package com.ecom.contratevent.commande;

import com.ecom.contratevent.commun.*;
import java.time.Instant;
import java.util.UUID;

public record CommandeAnnuleeEvent(
        UUID eventId, int eventVersion, String occurredAt, String correlationId,
        UUID causationId, CommandePayload commande, String motif) implements Evenement {
    public static final String TOPIC = "commande.annulee";

    public String topic() {
        return TOPIC;
    }

    public static CommandeAnnuleeEvent depuis(Evenement source, CommandePayload commande, String motif) {
        return new CommandeAnnuleeEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                source.correlationId(), source.eventId(), commande, motif);
    }
}
