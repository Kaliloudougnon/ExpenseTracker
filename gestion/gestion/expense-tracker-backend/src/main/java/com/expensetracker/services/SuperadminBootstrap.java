package com.expensetracker.services;

import com.expensetracker.entities.AccountUser;
import com.expensetracker.entities.Profile;
import com.expensetracker.model.ProfileData;
import com.expensetracker.repository.AccountUserRepository;
import com.expensetracker.repository.ProfileRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SuperadminBootstrap implements ApplicationRunner {
    private final AccountUserRepository users;
    private final ProfileRepository profiles;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public SuperadminBootstrap(AccountUserRepository users, ProfileRepository profiles,
                               PasswordEncoder passwordEncoder,
                               @Value("${app.superadmin.email:}") String email,
                               @Value("${app.superadmin.password:}") String password) {
        this.users = users;
        this.profiles = profiles;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        if (email.isEmpty() && password.isEmpty()) return;
        if (email.isEmpty() || password.isEmpty()) {
            throw new IllegalStateException("SUPERADMIN_EMAIL et SUPERADMIN_PASSWORD doivent être définis ensemble.");
        }
        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || password.getBytes(StandardCharsets.UTF_8).length < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("E-mail superadmin invalide ou mot de passe hors limites (12 à 72 octets).");
        }

        var existing = users.findByEmail(email);
        if (existing.isPresent()) {
            if (!"SUPERADMIN".equals(existing.get().getRole()) || !existing.get().isEnabled()) {
                throw new IllegalStateException("L'e-mail superadmin configuré est déjà utilisé par un autre compte.");
            }
            return;
        }

        AccountUser admin = users.saveAndFlush(
                new AccountUser("Superadmin", email, passwordEncoder.encode(password), "SUPERADMIN", true));
        profiles.save(new Profile(admin.getId(), new ProfileData("Superadmin", email, "EUR")));
    }
}
