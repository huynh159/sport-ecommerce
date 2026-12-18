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

    /** Google da xac nhan nguoi dung la chu email. Dang ky bang mat khau thi chua. */
    @Column(name = "is_verified", nullable = false)
    private boolean verified = true;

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

    public static User withPassword(String email, String passwordHash) {
        User user = new User();
        user.email = email;
        user.password = passwordHash;
        user.verified = false;
        return user;
    }

    public static User fromGoogle(String email) {
        User user = new User();
        user.email = email;
        user.password = "";
        return user;
    }

    public boolean hasPassword() {
        return !password.isEmpty();
    }
}
