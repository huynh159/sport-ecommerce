package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AuthApiTest extends ApiTest {

    String email;

    @BeforeEach
    void newEmail() {
        email = UUID.randomUUID() + "@test.local";
    }

    @Test
    void registerVerifyLoginAndReadProfile() throws Exception {
        register("secret1").andExpect(status().isCreated()).andExpect(jsonPath("$.userId").isNumber());
        register("secret1").andExpect(status().isTooManyRequests());
        login("secret1").andExpect(status().isForbidden());

        send(post("/api/auth/verify-otp"), "{'email':'%s','otp':'000000'}").andExpect(status().isBadRequest());
        verify().andExpect(status().isOk());
        register("secret1").andExpect(status().isConflict());
        login("wrong").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Email hoặc mật khẩu không chính xác"));

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token("secret1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.isVerified").value(true));
    }

    @Test
    void otpExpiryIsStoredInUtcAndExpiredOtpIsRejected() throws Exception {
        register("secret1");
        Double minutes = db.queryForObject("select extract(epoch from otp_expiry - (now() at time zone 'UTC')) / 60 "
                + "from users where email = ?", Double.class, email);
        assertThat(minutes).isBetween(9.0, 10.1);

        db.update("update users set otp_expiry = (now() at time zone 'UTC') - interval '1 second' where email = ?",
                email);
        verify().andExpect(status().isBadRequest());
    }

    @Test
    void resetAndChangePassword() throws Exception {
        register("secret1");
        verify();
        allowNewOtp();
        send(post("/api/auth/forgot-password"), "{'email':'%s'}").andExpect(status().isOk());
        send(post("/api/auth/reset-password"), "{'email':'%s','otp':'" + otp() + "','newPassword':'secret2'}")
                .andExpect(status().isOk());
        login("secret1").andExpect(status().isUnauthorized());

        String bearer = "Bearer " + token("secret2");
        send(put("/api/auth/change-password").header("Authorization", bearer),
                "{'currentPassword':'secret2','newPassword':'abc'}").andExpect(status().isBadRequest());
        send(put("/api/auth/change-password").header("Authorization", bearer),
                "{'currentPassword':'secret2','newPassword':'secret3'}").andExpect(status().isOk());
        login("secret3").andExpect(status().isOk());
    }

    @Test
    void otpIsLockedAfterFiveWrongGuessesAndCanBeRequestedAgain() throws Exception {
        register("secret1");
        for (int i = 0; i < 5; i++) {
            send(post("/api/auth/verify-otp"), "{'email':'%s','otp':'000000'}").andExpect(status().isBadRequest());
        }
        verify().andExpect(status().isBadRequest());

        allowNewOtp();
        register("secret2").andExpect(status().isCreated()); // chua xac minh thi duoc dang ky lai
        verify().andExpect(status().isOk());
        login("secret1").andExpect(status().isUnauthorized());
        login("secret2").andExpect(status().isOk());
    }

    @Test
    void forgotPasswordDoesNotRevealWhichEmailsExist() throws Exception {
        String unknown = send(post("/api/auth/forgot-password"), "{'email':'%s'}").andReturn().getResponse()
                .getContentAsString();
        register("secret1");
        assertThat(send(post("/api/auth/forgot-password"), "{'email':'%s'}").andReturn().getResponse()
                .getContentAsString()).isEqualTo(unknown);
    }

    @Test
    void rejectsMissingInvalidAndLockedSessions() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Chưa đăng nhập"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer x")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Token không hợp lệ hoặc đã hết hạn"));

        register("secret1");
        verify();
        String bearer = "Bearer " + token("secret1");
        db.update("update users set status = 'LOCKED' where email = ?", email);
        mvc.perform(get("/api/auth/me").header("Authorization", bearer)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Tài khoản của bạn đã bị khóa bởi Admin"));
        login("secret1").andExpect(status().isUnauthorized());
    }

    @Test
    void demotedUserLosesAccessEvenWithAnOldToken() throws Exception {
        Integer staff = newUser("STAFF");
        String bearer = "Bearer " + jwt.generate(staff, "STAFF");
        mvc.perform(get("/api/admin/orders").header("Authorization", bearer)).andExpect(status().isOk());
        db.update("update users set role = 'CUSTOMER' where id = ?", staff);
        mvc.perform(get("/api/admin/orders").header("Authorization", bearer)).andExpect(status().isForbidden());
    }

    private ResultActions register(String password) throws Exception {
        return send(post("/api/auth/register"), "{'email':'%s','password':'" + password + "'}");
    }

    private ResultActions login(String password) throws Exception {
        return send(post("/api/auth/login"), "{'email':'%s','password':'" + password + "'}");
    }

    private ResultActions verify() throws Exception {
        return send(post("/api/auth/verify-otp"), "{'email':'%s','otp':'" + otp() + "'}");
    }

    private String token(String password) throws Exception {
        return json.readTree(login(password).andReturn().getResponse().getContentAsString()).get("token").asString();
    }

    private void allowNewOtp() {
        db.update("update users set otp_sent_at = otp_sent_at - interval '2 minutes' where email = ?", email);
    }

    private String otp() {
        return db.queryForObject("select otp_code from users where email = ?", String.class, email);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON)
                .content(body.replace("%s", email).replace('\'', '"')));
    }
}
