package com.carlos.helpdesk.shared.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carlos.helpdesk.shared.security.SecurityConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

@WebMvcTest(
        controllers =
                GlobalExceptionHandlerTest.TestController
                        .class) // Sobe o contexto do Spring Boot para testes de integração focados em MVC
@Import({SecurityConfig.class, GlobalExceptionHandlerTest.TestController.class})
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvc mvc; // Permite simular requisições HTTP para o controller de teste

    @MockitoBean
    JwtDecoder jwtDecoder;

    @RestController
    @RequestMapping("/test-errors")
    static class TestController {
        record Payload(
                @NotBlank String name, @NotBlank @Email String email) {}

        @GetMapping("/not-found")
        void notFound() {
            throw new NotFoundException("Chamado não encontrado");
        }

        @GetMapping("/business")
        void business() {
            throw new BusinessRuleException("Regra violada");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("detalhe interno secreto");
        }

        @PostMapping("/validation")
        void validation(@Valid @RequestBody Payload payload) {}

        // dentro do TestController
        @GetMapping("/forbidden")
        void forbidden() {
            throw new AccessDeniedException("sem permissão");
        }
    }

    @Test
    void deveResponder404ComProblemDetail() throws Exception {
        mvc.perform(get("/test-errors/not-found")
                        .with(jwt())) // .with(jwt()) simula uma requisição com um token válido, sem passar pelo decoder
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"))
                .andExpect(jsonPath("$.detail").value("Chamado não encontrado"));
    }

    @Test
    void deveExigirAutenticacao() throws Exception {
        mvc.perform(get("/test-errors/not-found"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"))
                .andExpect(jsonPath("$.title").value("Não autenticado"));
    }

    @Test
    void deveResponder422ParaRegraDeNegocio() throws Exception {
        mvc.perform(get("/test-errors/business").with(jwt()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Regra de negócio violada"));
    }

    @Test
    void deveEsconderDetalhesInternosNoErro500() throws Exception {
        mvc.perform(get("/test-errors/boom").with(jwt()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath(
                        // $.detail é o campo "detail" da resposta: garante que um detalhe interno nunca vaza num erro
                        // 500.
                        "$.detail", not(containsString("secreto"))))
                .andExpect(jsonPath("$.requestId").exists());
    }

    @Test
    void deveListarOsCamposInvalidos() throws Exception {
        mvc.perform(post("/test-errors/validation")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "", "email": "nao-e-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void deveResponder400ParaJsonMalformado() throws Exception {
        mvc.perform(post("/test-errors/validation")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveGerarRequestIdQuandoNaoInformado() throws Exception {
        mvc.perform(get("/test-errors/not-found"))
                .andExpect(header().string("X-Request-Id", matchesPattern("^[0-9a-f-]{36}$")));
    }

    @Test
    void deveReaproveitarRequestIdValido() throws Exception {
        mvc.perform(get("/test-errors/not-found").header("X-Request-Id", "teste-123"))
                .andExpect(header().string("X-Request-Id", "teste-123"));
    }

    @Test
    void deveDescartarRequestIdComCaracteresProibidos() throws Exception {
        mvc.perform(get("/test-errors/not-found").header("X-Request-Id", "<script>"))
                .andExpect(header().string("X-Request-Id", not("<script>")));
    }

    @Test
    void deveResponder403ComProblemDetail() throws Exception {
        mvc.perform(get("/test-errors/forbidden").with(jwt()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acesso negado"))
                .andExpect(jsonPath("$.detail", not(containsString("sem permissão"))));
    }
}
