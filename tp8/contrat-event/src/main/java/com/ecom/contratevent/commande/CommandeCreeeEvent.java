package com.ecom.contratevent.commande;

import com.ecom.contratevent.commun.*;
import java.time.Instant;
import java.util.UUID;

public record CommandeCreeeEvent(
        UUID eventId, int eventVersion, String occurredAt, String correlationId,
        UUID causationId, CommandePayload commande) implements Evenement {
    public static final String TOPIC = "commande.cree";

    public String topic() {
        return TOPIC;
    }

    public static CommandeCreeeEvent depuis(String cle, CommandePayload commande) {
        return new CommandeCreeeEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                cle, null, commande);
    }
}
