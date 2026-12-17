package com.carlos.helpdesk.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.carlos.helpdesk.organization.Organization;
import com.carlos.helpdesk.shared.security.JwtProperties;
import com.carlos.helpdesk.user.AppUser;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class TokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");

    @Test
    void deveGerarTokenComUsuarioOrganizacaoPermissoesEValidade() throws Exception {
        // Arrange: um par de chaves só para este teste
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        RSAPublicKey publicKey = (RSAPublicKey) keys.getPublic();
        RSAPrivateKey privateKey = (RSAPrivateKey) keys.getPrivate();

        JwtProperties props =
                new JwtProperties(publicKey, privateKey, "helpdesk", Duration.ofMinutes(15), Duration.ofDays(7));
        RSAKey jwk = new RSAKey.Builder(publicKey).privateKey(privateKey).build();
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
        TokenService service = new TokenService(encoder, props, Clock.fixed(NOW, ZoneOffset.UTC));

        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        Organization org = mock(Organization.class);
        when(org.getId()).thenReturn(orgId);
        AppUser user = mock(AppUser.class);
        when(user.getId()).thenReturn(userId);
        when(user.getOrganization()).thenReturn(org);

        // Act
        TokenService.AccessToken token = service.issueAccessToken(user, List.of("TICKET_CREATE", "TICKET_READ_OWN"));

        // Assert: decodifica com a chave pública e confere o conteúdo
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
        decoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
        Jwt jwt = decoder.decode(token.value());

        assertThat(jwt.getSubject()).isEqualTo(userId.toString());
        assertThat(jwt.getClaimAsString("org")).isEqualTo(orgId.toString());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("helpdesk");
        assertThat(jwt.getClaimAsStringList("perms")).containsExactly("TICKET_CREATE", "TICKET_READ_OWN");
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(token.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
    }
}
