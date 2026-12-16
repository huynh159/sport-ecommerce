package com.smart.sport.service;

import com.smart.sport.entity.User;
import com.smart.sport.entity.UserStatus;
import com.smart.sport.exception.ApiException;
import com.smart.sport.integration.EmailService.OtpPurpose;
import com.smart.sport.integration.EmailService;
import com.smart.sport.repository.UserRepository;
import com.smart.sport.security.GoogleTokenVerifier;
import com.smart.sport.security.JwtService;
import com.smart.sport.security.PasswordHasher;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration OTP_TTL = Duration.ofMinutes(10);
    private static final Duration OTP_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final String BAD_CREDENTIALS = "Email hoặc mật khẩu không chính xác";
    private static final String BAD_OTP = "OTP không hợp lệ hoặc đã hết hạn";

    private final SecureRandom random = new SecureRandom();
    private final UserRepository users;
    private final PasswordHasher hasher;
    private final JwtService jwt;
    private final EmailService email;
    private final GoogleTokenVerifier google;

    public AuthService(UserRepository users, PasswordHasher hasher, JwtService jwt, EmailService email,
                       GoogleTokenVerifier google) {
        this.users = users;
        this.hasher = hasher;
        this.jwt = jwt;
        this.email = email;
        this.google = google;
    }

    public record LoginResult(String token, String role, Integer userId, String email) {
    }

    public Integer register(String address, String password) {
        if (isEmpty(address) || isEmpty(password)) {
            throw new ApiException(400, "Vui lòng nhập email và mật khẩu");
        }
        User existing = users.findByEmail(address).orElse(null);
        if (existing != null && (existing.isVerified() || existing.getStatus() != UserStatus.ACTIVE)) {
            throw new ApiException(409, "Email đã được sử dụng");
        }
        if (existing != null && sentRecently(existing)) {
            throw new ApiException(429, "Vui lòng đợi 60 giây rồi yêu cầu mã OTP mới");
        }
        String otp = newOtp();
        if (existing != null) {
            // Lan dang ky truoc chua xac minh (mat email, OTP het han...): cho lam lai tu dau
            users.restartRegistration(existing.getId(), hasher.hash(password), otp, otpExpiry(), now());
            sendRegisterOtp(existing.getId(), address, otp);
            return existing.getId();
        }
        User user = users.save(User.pendingVerification(address, hasher.hash(password), otp, otpExpiry()));
        sendRegisterOtp(user.getId(), address, otp);
        return user.getId();
    }

    public void verifyOtp(String address, String otp) {
        users.markVerified(findByValidOtp(address, otp).getId());
    }

    public LoginResult login(String address, String password) {
        User user = users.findByEmail(address)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(401, BAD_CREDENTIALS));
        if (!user.isVerified()) {
            throw new ApiException(403, "Tài khoản chưa xác minh OTP");
        }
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
        }
        return issueToken(user);
    }

    public String forgotPassword(String address) {
        User user = users.findByEmail(address).orElse(null);
        // Luon tra loi giong nhau de khong lo email nao da co tai khoan
        if (user != null && !sentRecently(user)) {
            String otp = newOtp();
            users.updateOtp(user.getId(), otp, otpExpiry(), now());
            trySendOtp(user.getId(), address, otp, OtpPurpose.RESET_PASSWORD);
        }
        return "Nếu email tồn tại, OTP đã được gửi";
    }

    public void resetPassword(String address, String otp, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new ApiException(400, "Mật khẩu mới phải có ít nhất 6 ký tự");
        }
        User user = findByValidOtp(address, otp);
        users.resetPassword(user.getId(), hasher.hash(newPassword));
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

    private User findByValidOtp(String address, String otp) {
        User user = users.findByEmail(address).filter(u -> u.getOtpCode() != null)
                .orElseThrow(() -> new ApiException(400, BAD_OTP));
        // Dem truoc khi so sanh de gui nhieu request song song cung khong do them duoc
        if (users.countOtpAttempt(user.getId(), MAX_OTP_ATTEMPTS) == 0) {
            throw new ApiException(400, "Nhập sai OTP quá nhiều lần, vui lòng yêu cầu mã mới");
        }
        if (!user.hasValidOtp(otp, Instant.now())) {
            throw new ApiException(400, BAD_OTP);
        }
        return user;
    }

    private void sendRegisterOtp(Integer userId, String address, String otp) {
        if (!trySendOtp(userId, address, otp, OtpPurpose.REGISTER)) {
            throw new ApiException(503, "Không gửi được email OTP, vui lòng thử lại sau");
        }
    }

    /** Gui loi thi bo thoi gian cho 60 giay de khach yeu cau lai duoc ngay. */
    private boolean trySendOtp(Integer userId, String address, String otp, OtpPurpose purpose) {
        try {
            email.sendOtp(address, otp, purpose);
            return true;
        } catch (RuntimeException e) {
            log.error("Khong gui duoc email OTP cho user #{}", userId, e);
            users.clearOtpCooldown(userId, otp);
            return false;
        }
    }

    private static boolean sentRecently(User user) {
        return user.getOtpSentAt() != null && user.getOtpSentAt().plus(OTP_COOLDOWN).isAfter(Instant.now());
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private LoginResult issueToken(User user) {
        String role = user.getRole().name();
        return new LoginResult(jwt.generate(user.getId(), role), role, user.getId(), user.getEmail());
    }

    private String newOtp() {
        return String.valueOf(random.nextInt(100_000, 1_000_000));
    }

    private static Instant otpExpiry() {
        return Instant.now().plus(OTP_TTL).truncatedTo(ChronoUnit.MILLIS);
    }

    private static boolean isEmpty(String value) {
        return value == null || value.isEmpty();
    }
}
