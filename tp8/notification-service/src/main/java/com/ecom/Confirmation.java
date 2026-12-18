package com.ecom;

import com.ecom.transport.journal.Inbox;

import com.ecom.contratevent.commande.CommandeConfirmeeEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class Confirmation {
    private final Inbox inbox;
    private final JavaMailSender smtp;

    Confirmation(JavaMailSender smtp, Inbox inbox) {
        this.inbox = inbox;
        this.smtp = smtp;
    }

    @Transactional
    public void envoyer(CommandeConfirmeeEvent fait) {
        if (!inbox.marquerTraite(fait.eventId())) return;

        var commande = fait.commande();
        var message = new SimpleMailMessage();
        message.setFrom("commandes@tp.local");
        message.setTo(commande.emailClient());
        message.setSubject("Commande confirmée #" + commande.id());
        message.setText("Merci pour votre commande. Total : " + commande.prixTotal() + " MAD");
        smtp.send(message);
    }
}

@Service
record EcouteConfirmation(Confirmation confirmation) {
    @KafkaListener(topics = CommandeConfirmeeEvent.TOPIC)
    public void recevoir(CommandeConfirmeeEvent fait) {
        confirmation.envoyer(fait);
    }
}
