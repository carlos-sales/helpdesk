package com.carlos.helpdesk.user;

import com.carlos.helpdesk.user.dto.ChangePasswordRequest;
import com.carlos.helpdesk.user.dto.UpdateUserRequest;
import com.carlos.helpdesk.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class MeController {

    private final UserService users;

    @GetMapping
    public UserResponse me() {
        return users.me();
    }

    @PutMapping
    public UserResponse update(@Valid @RequestBody UpdateUserRequest request) {
        return users.updateMe(request);
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        users.changeMyPassword(request);
        return ResponseEntity.noContent().build();
    }
}
