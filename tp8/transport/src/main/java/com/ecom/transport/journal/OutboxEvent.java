package com.ecom.transport.journal;

import com.ecom.contratevent.commun.Evenement;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_event", indexes = @Index(columnList = "statut, cree_le"))
public class OutboxEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private UUID eventId;
    @Column(nullable = false) private String clePartition;
    @Column(nullable = false) private String topic;
    @Lob @Column(nullable = false) private String payload;
    @Column(nullable = false) private int statut;
    @Column(name = "cree_le", nullable = false) private Instant creeLe;
    private Instant envoyeLe;

    protected OutboxEvent() {}

    public OutboxEvent(Evenement fait, String payload) {
        this.eventId = fait.eventId();
        this.clePartition = fait.commande().id().toString();
        this.topic = fait.topic();
        this.payload = payload;
        this.creeLe = Instant.now();
    }

    public UUID eventId() { return eventId; }
    public String clePartition() { return clePartition; }
    public String topic() { return topic; }
    public String payload() { return payload; }
}
