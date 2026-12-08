package com.rentreceipt.service;

import com.rentreceipt.core.ReceiptHash;
import com.rentreceipt.core.ReceiptPlanner;
import com.rentreceipt.core.RentInput;
import com.rentreceipt.core.RentValidator;
import com.rentreceipt.core.RuleSet;
import com.rentreceipt.domain.FunnelEvent;
import com.rentreceipt.domain.Receipt;
import com.rentreceipt.domain.RentDetails;
import com.rentreceipt.repo.ReceiptRepository;
import com.rentreceipt.repo.RentDetailsRepository;
import com.rentreceipt.web.ApiException;
import com.rentreceipt.web.Dtos;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReceiptService {

    private static final String NO_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; // no 0/O, 1/I/L
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final RuleService ruleService;
    private final SessionService sessionService;
    private final FunnelService funnel;
    private final RentDetailsRepository rentRepo;
    private final ReceiptRepository receiptRepo;
    private final SecureRandom random = new SecureRandom();

    /** Stateless check used while the user types; nothing is saved. */
    public Dtos.ValidationResponse validate(Dtos.RentRequest req) {
        RuleSet rules = ruleService.rules();
        RentInput in = req.toInput();
        RentValidator.Result r = RentValidator.validate(in, rules);
        List<Dtos.ReceiptPreview> preview = r.ok()
                ? ReceiptPlanner.plan(in, rules).stream()
                    .map(p -> new Dtos.ReceiptPreview(p.periodStart(), p.periodEnd(), p.amount(), p.paidOn(),
                            p.reference(), p.stampRequired()))
                    .toList()
                : List.of();
        return new Dtos.ValidationResponse(r.ok(), issues(r.errors()), issues(r.warnings()), r.panRequired(),
                r.panReason(), in.totalRent(), preview);
    }

    /**
     * Saves rent details and creates the receipts. Earlier receipts of the same session are kept but marked
     * REPLACED, so an old printout scanned by HR shows that it was superseded.
     */
    @Transactional
    public Dtos.SaveRentResponse save(UUID sessionId, Dtos.RentRequest req) {
        sessionService.requireExists(sessionId);
        RuleSet rules = ruleService.rules();
        RentInput in = req.toInput();
        RentValidator.Result result = RentValidator.validate(in, rules);
        if (!result.ok()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", "Please fix the highlighted fields",
                    result.errors().stream().map(e -> Map.of("field", e.field(), "message", e.message())).toList());
        }

        for (RentDetails old : rentRepo.findBySessionIdAndActiveTrue(sessionId)) {
            old.setActive(false);
            for (Receipt r : receiptRepo.findByRentDetailsIdOrderByPeriodStartAsc(old.getId())) {
                r.setStatus(Receipt.Status.REPLACED);
            }
        }

        RentDetails rd = new RentDetails();
        rd.setSessionId(sessionId);
        rd.setTenantName(in.tenantName());
        rd.setLandlordName(in.landlordName());
        rd.setLandlordAddress(in.landlordAddress());
        rd.setMonthlyRent(in.monthlyRent());
        rd.setStartMonth(in.startMonth().atDay(1));
        rd.setEndMonth(in.endMonth().atDay(1));
        rd.setCity(in.city());
        rd.setLandlordPan(in.landlordPan() == null || in.landlordPan().isBlank() ? null : in.landlordPan());
        rd.setLandlordNoPan(in.landlordNoPan());
        rd.setLandlordRelationship(in.landlordRelationship());
        rd.setPaymentMode(in.paymentMode());
        rd.setFrequency(in.frequency());
        rd.setHasAgreement(in.hasAgreement());
        rd.setAiExtracted(Boolean.TRUE.equals(req.aiExtracted()));
        rd.setAgreementRent(in.agreementRent());
        rentRepo.save(rd);

        Receipt.AmountSource source = rd.isAiExtracted() && rd.getAgreementRent() != null
                && rd.getAgreementRent().compareTo(rd.getMonthlyRent()) == 0
                ? Receipt.AmountSource.AGREEMENT_MATCHED : Receipt.AmountSource.TENANT_ENTERED;

        List<Receipt> receipts = ReceiptPlanner.plan(in, rules).stream().map(p -> {
            Receipt r = new Receipt();
            r.setRentDetailsId(rd.getId());
            r.setReceiptNo(newReceiptNo());
            r.setPeriodStart(p.periodStart().atDay(1));
            r.setPeriodEnd(p.periodEnd().atDay(1));
            r.setAmount(p.amount());
            r.setPaymentMode(rd.getPaymentMode());
            r.setPaidOn(p.paidOn());
            r.setPaymentRef(p.reference());
            r.setStampRequired(p.stampRequired());
            r.setAmountSource(source);
            r.setGeneratedAt(Instant.now().truncatedTo(ChronoUnit.MILLIS)); // DB keeps micros; hash must survive a reload
            r.setContentHash(hash(rd, r));
            return r;
        }).toList();
        receiptRepo.saveAll(receipts);
        funnel.record(sessionId, FunnelEvent.RECEIPTS_PREVIEWED);

        List<Dtos.ReceiptSummary> summaries = receipts.stream().map(r -> new Dtos.ReceiptSummary(
                r.getReceiptNo(), periodLabel(r), r.getAmount(), r.isStampRequired(), r.getPaymentRef() != null)).toList();
        int stamps = (int) receipts.stream().filter(Receipt::isStampRequired).count();
        return new Dtos.SaveRentResponse(rd.getId(), summaries, issues(result.warnings()), stamps);
    }

    public RentDetails activeRent(UUID sessionId) {
        return rentRepo.findFirstBySessionIdAndActiveTrueOrderByCreatedAtDesc(sessionId)
                .orElseThrow(() -> ApiException.notFound("Rent details"));
    }

    public List<Receipt> receipts(UUID rentDetailsId) {
        return receiptRepo.findByRentDetailsIdOrderByPeriodStartAsc(rentDetailsId);
    }

    /** Hash over everything printed on the receipt, so any change to the stored record is detectable. */
    public static String hash(RentDetails rd, Receipt r) {
        return ReceiptHash.of(r.getReceiptNo(), rd.getTenantName(), rd.getLandlordName(), rd.getLandlordAddress(),
                rd.getLandlordPan(), String.valueOf(rd.isLandlordNoPan()), r.getPeriodStart().toString(),
                r.getPeriodEnd().toString(), r.getAmount().stripTrailingZeros().toPlainString(),
                r.getPaymentMode().name(), r.getPaidOn() == null ? "" : r.getPaidOn().toString(),
                r.getPaymentRef(), r.getGeneratedAt().toString());
    }

    public static String periodLabel(Receipt r) {
        YearMonth s = YearMonth.from(r.getPeriodStart());
        YearMonth e = YearMonth.from(r.getPeriodEnd());
        return s.equals(e) ? s.format(MONTH) : s.format(MONTH) + " to " + e.format(MONTH);
    }

    private String newReceiptNo() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("RR-").append(Year.now().getValue() % 100).append('-');
            for (int i = 0; i < 6; i++) sb.append(NO_ALPHABET.charAt(random.nextInt(NO_ALPHABET.length())));
            String no = sb.toString();
            if (!receiptRepo.existsByReceiptNo(no)) return no;
        }
        throw new IllegalStateException("Could not allocate a receipt number");
    }

    private static List<Dtos.Issue> issues(List<RentValidator.Issue> list) {
        return list.stream().map(i -> new Dtos.Issue(i.field(), i.message())).toList();
    }
}
