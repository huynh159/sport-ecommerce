package com.smart.sport.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "users")
@Getter
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true)
    private String email;

    /** Chuoi rong voi tai khoan tao qua Google. */
    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "\"UserRole\"")
    private UserRole role = UserRole.CUSTOMER;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "\"UserStatus\"")
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "is_verified", nullable = false)
    private boolean verified = true;

    @Column(name = "otp_code")
    private String otpCode;

    @Column(name = "otp_expiry")
    private Instant otpExpiry;

    /** So lan nhap sai OTP hien tai. */
    @Column(name = "otp_attempts", nullable = false)
    private int otpAttempts;

    @Column(name = "otp_sent_at")
    private Instant otpSentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    private String address;
    private String phone;

    @Column(name = "accumulated_points", nullable = false)
    private int accumulatedPoints;

    @Column(name = "staff_code")
    private String staffCode;

    private String position;
    private String department;

    protected User() {
    }

    public static User pendingVerification(String email, String passwordHash, String otp, Instant otpExpiry) {
        User user = new User();
        user.email = email;
        user.password = passwordHash;
        user.verified = false;
        user.otpCode = otp;
        user.otpExpiry = otpExpiry;
        user.otpSentAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        return user;
    }

    public static User fromGoogle(String email) {
        User user = new User();
        user.email = email;
        user.password = "";
        return user;
    }

    public boolean hasValidOtp(String otp, Instant now) {
        return otp != null && otp.equals(otpCode) && otpExpiry != null && !otpExpiry.isBefore(now);
    }

    public boolean hasPassword() {
        return !password.isEmpty();
    }
}
