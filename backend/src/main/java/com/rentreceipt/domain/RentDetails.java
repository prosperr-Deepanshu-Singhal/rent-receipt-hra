package com.rentreceipt.domain;

import com.rentreceipt.core.PaymentMode;
import com.rentreceipt.core.ReceiptFrequency;
import com.rentreceipt.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "rent_details")
@Getter
@Setter
@NoArgsConstructor
public class RentDetails {
    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "tenant_name", nullable = false)
    private String tenantName;

    @Column(name = "landlord_name", nullable = false)
    private String landlordName;

    @Column(name = "landlord_address", nullable = false)
    private String landlordAddress;

    @Column(name = "monthly_rent", nullable = false, precision = 12, scale = 2)
    private BigDecimal monthlyRent;

    /** First day of the start month. */
    @Column(name = "start_month", nullable = false)
    private LocalDate startMonth;

    /** First day of the end month. */
    @Column(name = "end_month", nullable = false)
    private LocalDate endMonth;

    @Column(nullable = false)
    private String city;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "landlord_pan_enc")
    private String landlordPan;

    @Column(name = "landlord_no_pan_form60", nullable = false)
    private boolean landlordNoPan;

    /** NONE, PARENT, SPOUSE, SIBLING, OTHER_RELATIVE (needed for Form 124). */
    @Column(name = "landlord_relationship", nullable = false)
    private String landlordRelationship = "NONE";

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_mode", nullable = false)
    private PaymentMode paymentMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "receipt_frequency", nullable = false)
    private ReceiptFrequency frequency;

    @Column(name = "has_agreement", nullable = false)
    private boolean hasAgreement;

    @Column(name = "ai_extracted", nullable = false)
    private boolean aiExtracted;

    @Column(name = "agreement_rent", precision = 12, scale = 2)
    private BigDecimal agreementRent;

    @Column(name = "declaration_accepted", nullable = false)
    private boolean declarationAccepted;

    /** Only the latest rent details of a session are active; older ones keep their receipts as REPLACED. */
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
