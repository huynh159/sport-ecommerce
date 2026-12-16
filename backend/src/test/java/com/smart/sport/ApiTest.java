package com.smart.sport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.smart.sport.security.JwtService;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Chay ca ung dung tren mot PostgreSQL that duoc nhung trong test. */
@SpringBootTest
@AutoConfigureMockMvc
abstract class ApiTest {

    private static final EmbeddedPostgres POSTGRES = startPostgres();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired JsonMapper json;

    @Autowired JwtService jwt;

    record Reply(int status, JsonNode body) {
        String error() {
            return body.path("error").asString();
        }

        int id() {
            return body.get("id").asInt();
        }

        double number(String field) {
            return body.get(field).asDouble();
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("app.database-url",
                () -> "postgresql://postgres:postgres@localhost:" + POSTGRES.getPort() + "/postgres?schema=public");
    }

    private static EmbeddedPostgres startPostgres() {
        try {
            return EmbeddedPostgres.start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    Reply call(String method, String path, Integer userId, String body) throws Exception {
        MockHttpServletRequestBuilder request = request(HttpMethod.valueOf(method), path);
        if (userId != null) {
            String role = db.queryForObject("select role from users where id = ?", String.class, userId);
            request.header("Authorization", "Bearer " + jwt.generate(userId, role));
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
        return new Reply(response.getStatus(), json.readTree(response.getContentAsByteArray()));
    }

    static <T> List<T> inParallel(int times, Callable<T> task) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(times)) {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < times; i++) {
                futures.add(pool.submit(task));
            }
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    Integer newUser(String role) {
        return insert("insert into users (email, password, role) values (?, '', ?::\"UserRole\")",
                UUID.randomUUID() + "@test.local", role);
    }

    Integer insert(String sql, Object... args) {
        return db.queryForObject(sql + " returning id", Integer.class, args);
    }

    /** San pham khong co phan loai, gia 100.000. */
    Integer newProduct(int stock) {
        Integer category = insert("insert into categories (name) values (?)", UUID.randomUUID().toString());
        return insert("insert into products (name, price, stock, category_id) values ('Ao', 100000, ?, ?)", stock,
                category);
    }

    /** Dat mot san pham khong phan loai; extra la cac truong JSON them vao, vi du ,"couponCode":"X". */
    Reply order(Integer userId, Integer product, int quantity, String extra) throws Exception {
        return call("POST", "/api/orders", userId, """
                {"address":"Hải Châu, Đà Nẵng","province":"Đà Nẵng","phone":"0900000000",
                 "directItems":[{"productId":%d,"quantity":%d}]%s}""".formatted(product, quantity, extra));
    }

    int count(String sql, Object... args) {
        return db.queryForObject(sql, Integer.class, args);
    }

    String text(String sql, Object... args) {
        return db.queryForObject(sql, String.class, args);
    }
}
