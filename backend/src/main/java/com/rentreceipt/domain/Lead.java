package com.rentreceipt.domain;

import com.rentreceipt.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lead")
@Getter
@Setter
@NoArgsConstructor
public class Lead {
    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    @Column(nullable = false)
    private String name;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "phone_enc")
    private String phone;

    private String email;

    @Column(nullable = false)
    private boolean consent;

    @Column(name = "consent_at", nullable = false)
    private Instant consentAt;

    @Column(nullable = false)
    private int score;

    /** Comma-separated: RENTAL_AGREEMENT, TAX_PLANNING, HIGH_VALUE_TDS */
    @Column(name = "lead_types", nullable = false)
    private String leadTypes = "";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
