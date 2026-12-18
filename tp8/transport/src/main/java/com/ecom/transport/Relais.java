package com.ecom.transport;

import com.ecom.transport.journal.*;
import java.time.Instant;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.*;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@EnableAsync
@EnableScheduling
public class Relais {
    private static final Logger log = LoggerFactory.getLogger(Relais.class);
    private final KafkaTemplate<String, String> kafka;
    private final Outbox journal;

    public Relais(KafkaTemplate<String, String> kafka, Outbox journal) {
        this.kafka = kafka;
        this.journal = journal;
    }

    @Value("${outbox.age-minimal}")
    private Duration ageMinimal;

    @Scheduled(fixedDelayString = "${outbox.periode-ms}")
    public void reprendre() {
        var limite = Instant.now().minus(ageMinimal);
        journal.findByStatutAndCreeLeBeforeOrderById(0, limite).forEach(this::envoyer);
    }

    @Async
    @TransactionalEventListener
    public void apresCommit(OutboxEvent ligne) {
        envoyer(ligne);
    }

    private void envoyer(OutboxEvent ligne) {
        try {
            kafka.send(ligne.topic(), ligne.clePartition(), ligne.payload())
                    .thenAccept(ack -> journal.acquitter(ligne.eventId(), Instant.now()))
                    .exceptionally(erreur -> {
                        log.error("Envoi ou acquittement en attente {}", ligne.eventId(), erreur);
                        return null;
                    });
        } catch (RuntimeException erreur) {
            log.error("Envoi immédiat impossible {}", ligne.eventId(), erreur);
        }
    }
}
