package com.rentreceipt.web;

import com.rentreceipt.core.RuleSet;
import com.rentreceipt.domain.FunnelEvent;
import com.rentreceipt.domain.Receipt;
import com.rentreceipt.domain.RentDetails;
import com.rentreceipt.service.ExtractionService;
import com.rentreceipt.service.FunnelService;
import com.rentreceipt.service.HraService;
import com.rentreceipt.service.LeadService;
import com.rentreceipt.service.PdfService;
import com.rentreceipt.service.ReceiptService;
import com.rentreceipt.service.RuleService;
import com.rentreceipt.service.SessionService;
import com.rentreceipt.service.VerifyService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PublicController {

    private final SessionService sessionService;
    private final RuleService ruleService;
    private final ReceiptService receiptService;
    private final PdfService pdfService;
    private final HraService hraService;
    private final LeadService leadService;
    private final VerifyService verifyService;
    private final ExtractionService extractionService;
    private final FunnelService funnel;

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, UUID> createSession() {
        return Map.of("sessionId", sessionService.create());
    }

    @GetMapping("/config/rules")
    public Dtos.RulesResponse rules() {
        RuleSet r = ruleService.rules();
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("landlordPanYearlyThreshold", r.panYearlyThreshold());
        t.put("revenueStampCashThreshold", r.stampCashThreshold());
        t.put("tdsRentMonthlyThreshold", r.tdsMonthlyThreshold());
        t.put("hraMetroPct", r.hraMetroPct());
        t.put("hraNonMetroPct", r.hraNonMetroPct());
        t.put("panPattern", r.panPattern());
        return new Dtos.RulesResponse(t, ruleService.metroCities(), extractionService.available());
    }

    /** Is this city a metro for HRA in the financial year containing {@code date}? */
    @GetMapping("/config/metro")
    public Map<String, Object> isMetro(@RequestParam String city,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Map.of("city", city, "metro", ruleService.isMetro(city, date));
    }

    @PostMapping("/receipts/validate")
    public Dtos.ValidationResponse validate(@RequestBody Dtos.RentRequest req) {
        return receiptService.validate(req);
    }

    @PostMapping("/sessions/{sessionId}/rent")
    public Dtos.SaveRentResponse saveRent(@PathVariable UUID sessionId, @RequestBody Dtos.RentRequest req) {
        return receiptService.save(sessionId, req);
    }

    @PostMapping("/hra/calculate")
    public Dtos.HraResponse hra(@RequestBody Dtos.HraRequest req) {
        return hraService.calculate(req);
    }

    @PostMapping("/leads")
    @ResponseStatus(HttpStatus.CREATED)
    public Dtos.LeadResponse lead(@RequestBody Dtos.LeadRequest req) {
        return leadService.capture(req);
    }

    /** The PDF is released only after the lead (name, contact, consent) is captured. */
    @GetMapping("/receipts/{sessionId}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID sessionId) {
        sessionService.requireExists(sessionId);
        if (!leadService.hasLead(sessionId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "LEAD_REQUIRED", "Enter your contact details to download");
        }
        RentDetails rd = receiptService.activeRent(sessionId);
        List<Receipt> receipts = receiptService.receipts(rd.getId());
        byte[] pdf = pdfService.render(rd, receipts);
        funnel.record(sessionId, FunnelEvent.PDF_DOWNLOADED);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("rent-receipts.pdf").build().toString())
                .body(pdf);
    }

    @GetMapping("/verify/{receiptNo}")
    public Dtos.VerifyResponse verify(@PathVariable String receiptNo) {
        return verifyService.verify(receiptNo);
    }

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Dtos.ExtractResponse extract(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) throw ApiException.badRequest("The file is empty");
        return extractionService.extract(file.getBytes(), file.getContentType(), file.getOriginalFilename());
    }
}
