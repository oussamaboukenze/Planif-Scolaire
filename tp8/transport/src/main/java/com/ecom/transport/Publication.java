package com.ecom.transport;

import com.ecom.contratevent.commun.Evenement;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public record Publication(ApplicationEventPublisher bus, KafkaTemplate<String, Object> kafka) {
    public void publier(Evenement fait) {
        bus.publishEvent(fait);
    }

    @TransactionalEventListener
    public void apresCommit(Evenement fait) {
        kafka.send(fait.topic(), fait.commande().id().toString(), fait).whenComplete((ack, erreur) -> {
            if (erreur != null) LoggerFactory.getLogger(Publication.class).error("Perte " + fait.eventId(), erreur);
        });
    }
}
