package com.ecom.contratevent.commun;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CommandePayload(Long id, Long clientId, String emailClient, Instant dateCommande,
                              List<LigneCommandePayload> lignesCommande, BigDecimal prixTotal, String statut) {
    public CommandePayload {
        lignesCommande = List.copyOf(lignesCommande);
    }

    public CommandePayload avecEmailClient(String email) {
        return new CommandePayload(id, clientId, email, dateCommande, lignesCommande, prixTotal, statut);
    }

    public CommandePayload avecPrix(List<LigneCommandePayload> lignes, BigDecimal total) {
        return new CommandePayload(id, clientId, emailClient, dateCommande, lignes, total, statut);
    }
}
