package com.ats.auth;

import com.ats.auth.entity.UserAccount;
import com.ats.auth.repository.UserAccountRepository;
import com.ats.resumes.entity.ResumeAssessment;
import com.ats.resumes.repository.ResumeAssessmentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Signs in through the real security filters, with a small pretend OpenID Connect service in place of Keycloak. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:sign_in_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
    "app.auth.enabled=true",
    "app.auth.jwt-secret=test-secret-that-is-at-least-32-characters",
    "app.auth.admin-emails=boss@example.com",
    "app.auth.frontend-url=http://site.test",
    "app.auth.providers.keycloak.client-id=site-client",
    "app.auth.providers.keycloak.client-secret=site-secret",
    "app.auth.providers.company-sso.name=Company login",
    "app.auth.providers.company-sso.client-id=site-client",
    "app.auth.providers.empty.name=Empty one",
    "app.auth.providers.broken.client-id=site-client",
    "app.auth.providers.broken.issuer-uri=http://127.0.0.1:1",
    "app.rate-limit.enabled=false"
})
class ProviderSignInTest {

    private static final String VERIFIER = "a-long-random-value-made-by-the-browser-123456";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static HttpServer service;
    private static RSAKey key;
    private static volatile String idToken;
    private static volatile String tokenRequest;

    @LocalServerPort private int port;
    @Autowired private UserAccountRepository users;
    @Autowired private ResumeAssessmentRepository assessments;
    @MockitoBean private VectorStore vectorStore;

    private final HttpClient http = HttpClient.newHttpClient();
    private String email;

    private record Started(URI service, String cookie, Map<String, String> query) {
    }

    @DynamicPropertySource
    static void startService(DynamicPropertyRegistry registry) throws Exception {
        key = new RSAKeyGenerator(2048).keyID("k1").generate();
        service = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String issuer = issuer();
        answer("/.well-known/openid-configuration", () -> JSON.writeValueAsString(Map.of(
            "issuer", issuer, "authorization_endpoint", issuer + "/authorize", "token_endpoint", issuer + "/token",
            "jwks_uri", issuer + "/keys", "subject_types_supported", new String[]{"public"},
            "response_types_supported", new String[]{"code"},
            "id_token_signing_alg_values_supported", new String[]{"RS256"})));
        answer("/keys", () -> new JWKSet(key.toPublicJWK()).toString());
        answer("/token", () -> JSON.writeValueAsString(Map.of(
            "access_token", "x", "token_type", "Bearer", "expires_in", 60, "id_token", idToken)));
        service.start();
        registry.add("app.auth.providers.keycloak.issuer-uri", ProviderSignInTest::issuer);
        registry.add("app.auth.providers.company-sso.issuer-uri", ProviderSignInTest::issuer);
    }

    @AfterAll
    static void stopService() {
        service.stop(0);
    }

    @BeforeEach
    void newPerson() {
        email = "person-" + UUID.randomUUID() + "@example.com";
    }

    @Test
    void loginPageIsToldWhichServicesAreReadyAndNoSecrets() throws Exception {
        String config = send("GET", "/api/v1/auth/config", null, null).body();
        assertTrue(config.contains("\"id\":\"keycloak\"") && config.contains("\"name\":\"Company login\""), config);
        assertFalse(config.contains("Empty one"), "a service without settings must stay hidden");
        assertFalse(config.contains("secret") || config.contains("site-client"), config);
    }

    @Test
    void newPersonSignsInAndIsAnOrdinaryUser() throws Exception {
        String token = signIn("keycloak", "sub-" + email, email, true, "Priya Sharma");
        JsonNode me = data(send("GET", "/api/v1/auth/me", token, null));
        assertEquals(email, me.get("email").asText());
        assertEquals("Priya Sharma", me.get("displayName").asText());
        assertFalse(me.get("admin").asBoolean());
        assertEquals(403, send("GET", "/api/v1/admin/leads", token, null).statusCode());
        assertTrue(tokenRequest.contains("code_verifier="), "PKCE must be used");
    }

    @Test
    void samePersonKeepsOneAccountAcrossSignInsAndServices() throws Exception {
        long first = id(signIn("keycloak", "sub-" + email, email, true, "A"));
        assertEquals(first, id(signIn("keycloak", "sub-" + email, email, true, "A")));
        assertEquals(first, id(signIn("company-sso", "other-" + email, email, true, "A")));
        assertEquals(first, id(signIn("keycloak", "sub-" + email, "new-" + email, true, "A")), "the email may change");
    }

