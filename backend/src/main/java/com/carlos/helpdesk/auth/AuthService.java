package com.carlos.helpdesk.auth;

import com.carlos.helpdesk.access.EffectivePermissionReader;
import com.carlos.helpdesk.shared.exception.InvalidCredentialsException;
import com.carlos.helpdesk.shared.exception.InvalidRefreshTokenException;
import com.carlos.helpdesk.user.AppUser;
import com.carlos.helpdesk.user.AppUserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final EffectivePermissionReader permissions;
    private final TokenService tokens;
    private final Clock clock;
    private final String dummyHash; // calculado a partir do passwordEncoder
    private final RefreshTokenService refreshTokens;

    public AuthService(
            AppUserRepository users,
            PasswordEncoder passwordEncoder,
            EffectivePermissionReader permissions,
            TokenService tokens,
            RefreshTokenService refreshTokens,
            Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.permissions = permissions;
        this.tokens = tokens;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("senha-que-nao-pertence-a-ninguem");
    }

    // Sem essa configuração, o erro de senha incrementaria o contador, lançaria a
    // exceção, e o rollback apagaria o incremento
    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public AuthResult login(String email, String password, String ip, String userAgent) {
        Instant now = Instant.now(clock);
        Optional<AppUser> found = users.findByEmail(email.trim().toLowerCase(Locale.ROOT));

        if (found.isEmpty()) {
            // Mesmo tempo de resposta de uma senha errada: não revela se o e-mail existe
            passwordEncoder.matches(password, dummyHash);
            throw new InvalidCredentialsException();
        }

        AppUser user = found.get();
        // A senha é conferida antes das verificações de inativo e bloqueado, pelo mesmo motivo citado acima:
        // todas as respostas de falha levam o tempo de um cálculo de BCrypt.
        boolean passwordMatches = passwordEncoder.matches(password, user.getPasswordHash());

        if (!user.isActive() || user.isLocked(now)) {
            throw new InvalidCredentialsException();
        }
        if (!passwordMatches) {
            user.registerFailedLogin(now, MAX_FAILED_ATTEMPTS, LOCK_DURATION);
            throw new InvalidCredentialsException();
        }

        user.registerSuccessfulLogin(now);
        TokenService.AccessToken access = tokens.issueAccessToken(user, permissions.findCodesByUserId(user.getId()));
        String refresh = refreshTokens.issue(user, UUID.randomUUID(), ip, userAgent); // cada login = família nova
        return new AuthResult(access, refresh);
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthResult refresh(String rawRefreshToken, String ip, String userAgent) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(rawRefreshToken, ip, userAgent);
        AppUser user = rotation.user();

        // Usuário desativado depois do login: a sessão acaba aqui.
        // O bloqueio por senha errada NÃO derruba sessões já abertas: ele só impede novos logins.
        if (!user.isActive()) {
            refreshTokens.revokeAllForUser(user.getId());
            throw new InvalidRefreshTokenException();
        }

        // As permissões são relidas a cada refresh: uma mudança de papel vale em até 15 minutos
        TokenService.AccessToken access = tokens.issueAccessToken(user, permissions.findCodesByUserId(user.getId()));
        return new AuthResult(access, rotation.rawToken());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokens.revoke(rawRefreshToken);
    }

    public record AuthResult(TokenService.AccessToken accessToken, String refreshToken) {}
}
