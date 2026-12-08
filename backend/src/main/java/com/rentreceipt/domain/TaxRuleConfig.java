package com.rentreceipt.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "tax_rule_config")
@Getter
@NoArgsConstructor
public class TaxRuleConfig {
    @Id
    @Column(name = "rule_key")
    private String ruleKey;

    @Column(name = "rule_value", nullable = false)
    private String ruleValue;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "source_url")
    private String sourceUrl;

    private String note;
}
