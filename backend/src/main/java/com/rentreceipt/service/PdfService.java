package com.rentreceipt.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfGState;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.rentreceipt.config.AppProperties;
import com.rentreceipt.core.Money;
import com.rentreceipt.core.PaymentMode;
import com.rentreceipt.domain.Receipt;
import com.rentreceipt.domain.RentDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Renders receipts, two per A4 page. The app never draws a signature or a stamp: it prints the signature line,
 * an empty stamp box when the rule needs one, and a blank reference line when the user left the UTR empty.
 */
@Service
public class PdfService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Color GREY = new Color(110, 110, 110);
    private static final Color LINE = new Color(150, 150, 150);

    private static final Font TITLE = new Font(Font.HELVETICA, 15, Font.BOLD);
    private static final Font BOLD = new Font(Font.HELVETICA, 10.5f, Font.BOLD);
    private static final Font BODY = new Font(Font.HELVETICA, 10.5f, Font.NORMAL);
    private static final Font SMALL = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, GREY);

    private static final Color WATERMARK_COLOR = new Color(11, 59, 36); // Prosperr green

    private final AppProperties props;
    private final String watermarkText;

    /** WATERMARK_TEXT sets the faint text drawn behind each receipt; empty turns it off. */
    public PdfService(AppProperties props, @Value("${WATERMARK_TEXT:Prosperr}") String watermarkText) {
        this.props = props;
        this.watermarkText = watermarkText == null ? "" : watermarkText.trim();
    }

    public byte[] render(RentDetails rd, List<Receipt> receipts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            if (!watermarkText.isEmpty()) writer.setPageEvent(new Watermark(watermarkText));
            doc.addTitle("Rent receipts - " + rd.getTenantName());
            doc.open();
            for (int i = 0; i < receipts.size(); i++) {
                if (i > 0 && i % 2 == 0) doc.newPage();
                doc.add(receiptBlock(rd, receipts.get(i)));
                if (i % 2 == 0 && i + 1 < receipts.size()) {
                    Paragraph cut = new Paragraph("- - - - - - - - - - - - - - - - - - - - cut here - - - - - - - - - - - - - - - - - - - -", SMALL);
                    cut.setAlignment(Element.ALIGN_CENTER);
                    cut.setSpacingBefore(14);
                    cut.setSpacingAfter(14);
                    doc.add(cut);
                }
            }
            doc.close();
        } catch (DocumentException | IOException | WriterException e) {
            throw new IllegalStateException("Could not build the receipts PDF", e);
        }
        return out.toByteArray();
    }

    private PdfPTable receiptBlock(RentDetails rd, Receipt r) throws DocumentException, IOException, WriterException {
        PdfPTable outer = new PdfPTable(1);
        outer.setWidthPercentage(100);
        outer.setKeepTogether(true);
        PdfPCell frame = new PdfPCell();
        frame.setBorderColor(LINE);
        frame.setPadding(14);
        frame.setMinimumHeight(350);

        // Header: title + receipt number
        PdfPTable head = new PdfPTable(new float[]{1.2f, 1f});
        head.setWidthPercentage(100);
        head.addCell(plain(new Phrase("RENT RECEIPT", TITLE), Element.ALIGN_LEFT));
        Phrase no = new Phrase();
        no.add(new Chunk("Receipt No: ", BODY));
        no.add(new Chunk(r.getReceiptNo(), BOLD));
        head.addCell(plain(no, Element.ALIGN_RIGHT));
        Phrase period = new Phrase();
        period.add(new Chunk("Period: ", BODY));
        period.add(new Chunk(ReceiptService.periodLabel(r), BOLD));
        PdfPCell periodCell = plain(period, Element.ALIGN_LEFT);
        periodCell.setColspan(2);
        periodCell.setPaddingTop(6);
        head.addCell(periodCell);
        frame.addElement(head);

        // Main sentence
        Paragraph body = new Paragraph();
        body.setLeading(16);
        body.setSpacingBefore(12);
        body.add(new Chunk("Received a sum of ", BODY));
        body.add(new Chunk(Money.rupees(r.getAmount()), BOLD));
        body.add(new Chunk(" (" + Money.inWords(r.getAmount()) + ") from ", BODY));
        body.add(new Chunk(rd.getTenantName(), BOLD));
        body.add(new Chunk(" towards rent of the property at " + rd.getLandlordAddress()
                + " for the period " + ReceiptService.periodLabel(r) + ".", BODY));
        frame.addElement(body);

        // Payment line
        Paragraph pay = new Paragraph(paymentLine(r), BODY);
        pay.setSpacingBefore(10);
        frame.addElement(pay);

        // Landlord details
        Paragraph landlord = new Paragraph();
        landlord.setSpacingBefore(8);
        landlord.add(new Chunk("Landlord: ", BODY));
        landlord.add(new Chunk(rd.getLandlordName(), BOLD));
        String panText = panLine(rd);
        if (panText != null) {
            landlord.add(Chunk.NEWLINE);
            landlord.add(new Chunk(panText, BODY));
        }
        frame.addElement(landlord);

        // Stamp box (left) and signature (right)
        PdfPTable sign = new PdfPTable(new float[]{1f, 1.3f});
        sign.setWidthPercentage(100);
        sign.setSpacingBefore(16);
        if (r.isStampRequired()) {
            PdfPCell stamp = new PdfPCell(new Phrase("Affix Rs. 1 revenue stamp here.\nLandlord to sign across the stamp.", SMALL));
            stamp.setBorderColor(LINE);
            stamp.setFixedHeight(62);
            stamp.setHorizontalAlignment(Element.ALIGN_CENTER);
            stamp.setVerticalAlignment(Element.ALIGN_MIDDLE);
            stamp.setPadding(6);
            sign.addCell(stamp);
        } else {
            sign.addCell(plain(new Phrase(""), Element.ALIGN_LEFT));
        }
        boolean signatureRequired = r.getPaymentMode() == PaymentMode.CASH;
        Phrase sig = new Phrase();
        sig.add(new Chunk("\n\n______________________________\n", BODY));
        sig.add(new Chunk("Landlord signature" + (signatureRequired ? "" : " (optional for online payment)"), SMALL));
        sig.add(new Chunk("\nDate: ________________", SMALL));
        PdfPCell sigCell = plain(sig, Element.ALIGN_RIGHT);
        sigCell.setVerticalAlignment(Element.ALIGN_BOTTOM);
        sign.addCell(sigCell);
        frame.addElement(sign);

        // Footer: QR + verify text
        String verifyUrl = props.publicBaseUrl().replaceAll("/+$", "") + "/verify/" + r.getReceiptNo();
        PdfPTable foot = new PdfPTable(new float[]{0.22f, 1f});
        foot.setWidthPercentage(100);
        foot.setSpacingBefore(12);
        Image qr = Image.getInstance(qrPng(verifyUrl));
        qr.scaleAbsolute(58, 58);
        PdfPCell qrCell = new PdfPCell(qr, false);
        qrCell.setBorder(Rectangle.NO_BORDER);
        foot.addCell(qrCell);
        String generated = DAY.format(r.getGeneratedAt().atZone(IST));
        PdfPCell note = plain(new Phrase("Verify this receipt: " + verifyUrl + "\nGenerated on " + generated
                + ". Valid only when signed by the landlord or backed by the payment reference above.", SMALL),
                Element.ALIGN_LEFT);
        note.setVerticalAlignment(Element.ALIGN_MIDDLE);
        foot.addCell(note);
        frame.addElement(foot);

        outer.addCell(frame);
        return outer;
    }

    static String paymentLine(Receipt r) {
        String date = r.getPaidOn() == null ? "________________" : DAY.format(r.getPaidOn());
        PaymentMode m = r.getPaymentMode();
        if (m == PaymentMode.CASH) {
            return "Payment: Cash, paid on " + date;
        }
        String ref = r.getPaymentRef() == null ? "______________________________" : r.getPaymentRef();
        return "Payment: " + m.name() + " on " + date + ",  " + m.referenceLabel() + " " + ref;
    }

    static String panLine(RentDetails rd) {
        if (rd.getLandlordPan() != null && !rd.getLandlordPan().isBlank()) {
            return "Landlord PAN: " + rd.getLandlordPan();
        }
        if (rd.isLandlordNoPan()) {
            return "Landlord PAN: not available (landlord's declaration and Form 60 attached)";
        }
        return null;
    }

    private static PdfPCell plain(Phrase p, int align) {
        PdfPCell c = new PdfPCell(p);
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(align);
        c.setPadding(0);
        return c;
    }

    /**
     * Draws a faint diagonal watermark behind each of the two receipt slots on every page.
     * It goes on the layer UNDER the content, so it never covers the printed details.
     */
    private static final class Watermark extends PdfPageEventHelper {
        private final String text;
        private BaseFont font;

        Watermark(String text) {
            this.text = text;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            try {
                if (font == null) font = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.WINANSI, false);
                PdfContentByte under = writer.getDirectContentUnder();
                float w = document.getPageSize().getWidth();
                float h = document.getPageSize().getHeight();
                under.saveState();
                PdfGState faint = new PdfGState();
                faint.setFillOpacity(0.07f);
                under.setGState(faint);
                under.setColorFill(WATERMARK_COLOR);
                under.beginText();
                under.setFontAndSize(font, 72);
                under.showTextAligned(Element.ALIGN_CENTER, text, w / 2, h * 0.72f, 30); // top receipt
                under.showTextAligned(Element.ALIGN_CENTER, text, w / 2, h * 0.27f, 30); // bottom receipt
                under.endText();
                under.restoreState();
            } catch (Exception e) {
                // A watermark problem must never block the receipts; skip it on this page.
            }
        }
    }

    private static byte[] qrPng(String text) throws WriterException, IOException {
        BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 240, 240);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(m, "PNG", out);
        return out.toByteArray();
    }
}
