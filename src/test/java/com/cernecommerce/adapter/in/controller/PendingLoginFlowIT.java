package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.out.security.ratelimit.InMemoryLoginRateLimiterAdapter;
import com.cernecommerce.core.ports.out.ratelimit.LoginRateLimiterPort;
import com.cernecommerce.core.domain.model.auth.SessionInfo;
import com.cernecommerce.core.ports.in.UserSecurityUseCase;
import com.cernecommerce.core.ports.in.UserUseCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ações do admin sobre o login de outra pessoa, com banco real. {@code PendingLoginServiceTest} usa mocks e
 * não pegou o 500 do cadastro de 2FA: o erro estava na entidade em cache depois do UPDATE em lote.
 */
@SpringBootTest
@ActiveProfiles("dev")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PendingLoginFlowIT {

    private static final String PASSWORD = "Pending@Login1";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserUseCase userUseCase;
    @Autowired
    private UserSecurityUseCase userSecurity;
    @Autowired
    private LoginRateLimiterPort rateLimiter;

    private MockMvc mockMvc;
    private final ObjectMapper om = new ObjectMapper();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // Login, refresh e 2FA contam no mesmo limite por IP: os testes da classe passam de 10 no mesmo minuto.
        if (rateLimiter instanceof InMemoryLoginRateLimiterAdapter rl) rl.reset();
    }

    @Test
    void enrollConfirm_devolveTokensECodigosDeRecuperacao() throws Exception {
        String username = "pend_2fa_" + System.nanoTime();
        Long id = userUseCase.createUser(username, PASSWORD, List.of()).getId();
        userSecurity.setTwoFactorRequired(id, true);

        JsonNode pending = login(username);
        assertThat(pending.get("status").asText()).isEqualTo("TOTP_ENROLLMENT_REQUIRED");
        String enrollmentToken = pending.get("enrollmentToken").asText();

        String secret = body(postJson("/auth/2fa/enroll/setup",
                "{\"enrollmentToken\":\"" + enrollmentToken + "\"}").andExpect(status().isOk()))
                .get("secret").asText();
        String code = new DefaultCodeGenerator().generate(secret,
                Math.floorDiv(System.currentTimeMillis() / 1000L, 30L));

        postJson("/auth/2fa/enroll/confirm",
                "{\"enrollmentToken\":\"" + enrollmentToken + "\",\"code\":\"" + code + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backupCodes.length()").value(8))
                .andExpect(jsonPath("$.tokens.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokens.refreshToken").isNotEmpty());
    }

    @Test
    void refreshDeSessaoEncerradaPeloAdmin_responde401SemDerrubarOLoginNovo() throws Exception {
        String username = "pend_sessao_" + System.nanoTime();
        Long id = userUseCase.createUser(username, PASSWORD, List.of()).getId();

        String refreshA = login(username).get("refreshToken").asText();
        List<SessionInfo> sessions = userSecurity.listSessions(id);
        assertThat(sessions).hasSize(1);
        userSecurity.revokeSession(id, sessions.get(0).id());
        String refreshB = login(username).get("refreshToken").asText();

        refresh(refreshA).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));

        refresh(refreshB).andExpect(status().isOk());
    }

    @Test
    void refreshDepoisDeEncerrarTodasAsSessoes_naoDerrubaOLoginNovo() throws Exception {
        String username = "pend_todas_" + System.nanoTime();
        Long id = userUseCase.createUser(username, PASSWORD, List.of()).getId();

        String refreshA = login(username).get("refreshToken").asText();
        userSecurity.revokeSessions(id);
        String refreshB = login(username).get("refreshToken").asText();

        refresh(refreshA).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));
        refresh(refreshB).andExpect(status().isOk());
    }

    @Test
    void reusoDeTokenRotacionado_continuaDerrubandoTodasAsSessoes() throws Exception {
        String username = "pend_roubo_" + System.nanoTime();
        userUseCase.createUser(username, PASSWORD, List.of());

        String original = login(username).get("refreshToken").asText();
        String rotated = body(refresh(original).andExpect(status().isOk())).get("refreshToken").asText();

        refresh(original).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("REFRESH_TOKEN_REUSED"));
        refresh(rotated).andExpect(status().isUnauthorized());
    }

    private JsonNode login(String username) throws Exception {
        return body(postJson("/auth/login",
                "{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}").andExpect(status().isOk()));
    }

    private ResultActions refresh(String token) throws Exception {
        return postJson("/auth/refresh", "{\"refreshToken\":\"" + token + "\"}");
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return om.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
