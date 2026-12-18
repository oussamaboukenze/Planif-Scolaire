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
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:clients",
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

    @Autowired Clients clients;
    @MockitoBean Relais relais;

    @Test
    void decisionUniqueParClient() {
        var actif = racine(1L, 6L);
        clients.valider(actif);
        clients.valider(actif);
        clients.valider(racine(3L, 6L));
        assertEquals(1, compter("outbox_event where topic='commande.client.validee'"));
        assertEquals(1, compter("outbox_event where topic='commande.client.refusee'"));
        assertEquals(2, compter("processed_event"));
    }
}
