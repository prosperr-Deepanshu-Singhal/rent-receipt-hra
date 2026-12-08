package com.rentreceipt.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hra_calculation")
@Getter
@Setter
@NoArgsConstructor
public class HraCalculation {
    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "basic_monthly", nullable = false, precision = 12, scale = 2)
    private BigDecimal basicMonthly;

    @Column(name = "hra_monthly", nullable = false, precision = 12, scale = 2)
    private BigDecimal hraMonthly;

    @Column(name = "rent_monthly", nullable = false, precision = 12, scale = 2)
    private BigDecimal rentMonthly;

    @Column(name = "is_metro", nullable = false)
    private boolean metro;

    @Column(name = "hra_received", nullable = false, precision = 12, scale = 2)
    private BigDecimal hraReceived;

    @Column(name = "rent_minus_10pct", nullable = false, precision = 12, scale = 2)
    private BigDecimal rentMinus10Pct;

    @Column(name = "pct_of_basic", nullable = false, precision = 12, scale = 2)
    private BigDecimal pctOfBasic;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal exemption;

    @Column(name = "limiting_factor", nullable = false)
    private String limitingFactor;

    @Column(name = "rule_version", nullable = false)
    private String ruleVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
