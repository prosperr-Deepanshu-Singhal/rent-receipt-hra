package com.rentreceipt.service;

import com.rentreceipt.core.HraCalculator;
import com.rentreceipt.domain.HraCalculation;
import com.rentreceipt.repo.HraCalculationRepository;
import com.rentreceipt.repo.UserSessionRepository;
import com.rentreceipt.web.ApiException;
import com.rentreceipt.web.Dtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class HraService {

    private final RuleService ruleService;
    private final HraCalculationRepository repo;
    private final UserSessionRepository sessionRepo;

    @Transactional
    public Dtos.HraResponse calculate(Dtos.HraRequest req) {
        if (req.metro() == null) throw ApiException.badRequest("Choose metro or non-metro");
        HraCalculator.Result r;
        try {
            r = HraCalculator.calculate(req.basicMonthly(), req.hraMonthly(), req.rentMonthly(), req.metro(),
                    ruleService.rules());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest(e.getMessage());
        }

        // Saved only for real sessions, so the lead can be scored on the HRA figure.
        if (req.sessionId() != null && sessionRepo.existsById(req.sessionId())) {
            HraCalculation c = new HraCalculation();
            c.setSessionId(req.sessionId());
            c.setBasicMonthly(req.basicMonthly());
            c.setHraMonthly(req.hraMonthly());
            c.setRentMonthly(req.rentMonthly());
            c.setMetro(req.metro());
            c.setHraReceived(r.hraReceived());
            c.setRentMinus10Pct(r.rentMinus10PctBasic());
            c.setPctOfBasic(r.pctOfBasic());
            c.setExemption(r.exemption());
            c.setLimitingFactor(r.limitingFactor().name());
            c.setRuleVersion(ruleService.ruleVersion());
            repo.save(c);
        }

        return new Dtos.HraResponse(r.hraReceived(), r.rentMinus10PctBasic(), r.pctOfBasic(), r.pctUsed(),
                r.exemption(), r.limitingFactor().name(), r.taxableHra(),
                "HRA exemption applies only under the old tax regime. Under the new regime the full HRA is taxable.");
    }
}
