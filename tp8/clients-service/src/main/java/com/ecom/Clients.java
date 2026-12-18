package com.ecom;

import com.ecom.transport.journal.Inbox;

import com.ecom.contratevent.client.*;
import com.ecom.contratevent.commande.CommandeCreeeEvent;
import com.ecom.transport.Publication;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Entity
class Client {
    @Id Long id;
    String nom;
    String email;
    boolean actif;
}

@Service
class Clients {
    private final Inbox inbox;
    private final EntityManager base;
    private final Publication publication;

    Clients(EntityManager base, Publication publication, Inbox inbox) {
        this.inbox = inbox;
        this.base = base;
        this.publication = publication;
    }

    @Transactional
    public void valider(CommandeCreeeEvent fait) {
        if (!inbox.marquerTraite(fait.eventId())) return;

        var commande = fait.commande();
        Client client = base.find(Client.class, commande.clientId());
        if (client == null || !client.actif) {
            publication.publier(CommandeClientRefuseeEvent.depuis(fait, commande, "Client inconnu ou inactif"));
            return;
        }
        publication.publier(CommandeClientValideeEvent.depuis(fait, commande.avecEmailClient(client.email)));
    }
}

@RestController
record ApiClients(Clients clients, ObjectMapper json, EntityManager base) {
    @GetMapping("/clients/{id}")
    public String nom(@PathVariable Long id) {
        Client client = base.find(Client.class, id);
        return client == null ? "Inconnu" : client.nom;
    }

    @KafkaListener(topics = CommandeCreeeEvent.TOPIC)
    public void recevoir(String valeur) throws Exception {
        clients.valider(json.readValue(valeur, CommandeCreeeEvent.class));
    }
}
