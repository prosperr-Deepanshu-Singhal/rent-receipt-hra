package com.rentreceipt.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "lead_reason")
@Getter
@Setter
@NoArgsConstructor
public class LeadReason {
    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "lead_id", nullable = false)
    private UUID leadId;

    @Column(name = "rule_code", nullable = false)
    private String ruleCode;

    @Column(name = "reason_text", nullable = false)
    private String reasonText;

    @Column(nullable = false)
    private int points;
}
