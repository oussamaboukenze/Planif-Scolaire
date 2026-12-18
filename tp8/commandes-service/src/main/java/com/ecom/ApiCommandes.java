package com.ecom;

import com.ecom.contratevent.catalogue.*;
import com.ecom.contratevent.client.*;
import com.ecom.contratevent.commande.CommandeAnnuleeEvent;
import com.ecom.contratevent.commun.CommandePayload;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import java.net.URI;
import java.util.*;
import java.util.function.Supplier;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

record Demande(Long clientId, List<Article> lignesCommande) {}
record Article(Long produitId, int quantite) {}

@FeignClient(name = "clients", url = "${clients.url:http://localhost:8181}")
interface NomsClients {
    @GetMapping("/clients/{id}") String nom(@PathVariable("id") Long id);
}

@FeignClient(name = "catalogue", url = "${catalogue.url:http://localhost:8182}")
interface NomsProduits {
    @GetMapping("/produits/{id}") String nom(@PathVariable("id") Long id);
}

@RestController
@RequestMapping({"/commandes", "/commandes-service/commandes"})
record ApiCommandes(Commandes commandes, ObjectMapper json, NomsClients clients, NomsProduits produits) {
    @PostMapping("/new")
    public ResponseEntity<CommandePayload> creer(@RequestHeader("idempotencyKey") String cle,
                                                 @RequestBody Demande demande) {
        var commande = commandes.creer(cle, demande);
        URI adresse = ServletUriComponentsBuilder.fromCurrentRequestUri().build().toUri().resolve(commande.id().toString());
        return ResponseEntity.accepted().location(adresse).body(commande);
    }

    @GetMapping("/{id}")
    public CommandePayload lire(@PathVariable Long id) {
        return commandes.lire(id);
    }

    @GetMapping("/{id}/detail")
    public Map<String, Object> detail(@PathVariable Long id) {
        var commande = commandes.lire(id);
        var noms = commande.lignesCommande().stream().map(l -> nom(() -> produits.nom(l.produitId()))).toList();
        return Map.of("commande", commande, "client", nom(() -> clients.nom(commande.clientId())), "produits", noms);
    }

    private String nom(Supplier<String> lecture) {
        try {
            return lecture.get();
        } catch (FeignException indisponible) {
            return "Indisponible";
        }
    }

    @KafkaListener(topics = {CommandeClientValideeEvent.TOPIC, CommandeClientRefuseeEvent.TOPIC,
            CommandeProduitReserveeEvent.TOPIC, CommandeProduitRefuseeEvent.TOPIC, CommandeAnnuleeEvent.TOPIC})
    public void recevoir(ConsumerRecord<String, String> message) throws Exception {
        var type = switch (message.topic()) {
            case CommandeClientValideeEvent.TOPIC -> CommandeClientValideeEvent.class;
            case CommandeClientRefuseeEvent.TOPIC -> CommandeClientRefuseeEvent.class;
            case CommandeProduitReserveeEvent.TOPIC -> CommandeProduitReserveeEvent.class;
            case CommandeProduitRefuseeEvent.TOPIC -> CommandeProduitRefuseeEvent.class;
            case CommandeAnnuleeEvent.TOPIC -> CommandeAnnuleeEvent.class;
            default -> throw new IllegalArgumentException(message.topic());
        };
        commandes.reagir(json.readValue(message.value(), type));
    }
}
