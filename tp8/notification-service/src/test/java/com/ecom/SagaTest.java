package com.ecom;

import com.ecom.contratevent.commande.*;
import com.ecom.contratevent.commun.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notification",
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

    @Autowired Confirmation confirmation;
    @MockitoBean JavaMailSender smtp;

    @Test
    void echecSmtpPuisRejeu() {
        var depart = racine(1L, 6L);
        var fait = CommandeConfirmeeEvent.depuis(depart, depart.commande().avecEmailClient("a@b.fr"));
        doThrow(new IllegalStateException("SMTP")).doNothing().when(smtp).send(any(SimpleMailMessage.class));
        assertThrows(IllegalStateException.class, () -> confirmation.envoyer(fait));
        assertEquals(0, compter("processed_event"));
        confirmation.envoyer(fait);
        confirmation.envoyer(fait);
        verify(smtp, times(2)).send(any(SimpleMailMessage.class));
        assertEquals(1, compter("processed_event"));
    }
}
