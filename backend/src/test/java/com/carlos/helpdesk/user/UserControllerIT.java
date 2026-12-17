package com.carlos.helpdesk.user;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carlos.helpdesk.TestcontainersConfiguration;
import com.carlos.helpdesk.organization.Organization;
import com.carlos.helpdesk.organization.OrganizationRepository;
import java.time.Instant;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class UserControllerIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    OrganizationRepository organizations;

    @Autowired
    AppUserRepository users;

    @Autowired
    PasswordEncoder encoder;

    Organization org;
    AppUser admin;

    @BeforeEach
    void setUp() {
        org = organizations.save(new Organization("Empresa A", "empresa-users"));
        admin = users.save(new AppUser(org, "Admin", "admin@users.com", encoder.encode("Senha@12345"), Instant.now()));
    }

    // Simula um token com o usuário, a organização e as permissões informadas
    private RequestPostProcessor as(AppUser user, String... permissions) {
        return jwt().jwt(j -> j.subject(user.getId().toString())
                        .claim("org", user.getOrganization().getId().toString()))
                .authorities(Arrays.stream(permissions)
                        .map(SimpleGrantedAuthority::new)
                        .toArray(GrantedAuthority[]::new));
    }

    @Test
    void deveCriarUsuarioSemExporASenha() throws Exception {
        mvc.perform(post("/api/v1/users")
                        .with(as(admin, "USER_MANAGE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Bruno", "email": "Bruno@Users.com", "password": "Senha@12345"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/users/")))
                .andExpect(jsonPath("$.email").value("bruno@users.com"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void deveNegarSemAPermissao() throws Exception {
        mvc.perform(get("/api/v1/users").with(as(admin))).andExpect(status().isForbidden());
    }

    @Test
    void naoDeveEnxergarUsuarioDeOutraOrganizacao() throws Exception {
        Organization other = organizations.save(new Organization("Empresa B", "empresa-b-users"));
        AppUser stranger = users.save(
                new AppUser(other, "Estranho", "estranho@b.com", encoder.encode("Senha@12345"), Instant.now()));

        mvc.perform(get("/api/v1/users/" + stranger.getId()).with(as(admin, "USER_MANAGE")))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/users").with(as(admin, "USER_MANAGE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void deveRecusarEmailDuplicado() throws Exception {
        mvc.perform(post("/api/v1/users")
                        .with(as(admin, "USER_MANAGE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Outro", "email": "admin@users.com", "password": "Senha@12345"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void naoDevePermitirDesativarOProprioUsuario() throws Exception {
        mvc.perform(patch("/api/v1/users/" + admin.getId() + "/status")
                        .with(as(admin, "USER_MANAGE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"active": false}
                                """))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void deveRecusarOrdenacaoNaoPermitida() throws Exception {
        mvc.perform(get("/api/v1/users?sort=passwordHash").with(as(admin, "USER_MANAGE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveTrocarAPropriaSenhaConferindoAAtual() throws Exception {
        mvc.perform(put("/api/v1/me/password")
                        .with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword": "errada", "newPassword": "NovaSenha123"}
                                """))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(put("/api/v1/me/password")
                        .with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword": "Senha@12345", "newPassword": "NovaSenha123"}
                                """))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "admin@users.com", "password": "NovaSenha123"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void deveEditarUsuarioComoAdmin() throws Exception {
        mvc.perform(put("/api/v1/users/" + admin.getId())
                        .with(as(admin, "USER_MANAGE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Ana Silva", "jobTitle": "Gerente", "phone": "11999990000"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana Silva"))
                .andExpect(jsonPath("$.jobTitle").value("Gerente"));
    }

    @Test
    void deveDesativarOutroUsuarioEImpedirOLogin() throws Exception {
        AppUser bruno =
                users.save(new AppUser(org, "Bruno", "bruno@users.com", encoder.encode("Senha@12345"), Instant.now()));

        mvc.perform(patch("/api/v1/users/" + bruno.getId() + "/status")
                        .with(as(admin, "USER_MANAGE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"active": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Desativado, o Bruno não consegue mais entrar
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "bruno@users.com", "password": "Senha@12345"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveLerEEditarOProprioPerfilSemPermissaoEspecial() throws Exception {
        mvc.perform(get("/api/v1/me").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@users.com"));

        mvc.perform(put("/api/v1/me")
                        .with(as(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Admin Renomeado", "jobTitle": "Coordenador"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Admin Renomeado"));
    }

    @Test
    void deveDetalharUsuarioDaPropriaOrganizacao() throws Exception {
        mvc.perform(get("/api/v1/users/" + admin.getId()).with(as(admin, "USER_MANAGE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(admin.getId().toString()))
                .andExpect(jsonPath("$.name").value("Admin"));
    }
}
