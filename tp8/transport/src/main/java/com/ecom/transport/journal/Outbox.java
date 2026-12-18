package com.ecom.transport.journal;

import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.*;

public interface Outbox extends JpaRepository<OutboxEvent, Long> {
    List<OutboxEvent> findByStatutAndCreeLeBeforeOrderById(int statut, Instant limite);

    @Modifying
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Query("update OutboxEvent e set e.statut = 1, e.envoyeLe = :date where e.eventId = :id and e.statut = 0")
    int acquitter(UUID id, Instant date);
}
