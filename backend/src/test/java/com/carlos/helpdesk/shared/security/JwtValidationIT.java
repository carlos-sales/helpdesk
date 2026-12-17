package com.carlos.helpdesk.shared.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.carlos.helpdesk.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

// Usa o JwtDecoder REAL (sem jwt()): prova que tokens falsos, vencidos ou de outro emissor são recusados.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class JwtValidationIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtEncoder encoder;

    @Test
    void controleTokenValidoSemPermissaoRecebe403() throws Exception {
        // Prova de que os 401 abaixo vêm da validação: um token válido passa e só esbarra na permissão
        Instant now = Instant.now();
        mvc.perform(get("/api/v1/users")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                bearer(sign("helpdesk", now, now.plus(Duration.ofMinutes(10))))))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRecusarTokenExpirado() throws Exception {
        Instant now = Instant.now();
        expect401(sign("helpdesk", now.minus(Duration.ofHours(1)), now.minus(Duration.ofMinutes(30))));
    }

    @Test
    void deveRecusarTokenDeOutroEmissor() throws Exception {
        Instant now = Instant.now();
        expect401(sign("outro-sistema", now, now.plus(Duration.ofMinutes(10))));
    }

    @Test
    void deveRecusarPayloadAdulterado() throws Exception {
        Instant now = Instant.now();
        String[] parts = sign("helpdesk", now, now.plus(Duration.ofMinutes(10))).split("\\.");
        // Mantém a assinatura original, mas troca o conteúdo por um com USER_MANAGE
        expect401(parts[0] + "." + forgedPayload() + "." + parts[2]);
    }

    @Test
    void deveRecusarTokenSemAssinatura() throws Exception {
        // "alg": "none" é o truque clássico contra bibliotecas JWT mal configuradas
        expect401(base64Url("{\"alg\":\"none\"}") + "." + forgedPayload() + ".");
    }

    private String sign(String issuer, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(UUID.randomUUID().toString())
                .claim("org", UUID.randomUUID().toString())
                .claim("perms", List.of())
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String forgedPayload() {
        String json = """
                {"iss":"helpdesk","sub":"%s","org":"%s","perms":["USER_MANAGE"],"exp":%d}""".formatted(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        Instant.now().plusSeconds(600).getEpochSecond());
        return base64Url(json);
    }

    private static String base64Url(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private void expect401(String token) throws Exception {
        mvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized());
    }
}
