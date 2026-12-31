package com.ats.auth;

import com.ats.auth.entity.UserAccount;
import com.ats.auth.repository.UserAccountRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Signs in with notes made by {@link TestGoogle} and tries many forged ones. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:google_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
    "app.auth.enabled=true",
    "app.auth.jwt-secret=test-secret-that-is-at-least-32-characters",
    "app.auth.admin-emails=boss@gmail.com, old@outlook.example",
    "app.auth.google.client-id=" + TestGoogle.CLIENT_ID,
    "app.rate-limit.enabled=false"
})
class GoogleSignInTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserAccountRepository users;
    @MockitoBean private VectorStore vectorStore;

    private String email;
    private String sub;

    @DynamicPropertySource
    static void google(DynamicPropertyRegistry registry) {
        registry.add("app.auth.google.jwks-uri", TestGoogle::jwksUri);
    }

    @BeforeEach
    void newPerson() {
        sub = UUID.randomUUID().toString();
        email = "p" + sub + "@gmail.com";
    }

    @Test
    void newPersonGetsAnOrdinaryAccountAndKeepsIt() throws Exception {
        String token = login(email, Map.of());
        JsonNode me = me(token);
        assertEquals(email, me.get("email").asText());
        assertEquals("Priya", me.get("displayName").asText());
        assertFalse(me.get("admin").asBoolean());
        assertEquals(403, admin(token));
        assertEquals(me.get("id").asLong(), me(login("new" + email, Map.of())).get("id").asLong(), "Google's ID decides");
        assertEquals("new" + email, me(token).get("email").asText());
    }

    @Test
    void forgedNotesAreRefused() throws Exception {
        Map<String, Map<String, Object>> forged = new LinkedHashMap<>();
        forged.put("another website", Map.of("aud", "other.apps.googleusercontent.com"));
        forged.put("not from Google", Map.of("iss", "https://evil.example"));
        forged.put("too old", Map.of("exp", Date.from(Instant.now().minusSeconds(600))));
        forged.put("never ends", Map.of("exp", ""));
        forged.put("another browser", Map.of("nonce", "x"));
        forged.put("no browser", Map.of("nonce", ""));
        forged.put("nobody", Map.of("sub", ""));
        for (var entry : forged.entrySet()) {
            assertEquals(401, send(TestGoogle.note(sub, email, "X", entry.getValue())).getStatus(), entry.getKey());
        }
        assertEquals(401, send(TestGoogle.sign(TestGoogle.newKey(), sub, email, "X", Map.of())).getStatus(), "wrong key");
        assertEquals(401, send("not-a-note").getStatus());
        assertEquals(400, send("").getStatus());
        assertTrue(users.findFirstByEmailIgnoreCaseOrderById(email).isEmpty());
    }

    @Test
    void googlesNoteItselfIsNotASession() throws Exception {
        assertEquals(401, admin(TestGoogle.note(sub, "boss@gmail.com", "X", Map.of())));
    }

    @Test
    void unconfirmedEmailIsRefused() throws Exception {
        assertEquals(403, send(TestGoogle.note(sub, email, "X", Map.of("email_verified", false))).getStatus());
        assertTrue(users.findFirstByEmailIgnoreCaseOrderById(email).isEmpty());
    }

    @Test
    void onlyTheAdminListGivesAdminRightsAndTheyEndAtOnce() throws Exception {
        String token = login("boss@gmail.com", Map.of());
        assertEquals(200, admin(token));
        UserAccount boss = users.findFirstByEmailIgnoreCaseOrderById("boss@gmail.com").orElseThrow();
        boss.setRole("USER");
        users.save(boss);
        assertEquals(403, admin(token));
    }

    @Test
    void addressGoogleDoesNotRunCannotTakeAnAccountOrAdminRights() throws Exception {
        assertEquals(403, admin(login("old@outlook.example", Map.of())), "Google does not run this mailbox");
        String company = "c" + sub + "@company.example";
        users.save(UserAccount.builder().subject(UUID.randomUUID().toString()).email(company).displayName("C").build());
        assertEquals(409, send(TestGoogle.note(sub + "1", company, "X", Map.of())).getStatus());
        assertEquals(200, send(TestGoogle.note(sub + "2", company, "X", Map.of("hd", "company.example"))).getStatus());
    }

    @Test
    void passwordLoginIsGoneAndTheClientIdIsShown() throws Exception {
        for (String path : List.of("login", "register")) {
            assertEquals(401, mvc.perform(post("/api/v1/auth/" + path).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@b.co\",\"password\":\"long-password-1\"}")).andReturn().getResponse().getStatus());
        }
        JsonNode config = data(mvc.perform(get("/api/v1/auth/config")).andReturn().getResponse());
        assertEquals(TestGoogle.CLIENT_ID, config.get("googleClientId").asText());
        assertEquals(0, config.get("providers").size());
    }

    private String login(String address, Map<String, Object> changes) throws Exception {
        return data(send(TestGoogle.note(sub, address, "Priya", changes))).get("token").asText();
    }

    private MockHttpServletResponse send(String note) throws Exception {
        return mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON).content(
            json.writeValueAsString(Map.of("credential", note, "verifier", TestGoogle.VERIFIER)))).andReturn().getResponse();
    }

    private JsonNode me(String token) throws Exception {
        return data(mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)).andReturn().getResponse());
    }

    private int admin(String token) throws Exception {
        return mvc.perform(get("/api/v1/admin/leads").header("Authorization", "Bearer " + token))
            .andReturn().getResponse().getStatus();
    }

    private JsonNode data(MockHttpServletResponse reply) throws Exception {
        assertEquals(200, reply.getStatus(), reply.getContentAsString());
        return json.readTree(reply.getContentAsString()).get("data");
    }
}
