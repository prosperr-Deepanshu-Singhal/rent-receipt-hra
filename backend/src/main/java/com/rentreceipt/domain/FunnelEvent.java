package com.rentreceipt.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "funnel_event")
@Getter
@NoArgsConstructor
public class FunnelEvent {
    public static final String VISIT = "VISIT";
    public static final String RECEIPTS_PREVIEWED = "RECEIPTS_PREVIEWED";
    public static final String LEAD_CREATED = "LEAD_CREATED";
    public static final String PDF_DOWNLOADED = "PDF_DOWNLOADED";

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public FunnelEvent(UUID sessionId, String eventType) {
        this.sessionId = sessionId;
        this.eventType = eventType;
    }
}
