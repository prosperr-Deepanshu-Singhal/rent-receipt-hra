package com.rentreceipt.service;

import com.rentreceipt.core.Masking;
import com.rentreceipt.domain.HraCalculation;
import com.rentreceipt.domain.Lead;
import com.rentreceipt.domain.LeadReason;
import com.rentreceipt.domain.RentDetails;
import com.rentreceipt.repo.HraCalculationRepository;
import com.rentreceipt.repo.LeadReasonRepository;
import com.rentreceipt.repo.LeadRepository;
import com.rentreceipt.repo.RentDetailsRepository;
import com.rentreceipt.web.Dtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** Leads page data. Phone and PAN are always masked here and in the CSV. */
@Service
@RequiredArgsConstructor
public class AdminLeadService {

    private final LeadRepository leadRepo;
    private final LeadReasonRepository reasonRepo;
    private final RentDetailsRepository rentRepo;
    private final HraCalculationRepository hraRepo;

    public List<Dtos.AdminLead> list(Integer minScore, String type) {
        return leadRepo.findByScoreGreaterThanEqualOrderByScoreDescCreatedAtDesc(minScore == null ? 0 : minScore)
                .stream()
                .filter(l -> type == null || type.isBlank() || Arrays.asList(l.getLeadTypes().split(",")).contains(type))
                .map(this::toDto)
                .toList();
    }

    public String csv(Integer minScore, String type) {
        StringBuilder sb = new StringBuilder(
                "name,phone,email,score,lead_types,reasons,city,monthly_rent,has_agreement,payment_mode,landlord_pan,hra_exemption,created_at\n");
        for (Dtos.AdminLead l : list(minScore, type)) {
            sb.append(String.join(",",
                    esc(l.name()), esc(l.phone()), esc(l.email()), String.valueOf(l.score()),
                    esc(String.join("|", l.leadTypes())), esc(String.join("; ", l.reasons())),
                    esc(l.city()), str(l.monthlyRent()), str(l.hasAgreement()), esc(l.paymentMode()),
                    esc(l.landlordPan()), str(l.hraExemption()), l.createdAt().toString())).append('\n');
        }
        return sb.toString();
    }

    private Dtos.AdminLead toDto(Lead l) {
        RentDetails rent = rentRepo.findFirstBySessionIdAndActiveTrueOrderByCreatedAtDesc(l.getSessionId()).orElse(null);
        HraCalculation hra = hraRepo.findFirstBySessionIdOrderByCreatedAtDesc(l.getSessionId()).orElse(null);
        List<String> reasons = reasonRepo.findByLeadIdOrderByPointsDesc(l.getId()).stream()
                .map(LeadReason::getReasonText).collect(Collectors.toList());
        List<String> types = l.getLeadTypes().isBlank() ? List.of() : List.of(l.getLeadTypes().split(","));
        return new Dtos.AdminLead(l.getId(), l.getName(), Masking.phone(l.getPhone()), l.getEmail(), l.getScore(),
                types, reasons, l.getCreatedAt(),
                rent == null ? null : rent.getCity(),
                rent == null ? null : rent.getMonthlyRent(),
                rent == null ? null : rent.isHasAgreement(),
                rent == null ? null : rent.getPaymentMode().name(),
                rent == null || rent.getLandlordPan() == null ? null : Masking.pan(rent.getLandlordPan()),
                hra == null ? null : hra.getExemption());
    }

    /** CSV-escapes a value and neutralises spreadsheet formulas (=, +, -, @). */
    static String esc(String v) {
        if (v == null) return "";
        String s = v;
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) s = "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }
}
