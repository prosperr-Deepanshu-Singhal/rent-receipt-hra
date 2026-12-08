package com.rentreceipt.service;

import com.rentreceipt.core.LeadScorer;
import com.rentreceipt.domain.FunnelEvent;
import com.rentreceipt.domain.HraCalculation;
import com.rentreceipt.domain.Lead;
import com.rentreceipt.domain.LeadReason;
import com.rentreceipt.domain.RentDetails;
import com.rentreceipt.repo.HraCalculationRepository;
import com.rentreceipt.repo.LeadReasonRepository;
import com.rentreceipt.repo.LeadRepository;
import com.rentreceipt.repo.RentDetailsRepository;
import com.rentreceipt.web.ApiException;
import com.rentreceipt.web.Dtos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class LeadService {

    private static final Pattern PHONE = Pattern.compile("[6-9]\\d{9}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private final SessionService sessionService;
    private final RuleService ruleService;
    private final FunnelService funnel;
    private final LeadRepository leadRepo;
    private final LeadReasonRepository reasonRepo;
    private final RentDetailsRepository rentRepo;
    private final HraCalculationRepository hraRepo;

    /** Creates the lead (or updates it if the same session submits again) and scores it. */
    @Transactional
    public Dtos.LeadResponse capture(Dtos.LeadRequest req) {
        sessionService.requireExists(req.sessionId());
        if (!Boolean.TRUE.equals(req.consent())) {
            throw ApiException.badRequest("Please agree to be contacted to download your receipts");
        }
        String name = req.name() == null ? "" : req.name().trim();
        if (name.isEmpty()) throw ApiException.badRequest("Enter your name");

        String phone = normalisePhone(req.phone());
        String email = req.email() == null || req.email().isBlank() ? null : req.email().trim().toLowerCase();
        if (phone == null && email == null) throw ApiException.badRequest("Enter a phone number or an email");
        if (phone != null && !PHONE.matcher(phone).matches()) {
            throw ApiException.badRequest("Enter a valid 10-digit Indian mobile number");
        }
        if (email != null && !EMAIL.matcher(email).matches()) throw ApiException.badRequest("Enter a valid email");

        RentDetails rent = rentRepo.findFirstBySessionIdAndActiveTrueOrderByCreatedAtDesc(req.sessionId()).orElse(null);
        if (rent != null) {
            if (!Boolean.TRUE.equals(req.declaration())) {
                throw ApiException.badRequest("Please confirm the rent details are true");
            }
            rent.setDeclarationAccepted(true);
        }
        HraCalculation hra = hraRepo.findFirstBySessionIdOrderByCreatedAtDesc(req.sessionId()).orElse(null);

        LeadScorer.Score score = LeadScorer.score(new LeadScorer.Facts(
                rent != null && rent.isHasAgreement(),
                rent == null ? null : rent.getMonthlyRent(),
                rent == null ? null : rent.getPaymentMode(),
                hra == null ? null : hra.getExemption(),
                phone != null, email != null), ruleService.rules());

        Lead lead = leadRepo.findBySessionId(req.sessionId()).orElseGet(Lead::new);
        boolean isNew = lead.getSessionId() == null;
        lead.setSessionId(req.sessionId());
        lead.setName(name);
        lead.setPhone(phone);
        lead.setEmail(email);
        lead.setConsent(true);
        lead.setConsentAt(Instant.now());
        lead.setScore(score.score());
        lead.setLeadTypes(String.join(",", score.leadTypes()));
        leadRepo.save(lead);

        reasonRepo.deleteByLeadId(lead.getId());
        for (LeadScorer.Reason r : score.reasons()) {
            LeadReason lr = new LeadReason();
            lr.setLeadId(lead.getId());
            lr.setRuleCode(r.code());
            lr.setReasonText(r.text());
            lr.setPoints(r.points());
            reasonRepo.save(lr);
        }
        if (isNew) funnel.record(req.sessionId(), FunnelEvent.LEAD_CREATED);
        log.info("Lead {} scored {} ({} reasons)", lead.getId(), score.score(), score.reasons().size());
        return new Dtos.LeadResponse(lead.getId(), rent != null);
    }

    public boolean hasLead(UUID sessionId) {
        return leadRepo.findBySessionId(sessionId).isPresent();
    }

    static String normalisePhone(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String digits = raw.replaceAll("\\D", "");
        if (digits.length() == 12 && digits.startsWith("91")) digits = digits.substring(2);
        if (digits.length() == 11 && digits.startsWith("0")) digits = digits.substring(1);
        return digits;
    }
}
