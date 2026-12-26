package com.expensetracker.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import jakarta.servlet.http.Cookie;
import com.expensetracker.entities.AccountUser;
import com.expensetracker.repository.AccountUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.mockito.ArgumentCaptor;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@org.springframework.transaction.annotation.Transactional
class AuthControllerTests {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private AccountUserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private JavaMailSender mailSender;

    @Test
    void registersWithoutSendingEmail() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Alice", "alice-notification@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        verifyNoInteractions(mailSender);
    }

    @Test
    void notifiesUserWhenSuperadminApprovesAccount() throws Exception {
        AccountUser user = users.saveAndFlush(new AccountUser("Alice", "alice-approved@example.com",
                passwordEncoder.encode("password123"), "USER", false));
        users.saveAndFlush(new AccountUser("Admin", "admin-approval@example.com",
                passwordEncoder.encode("password123"), "SUPERADMIN", true));
        String adminToken = login("admin-approval@example.com");

        mvc.perform(post("/api/admin/users/" + user.getId() + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        SimpleMailMessage message = messageCaptor.getValue();
        org.assertj.core.api.Assertions.assertThat(message.getTo()).containsExactly("alice-approved@example.com");
        org.assertj.core.api.Assertions.assertThat(message.getSubject())
                .isEqualTo("Votre compte Expense Tracker a été approuvé");
        org.assertj.core.api.Assertions.assertThat(message.getText())
                .contains("Bonjour Alice", "a été approuvé", "connecter");

        mvc.perform(post("/api/admin/users/" + user.getId() + "/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        verify(mailSender, times(1)).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }

    @Test
    void requiresAuthenticationForPrivateEndpoints() throws Exception {
        mvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/profile")).andExpect(status().isUnauthorized());
    }

    @Test
    void registersAndSeparatesFinancialDataByAccount() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Alice", "alice-auth@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice-auth@example.com"))
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.role").value("USER"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Bob", "bob-auth@example.com")))
                .andExpect(status().isOk());
        verifyNoInteractions(mailSender);

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice-auth@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isUnauthorized());
        users.saveAndFlush(new AccountUser("Admin", "admin-auth@example.com",
                passwordEncoder.encode("password123"), "SUPERADMIN", true));
        String adminToken = login("admin-auth@example.com");
        mvc.perform(get("/api/admin/users/pending").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/admin/users/pending"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/users/" + users.findByEmail("alice-auth@example.com").orElseThrow().getId()
                        + "/approve").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mvc.perform(post("/api/admin/users/" + users.findByEmail("bob-auth@example.com").orElseThrow().getId()
                        + "/approve").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        String alice = login("alice-auth@example.com");
        String bob = login("bob-auth@example.com");
        mvc.perform(get("/api/admin/users/pending").header("Authorization", "Bearer " + alice))
                .andExpect(status().isForbidden());
        MvcResult created = mvc.perform(post("/api/categories").header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Perso\",\"type\":\"expense\",\"color\":\"#123456\",\"icon\":\"cart\"}"))
                .andExpect(status().isCreated()).andReturn();

        mvc.perform(get("/api/categories").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/categories").header("Authorization", "Bearer " + bob))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        long categoryId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(created.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(get("/api/categories/" + categoryId).header("Authorization", "Bearer " + bob))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("alice-auth@example.com"));
        mvc.perform(get("/api/categories").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").cookie(new Cookie("AUTH-TOKEN", alice)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", alice))
                .andExpect(status().isUnauthorized());
        MvcResult logout = mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk()).andReturn();
        org.assertj.core.api.Assertions.assertThat(logout.getResponse().getHeaders("Set-Cookie")).isEmpty();
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk());
    }

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andReturn();
        org.assertj.core.api.Assertions.assertThat(result.getResponse().getHeaders("Set-Cookie")).isEmpty();
        String token = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(result.getResponse().getContentAsString()).path("token").asText();
        org.assertj.core.api.Assertions.assertThat(token).isNotBlank();
        return token;
    }

    @Test
    void allowsCorsPreflightForBearerAuthorization() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/api/profile")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Headers", "Authorization"));
    }

    private String registerJson(String name, String email) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"password123\"}";
    }
}
