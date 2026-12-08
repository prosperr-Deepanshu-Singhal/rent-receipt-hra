package com.rentreceipt.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.rentreceipt.config.AppProperties;
import com.rentreceipt.web.ApiException;
import com.rentreceipt.web.Dtos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;

/**
 * Reads landlord, tenant, address, rent and start date from an uploaded agreement using Hugging Face.
 * The file is processed in memory and its bytes are wiped afterwards; nothing is written to disk or the database.
 * When no API key is configured, extraction is reported as unavailable and the manual form is used instead.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExtractionService {

    private static final int MAX_TEXT_CHARS = 12_000;
    private static final String SYSTEM_PROMPT = """
            You extract fields from Indian residential rental agreements.
            Reply with ONLY a JSON object, no other text, with these keys:
            "tenant_name", "landlord_name", "property_address", "monthly_rent" (number, rupees, no commas),
            "start_date" (YYYY-MM-DD, the date the tenancy starts), "city".
            Use null for anything you cannot find. Do not guess.""";

    private final AppProperties props;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public boolean available() {
        return props.hf().enabled();
    }

    public Dtos.ExtractResponse extract(byte[] file, String contentType, String filename) {
        if (!available()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EXTRACTION_UNAVAILABLE",
                    "Automatic reading is unavailable right now. Please fill in the form by hand.");
        }
        try {
            String type = detectType(file, contentType, filename);
            String reply = switch (type) {
                case "pdf" -> fromPdf(file);
                case "image" -> askVision(file, imageMime(contentType));
                default -> throw ApiException.badRequest("Upload a PDF or a photo (JPG or PNG) of the agreement");
            };
            Dtos.ExtractResponse out = parse(reply);
            log.info("Agreement extraction succeeded ({} bytes, type {})", file.length, type);
            return out;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Agreement extraction failed: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "EXTRACTION_FAILED",
                    "We couldn't read this agreement. Please fill in the form by hand.");
        } finally {
            Arrays.fill(file, (byte) 0); // uploaded agreement is not kept
        }
    }

    private String fromPdf(byte[] file) throws IOException, InterruptedException {
        try (PDDocument doc = Loader.loadPDF(file)) {
            String text = new PDFTextStripper().getText(doc).trim();
            if (text.length() >= 200) {
                return askText(text.length() > MAX_TEXT_CHARS ? text.substring(0, MAX_TEXT_CHARS) : text);
            }
            // Scanned PDF with no text layer: send the first page as an image to the vision model.
            BufferedImage page = new PDFRenderer(doc).renderImageWithDPI(0, 150);
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(page, "png", png);
            return askVision(png.toByteArray(), "image/png");
        }
    }

    private String askText(String agreementText) throws IOException, InterruptedException {
        ObjectNode body = baseBody(props.hf().textModel());
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", SYSTEM_PROMPT);
        messages.addObject().put("role", "user").put("content", "Agreement text:\n\n" + agreementText);
        return send(body);
    }

    private String askVision(byte[] image, String mime) throws IOException, InterruptedException {
        ObjectNode body = baseBody(props.hf().visionModel());
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", SYSTEM_PROMPT);
        ObjectNode user = messages.addObject().put("role", "user");
        ArrayNode parts = user.putArray("content");
        parts.addObject().put("type", "text").put("text", "This is a photo of a rental agreement page.");
        parts.addObject().put("type", "image_url").putObject("image_url")
                .put("url", "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(image));
        return send(body);
    }

    private ObjectNode baseBody(String model) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("temperature", 0);
        body.put("max_tokens", 2048); // room for "thinking" models (e.g. Gemini) plus the short JSON answer
        return body;
    }

    /** Hugging Face Inference Providers expose an OpenAI-compatible chat completions endpoint. */
    private String send(ObjectNode body) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(props.hf().baseUrl().replaceAll("/+$", "") + "/chat/completions"))
                .timeout(Duration.ofSeconds(props.hf().timeoutSeconds()))
                .header("Authorization", "Bearer " + props.hf().apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            // The provider's error text (e.g. "no credits", "invalid key") never contains the agreement itself.
            String detail = res.body() == null ? "" : res.body().replaceAll("\\s+", " ");
            throw new IOException("AI provider returned HTTP " + res.statusCode() + ": "
                    + (detail.length() > 300 ? detail.substring(0, 300) : detail));
        }
        String content = mapper.readTree(res.body()).path("choices").path(0).path("message").path("content").asText("");
        if (content.isBlank()) throw new IOException("AI provider returned an empty answer");
        return content;
    }

    /** Takes the first JSON object in the model's reply and keeps only values that look right. */
    Dtos.ExtractResponse parse(String reply) throws IOException {
        // Reasoning models (e.g. Qwen3.5) may write their thinking in <think>...</think> before the JSON.
        reply = reply.replaceAll("(?s)<think>.*?</think>", "");
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end <= start) throw new IOException("No JSON in model reply");
        JsonNode j = mapper.readTree(reply.substring(start, end + 1));

        BigDecimal rent = null;
        String rentRaw = text(j, "monthly_rent");
        if (rentRaw != null) {
            try {
                BigDecimal v = new BigDecimal(rentRaw.replaceAll("[^0-9.]", ""));
                if (v.signum() > 0 && v.compareTo(BigDecimal.valueOf(10_000_000)) < 0) rent = v;
            } catch (NumberFormatException ignored) {
                // leave empty for the user to fill
            }
        }
        YearMonth startMonth = null;
        String date = text(j, "start_date");
        if (date != null) {
            try {
                startMonth = YearMonth.from(LocalDate.parse(date.trim()));
            } catch (RuntimeException ignored) {
                // leave empty
            }
        }
        Dtos.ExtractResponse out = new Dtos.ExtractResponse(text(j, "tenant_name"), text(j, "landlord_name"),
                text(j, "property_address"), rent, startMonth, text(j, "city"));
        if (out.tenantName() == null && out.landlordName() == null && out.monthlyRent() == null) {
            throw new IOException("Nothing useful extracted");
        }
        return out;
    }

    private static String text(JsonNode j, String key) {
        JsonNode n = j.get(key);
        if (n == null || n.isNull()) return null;
        String s = n.asText().trim();
        return s.isEmpty() || s.equalsIgnoreCase("null") ? null : s;
    }

    private static String detectType(byte[] file, String contentType, String filename) {
        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        String fn = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (file.length > 4 && file[0] == '%' && file[1] == 'P' && file[2] == 'D' && file[3] == 'F') return "pdf";
        if (ct.startsWith("image/") || fn.endsWith(".jpg") || fn.endsWith(".jpeg") || fn.endsWith(".png")) return "image";
        if (ct.equals("application/pdf") || fn.endsWith(".pdf")) return "pdf";
        return "unknown";
    }

    private static String imageMime(String contentType) {
        return contentType != null && contentType.startsWith("image/") ? contentType : "image/jpeg";
    }
}
