package com.expensetracker.services;

import com.expensetracker.entities.AccountUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class RegistrationNotificationService {
    private final JavaMailSender mailSender;
    private final String superadminEmail;

    public RegistrationNotificationService(JavaMailSender mailSender,
                                           @Value("${app.superadmin.email}") String superadminEmail) {
        this.mailSender = mailSender;
        this.superadminEmail = superadminEmail;
    }

    public void notifySuperadmin(AccountUser user) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(superadminEmail);
        message.setSubject("Nouvelle inscription sur Expense Tracker");
        message.setText("Un nouvel utilisateur vient de créer un compte.\n\n"
                + "Nom : " + user.getName() + "\n"
                + "E-mail : " + user.getUsername() + "\n\n"
                + "Ce compte est en attente de votre approbation.");
        mailSender.send(message);
    }

    public void notifyUserApproved(AccountUser user) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(user.getUsername());
        message.setSubject("Votre compte Expense Tracker a été approuvé");
        message.setText("Bonjour " + user.getName() + ",\n\n"
                + "Votre compte Expense Tracker a été approuvé. "
                + "Vous pouvez maintenant vous connecter à l'application.");
        mailSender.send(message);
    }
}
