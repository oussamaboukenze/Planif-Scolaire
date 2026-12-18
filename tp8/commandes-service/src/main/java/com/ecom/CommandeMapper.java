package com.ecom;

import com.ecom.contratevent.commun.*;

class CommandeMapper {
    static CommandePayload snapshot(Commande commande) {
        var lignes = commande.lignes.stream()
                .map(l -> new LigneCommandePayload(l.produitId, l.quantite, l.prixUnitaire, l.sousTotal))
                .toList();
        return new CommandePayload(commande.id, commande.clientId, commande.emailClient,
                commande.dateCommande, lignes, commande.prixTotal, commande.statut.name());
    }
}
