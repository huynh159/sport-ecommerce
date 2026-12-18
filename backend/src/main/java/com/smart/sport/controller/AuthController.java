package com.smart.sport.controller;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.smart.sport.entity.User;
import com.smart.sport.security.AuthUser;
import com.smart.sport.service.AuthService.LoginResult;
import com.smart.sport.service.AuthService;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    record Credentials(String email, String password) {
    }

    record GoogleRequest(String idToken) {
    }

    record ChangePasswordRequest(String currentPassword, String newPassword) {
    }

    record MessageResponse(String message) {
    }

    record MeResponse(Integer id, String email, String role, String status,
                      @JsonProperty("isVerified") boolean isVerified, Instant createdAt) {
    }

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    LoginResult register(@RequestBody Credentials body) {
        return auth.register(body.email(), body.password());
    }

    @PostMapping("/login")
    LoginResult login(@RequestBody Credentials body) {
        return auth.login(body.email(), body.password());
    }

    @PostMapping("/google-login")
    LoginResult googleLogin(@RequestBody GoogleRequest body) {
        return auth.googleLogin(body.idToken());
    }

    @PutMapping("/change-password")
    MessageResponse changePassword(@AuthenticationPrincipal AuthUser me, @RequestBody ChangePasswordRequest body) {
        auth.changePassword(me.userId(), body.currentPassword(), body.newPassword());
        return new MessageResponse("Đổi mật khẩu thành công");
    }

    @GetMapping("/me")
    MeResponse me(@AuthenticationPrincipal AuthUser me) {
        User user = auth.getUser(me.userId());
        return new MeResponse(user.getId(), user.getEmail(), user.getRole().name(), user.getStatus().name(),
                user.isVerified(), user.getCreatedAt());
    }
}
