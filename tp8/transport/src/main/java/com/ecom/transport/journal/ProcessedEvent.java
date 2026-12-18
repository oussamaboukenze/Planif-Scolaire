package com.ecom.transport.journal;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processed_event")
public class ProcessedEvent {
    @Id private UUID eventId;
    @Column(nullable = false) private Instant traiteLe;

    protected ProcessedEvent() {}

    public ProcessedEvent(UUID eventId) {
        this.eventId = eventId;
        this.traiteLe = Instant.now();
    }
}
