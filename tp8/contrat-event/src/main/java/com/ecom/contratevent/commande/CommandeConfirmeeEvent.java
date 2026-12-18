package com.ecom.contratevent.commande;

import com.ecom.contratevent.commun.*;
import java.time.Instant;
import java.util.UUID;

public record CommandeConfirmeeEvent(
        UUID eventId, int eventVersion, String occurredAt, String correlationId,
        UUID causationId, CommandePayload commande) implements Evenement {
    public static final String TOPIC = "commande.confirmee";

    public String topic() {
        return TOPIC;
    }

    public static CommandeConfirmeeEvent depuis(Evenement source, CommandePayload commande) {
        return new CommandeConfirmeeEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                source.correlationId(), source.eventId(), commande);
    }
}
