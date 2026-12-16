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

    record OtpRequest(String email, String otp) {
    }

    record GoogleRequest(String idToken) {
    }

    record EmailRequest(String email) {
    }

    record ResetRequest(String email, String otp, String newPassword) {
    }

    record ChangePasswordRequest(String currentPassword, String newPassword) {
    }

    record MessageResponse(String message) {
    }

    record RegisterResponse(String message, Integer userId) {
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
    RegisterResponse register(@RequestBody Credentials body) {
        Integer userId = auth.register(body.email(), body.password());
        return new RegisterResponse("Đăng ký thành công. Kiểm tra email để xác minh OTP.", userId);
    }

    @PostMapping("/verify-otp")
    MessageResponse verifyOtp(@RequestBody OtpRequest body) {
        auth.verifyOtp(body.email(), body.otp());
        return new MessageResponse("Xác minh OTP thành công");
    }

    @PostMapping("/login")
    LoginResult login(@RequestBody Credentials body) {
        return auth.login(body.email(), body.password());
    }

    @PostMapping("/google-login")
    LoginResult googleLogin(@RequestBody GoogleRequest body) {
        return auth.googleLogin(body.idToken());
    }

    @PostMapping("/forgot-password")
    MessageResponse forgotPassword(@RequestBody EmailRequest body) {
        return new MessageResponse(auth.forgotPassword(body.email()));
    }

    @PostMapping("/reset-password")
    MessageResponse resetPassword(@RequestBody ResetRequest body) {
        auth.resetPassword(body.email(), body.otp(), body.newPassword());
        return new MessageResponse("Đổi mật khẩu thành công");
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
