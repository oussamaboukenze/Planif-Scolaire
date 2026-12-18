package com.ecom.transport;

import com.ecom.contratevent.commun.Evenement;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.*;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
class ErreursKafka {
    @Bean
    DefaultErrorHandler erreurs(ObjectMapper json) {
        var gestionnaire = new DefaultErrorHandler((message, erreur) -> {
            LoggerFactory.getLogger(ErreursKafka.class).error(
                    "Abandon topic={} partition={} offset={} eventId={}",
                    message.topic(), message.partition(), message.offset(), identifiant(message.value(), json), erreur);
        }, new FixedBackOff(1000, 2));
        gestionnaire.setClassifications(java.util.Map.of(Exception.class, true), true);
        return gestionnaire;
    }

    private String identifiant(Object valeur, ObjectMapper json) {
        if (valeur instanceof Evenement fait) return fait.eventId().toString();
        try {
            return json.readTree(String.valueOf(valeur)).path("eventId").asText("absent");
        } catch (Exception illisible) {
            return "illisible";
        }
    }
}
