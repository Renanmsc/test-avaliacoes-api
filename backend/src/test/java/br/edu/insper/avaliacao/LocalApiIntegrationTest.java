package br.edu.insper.avaliacao;

import br.edu.insper.avaliacao.config.WebSecurityConfig;
import br.edu.insper.avaliacao.avaliacao.AvaliacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:avaliacoes_local;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${TEST_DB_USER:sa}", "spring.datasource.password=${TEST_DB_PASSWORD:}"
})
@ActiveProfiles("local")
@AutoConfigureMockMvc
class LocalApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired AvaliacaoRepository repository;
    @Autowired ApplicationContext context;
    @Autowired Environment environment;

    @BeforeEach void cleanDatabase() { repository.deleteAll(); }

    @Test void createsAndListsWithoutToken() throws Exception {
        mvc.perform(post("/api/avaliacoes").contentType("application/json").content(payload("8.5")))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber());
        mvc.perform(get("/api/avaliacoes")).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].aluno").value("Teste local"))
            .andExpect(jsonPath("$[0].nota").value(8.5));
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test void stillRejectsInvalidGrade() throws Exception {
        mvc.perform(post("/api/avaliacoes").contentType("application/json").content(payload("11")))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.nota").exists());
        assertThat(repository.count()).isZero();
    }

    @Test void allowsBrowserPreflightAndRequestsFromAnotherOrigin() throws Exception {
        mvc.perform(options("/api/avaliacoes")
                .header("Origin", "https://front.example")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "*"));
        mvc.perform(get("/api/avaliacoes").header("Origin", "https://front.example"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "*"));
    }

    @Test void doesNotCreateAuth0BeansAndUsesLoopback() {
        assertThat(context.getBeanNamesForType(JwtDecoder.class)).isEmpty();
        assertThat(context.getBeanNamesForType(WebSecurityConfig.class)).isEmpty();
        assertThat(environment.getProperty("server.address")).isEqualTo("127.0.0.1");
    }

    private String payload(String grade) {
        return "{\"professor\":\"Ana\",\"materia\":\"Software\",\"data\":\"2026-11-11\",\"nota\":" + grade + ",\"aluno\":\"Teste local\"}";
    }
}
