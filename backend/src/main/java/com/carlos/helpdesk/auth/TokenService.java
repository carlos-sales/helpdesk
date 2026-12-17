package com.carlos.helpdesk.auth;

import com.carlos.helpdesk.shared.security.JwtProperties;
import com.carlos.helpdesk.user.AppUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwtEncoder encoder;
    private final JwtProperties props;
    private final Clock clock;

    public AccessToken issueAccessToken(AppUser user, List<String> permissions) {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(props.accessTokenTtl());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer()) // iss: quem emitiu
                .issuedAt(now) // iat: quando
                .expiresAt(expiresAt) // exp: até quando vale
                .subject(user.getId().toString()) // sub: o usuário
                .claim("org", user.getOrganization().getId().toString()) // a organização (ADR-0001)
                .claim("perms", permissions) // as permissões efetivas
                .build();

        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(value, expiresAt);
    }

    public record AccessToken(String value, Instant expiresAt) {}
}
