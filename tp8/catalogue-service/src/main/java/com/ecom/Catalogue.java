package com.ecom;

import com.ecom.transport.journal.Inbox;

import com.ecom.contratevent.commande.CommandeAnnuleeEvent;
import com.ecom.contratevent.catalogue.*;
import com.ecom.contratevent.client.CommandeClientValideeEvent;
import com.ecom.contratevent.commun.LigneCommandePayload;
import com.ecom.transport.Publication;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Entity
class Produit {
    @Id Long id;
    String nom;
    BigDecimal prix;
    int stock;
}

@Entity
class Reservation {
    @Id Long commandeId;
    String statut = "ACQUISE";
    @ElementCollection Map<Long, Integer> quantites = new TreeMap<>();
}

@Service
class Catalogue {
    private final Inbox inbox;
    private final EntityManager base;
    private final Publication publication;

    Catalogue(EntityManager base, Publication publication, Inbox inbox) {
        this.inbox = inbox;
        this.base = base;
        this.publication = publication;
    }

    @Transactional
    public void reserver(CommandeClientValideeEvent fait) {
        if (!inbox.marquerTraite(fait.eventId())) return;

        var commande = fait.commande();
        if (base.find(Reservation.class, commande.id()) != null) return;

        // Agréger les lignes répétées et verrouiller dans le même ordre pour toutes les commandes.
        var reservation = new Reservation();
        reservation.commandeId = commande.id();
        for (var ligne : commande.lignesCommande()) {
            if (ligne.quantite() <= 0) throw new IllegalArgumentException("Quantité invalide");
            reservation.quantites.merge(ligne.produitId(), ligne.quantite(), Math::addExact);
        }

        var produits = new HashMap<Long, Produit>();
        for (var besoin : reservation.quantites.entrySet()) {
            var produit = base.find(Produit.class, besoin.getKey(), LockModeType.PESSIMISTIC_WRITE);
            if (produit == null || produit.stock < besoin.getValue()) {
                publication.publier(CommandeProduitRefuseeEvent.depuis(fait, commande,
                        "Stock indisponible pour le produit " + besoin.getKey()));
                return;
            }
            produits.put(produit.id, produit);
        }

        // Aucun débit avant d'avoir vérifié le panier entier.
        var lignes = new ArrayList<LigneCommandePayload>();
        var total = BigDecimal.ZERO;
        for (var ligne : commande.lignesCommande()) {
            var produit = produits.get(ligne.produitId());
            produit.stock -= ligne.quantite();
            var montant = produit.prix.multiply(BigDecimal.valueOf(ligne.quantite()));
            lignes.add(new LigneCommandePayload(produit.id, ligne.quantite(), produit.prix, montant));
            total = total.add(montant);
        }
        base.persist(reservation);
        publication.publier(CommandeProduitReserveeEvent.depuis(fait, commande.avecPrix(lignes, total)));
    }

    @Transactional
    public void liberer(CommandeAnnuleeEvent fait) {
        if (!inbox.marquerTraite(fait.eventId())) return;

        var reservation = base.find(Reservation.class, fait.commande().id(), LockModeType.PESSIMISTIC_WRITE);
        if (reservation == null || !"ACQUISE".equals(reservation.statut)) return;

        // Restituer exactement les quantités débitées, même si le message a été modifié.
        new TreeMap<>(reservation.quantites).forEach((id, quantite) -> {
            var produit = base.find(Produit.class, id, LockModeType.PESSIMISTIC_WRITE);
            produit.stock += quantite;
        });
        reservation.statut = "LIBEREE";
    }
}

@RestController
record ApiCatalogue(Catalogue catalogue, ObjectMapper json, EntityManager base) {
    @KafkaListener(topics = CommandeAnnuleeEvent.TOPIC)
    public void annuler(String valeur) throws Exception {
        catalogue.liberer(json.readValue(valeur, CommandeAnnuleeEvent.class));
    }

    @GetMapping("/produits/{id}")
    public String nom(@PathVariable Long id) {
        Produit produit = base.find(Produit.class, id);
        return produit == null ? "Inconnu" : produit.nom;
    }

    @KafkaListener(topics = CommandeClientValideeEvent.TOPIC)
    public void recevoir(String valeur) throws Exception {
        catalogue.reserver(json.readValue(valeur, CommandeClientValideeEvent.class));
    }
}