    @Test
    void unconfirmedEmailIsRefused() throws Exception {
        assertEquals("http://site.test/login#error=email",
            finish(start("keycloak", challenge()), "sub-" + email, email, false, "A", null));
        assertTrue(users.findFirstByEmailIgnoreCaseOrderById(email).isEmpty());
    }

    @Test
    void adminListWorksOnlyWithAConfirmedEmailAndCanBeTakenBack() throws Exception {
        String token = signIn("keycloak", "sub-boss", "boss@example.com", true, "Boss");
        assertEquals(200, send("GET", "/api/v1/admin/leads", token, null).statusCode());

        UserAccount boss = users.findFirstByEmailIgnoreCaseOrderById("boss@example.com").orElseThrow();
        boss.setRole("USER");
        users.save(boss);
        assertEquals(403, send("GET", "/api/v1/admin/leads", token, null).statusCode(), "a lost right ends at once");
    }

    @Test
    void codeWorksOnceAndOnlyInTheBrowserThatStarted() throws Exception {
        String code = code(finish(start("keycloak", challenge()), "sub-" + email, email, true, "A", null));
        assertEquals(401, exchange(code, "someone-elses-value").statusCode());
        assertEquals(401, exchange(code, VERIFIER).statusCode(), "a wrong try uses the code up");
        String next = code(finish(start("keycloak", challenge()), "sub-" + email, email, true, "A", null));
        assertEquals(200, exchange(next, VERIFIER).statusCode());
        assertEquals(401, exchange(next, VERIFIER).statusCode());
    }

    @Test
    void forgedAnswersAreRefused() throws Exception {
        String failed = "http://site.test/login#error=failed";
        Started started = start("keycloak", challenge());
        idToken = token("sub-" + email, email, true, "A", "wrong-nonce", "site-client");
        assertEquals(failed, callback(started, started.query().get("state"), started.cookie()));
        started = start("keycloak", challenge());
        idToken = token("sub-" + email, email, true, "A", started.query().get("nonce"), "another-site");
        assertEquals(failed, callback(started, started.query().get("state"), started.cookie()));
        started = start("keycloak", challenge());
        idToken = token("sub-" + email, email, true, "A", started.query().get("nonce"), "site-client");
        assertEquals(failed, callback(started, "wrong-state", started.cookie()));
        started = start("keycloak", challenge());
        assertEquals(failed, callback(started, started.query().get("state"), "JSESSIONID=none"));
        assertTrue(users.findFirstByEmailIgnoreCaseOrderById(email).isEmpty());
        // A sign-in cannot start without the browser's own value
        assertFalse(location(send("GET", "/api/v1/auth/oauth2/start/keycloak", null, null)).startsWith(issuer()));
    }

    @Test
    void unreachableOrUnknownServiceSendsPeopleBackToTheLoginPage() throws Exception {
        for (String id : new String[]{"broken", "unknown", "empty"}) {
            assertEquals("http://site.test/login#error=failed",
                location(send("GET", "/api/v1/auth/oauth2/start/" + id + "?challenge=" + challenge(), null, null)), id);
        }
    }

    @Test
    void publicPagesStayOpenAndPrivateOnesNeedASession() throws Exception {
        assertEquals(200, send("GET", "/api/v1/programs", null, null).statusCode());
        for (String path : new String[]{"auth/me", "auth/my-assessments", "admin/programs"}) {
            HttpResponse<String> reply = send("GET", "/api/v1/" + path, null, null);
            assertEquals(401, reply.statusCode(), path);
            assertTrue(reply.body().contains("\"success\":false"), path);
        }
        assertEquals(401, send("GET", "/api/v1/auth/me", "not-a-token", null).statusCode());
        // The service's own token is not a session on our site
        assertEquals(401, send("GET", "/api/v1/auth/me",
            token("sub-" + email, email, true, "A", "n", "site-client"), null).statusCode());
    }

