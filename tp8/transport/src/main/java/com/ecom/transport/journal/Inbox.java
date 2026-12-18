package com.ecom.transport.journal;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.*;

@Repository
public class Inbox {
    private final EntityManager base;

    public Inbox(EntityManager base) {
        this.base = base;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean marquerTraite(UUID id) {
        if (base.find(ProcessedEvent.class, id) != null) {
            LoggerFactory.getLogger(Inbox.class).info("Événement déjà traité {}", id);
            return false;
        }
        base.persist(new ProcessedEvent(id));
        base.flush();
        return true;
    }
}
