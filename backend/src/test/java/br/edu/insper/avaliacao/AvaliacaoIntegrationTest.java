package br.edu.insper.avaliacao;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.crypto.MACSigner;
import com.sun.net.httpserver.HttpServer;
import br.edu.insper.avaliacao.avaliacao.AvaliacaoRepository;
import br.edu.insper.avaliacao.avaliacao.Avaliacao;
import br.edu.insper.avaliacao.avaliacao.AvaliacaoService;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import jakarta.validation.ConstraintViolationException;
import java.net.InetSocketAddress;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import java.security.*;
import java.security.interfaces.*;
import java.time.Instant;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:avaliacoes;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${TEST_DB_USER:sa}", "spring.datasource.password=${TEST_DB_PASSWORD:}",
    "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://test.auth0.com/", "spring.security.oauth2.resourceserver.jwt.audiences=https://avaliacoes-api",
    "app.cors-origins=http://localhost:5173"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AvaliacaoIntegrationTest {
    private static final KeyPair KEY_PAIR = newKeys();
    private static final String CLAIM = "https://social-insper.com/roles";
    @Autowired MockMvc mvc;
    @Autowired AvaliacaoRepository repository;

    @Autowired AvaliacaoService service;
    @Autowired JdbcTemplate jdbc;
    private static final RSAKey PUBLIC_KEY = new RSAKey.Builder((RSAPublicKey) KEY_PAIR.getPublic())
        .keyID("primary-key").build();
    private static final AtomicReference<String> JWKS = new AtomicReference<>(new JWKSet(PUBLIC_KEY).toString());
    private static final HttpServer JWKS_SERVER = startJwksServer();

    @DynamicPropertySource
    static void publicKeys(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> "http://127.0.0.1:" + JWKS_SERVER.getAddress().getPort() + "/jwks");
    }

    private static HttpServer startJwksServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/jwks", exchange -> {
                byte[] body = JWKS.get().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (var output = exchange.getResponseBody()) { output.write(body); }
            });
            server.start();
            return server;
        } catch (IOException error) { throw new IllegalStateException(error); }
    }

    @BeforeEach void cleanDatabase() { SecurityContextHolder.clearContext(); repository.deleteAll(); }
    @AfterEach void clearSecurityContext() { SecurityContextHolder.clearContext(); }
    @AfterAll static void stopJwksServer() { JWKS_SERVER.stop(0); }

    @Test void anonymousCannotListOrCreate() throws Exception {
        mvc.perform(get("/api/avaliacoes")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/avaliacoes").contentType("application/json").content(payload("8.5")))
            .andExpect(status().isUnauthorized());
    }

    @Test void userCanListButCannotCreate() throws Exception {
        mvc.perform(get("/api/avaliacoes").header("Authorization", bearer("USER")))
            .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("USER"))
            .contentType("application/json").content(payload("8.5")))
            .andExpect(status().isForbidden());
        assertThat(repository.count()).isZero();
    }

    @Test void validTokenWithoutRoleIsForbidden() throws Exception {
        mvc.perform(get("/api/avaliacoes").header("Authorization", bearer()))
            .andExpect(status().isForbidden());
    }

    @Test void adminCreatesAndBothRolesReadPersistedRecord() throws Exception {
        mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("ADMIN"))
            .contentType("application/json").content(payload("8.5")))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.nota").value(8.5)).andExpect(jsonPath("$.professor").value("Ana Silva"));
        for (String role : List.of("ADMIN", "USER")) {
            mvc.perform(get("/api/avaliacoes").header("Authorization", bearer(role)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].aluno").value("Renan"))
                .andExpect(jsonPath("$[0].materia").value("Engenharia de Software"))
                .andExpect(jsonPath("$[0].data").value("2026-11-09"));
        }
        assertThat(repository.count()).isEqualTo(1);
    }

    @ParameterizedTest @ValueSource(strings = {"0", "10", "7.25"})
    void acceptsValidGrades(String grade) throws Exception {
        mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("ADMIN"))
            .contentType("application/json").content(payload(grade))).andExpect(status().isCreated());
    }

    @ParameterizedTest @ValueSource(strings = {"-0.01", "10.01", "null", "8.555"})
    void rejectsInvalidGrades(String grade) throws Exception {
        mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("ADMIN"))
            .contentType("application/json").content(payload(grade)))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.nota").exists());
        assertThat(repository.count()).isZero();
    }

    @ParameterizedTest @ValueSource(strings = {"professor", "materia", "aluno"})
    void rejectsBlankNames(String field) throws Exception {
        String json = payload("8").replace(switch (field) {
            case "professor" -> " Ana Silva "; case "materia" -> "Engenharia de Software"; default -> "Renan";
        }, "   ");
        mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("ADMIN"))
            .contentType("application/json").content(json)).andExpect(status().isBadRequest());
    }

    @Test void rejectsMalformedDateAndUnknownFields() throws Exception {
        for (String json : List.of(payload("8").replace("2026-11-09", "2026-02-30"),
                payload("8").replace("\"aluno\":", "\"extra\":true,\"aluno\":"))) {
            mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("ADMIN"))
                .contentType("application/json").content(json)).andExpect(status().isBadRequest());
        }
    }

    @Test void rejectsBadAudienceIssuerExpiryAndSignature() throws Exception {
        for (String token : List.of(
                token("https://test.auth0.com/", "wrong-api", Instant.now().plusSeconds(600), KEY_PAIR),
                token("https://other.auth0.com/", "https://avaliacoes-api", Instant.now().plusSeconds(600), KEY_PAIR),
                token("https://test.auth0.com/", "https://avaliacoes-api", Instant.now().minusSeconds(300), KEY_PAIR),
                token("https://test.auth0.com/", "https://avaliacoes-api", Instant.now().plusSeconds(600), newKeys()))) {
            mvc.perform(get("/api/avaliacoes").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        }
    }

    @Test void corsOnlyAllowsConfiguredOrigin() throws Exception {
        mvc.perform(options("/api/avaliacoes").header("Origin", "http://localhost:5173")
            .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "authorization,content-type"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/avaliacoes").header("Origin", "https://other.example")
            .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }

    @ParameterizedTest @ValueSource(strings = {"aud", "exp", "iat", "sub", "iss"})
    void rejectsMissingRequiredClaims(String name) throws Exception {
        Map<String, Object> claims = baseClaims().toJSONObject();
        Map<String, Object> missing = new HashMap<>(claims);
        missing.remove(name);
        String value = signClaims(JWTClaimsSet.parse(missing));
        mvc.perform(get("/api/avaliacoes").header("Authorization", "Bearer " + value))
            .andExpect(status().isUnauthorized());
    }

    @Test void rejectsFutureTokenAndWrongIdTokenAudience() throws Exception {
        for (JWTClaimsSet claims : List.of(
                new JWTClaimsSet.Builder(baseClaims()).notBeforeTime(Date.from(Instant.now().plusSeconds(300))).build(),
                new JWTClaimsSet.Builder(baseClaims()).issueTime(Date.from(Instant.now().plusSeconds(300))).build(),
                new JWTClaimsSet.Builder(baseClaims()).audience("spa-client-id").build())) {
            mvc.perform(get("/api/avaliacoes").header("Authorization", "Bearer " + signClaims(claims)))
                .andExpect(status().isUnauthorized());
        }
    }

    @Test void rejectsUnsignedAndHmacTokens() throws Exception {
        SignedJWT hmac = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), baseClaims());
        hmac.sign(new MACSigner(new byte[32]));
        for (String value : List.of(new PlainJWT(baseClaims()).serialize(), hmac.serialize(), "not-a-jwt")) {
            mvc.perform(get("/api/avaliacoes").header("Authorization", "Bearer " + value))
                .andExpect(status().isUnauthorized());
        }
    }

    @Test void rolesMustBeAnArrayInTheConfiguredClaim() throws Exception {
        for (JWTClaimsSet claims : List.of(
                new JWTClaimsSet.Builder(baseClaims()).claim(CLAIM, "ADMIN").build(),
                new JWTClaimsSet.Builder(baseClaims()).claim(CLAIM, List.of("admin")).build(),
                new JWTClaimsSet.Builder(baseClaims()).claim(CLAIM, List.of("OTHER")).build(),
                new JWTClaimsSet.Builder(baseClaims()).claim(CLAIM, null).claim("roles", List.of("ADMIN")).build())) {
            mvc.perform(get("/api/avaliacoes").header("Authorization", "Bearer " + signClaims(claims)))
                .andExpect(status().isForbidden());
        }
    }

    @Test void acceptsAudienceArrayContainingOurApi() throws Exception {
        var claims = new JWTClaimsSet.Builder(baseClaims())
            .audience(List.of("https://test.auth0.com/userinfo", "https://avaliacoes-api")).build();
        mvc.perform(get("/api/avaliacoes").header("Authorization", "Bearer " + signClaims(claims)))
            .andExpect(status().isOk());
    }

    @Test void refreshesJwksForANewSigningKey() throws Exception {
        KeyPair rotated = newKeys();
        RSAKey rotatedPublic = new RSAKey.Builder((RSAPublicKey) rotated.getPublic()).keyID("rotated-key").build();
        JWKS.set(new JWKSet(List.of(PUBLIC_KEY, rotatedPublic)).toString());
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("rotated-key").build(), baseClaims());
            jwt.sign(new RSASSASigner((RSAPrivateKey) rotated.getPrivate()));
            mvc.perform(get("/api/avaliacoes").header("Authorization", "Bearer " + jwt.serialize()))
                .andExpect(status().isOk());
        } finally { JWKS.set(new JWKSet(PUBLIC_KEY).toString()); }
    }

    @Test void serviceEnforcesPermissionsWhenCalledDirectly() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            "test-user", "unused", List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        assertThat(service.listarTodas()).isEmpty();
        var request = validRequest();
        assertThatThrownBy(() -> service.criar(request)).isInstanceOf(AccessDeniedException.class);
        assertThat(repository.count()).isZero();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            "test-admin", "unused", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        assertThat(service.criar(request).getId()).isNotNull();
        assertThat(service.listarTodas()).hasSize(1);
    }

    @Test void serviceAlsoValidatesRequests() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            "test-admin", "unused", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        var invalid = validRequest();
        invalid.setNota(new BigDecimal("11"));
        assertThatThrownBy(() -> service.criar(invalid)).isInstanceOf(ConstraintViolationException.class);
        assertThat(repository.count()).isZero();
    }

    @Test void databaseConstraintsRejectOutOfRangeGrades() {
        assertThatThrownBy(() -> jdbc.update(
            "INSERT INTO avaliacoes (professor, materia, data, nota, aluno) VALUES (?, ?, ?, ?, ?)",
            "Ana", "Software", LocalDate.of(2026, 11, 10), new BigDecimal("11"), "Renan"))
            .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(repository.count()).isZero();
    }

    @Test void hibernateCreatedTheTable() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM avaliacoes", Integer.class)).isZero();
    }

    @Test void providedIdCannotOverwriteAnExistingEvaluation() throws Exception {
        mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("ADMIN"))
            .contentType("application/json").content(payload("8"))).andExpect(status().isCreated());
        Long originalId = repository.findAll().getFirst().getId();
        String second = payload("7").replace("{", "{\"id\":" + originalId + ",").replace("Renan", "Outro aluno");
        mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("ADMIN"))
            .contentType("application/json").content(second)).andExpect(status().isCreated());
        assertThat(repository.count()).isEqualTo(2);
        assertThat(repository.findById(originalId).orElseThrow().getAluno()).isEqualTo("Renan");
    }

    @Test void listsMostRecentDatesFirst() throws Exception {
        for (String date : List.of("2026-11-01", "2026-11-09", "2026-11-03")) {
            mvc.perform(post("/api/avaliacoes").header("Authorization", bearer("ADMIN"))
                .contentType("application/json").content(payload("8").replace("2026-11-09", date)))
                .andExpect(status().isCreated());
        }
        mvc.perform(get("/api/avaliacoes").header("Authorization", bearer("USER")))
            .andExpect(jsonPath("$[0].data").value("2026-11-09"))
            .andExpect(jsonPath("$[1].data").value("2026-11-03"))
            .andExpect(jsonPath("$[2].data").value("2026-11-01"));
    }

    private Avaliacao validRequest() {
        Avaliacao avaliacao = new Avaliacao();
        avaliacao.setProfessor("Ana");
        avaliacao.setMateria("Software");
        avaliacao.setData(LocalDate.of(2026, 11, 10));
        avaliacao.setNota(new BigDecimal("8.5"));
        avaliacao.setAluno("Renan");
        return avaliacao;
    }

    private JWTClaimsSet baseClaims() {
        return new JWTClaimsSet.Builder().issuer("https://test.auth0.com/").audience("https://avaliacoes-api")
            .subject("auth0|test-user").issueTime(Date.from(Instant.now().minusSeconds(30)))
            .expirationTime(Date.from(Instant.now().plusSeconds(600))).claim(CLAIM, List.of("ADMIN")).build();
    }

    private String signClaims(JWTClaimsSet claims) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("primary-key").build(), claims);
        jwt.sign(new RSASSASigner((RSAPrivateKey) KEY_PAIR.getPrivate()));
        return jwt.serialize();
    }

    private String bearer(String... roles) throws Exception {
        return "Bearer " + signed("https://test.auth0.com/", "https://avaliacoes-api", Instant.now().plusSeconds(600), KEY_PAIR, roles);
    }

    private String token(String issuer, String audience, Instant expiry, KeyPair key) throws Exception {
        return signed(issuer, audience, expiry, key, "ADMIN");
    }

    private String signed(String issuer, String audience, Instant expiry, KeyPair key, String... roles) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("primary-key").build(), new JWTClaimsSet.Builder()
            .issuer(issuer).audience(audience).subject("auth0|test-user").issueTime(Date.from(Instant.now().minusSeconds(600)))
            .expirationTime(Date.from(expiry)).claim(CLAIM, List.of(roles)).build());
        jwt.sign(new RSASSASigner((RSAPrivateKey) key.getPrivate()));
        return jwt.serialize();
    }

    private static KeyPair newKeys() {
        try { KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA"); generator.initialize(2048); return generator.generateKeyPair(); }
        catch (GeneralSecurityException exception) { throw new IllegalStateException(exception); }
    }

    private String payload(String grade) {
        return "{\"professor\":\" Ana Silva \",\"materia\":\"Engenharia de Software\",\"data\":\"2026-11-09\",\"nota\":" + grade + ",\"aluno\":\"Renan\"}";
    }
}
