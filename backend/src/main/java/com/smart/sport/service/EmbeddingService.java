package com.smart.sport.service;

import com.smart.sport.dto.Views;
import com.smart.sport.entity.Category;
import com.smart.sport.entity.Product;
import com.smart.sport.exception.ApiException;
import com.smart.sport.integration.GeminiEmbeddingClient;
import com.smart.sport.repository.CategoryRepository;
import com.smart.sport.repository.ProductRepository;
import com.smart.sport.repository.ProductVectorRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);
    private static final long DELAY_BETWEEN_CALLS_MS = 200; // gioi han cua goi Gemini mien phi

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final ProductVectorRepository vectors;
    private final GeminiEmbeddingClient gemini;
    private final JsonMapper json;

    public EmbeddingService(ProductRepository products, CategoryRepository categories, ProductVectorRepository vectors,
                            GeminiEmbeddingClient gemini, JsonMapper json) {
        this.products = products;
        this.categories = categories;
        this.vectors = vectors;
        this.gemini = gemini;
        this.json = json;
    }

    /** Chay nen sau khi tao/sua san pham de admin khong phai cho Gemini. */
    @Async
    public void embedInBackground(Integer productId) {
        if (!gemini.isConfigured()) {
            return;
        }
        try {
            products.findById(productId).ifPresent(this::embed);
        } catch (RuntimeException e) {
            log.warn("Khong tao duoc vector cho san pham #{}: {}", productId, e.getMessage());
        }
    }

    public Map<String, Object> embedAll() {
        List<Product> active = products.findByStatusOrderById("ACTIVE");
        int success = 0;
        List<String> errors = new ArrayList<>();
        for (Product product : active) {
            try {
                embed(product);
                success++;
                Thread.sleep(DELAY_BETWEEN_CALLS_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ApiException(500, "Đồng bộ dữ liệu tìm kiếm AI bị gián đoạn");
            } catch (RuntimeException e) {
                errors.add("Product #%d (%s): %s".formatted(product.getId(), product.getName(), e.getMessage()));
            }
        }
        Map<String, Object> result = Views.map(
                "message", "Đã tạo vector cho %d/%d sản phẩm".formatted(success, active.size()),
                "success", success, "failed", errors.size(), "total", active.size());
        if (!errors.isEmpty()) {
            result.put("errors", errors);
        }
        return result;
    }

    public Map<String, Object> status() {
        long active = products.countByStatus("ACTIVE");
        long embedded = vectors.countActive();
        return Views.map("totalActive", active, "totalEmbedded", embedded,
                "percentage", active > 0 ? Math.round(embedded * 100.0 / active) : 0);
    }

    private void embed(Product product) {
        String categoryName = categories.findById(product.getCategoryId()).map(Category::getName).orElse(null);
        vectors.save(product.getId(), gemini.embed(describe(product, categoryName)));
    }

    private String describe(Product p, String categoryName) {
        List<String> parts = new ArrayList<>();
        parts.add("Sản phẩm: " + p.getName());
        addPart(parts, "Thương hiệu: ", p.getBrand());
        addPart(parts, "Danh mục: ", categoryName);
        addPart(parts, "Màu sắc: ", String.join(", ", variationValues(p, "color")));
        addPart(parts, "Kích thước: ", String.join(", ", variationValues(p, "size")));
        addPart(parts, "Mô tả: ", p.getDescription());
        return String.join(". ", parts).trim();
    }

    private static void addPart(List<String> parts, String label, String value) {
        if (value != null && !value.isEmpty()) {
            parts.add(label + value);
        }
    }

    private Set<String> variationValues(Product p, String field) {
        Set<String> values = new LinkedHashSet<>();
        if (p.getVariations() == null) {
            return values;
        }
        try {
            for (JsonNode variation : json.readTree(p.getVariations())) {
                String value = variation.path(field).asString("");
                if (!value.isEmpty()) {
                    values.add(value);
                }
            }
        } catch (JacksonException e) {
            log.debug("variations cua san pham #{} khong phai JSON", p.getId());
        }
        return values;
    }
}
