package com.ecom.contratevent.client;

import com.ecom.contratevent.commun.*;
import java.time.Instant;
import java.util.UUID;

public record CommandeClientRefuseeEvent(
        UUID eventId, int eventVersion, String occurredAt, String correlationId,
        UUID causationId, CommandePayload commande, String motif) implements Evenement {
    public static final String TOPIC = "commande.client.refusee";

    public String topic() {
        return TOPIC;
    }

    public static CommandeClientRefuseeEvent depuis(Evenement source, CommandePayload commande, String motif) {
        return new CommandeClientRefuseeEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                source.correlationId(), source.eventId(), commande, motif);
    }
}
