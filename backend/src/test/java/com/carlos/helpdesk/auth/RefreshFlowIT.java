package com.carlos.helpdesk.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carlos.helpdesk.TestcontainersConfiguration;
import com.carlos.helpdesk.organization.Organization;
import com.carlos.helpdesk.organization.OrganizationRepository;
import com.carlos.helpdesk.user.AppUser;
import com.carlos.helpdesk.user.AppUserRepository;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class RefreshFlowIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    OrganizationRepository organizations;

    @Autowired
    AppUserRepository users;

    @Autowired
    PasswordEncoder encoder;

    @BeforeEach
    void setUp() {
        Organization org = organizations.save(new Organization("Empresa", "empresa-refresh"));
        users.save(new AppUser(org, "Ana", "ana@refresh.com", encoder.encode("Senha@12345"), Instant.now()));
    }

    private String login() throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "ana@refresh.com", "password": "Senha@12345"}
                                """))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().secure("refresh_token", true))
                .andExpect(cookie().sameSite("refresh_token", "Strict"))
                .andExpect(cookie().path("refresh_token", "/api/v1/auth"))
                .andReturn()
                .getResponse()
                .getCookie("refresh_token")
                .getValue();
    }

    private String refresh(String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", token)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("refresh_token")
                .getValue();
    }

    @Test
    void deveTrocarORefreshTokenACadaUso() throws Exception {
        String first = login();
        String second = refresh(first);

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void deveEncerrarAFamiliaQuandoUmTokenUsadoForReutilizado() throws Exception {
        String stolen = login();
        String legitimate = refresh(stolen); // a Ana usa o token; o antigo é revogado

        // o atacante tenta o token antigo: recusado
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", stolen)))
                .andExpect(status().isUnauthorized());

        // e a família inteira caiu: o token atual da Ana também deixou de valer
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", legitimate)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRevogarNoLogout() throws Exception {
        String token = login();

        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("refresh_token", token)))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("refresh_token", 0));

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRecusarRefreshSemCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void deveRecusarOrigemNaoPermitida() throws Exception {
        String token = login();

        mvc.perform(post("/api/v1/auth/refresh")
                        .header("Origin", "https://site-malicioso.example")
                        .cookie(new Cookie("refresh_token", token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void bloqueioPorSenhaErradaNaoDeveDerrubarSessaoAberta() throws Exception {
        String token = login();

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email": "ana@refresh.com", "password": "errada"}
                                    """))
                    .andExpect(status().isUnauthorized());
        }

        refresh(token); // o auxiliar já exige 200
    }
}
