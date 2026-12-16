package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Nhu production chua cau hinh email: khong duoc ghi OTP ra log, gui OTP bao loi. */
@SpringBootTest(properties = {"app.log-otp=false", "BREVO_API_KEY=", "SMTP_HOST=", "EMAIL_HOST="})
class EmailFailureTest extends ApiTest {

    @Test
    void failedRegistrationEmailDoesNotStartTheCooldown() throws Exception {
        String body = "{\"email\":\"%s@test.local\",\"password\":\"secret1\"}".formatted(UUID.randomUUID());
        assertThat(call("POST", "/api/auth/register", null, body).status()).isEqualTo(503);
        assertThat(call("POST", "/api/auth/register", null, body).status()).as("khong phai 429").isEqualTo(503);
    }

    @Test
    void forgotPasswordAnswersTheSameWhenSendingFails() throws Exception {
        String known = text("select email from users where id = ?", newUser("CUSTOMER"));
        Reply existing = forgot(known);
        Reply unknown = forgot("khong-co@test.local");
        assertThat(existing.status()).isEqualTo(200);
        assertThat(existing).isEqualTo(unknown);
    }

    private Reply forgot(String email) throws Exception {
        return call("POST", "/api/auth/forgot-password", null, "{\"email\":\"" + email + "\"}");
    }
}
