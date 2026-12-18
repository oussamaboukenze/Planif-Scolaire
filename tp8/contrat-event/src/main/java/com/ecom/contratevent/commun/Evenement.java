package com.ecom.contratevent.commun;

import java.util.UUID;

public interface Evenement {
    UUID eventId();
    int eventVersion();
    String occurredAt();
    String correlationId();
    UUID causationId();
    CommandePayload commande();
    String topic();
}
