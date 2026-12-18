package com.ecom.transport;

import com.ecom.contratevent.commun.Evenement;
import com.ecom.transport.journal.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

@Component
public class Publication {
    private final ApplicationEventPublisher bus;
    private final ObjectMapper json;
    private final Outbox journal;

    public Publication(ApplicationEventPublisher bus, ObjectMapper json, Outbox journal) {
        this.bus = bus;
        this.json = json;
        this.journal = journal;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publier(Evenement fait) {
        try {
            var ligne = new OutboxEvent(fait, json.writeValueAsString(fait));
            bus.publishEvent(journal.save(ligne));
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("Événement non sérialisable", erreur);
        }
    }
}
