package com.ecom;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

enum Statut { EN_ATTENTE_CLIENT, EN_ATTENTE_STOCK, CONFIRMEE, ANNULEE }

@Entity
class Commande {
    @Id @GeneratedValue Long id;
    @Column(unique = true, nullable = false) String idempotencyKey;
    Long clientId;
    String emailClient;
    Instant dateCommande = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    @Enumerated(EnumType.STRING) Statut statut = Statut.EN_ATTENTE_CLIENT;
    BigDecimal prixTotal;
    @ElementCollection @OrderColumn List<Ligne> lignes = new ArrayList<>();
}

@Embeddable
class Ligne {
    Long produitId;
    int quantite;
    BigDecimal prixUnitaire;
    BigDecimal sousTotal;

    protected Ligne() {}

    Ligne(Long produitId, int quantite) {
        this.produitId = produitId;
        this.quantite = quantite;
    }
}
