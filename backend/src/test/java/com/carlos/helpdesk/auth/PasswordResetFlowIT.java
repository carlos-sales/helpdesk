package com.carlos.helpdesk.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class PasswordResetFlowIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    OrganizationRepository organizations;

    @Autowired
    AppUserRepository users;

    @Autowired
    PasswordEncoder encoder;

    @MockitoBean
    PasswordResetNotifier notifier;

    @BeforeEach
    void setUp() {
        Organization org = organizations.save(new Organization("Empresa", "empresa-reset"));
        users.save(new AppUser(org, "Ana", "ana@reset.com", encoder.encode("Senha@12345"), Instant.now()));
    }

    private String requestResetAndCaptureToken() throws Exception {
        mvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "ana@reset.com"}
                                """))
                .andExpect(status().isAccepted());

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendResetLink(any(), any(), link.capture());
        return link.getValue().substring(link.getValue().indexOf("token=") + "token=".length());
    }

    private ResultActions resetPassword(String token, String newPassword) throws Exception {
        return mvc.perform(post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"token": "%s", "newPassword": "%s"}
                        """.formatted(token, newPassword)));
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "ana@reset.com", "password": "%s"}
                        """.formatted(password)));
    }

    @Test
    void deveRedefinirASenhaComOLinkRecebido() throws Exception {
        String token = requestResetAndCaptureToken();

        resetPassword(token, "NovaSenha123").andExpect(status().isNoContent());

        login("NovaSenha123").andExpect(status().isOk());
        login("Senha@12345").andExpect(status().isUnauthorized());
    }

    @Test
    void deveAceitarOLinkUmaUnicaVez() throws Exception {
        String token = requestResetAndCaptureToken();

        resetPassword(token, "NovaSenha123").andExpect(status().isNoContent());
        resetPassword(token, "OutraSenha456")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Link inválido"));
    }

    @Test
    void deveResponderIgualParaEmailInexistente() throws Exception {
        mvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "ninguem@reset.com"}
                                """))
                .andExpect(status().isAccepted());

        verifyNoInteractions(notifier);
    }

    @Test
    void deveEncerrarAsSessoesAoRedefinir() throws Exception {
        String refreshToken = login("Senha@12345")
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie("refresh_token")
                .getValue();

        String token = requestResetAndCaptureToken();
        resetPassword(token, "NovaSenha123").andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRecusarSenhaFraca() throws Exception {
        String token = requestResetAndCaptureToken();

        resetPassword(token, "curta")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").exists());
    }
}
