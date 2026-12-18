package com.smart.sport.service;

import com.smart.sport.entity.User;
import com.smart.sport.entity.UserStatus;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.UserRepository;
import com.smart.sport.security.GoogleTokenVerifier;
import com.smart.sport.security.JwtService;
import com.smart.sport.security.PasswordHasher;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final String BAD_CREDENTIALS = "Email hoặc mật khẩu không chính xác";

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final JwtService jwt;
    private final GoogleTokenVerifier google;

    public AuthService(UserRepository users, PasswordHasher hasher, JwtService jwt, GoogleTokenVerifier google) {
        this.users = users;
        this.hasher = hasher;
        this.jwt = jwt;
        this.google = google;
    }

    public record LoginResult(String token, String role, Integer userId, String email) {
    }

    /** Khong xac minh email: dang ky xong la dang nhap luon. */
    public LoginResult register(String address, String password) {
        if (isEmpty(address) || isEmpty(password)) {
            throw new ApiException(400, "Vui lòng nhập email và mật khẩu");
        }
        if (password.length() < 6) {
            throw new ApiException(400, "Mật khẩu phải có ít nhất 6 ký tự");
        }
        if (users.findByEmail(address).isPresent()) {
            throw new ApiException(409, "Email đã được sử dụng");
        }
        return issueToken(users.save(User.withPassword(address, hasher.hash(password))));
    }

    public LoginResult login(String address, String password) {
        User user = users.findByEmail(address)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(401, BAD_CREDENTIALS));
        if (!hasher.matches(password, user.getPassword())) {
            throw new ApiException(401, BAD_CREDENTIALS);
        }
        return issueToken(user);
    }

    public LoginResult googleLogin(String idToken) {
        String address = google.verifyAndGetEmail(idToken);
        if (isEmpty(address)) {
            throw new ApiException(400, "Token Google không hợp lệ");
        }
        User user = users.findByEmail(address).orElse(null);
        if (user != null && user.getStatus() == UserStatus.LOCKED) {
            throw new ApiException(401, "Tài khoản của bạn đã bị khóa bởi Admin");
        }
        if (user == null) {
            user = users.save(User.fromGoogle(address));
        } else if (!user.isVerified()) {
            // Ai cung dang ky duoc bang email cua nguoi khac. Google xac nhan day la chu email,
            // nen bo mat khau nguoi dang ky dat de ho khong dung chung tai khoan nua.
            users.claimByEmailOwner(user.getId());
        }
        return issueToken(user);
    }

    public void changePassword(Integer userId, String currentPassword, String newPassword) {
        if (isEmpty(currentPassword) || isEmpty(newPassword)) {
            throw new ApiException(400, "Vui lòng nhập đầy đủ mật khẩu hiện tại và mật khẩu mới");
        }
        if (newPassword.length() < 6) {
            throw new ApiException(400, "Mật khẩu mới phải có ít nhất 6 ký tự");
        }
        User user = getUser(userId);
        if (!user.hasPassword()) {
            throw new ApiException(400, "Tài khoản này đăng nhập bằng Google, chưa có mật khẩu cũ để đổi");
        }
        if (!hasher.matches(currentPassword, user.getPassword())) {
            throw new ApiException(400, "Mật khẩu hiện tại không chính xác");
        }
        users.updatePassword(userId, hasher.hash(newPassword));
    }

    public User getUser(Integer userId) {
        return users.findById(userId).orElseThrow(() -> new ApiException(404, "Không tìm thấy tài khoản"));
    }

    private LoginResult issueToken(User user) {
        String role = user.getRole().name();
        return new LoginResult(jwt.generate(user.getId(), role), role, user.getId(), user.getEmail());
    }

    private static boolean isEmpty(String value) {
        return value == null || value.isEmpty();
    }
}
