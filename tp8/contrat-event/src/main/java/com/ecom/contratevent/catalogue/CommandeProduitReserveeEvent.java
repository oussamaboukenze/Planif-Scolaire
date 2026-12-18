package com.ecom.contratevent.catalogue;

import com.ecom.contratevent.commun.*;
import java.time.Instant;
import java.util.UUID;

public record CommandeProduitReserveeEvent(
        UUID eventId, int eventVersion, String occurredAt, String correlationId,
        UUID causationId, CommandePayload commande) implements Evenement {
    public static final String TOPIC = "commande.produit.reservee";

    public String topic() {
        return TOPIC;
    }

    public static CommandeProduitReserveeEvent depuis(Evenement source, CommandePayload commande) {
        return new CommandeProduitReserveeEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                source.correlationId(), source.eventId(), commande);
    }
}