    @Test
    void historyShowsOnlyTheSignedInPersonsReports() throws Exception {
        String token = signIn("keycloak", "sub-" + email, email, true, "A");
        assessments.save(ResumeAssessment.builder().targetRole("Backend Engineer").overallScore(82).structureScore(18)
            .skillsScore(21).experienceScore(16).projectsScore(12).alignmentScore(11).completenessScore(4)
            .feedbackJson("{}").user(users.findFirstByEmailIgnoreCaseOrderById(email).orElseThrow()).build());
        JsonNode mine = data(send("GET", "/api/v1/auth/my-assessments", token, null));
        assertEquals(1, mine.size());
        assertEquals(82, mine.get(0).get("overallScore").asInt());
        String other = signIn("keycloak", "sub-2" + email, "2" + email, true, "B");
        assertEquals(0, data(send("GET", "/api/v1/auth/my-assessments", other, null)).size());
    }

    private interface Body {
        String get() throws Exception;
    }

    private static String issuer() {
        return "http://127.0.0.1:" + service.getAddress().getPort();
    }

    private static void answer(String path, Body body) {
        service.createContext(path, exchange -> {
            String received = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (path.equals("/token")) {
                tokenRequest = received;
            }
            try {
                byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (Exception ex) {
                exchange.sendResponseHeaders(500, -1);
            }
            exchange.close();
        });
    }

    private static String token(String subject, String email, boolean confirmed, String name, String nonce,
                                String audience) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k1").build(),
            new JWTClaimsSet.Builder().issuer(issuer()).subject(subject).audience(audience).claim("nonce", nonce)
                .claim("email", email).claim("email_verified", confirmed).claim("name", name)
                .issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(60))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String challenge() throws Exception {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(VERIFIER.getBytes(StandardCharsets.UTF_8)));
    }

    private Started start(String provider, String challenge) throws Exception {
        HttpResponse<String> reply = send("GET", "/api/v1/auth/oauth2/start/" + provider + "?challenge=" + challenge, null, null);
        assertEquals(302, reply.statusCode(), reply.body());
        URI target = URI.create(location(reply));
        assertTrue(target.toString().startsWith(issuer() + "/authorize"), target.toString());
        Map<String, String> query = UriComponentsBuilder.fromUri(target).build().getQueryParams().toSingleValueMap();
        query.replaceAll((name, value) -> URLDecoder.decode(value, StandardCharsets.UTF_8));
        assertEquals("http://localhost:" + port + "/api/v1/auth/oauth2/callback/" + provider, query.get("redirect_uri"));
        return new Started(target, reply.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0], query);
    }

    private String finish(Started started, String subject, String email, boolean confirmed, String name, String nonce)
            throws Exception {
        idToken = token(subject, email, confirmed, name, nonce == null ? started.query().get("nonce") : nonce, "site-client");
        return callback(started, started.query().get("state"), started.cookie());
    }

    private String callback(Started started, String state, String cookie) throws Exception {
        String path = URI.create(started.query().get("redirect_uri")).getPath();
        String query = "?code=abc&state=" + java.net.URLEncoder.encode(state, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path + query))
            .header("Cookie", cookie).build();
        return location(http.send(request, HttpResponse.BodyHandlers.ofString()));
    }

    private String signIn(String provider, String subject, String email, boolean confirmed, String name) throws Exception {
        String code = code(finish(start(provider, challenge()), subject, email, confirmed, name, null));
        return data(exchange(code, VERIFIER)).get("token").asText();
    }

    private static String code(String location) {
        assertTrue(location.startsWith("http://site.test/login#code="), location);
        return location.substring(location.indexOf("#code=") + 6);
    }

    private HttpResponse<String> exchange(String code, String verifier) throws Exception {
        return send("POST", "/api/v1/auth/session", null, Map.of("code", code, "verifier", verifier));
    }

    private long id(String token) throws Exception {
        return data(send("GET", "/api/v1/auth/me", token, null)).get("id").asLong();
    }

    private static JsonNode data(HttpResponse<String> reply) throws Exception {
        assertTrue(reply.statusCode() < 300, reply.statusCode() + " " + reply.body());
        return JSON.readTree(reply.body()).get("data");
    }

    private static String location(HttpResponse<String> reply) {
        return reply.headers().firstValue("Location").orElse("");
    }

    private HttpResponse<String> send(String method, String path, String token, Object body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)))
            .header("Content-Type", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
