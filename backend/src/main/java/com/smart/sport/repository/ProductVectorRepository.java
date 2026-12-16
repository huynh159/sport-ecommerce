package com.smart.sport.repository;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Vector tim kiem AI cua san pham, luu dang mang JSON trong cot vector_data. */
@Repository
public class ProductVectorRepository {

    private static final Logger log = LoggerFactory.getLogger(ProductVectorRepository.class);

    private final JdbcClient db;
    private final JsonMapper json;

    public ProductVectorRepository(JdbcClient db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    public record StoredVector(Integer productId, float[] values) {
    }

    public record Scored(Integer productId, double similarity) {
    }

    public Optional<float[]> find(Integer productId) {
        return db.sql("select vector_data from products where id = :id and vector_data is not null")
                .param("id", productId)
                .query((row, n) -> parse(productId, row.getString(1)))
                .optional()
                .map(StoredVector::values);
    }

    public List<StoredVector> findActive() {
        return db.sql("select id, vector_data from products where status = 'ACTIVE' and vector_data is not null")
                .query((row, n) -> parse(row.getInt(1), row.getString(2)))
                .list().stream()
                .filter(Objects::nonNull)
                .toList();
    }

    public long countActive() {
        return db.sql("select count(*) from products where status = 'ACTIVE' and vector_data is not null")
                .query(Long.class).single();
    }

    public void save(Integer productId, float[] vector) {
        db.sql("update products set vector_data = :vector where id = :id")
                .param("vector", json.writeValueAsString(vector))
                .param("id", productId)
                .update();
    }

    private StoredVector parse(Integer productId, String value) {
        try {
            return new StoredVector(productId, json.readValue(value, float[].class));
        } catch (JacksonException e) {
            log.warn("vector_data cua san pham #{} bi hong", productId);
            return null;
        }
    }

    public static double cosineSimilarity(float[] a, float[] b) {
        if (a.length != b.length || a.length == 0) {
            return 0;
        }
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        return normA == 0 || normB == 0 ? 0 : dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
