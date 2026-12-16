package com.smart.sport.security;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class PasswordHasher {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    /** BCrypt chi dung 72 byte dau; phai tu cat vi Spring nem loi voi mat khau dai hon. */
    public String hash(String password) {
        byte[] bytes = password.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > BCRYPT_MAX_BYTES) {
            bytes = Arrays.copyOf(bytes, BCRYPT_MAX_BYTES);
        }
        return BCrypt.hashpw(bytes, BCrypt.gensalt("$2b", 10));
    }

    public boolean matches(String password, String hash) {
        return password != null && !hash.isEmpty() && encoder.matches(password, hash);
    }
}
