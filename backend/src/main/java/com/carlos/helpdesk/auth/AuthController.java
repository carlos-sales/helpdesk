package com.carlos.helpdesk.auth;

import com.carlos.helpdesk.auth.dto.LoginRequest;
import com.carlos.helpdesk.auth.dto.LoginResponse;
import com.carlos.helpdesk.shared.security.JwtProperties;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final JwtProperties jwtProperties;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        TokenService.AccessToken token = authService.login(request.email(), request.password());
        return new LoginResponse(
                token.value(), "Bearer", jwtProperties.accessTokenTtl().toSeconds());
    }
}
