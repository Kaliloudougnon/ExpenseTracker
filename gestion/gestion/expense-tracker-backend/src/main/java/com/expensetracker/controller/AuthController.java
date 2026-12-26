package com.expensetracker.controller;

import com.expensetracker.entities.AccountUser;
import com.expensetracker.entities.Profile;
import com.expensetracker.model.AuthData;
import com.expensetracker.model.ProfileData;
import com.expensetracker.repository.AccountUserRepository;
import com.expensetracker.repository.ProfileRepository;
import com.expensetracker.repository.PasswordResetTokenRepository;
import com.expensetracker.entities.PasswordResetToken;
import com.expensetracker.services.JwtTokenService;
import com.expensetracker.services.RegistrationNotificationService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final AccountUserRepository users;
    private final ProfileRepository profiles;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService tokens;
    private final RegistrationNotificationService registrationNotifications;
    private final PasswordResetTokenRepository resetTokens;
    private final JavaMailSender mailSender;
    private final String frontendUrl;

    public AuthController(AccountUserRepository users, ProfileRepository profiles,
                          PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager,
                          JwtTokenService tokens,
                          RegistrationNotificationService registrationNotifications,
                          PasswordResetTokenRepository resetTokens,
                          JavaMailSender mailSender,
                          @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {
        this.users = users;
        this.profiles = profiles;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokens = tokens;
        this.registrationNotifications = registrationNotifications;
        this.resetTokens = resetTokens;
        this.mailSender = mailSender;
        this.frontendUrl = frontendUrl.replaceAll("/$", "");
    }

    @PostMapping("/register")
    @Transactional
    public AuthData.UserView register(@Valid @RequestBody AuthData.RegisterRequest input) {
        validatePasswordLength(input.password());
        String email = normalizeEmail(input.email());
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette adresse e-mail est déjà utilisée.");
        }
        AccountUser user = users.saveAndFlush(new AccountUser(input.name().trim(), email,
                passwordEncoder.encode(input.password()), "USER", false));
        profiles.save(new Profile(user.getId(),
                new ProfileData(input.name().trim(), email, "EUR")));
        // registrationNotifications.notifySuperadmin(user);
        return view(user);
    }

    @PostMapping("/login")
    public AuthData.TokenView login(@Valid @RequestBody AuthData.Credentials credentials) {
        validatePasswordLength(credentials.password());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            normalizeEmail(credentials.email()), credentials.password()));
        } catch (AuthenticationException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou mot de passe invalide.");
        }
        AccountUser user = (AccountUser) authentication.getPrincipal();
        return new AuthData.TokenView(user.getName(), user.getUsername(), tokens.createToken(user), user.getRole());
    }

    @GetMapping("/me")
    public AuthData.UserView me(Authentication authentication) {
        return users.findByEmail(authentication.getName()).map(this::view)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @PostMapping("/forgot-password")
    @Transactional
    public void forgotPassword(@Valid @RequestBody AuthData.ForgotPasswordRequest input) {
        String email = normalizeEmail(input.email());
        users.findByEmail(email).ifPresentOrElse(user -> {
            resetTokens.deleteByUserId(user.getId());
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            String hash = sha256(token);
            resetTokens.saveAndFlush(new PasswordResetToken(hash, user.getId(), Instant.now().plus(30, ChronoUnit.MINUTES)));

            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(user.getUsername());
            message.setSubject("Réinitialisation de votre mot de passe");
            message.setText("Bonjour " + user.getName() + ",\n\n"
                    + "Utilisez ce lien pour réinitialiser votre mot de passe :\n"
                    + frontendUrl + "/reset-password?token=" + token + "\n\n"
                    + "Ce lien expire dans 30 minutes. S'il n'est pas de vous, ignorez cet e-mail.");
            try {
                mailSender.send(message);
                logger.info("Password reset email sent for account id {}", user.getId());
            } catch (MailException exception) {
                logger.warn("Failed to send password reset email for account id {}", user.getId(), exception);
                // The same generic response is returned to avoid account enumeration.
            }
        }, () -> logger.debug("Password reset requested for an unknown account"));
    }

    @PostMapping("/reset-password")
    @Transactional
    public void resetPassword(@Valid @RequestBody AuthData.ResetPasswordRequest input) {
        validatePasswordLength(input.password());
        PasswordResetToken resetToken = resetTokens.findByTokenHash(sha256(input.token().trim()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le lien de réinitialisation est invalide."));
        if (resetToken.isUsed() || resetToken.getExpiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le lien de réinitialisation est invalide ou expiré.");
        }
        AccountUser user = users.findById(resetToken.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le lien de réinitialisation est invalide."));
        user.changePassword(passwordEncoder.encode(input.password()));
        resetToken.use();
        resetTokens.save(resetToken);
        resetTokens.deleteByUserId(user.getId());
    }

    @PostMapping("/logout")
    public void logout() {
        SecurityContextHolder.clearContext();
    }

    private AuthData.UserView view(AccountUser user) {
        return new AuthData.UserView(user.getName(), user.getUsername(), user.getRole(), user.isEnabled());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 n'est pas disponible", exception);
        }
    }

    private void validatePasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le mot de passe ne peut pas dépasser 72 octets UTF-8.");
        }
    }
}
