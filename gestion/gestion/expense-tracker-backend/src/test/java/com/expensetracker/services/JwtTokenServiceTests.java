package com.expensetracker.services;

import com.expensetracker.entities.AccountUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTests {
    private final ObjectMapper mapper = new ObjectMapper();
    private final AccountUser user = new AccountUser("Alice", "alice@example.com", "unused");

    @Test
    void createsTokensThatExpireAfterFifteenMinutes() throws Exception {
        JwtTokenService service = new JwtTokenService(mapper, "a".repeat(32));
        String token = service.createToken(user);
        var claims = mapper.readTree(java.util.Base64.getUrlDecoder().decode(token.split("\\.")[1]));

        assertThat(claims.path("exp").asLong() - claims.path("iat").asLong()).isEqualTo(900);
        assertThat(service.subject(token)).contains("alice@example.com");
    }

    @Test
    void createsAnIndependentKeyWhenNoSecretIsConfigured() {
        JwtTokenService first = new JwtTokenService(mapper, "");
        JwtTokenService second = new JwtTokenService(mapper, "");
        String token = first.createToken(user);

        assertThat(first.subject(token)).contains("alice@example.com");
        assertThat(second.subject(token)).isEmpty();
    }

    @Test
    void rejectsConfiguredSecretsThatAreTooShort() {
        assertThatThrownBy(() -> new JwtTokenService(mapper, "short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 octets");
    }

    @Test
    void instancesWithTheSameConfiguredSecretAcceptTheSameToken() {
        String secret = "a".repeat(32);
        JwtTokenService first = new JwtTokenService(mapper, secret);
        JwtTokenService second = new JwtTokenService(mapper, secret);

        assertThat(second.subject(first.createToken(user))).contains("alice@example.com");
    }
}
