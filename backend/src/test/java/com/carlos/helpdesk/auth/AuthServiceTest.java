package com.carlos.helpdesk.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.carlos.helpdesk.access.EffectivePermissionReader;
import com.carlos.helpdesk.organization.Organization;
import com.carlos.helpdesk.shared.exception.InvalidCredentialsException;
import com.carlos.helpdesk.user.AppUser;
import com.carlos.helpdesk.user.AppUserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");
    static final String EMAIL = "ana@demo.local";
    static final String PASSWORD = "Senha@12345";

    PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    AppUserRepository users = mock(AppUserRepository.class);
    EffectivePermissionReader permissions = mock(EffectivePermissionReader.class);
    TokenService tokens = mock(TokenService.class);
    RefreshTokenService refreshTokens = mock(RefreshTokenService.class);
    AuthService service =
            new AuthService(users, encoder, permissions, tokens, refreshTokens, Clock.fixed(NOW, ZoneOffset.UTC));

    AppUser user;

    @BeforeEach
    void setUp() {
        user = new AppUser(mock(Organization.class), "Ana", EMAIL, encoder.encode(PASSWORD), NOW);
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
    }

    @Test
    void deveEmitirTokenComCredenciaisCorretas() {
        TokenService.AccessToken expected = new TokenService.AccessToken("token", NOW.plusSeconds(900));
        when(tokens.issueAccessToken(eq(user), anyList())).thenReturn(expected);
        when(refreshTokens.issue(eq(user), any(), any(), any())).thenReturn("refresh-token");

        AuthService.AuthResult result = service.login("  Ana@Demo.LOCAL ", PASSWORD, "127.0.0.1", "teste");

        assertThat(result.accessToken()).isEqualTo(expected);
        assertThat(result.refreshToken()).isEqualTo("refresh-token");
    }

    @Test
    void deveRecusarSenhaErradaEContarATentativa() {
        assertThatThrownBy(() -> service.login(EMAIL, "senha-errada", "127.0.0.1", "teste"))
                .isInstanceOf(InvalidCredentialsException.class);

        assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
    }

    @Test
    void deveBloquearAposCincoTentativasMesmoComASenhaCerta() {
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> service.login(EMAIL, "senha-errada", "127.0.0.1", "teste"))
                    .isInstanceOf(InvalidCredentialsException.class);
        }

        assertThat(user.getLockedUntil()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThatThrownBy(() -> service.login(EMAIL, PASSWORD, "127.0.0.1", "teste"))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(tokens);
    }

    @Test
    void deveRecusarEmailInexistenteComAMesmaMensagem() {
        when(users.findByEmail("ninguem@demo.local")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login("ninguem@demo.local", PASSWORD, "127.0.0.1", "teste"))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("E-mail ou senha inválidos.");
    }

    @Test
    void deveRecusarUsuarioInativo() {
        user.setActive(false);

        assertThatThrownBy(() -> service.login(EMAIL, PASSWORD, "127.0.0.1", "teste"))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(tokens);
    }
}
