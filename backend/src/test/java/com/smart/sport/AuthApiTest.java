package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.smart.sport.security.GoogleTokenVerifier;
import com.smart.sport.security.PasswordHasher;
import com.smart.sport.service.DemoAccountSeeder;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AuthApiTest extends ApiTest {

    @MockitoBean GoogleTokenVerifier google;
    @Autowired PasswordHasher hasher;

    String email;

    @BeforeEach
    void newEmail() {
        email = UUID.randomUUID() + "@test.local";
    }

    @Test
    void registerLogsInRightAwayWithoutEmailVerification() throws Exception {
        register("abc").andExpect(status().isBadRequest());
        String token = register("secret1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andReturn().getResponse().getContentAsString();
        register("secret1").andExpect(status().isConflict());
        login("wrong").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Email hoặc mật khẩu không chính xác"));

        String bearer = "Bearer " + json.readTree(token).get("token").asString();
        mvc.perform(get("/api/auth/me").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.isVerified").value(false));
    }

    @Test
    void googleOwnerRemovesThePasswordSomeoneElseRegisteredWith() throws Exception {
        register("secret1");
        when(google.verifyAndGetEmail("id-token")).thenReturn(email);
        send(post("/api/auth/google-login"), "{'idToken':'id-token'}").andExpect(status().isOk());
        login("secret1").andExpect(status().isUnauthorized());
        assertThat(db.queryForObject("select is_verified from users where email = ?", Boolean.class, email)).isTrue();
    }

    @Test
    void changePassword() throws Exception {
        register("secret1");
        String bearer = "Bearer " + token("secret1");
        send(put("/api/auth/change-password").header("Authorization", bearer),
                "{'currentPassword':'wrong1','newPassword':'secret2'}").andExpect(status().isBadRequest());
        send(put("/api/auth/change-password").header("Authorization", bearer),
                "{'currentPassword':'secret1','newPassword':'abc'}").andExpect(status().isBadRequest());
        send(put("/api/auth/change-password").header("Authorization", bearer),
                "{'currentPassword':'secret1','newPassword':'secret2'}").andExpect(status().isOk());
        login("secret2").andExpect(status().isOk());
    }

    @Test
    void rejectsMissingInvalidAndLockedSessions() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Chưa đăng nhập"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer x")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Token không hợp lệ hoặc đã hết hạn"));

        register("secret1");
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

    @Test
    void demoAccountsAlwaysLogInWithTheSharedPassword() throws Exception {
        DemoAccountSeeder seeder = new DemoAccountSeeder(db, hasher);
        try {
            seeder.run(null);
            email = "admin@example.com";
            db.update("update users set status = 'LOCKED', password = '', role = 'CUSTOMER' where email = ?", email);
            seeder.run(null); // khoi dong lai thi tra ve nhu cu
            login("Demo@123").andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
            email = "khachhang@example.com";
            login("Demo@123").andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CUSTOMER"));
        } finally {
            db.update("delete from users where email in ('admin@example.com', 'khachhang@example.com')");
        }
    }

    private ResultActions register(String password) throws Exception {
        return send(post("/api/auth/register"), "{'email':'%s','password':'" + password + "'}");
    }

    private ResultActions login(String password) throws Exception {
        return send(post("/api/auth/login"), "{'email':'%s','password':'" + password + "'}");
    }

    private String token(String password) throws Exception {
        return json.readTree(login(password).andReturn().getResponse().getContentAsString()).get("token").asString();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON)
                .content(body.replace("%s", email).replace('\'', '"')));
    }
}
