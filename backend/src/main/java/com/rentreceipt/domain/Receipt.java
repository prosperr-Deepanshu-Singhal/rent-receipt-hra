package com.rentreceipt.domain;

import com.rentreceipt.core.PaymentMode;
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
@Table(name = "receipt")
@Getter
@Setter
@NoArgsConstructor
public class Receipt {

    public enum Status { VALID, REPLACED }

    public enum AmountSource { TENANT_ENTERED, AGREEMENT_MATCHED }

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "rent_details_id", nullable = false)
    private UUID rentDetailsId;

    @Column(name = "receipt_no", nullable = false, unique = true)
    private String receiptNo;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_mode", nullable = false)
    private PaymentMode paymentMode;

    @Column(name = "paid_on")
    private LocalDate paidOn;

    /** UTR or cheque number. Null means the receipt prints a blank line to fill in by pen. */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "payment_ref_enc")
    private String paymentRef;

    @Column(name = "stamp_required", nullable = false)
    private boolean stampRequired;

    @Enumerated(EnumType.STRING)
    @Column(name = "amount_source", nullable = false)
    private AmountSource amountSource;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.VALID;

    @Column(name = "content_hash", nullable = false)
    private String contentHash;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt = Instant.now();
}
