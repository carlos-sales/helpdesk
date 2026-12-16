package com.carlos.helpdesk.auth;

import com.carlos.helpdesk.access.EffectivePermissionReader;
import com.carlos.helpdesk.shared.exception.InvalidCredentialsException;
import com.carlos.helpdesk.user.AppUser;
import com.carlos.helpdesk.user.AppUserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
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

    public AuthService(
            AppUserRepository users,
            PasswordEncoder passwordEncoder,
            EffectivePermissionReader permissions,
            TokenService tokens,
            Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.permissions = permissions;
        this.tokens = tokens;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("senha-que-nao-pertence-a-ninguem");
    }

    @Transactional(
            noRollbackFor =
                    InvalidCredentialsException
                            .class) // Sem essa configuração, o erro de senha incrementaria o contador, lançaria a
    // exceção, e o rollback apagaria o incremento
    public TokenService.AccessToken login(String email, String password) {
        Instant now = Instant.now(clock);
        Optional<AppUser> found = users.findByEmail(email.trim().toLowerCase(Locale.ROOT));

        if (found.isEmpty()) {
            // Para um e-mail inexistente, o BCrypt é calculado do mesmo jeito. O tempo de resposta fica igual ao de uma
            // senha errada.
            // Isso ajuda a evitar ataque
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
        return tokens.issueAccessToken(user, permissions.findCodesByUserId(user.getId()));
    }
}
