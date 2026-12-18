package com.ecom.contratevent.client;

import com.ecom.contratevent.commun.*;
import java.time.Instant;
import java.util.UUID;

public record CommandeClientValideeEvent(
        UUID eventId, int eventVersion, String occurredAt, String correlationId,
        UUID causationId, CommandePayload commande) implements Evenement {
    public static final String TOPIC = "commande.client.validee";

    public String topic() {
        return TOPIC;
    }

    public static CommandeClientValideeEvent depuis(Evenement source, CommandePayload commande) {
        return new CommandeClientValideeEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                source.correlationId(), source.eventId(), commande);
    }
}
