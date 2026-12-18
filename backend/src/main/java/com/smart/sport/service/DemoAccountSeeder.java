package com.smart.sport.service;

import com.smart.sport.security.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tai khoan dung thu (hien san tren trang dang nhap) de nha tuyen dung vao xem web.
 * Chay moi lan khoi dong va dat lai mat khau, quyen, trang thai: ai doi mat khau hay khoa thi khoi dong lai la dung lai.
 * Email va mat khau phai trung voi DEMO_ACCOUNTS trong frontend/src/pages/Login.jsx.
 */
@Component
@Order(0)
@ConditionalOnProperty("app.seed-demo-data")
public class DemoAccountSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoAccountSeeder.class);

    static final String PASSWORD = "Demo@123";

    private static final String[][] ACCOUNTS = {
        // email, quyen, dia chi, so dien thoai
        {"khachhang@example.com", "CUSTOMER", "Số 10, Nguyễn Văn Linh, Hải Châu, Đà Nẵng", "0900000990"},
        {"admin@example.com", "ADMIN", "Số 54, Nguyễn Lương Bằng, Đà Nẵng", "0900000991"},
    };

    private final JdbcTemplate db;
    private final PasswordHasher hasher;

    public DemoAccountSeeder(JdbcTemplate db, PasswordHasher hasher) {
        this.db = db;
        this.hasher = hasher;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String hash = hasher.hash(PASSWORD);
        for (String[] a : ACCOUNTS) {
            db.update("""
                    INSERT INTO users (email, password, role, status, is_verified, address, phone, created_at)
                    VALUES (?, ?, ?::"UserRole", 'ACTIVE', true, ?, ?, now() AT TIME ZONE 'utc')
                    ON CONFLICT (email) DO UPDATE
                    SET password = excluded.password, role = excluded.role, status = 'ACTIVE', is_verified = true""",
                    a[0], hash, a[1], a[2], a[3]);
        }
        log.info("Da chuan bi {} tai khoan dung thu", ACCOUNTS.length);
    }
}
