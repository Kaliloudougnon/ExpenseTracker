package com.expensetracker.services;

import com.expensetracker.entities.AccountUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
    private static final Logger log = LoggerFactory.getLogger(JwtTokenService.class);
    private static final String ISSUER = "expense-tracker";
    private static final String ALGORITHM = "HmacSHA256";
    private static final long LIFETIME_SECONDS = 15 * 60;

    private final ObjectMapper objectMapper;
    private final byte[] secret;

    public JwtTokenService(ObjectMapper objectMapper, @Value("${app.jwt.secret}") String secret) {
        this.objectMapper = objectMapper;
        if (secret.isEmpty()) {
            this.secret = new byte[32];
            new SecureRandom().nextBytes(this.secret);
            log.warn("JWT_SECRET absent : clé temporaire générée. Les jetons seront invalides après redémarrage et entre instances.");
        } else {
            this.secret = secret.getBytes(StandardCharsets.UTF_8);
            if (this.secret.length < 32) {
                throw new IllegalStateException("JWT_SECRET doit contenir au moins 32 octets.");
            }
        }
    }

    public String createToken(AccountUser user) {
        long issuedAt = Instant.now().getEpochSecond();
        try {
            String header = encode(objectMapper.writeValueAsBytes(
                    objectMapper.createObjectNode().put("alg", "HS256").put("typ", "JWT")));
            String payload = encode(objectMapper.writeValueAsBytes(
                    objectMapper.createObjectNode()
                            .put("iss", ISSUER)
                            .put("sub", user.getUsername())
                            .put("iat", issuedAt)
                            .put("exp", issuedAt + LIFETIME_SECONDS)));
            String signingInput = header + "." + payload;
            return signingInput + "." + encode(sign(signingInput));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Impossible de créer le jeton JWT.", exception);
        }
    }

    public Optional<String> subject(String token) {
        if (token == null || token.length() > 4096) return Optional.empty();
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode header = objectMapper.readTree(decode(parts[0]));
            if (!header.path("alg").asText().equals("HS256")
                    || !header.path("typ").asText().equals("JWT")) return Optional.empty();

            byte[] expectedSignature = sign(parts[0] + "." + parts[1]);
            byte[] actualSignature = decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSignature, actualSignature)) return Optional.empty();

            JsonNode claims = objectMapper.readTree(decode(parts[1]));
            long now = Instant.now().getEpochSecond();
            long issuedAt = claims.path("iat").asLong(Long.MAX_VALUE);
            long expiresAt = claims.path("exp").asLong(Long.MIN_VALUE);
            String issuer = claims.path("iss").asText();
            String subject = claims.path("sub").asText();
            if (!ISSUER.equals(issuer) || subject.isBlank()
                    || issuedAt > now + 30 || expiresAt <= now || expiresAt <= issuedAt
                    || expiresAt - issuedAt > LIFETIME_SECONDS) return Optional.empty();
            return Optional.of(subject);
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            return Optional.empty();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private byte[] decode(String value) {
        return Base64.getUrlDecoder().decode(value);
    }

    private byte[] sign(String value) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return mac.doFinal(value.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Impossible de signer le jeton JWT.", exception);
        }
    }
}
