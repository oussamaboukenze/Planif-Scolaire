package com.ecom;

import com.ecom.contratevent.commande.*;
import com.ecom.contratevent.commun.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.ecom.transport.Relais;
import com.ecom.contratevent.client.*;
import com.ecom.contratevent.catalogue.*;
import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:commandes",
        "spring.kafka.listener.auto-startup=false",
        "outbox.periode-ms=3600000"
})
class SagaTest {
    @Autowired JdbcTemplate sql;

    private int compter(String filtre) {
        return sql.queryForObject("select count(*) from " + filtre, Integer.class);
    }

    @Autowired Commandes commandes;
    @Autowired TransactionTemplate transaction;
    @Autowired Relais relais;
    @MockitoBean KafkaTemplate<String, String> kafka;

    private Demande panier() {
        return new Demande(1L, List.of(new Article(6L, 2)));
    }

    @Test
    void rollbackAnnuleLesDeuxEcritures() {
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(tx -> {
            commandes.creer("rollback", panier());
            throw new IllegalStateException("panne volontaire");
        }));
        assertEquals(0, compter("commande where idempotency_key='rollback'"));
        assertEquals(0, compter("outbox_event where payload like '%rollback%'"));
    }

    @Test
    void leStockPeutArriverAvantLeClient() {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
        var depart = commandes.creer("rapide", panier());
        assertEquals(depart.id(), commandes.creer("rapide", panier()).id());
        var racine = CommandeCreeeEvent.depuis("rapide", depart);
        var client = CommandeClientValideeEvent.depuis(racine, depart.avecEmailClient("test@example.org"));
        var prix = new LigneCommandePayload(6L, 2, BigDecimal.TEN, BigDecimal.valueOf(20));
        var stock = CommandeProduitReserveeEvent.depuis(client,
                client.commande().avecPrix(List.of(prix), prix.sousTotal()));
        commandes.reagir(stock);
        commandes.reagir(stock);
        commandes.reagir(CommandeProduitReserveeEvent.depuis(client, stock.commande()));
        commandes.reagir(client);
        assertEquals("CONFIRMEE", commandes.lire(depart.id()).statut());
        assertEquals(1, compter("outbox_event where topic='commande.confirmee'"));
        commandes.reagir(CommandeAnnuleeEvent.depuis(stock, stock.commande(), "test"));
        assertEquals("ANNULEE", commandes.lire(depart.id()).statut());
        assertEquals(0, compter("outbox_event where topic='commande.annulee'"));
    }

    @Test
    void pannePuisRepriseDuMemeJson() {
        var ack = new CompletableFuture<org.springframework.kafka.support.SendResult<String, String>>();
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(ack);
        var commande = commandes.creer("reprise", panier());
        String cle = commande.id().toString();
        String payload = sql.queryForObject("select payload from outbox_event where cle_partition=?", String.class, cle);
        verify(kafka, timeout(4000)).send("commande.cree", cle, payload);
        ack.completeExceptionally(new IllegalStateException("Kafka arrêté"));
        relais.reprendre();
        verify(kafka, times(1)).send("commande.cree", cle, payload);
        sql.update("update outbox_event set cree_le=dateadd('minute', -2, current_timestamp) where cle_partition=?", cle);
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
        relais.reprendre();
        verify(kafka, times(2)).send("commande.cree", cle, payload);
        assertEquals(1, compter("outbox_event where statut=1 and payload like '%reprise%'"));
    }
}
