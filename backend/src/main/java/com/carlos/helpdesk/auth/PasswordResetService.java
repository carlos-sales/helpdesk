package com.carlos.helpdesk.auth;

import com.carlos.helpdesk.shared.exception.InvalidResetTokenException;
import com.carlos.helpdesk.shared.security.SecureTokens;
import com.carlos.helpdesk.user.AppUser;
import com.carlos.helpdesk.user.AppUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private final AppUserRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final RefreshTokenService refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetNotifier notifier;
    private final PasswordResetProperties props;
    private final Clock clock;

    @Transactional
    public void requestReset(String email) {
        Optional<AppUser> found =
                users.findByEmail(email.trim().toLowerCase(Locale.ROOT)).filter(AppUser::isActive);
        if (found.isEmpty()) {
            log.info("Pedido de redefinição para e-mail não cadastrado ou inativo");
            return;
        }

        UUID userId = found.get().getId();
        Instant now = Instant.now(clock);
        // Esvazia o cache do Hibernate: objetos de entidade lidos antes desta linha ficam desligados
        resetTokens.invalidateAllByUserId(userId, now);

        // Uma referência nova, observada pelo Hibernate, para usar daqui em diante
        AppUser user = users.getReferenceById(userId);
        String rawToken = SecureTokens.newToken();
        resetTokens.save(new PasswordResetToken(user, SecureTokens.sha256(rawToken), now.plus(props.tokenTtl())));
        notifier.sendResetLink(user.getEmail(), user.getName(), props.linkBaseUrl() + "?token=" + rawToken);
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        Instant now = Instant.now(clock);
        PasswordResetToken token = resetTokens
                .findByTokenHash(SecureTokens.sha256(rawToken))
                .filter(t -> t.isUsable(now))
                .orElseThrow(InvalidResetTokenException::new);

        AppUser user = token.getUser();
        token.markUsed(now);
        user.changePassword(passwordEncoder.encode(newPassword), now);
        user.clearLoginLock();
        refreshTokens.revokeAllForUser(user.getId()); // encerra todas as sessões abertas
    }
}
