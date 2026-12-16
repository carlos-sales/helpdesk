package com.carlos.helpdesk.auth;

import com.carlos.helpdesk.shared.exception.InvalidRefreshTokenException;
import com.carlos.helpdesk.shared.security.JwtProperties;
import com.carlos.helpdesk.user.AppUser;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final JwtProperties props;
    private final Clock clock;

    // Cria um refresh token novo e devolve o valor PURO (só o hash vai para o banco)
    @Transactional
    public String issue(AppUser user, UUID familyId, String ip, String userAgent) {
        String rawToken = newRawToken();
        Instant expiresAt = Instant.now(clock).plus(props.refreshTokenTtl());
        repository.save(new RefreshToken(user, sha256(rawToken), familyId, expiresAt, ip, truncate(userAgent)));
        return rawToken;
    }

    // Troca um refresh token válido por um novo, da mesma família
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String rawToken, String ip, String userAgent) {
        Instant now = Instant.now(clock);
        RefreshToken current =
                repository.findByTokenHash(sha256(rawToken)).orElseThrow(InvalidRefreshTokenException::new);

        if (current.isRevoked()) {
            // Token já usado sendo usado de novo: alguém tem uma cópia. Encerra a família inteira.
            repository.revokeFamily(current.getFamilyId(), now);
            log.warn("Reuso de refresh token revogado. Família {} encerrada.", current.getFamilyId());
            throw new InvalidRefreshTokenException();
        }
        if (current.isExpired(now)) {
            throw new InvalidRefreshTokenException();
        }

        String newRawToken = newRawToken();
        RefreshToken next = repository.save(new RefreshToken(
                current.getUser(),
                sha256(newRawToken),
                current.getFamilyId(),
                now.plus(props.refreshTokenTtl()),
                ip,
                truncate(userAgent)));
        current.revoke(now, next.getId());
        return new Rotation(current.getUser(), newRawToken);
    }

    @Transactional
    public void revoke(String rawToken) {
        repository
                .findByTokenHash(sha256(rawToken))
                .filter(token -> !token.isRevoked())
                .ifPresent(token -> token.revoke(Instant.now(clock), null));
    }

    @Transactional
    public void revokeAllForUser(UUID userId) {
        repository.revokeAllByUserId(userId, Instant.now(clock));
    }

    private static String newRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível na JVM", e);
        }
    }

    private static String truncate(String value) {
        return value == null || value.length() <= 255 ? value : value.substring(0, 255);
    }

    public record Rotation(AppUser user, String rawToken) {}
}
