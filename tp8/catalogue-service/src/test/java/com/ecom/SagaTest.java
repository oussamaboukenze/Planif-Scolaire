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
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:catalogue",
        "spring.kafka.listener.auto-startup=false",
        "outbox.periode-ms=3600000"
})
class SagaTest {
    @Autowired JdbcTemplate sql;

    private int compter(String filtre) {
        return sql.queryForObject("select count(*) from " + filtre, Integer.class);
    }

    private CommandeCreeeEvent racine(Long id, Long produit) {
        var lignes = List.of(new LigneCommandePayload(produit, 2, null, null));
        var commande = new CommandePayload(id, id, null, Instant.now(), lignes, null, "EN_ATTENTE_CLIENT");
        return CommandeCreeeEvent.depuis("test-" + id, commande);
    }

    @Autowired Catalogue catalogue;
    @MockitoBean Relais relais;

    @Test
    void debitEtCompensationUniques() {
        var depart = racine(1L, 6L);
        var client = CommandeClientValideeEvent.depuis(depart, depart.commande().avecEmailClient("a@b.fr"));
        catalogue.reserver(client);
        catalogue.reserver(client);
        catalogue.reserver(CommandeClientValideeEvent.depuis(depart, client.commande()));
        assertEquals(98, stock());
        assertEquals(1, compter("reservation"));
        var annulation = CommandeAnnuleeEvent.depuis(client, client.commande(), "test");
        catalogue.liberer(annulation);
        catalogue.liberer(annulation);
        catalogue.liberer(CommandeAnnuleeEvent.depuis(client, client.commande(), "test"));
        assertEquals(100, stock());
        assertEquals(1, compter("reservation where statut='LIBEREE'"));
    }

    @Test
    void refusSansDebit() {
        var depart = racine(2L, 1L);
        catalogue.reserver(CommandeClientValideeEvent.depuis(depart, depart.commande()));
        assertEquals(0, compter("reservation where commande_id=2"));
        assertEquals(1, compter("outbox_event where topic='commande.produit.refusee'"));
    }

    private int stock() {
        return sql.queryForObject("select stock from produit where id=6", Integer.class);
    }
}
