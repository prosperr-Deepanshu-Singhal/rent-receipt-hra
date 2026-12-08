package com.rentreceipt.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** Anonymous visit. Everything the user enters hangs off a session until they become a lead. */
@Entity
@Table(name = "user_session")
@Getter
@NoArgsConstructor
public class UserSession {
    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
