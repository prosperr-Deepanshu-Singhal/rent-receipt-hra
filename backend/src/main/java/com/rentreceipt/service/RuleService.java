package com.rentreceipt.service;

import com.rentreceipt.core.RuleSet;
import com.rentreceipt.domain.MetroCity;
import com.rentreceipt.domain.TaxRuleConfig;
import com.rentreceipt.repo.MetroCityRepository;
import com.rentreceipt.repo.TaxRuleConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Reads tax and scoring rules from the database. Values are re-read on each call: the tables are tiny. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RuleService {

    private final TaxRuleConfigRepository ruleRepo;
    private final MetroCityRepository metroRepo;

    public RuleSet rules() {
        Map<String, String> v = ruleRepo.findAll().stream()
                .filter(r -> r.getEffectiveTo() == null || !r.getEffectiveTo().isBefore(LocalDate.now()))
                .collect(Collectors.toMap(TaxRuleConfig::getRuleKey, TaxRuleConfig::getRuleValue, (a, b) -> b));
        RuleSet d = RuleSet.defaults();
        return new RuleSet(
                dec(v, "landlord_pan_yearly_threshold", d.panYearlyThreshold()),
                dec(v, "revenue_stamp_cash_threshold", d.stampCashThreshold()),
                dec(v, "tds_rent_monthly_threshold", d.tdsMonthlyThreshold()),
                dec(v, "hra_metro_pct", d.hraMetroPct()),
                dec(v, "hra_non_metro_pct", d.hraNonMetroPct()),
                dec(v, "score_large_hra_threshold", d.largeHraThreshold()),
                num(v, "score_points_no_agreement", d.pointsNoAgreement()),
                num(v, "score_points_large_hra", d.pointsLargeHra()),
                num(v, "score_points_high_rent", d.pointsHighRent()),
                num(v, "score_points_cash_no_agreement", d.pointsCashNoAgreement()),
                num(v, "score_points_both_contacts", d.pointsBothContacts()),
                v.getOrDefault("pattern_pan", d.panPattern()),
                v.getOrDefault("pattern_ref_upi_imps", d.upiImpsRefPattern()),
                v.getOrDefault("pattern_ref_neft", d.neftRefPattern()),
                v.getOrDefault("pattern_ref_cheque", d.chequeRefPattern()));
    }

    /** Version label stored with each HRA calculation: the latest effective date among the rules. */
    public String ruleVersion() {
        return ruleRepo.findAll().stream().map(TaxRuleConfig::getEffectiveFrom)
                .max(Comparator.naturalOrder()).map(d -> "rules-" + d).orElse("rules-default");
    }

    /**
     * Metro status depends on the financial year: Bengaluru is non-metro for FY 2025-26 and metro from FY 2026-27.
     * {@code onDate} is any date inside the rent period; the FY start (1 April) is compared with effective_from.
     */
    public boolean isMetro(String city, LocalDate onDate) {
        if (city == null) return false;
        LocalDate fyStart = financialYearStart(onDate == null ? LocalDate.now() : onDate);
        String wanted = normalise(city);
        return metroRepo.findAll().stream()
                .anyMatch(m -> normalise(m.getCity()).equals(wanted) && !m.getEffectiveFrom().isAfter(fyStart));
    }

    /** City names with the date each became a 50% HRA city, for the UI. */
    public List<Map<String, Object>> metroCities() {
        return metroRepo.findAll().stream()
                .sorted(Comparator.comparing(MetroCity::getCity))
                .map(m -> Map.<String, Object>of("city", m.getCity(), "effectiveFrom", m.getEffectiveFrom().toString()))
                .toList();
    }

    public List<TaxRuleConfig> allRules() {
        return ruleRepo.findAll().stream().sorted(Comparator.comparing(TaxRuleConfig::getRuleKey)).toList();
    }

    static LocalDate financialYearStart(LocalDate d) {
        int year = MonthDay.from(d).isBefore(MonthDay.of(4, 1)) ? d.getYear() - 1 : d.getYear();
        return LocalDate.of(year, 4, 1);
    }

    private static String normalise(String city) {
        String c = city.trim().toLowerCase(Locale.ROOT);
        return switch (c) {
            case "bangalore", "bengaluru" -> "bengaluru";
            case "bombay", "mumbai" -> "mumbai";
            case "calcutta", "kolkata" -> "kolkata";
            case "madras", "chennai" -> "chennai";
            case "new delhi", "delhi" -> "delhi";
            default -> c;
        };
    }

    private static BigDecimal dec(Map<String, String> v, String key, BigDecimal fallback) {
        return parse(v, key, fallback, BigDecimal::new);
    }

    private static int num(Map<String, String> v, String key, int fallback) {
        return parse(v, key, fallback, Integer::parseInt);
    }

    private static <T> T parse(Map<String, String> v, String key, T fallback, Function<String, T> fn) {
        String raw = v.get(key);
        if (raw == null) {
            log.warn("Rule {} missing from tax_rule_config, using default {}", key, fallback);
            return fallback;
        }
        try {
            return fn.apply(raw.trim());
        } catch (RuntimeException e) {
            log.warn("Rule {} has an invalid value, using default {}", key, fallback);
            return fallback;
        }
    }
}
