package com.expensetracker.profile;

import com.expensetracker.entities.Profile;
import com.expensetracker.entities.AccountUser;
import com.expensetracker.model.ProfileData;
import com.expensetracker.repository.AccountUserRepository;
import com.expensetracker.repository.ProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "legacy-data@invalid.invalid")
@Transactional
class ProfileControllerTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProfileRepository repository;

    @Autowired
    private AccountUserRepository users;

    private String image(String format) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, output);
        return "data:image/" + format + ";base64," + Base64.getEncoder().encodeToString(output.toByteArray());
    }

    private String profileBody(String photo) {
        return "{\"name\":\"Alice\",\"email\":\"alice@example.com\",\"currency\":\"EUR\",\"photo\":"
                + (photo == null ? "null" : "\"" + photo + "\"") + "}";
    }

    @Test
    void savesReplacesAndRemovesPhotoPerAccount() throws Exception {
        users.saveAndFlush(new AccountUser("Bob", "bob-photo@example.com", "hash"));
        String png = image("png");
        String jpeg = image("jpeg");
        mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(profileBody(png)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photo").value(png));
        repository.flush();
        mvc.perform(get("/api/profile")).andExpect(status().isOk()).andExpect(jsonPath("$.photo").value(png));
        mvc.perform(get("/api/profile").with(user("bob-photo@example.com"))).andExpect(status().isNotFound());
        mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(profileBody(jpeg)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photo").value(jpeg));
        mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(profileBody(null)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photo").doesNotExist());
    }

    @Test
    void rejectsInvalidPhotosWithoutReplacingTheSavedPhoto() throws Exception {
        String photo = image("png");
        mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(profileBody(photo)))
                .andExpect(status().isOk());
        for (String invalid : new String[] {
                "data:image/svg+xml;base64,PHN2Zz4=",
                "data:image/png;base64,broken!",
                "data:image/jpeg;base64," + photo.substring("data:image/png;base64,".length()),
                "data:image/png;base64," + "A".repeat(699076)
        }) {
            mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(profileBody(invalid)))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/profile")).andExpect(status().isOk()).andExpect(jsonPath("$.photo").value(photo));
    }

    @Test
    void returnsNotFoundWhenNoProfileExists() throws Exception {
        mvc.perform(get("/api/profile"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createsAndReplacesTheAccountProfile() throws Exception {
        mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" Alice Exemple ","email":" alice@example.com ","currency":"XOF"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Exemple"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.currency").value("XOF"));

        mvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Exemple"));

        mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Alice","email":"alice@example.org","currency":"USD"}
                                """))
                .andExpect(status().isOk());

        repository.flush();
        assertThat(repository.findById(users.findByEmail("legacy-data@invalid.invalid").orElseThrow().getId())).isPresent();
        mvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.email").value("alice@example.org"))
                .andExpect(jsonPath("$.currency").value("USD"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"name\":\" \",\"email\":\"alice@example.com\",\"currency\":\"EUR\"}",
            "{\"name\":\"Alice\",\"email\":\"invalide\",\"currency\":\"EUR\"}",
            "{\"name\":\"Alice\",\"email\":\"alice@localhost\",\"currency\":\"EUR\"}",
            "{\"name\":\"Alice\",\"email\":\"alice@example.com\",\"currency\":\"BAD\"}",
            "{\"name\":null,\"email\":null,\"currency\":null}",
            "null",
            "{broken"
    })
    void rejectsInvalidInputWithoutPersisting(String body) throws Exception {
        mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertThat(repository.findById(users.findByEmail("legacy-data@invalid.invalid").orElseThrow().getId())).isEmpty();
    }

    @Test
    void rejectsOversizedFieldsAndPreservesSavedProfile() throws Exception {
        repository.saveAndFlush(new Profile(1L, new ProfileData("Alice", "alice@example.com", "EUR")));
        String[] bodies = {
                "{\"name\":\"" + "a".repeat(81) + "\",\"email\":\"alice@example.com\",\"currency\":\"EUR\"}",
                "{\"name\":\"Alice\",\"email\":\"" + "a".repeat(243) + "@example.com\",\"currency\":\"EUR\"}"
        };
        for (String body : bodies) {
            mvc.perform(put("/api/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }
}
