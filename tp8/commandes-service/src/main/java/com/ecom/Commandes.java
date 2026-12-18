package com.ecom;

import com.ecom.transport.journal.Inbox;

import com.ecom.contratevent.catalogue.*;
import com.ecom.contratevent.client.*;
import com.ecom.contratevent.commande.*;
import com.ecom.contratevent.commun.*;
import com.ecom.transport.Publication;
import java.util.List;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static com.ecom.Statut.*;

interface DepotCommandes extends JpaRepository<Commande, Long> {
    Commande findByIdempotencyKey(String cle);

    @Modifying(clearAutomatically = true)
    @Query("update Commande c set c.statut = :cible where c.id = :id and c.idempotencyKey = :cle and c.statut in :origines")
    int transition(Long id, String cle, Statut cible, List<Statut> origines);
}

@Service
@Transactional
class Commandes {
    private final Inbox inbox;
    private final DepotCommandes depot;
    private final Publication publication;

    Commandes(DepotCommandes depot, Publication publication, Inbox inbox) {
        this.inbox = inbox;
        this.depot = depot;
        this.publication = publication;
    }

    public CommandePayload creer(String cle, Demande demande) {
        if (cle.isBlank() || cle.length() > 255 || demande.clientId() == null ||
                demande.lignesCommande() == null || demande.lignesCommande().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var existante = depot.findByIdempotencyKey(cle);
        if (existante != null) return CommandeMapper.snapshot(existante);

        var commande = new Commande();
        commande.idempotencyKey = cle;
        commande.clientId = demande.clientId();
        for (var ligne : demande.lignesCommande()) {
            if (ligne == null || ligne.produitId() == null || ligne.quantite() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            }
            commande.lignes.add(new Ligne(ligne.produitId(), ligne.quantite()));
        }
        var snapshot = CommandeMapper.snapshot(depot.save(commande));
        publication.publier(CommandeCreeeEvent.depuis(cle, snapshot));
        return snapshot;
    }

    @Transactional(readOnly = true)
    public CommandePayload lire(Long id) {
        return depot.findById(id).map(CommandeMapper::snapshot)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public void reagir(Evenement fait) {
        if (!inbox.marquerTraite(fait.eventId())) return;

        if (fait instanceof CommandeAnnuleeEvent) {
            // Ne jamais produire une seconde annulation en réponse à la première.
            if (depot.transition(fait.commande().id(), fait.correlationId(), ANNULEE,
                    List.of(EN_ATTENTE_STOCK, CONFIRMEE)) == 0) {
                LoggerFactory.getLogger(Commandes.class).info("Annulation ignorée {}", fait.eventId());
            }
        } else if (fait instanceof CommandeClientValideeEvent) {
            appliquer(fait, EN_ATTENTE_STOCK, List.of(EN_ATTENTE_CLIENT), null);
        } else if (fait instanceof CommandeClientRefuseeEvent refus) {
            appliquer(fait, ANNULEE, List.of(EN_ATTENTE_CLIENT), refus.motif());
        } else if (fait instanceof CommandeProduitReserveeEvent) {
            appliquer(fait, CONFIRMEE, List.of(EN_ATTENTE_CLIENT, EN_ATTENTE_STOCK), null);
        } else if (fait instanceof CommandeProduitRefuseeEvent refus) {
            appliquer(fait, ANNULEE, List.of(EN_ATTENTE_CLIENT, EN_ATTENTE_STOCK), refus.motif());
        }
    }

    private void appliquer(Evenement fait, Statut cible, List<Statut> origines, String motif) {
        var source = fait.commande();
        if (depot.transition(source.id(), fait.correlationId(), cible, origines) == 0) {
            LoggerFactory.getLogger(Commandes.class).info("Transition ignorée {}", fait.eventId());
            return;
        }
        var commande = depot.findById(source.id()).orElseThrow();
        commande.emailClient = source.emailClient();
        if (cible == CONFIRMEE) {
            commande.prixTotal = source.prixTotal();
            for (int i = 0; i < commande.lignes.size(); i++) {
                var ligne = commande.lignes.get(i);
                var prix = source.lignesCommande().get(i);
                ligne.prixUnitaire = prix.prixUnitaire();
                ligne.sousTotal = prix.sousTotal();
            }
            publication.publier(CommandeConfirmeeEvent.depuis(fait, CommandeMapper.snapshot(commande)));
        } else if (cible == ANNULEE) {
            publication.publier(CommandeAnnuleeEvent.depuis(fait, CommandeMapper.snapshot(commande), motif));
        }
    }
}
