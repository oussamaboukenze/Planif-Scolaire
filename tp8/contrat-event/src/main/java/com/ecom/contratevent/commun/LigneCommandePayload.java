package com.ecom.contratevent.commun;

import java.math.BigDecimal;

public record LigneCommandePayload(Long produitId, int quantite, BigDecimal prixUnitaire, BigDecimal sousTotal) {}
