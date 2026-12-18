package com.ecom.contratevent.catalogue;

import com.ecom.contratevent.commun.*;
import java.time.Instant;
import java.util.UUID;

public record CommandeProduitRefuseeEvent(
        UUID eventId, int eventVersion, String occurredAt, String correlationId,
        UUID causationId, CommandePayload commande, String motif) implements Evenement {
    public static final String TOPIC = "commande.produit.refusee";

    public String topic() {
        return TOPIC;
    }

    public static CommandeProduitRefuseeEvent depuis(Evenement source, CommandePayload commande, String motif) {
        return new CommandeProduitRefuseeEvent(UUID.randomUUID(), 1, Instant.now().toString(),
                source.correlationId(), source.eventId(), commande, motif);
    }
}
