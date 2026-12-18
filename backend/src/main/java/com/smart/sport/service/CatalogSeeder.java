package com.smart.sport.service;

import com.smart.sport.entity.Category;
import com.smart.sport.entity.Product;
import com.smart.sport.entity.ProductImage;
import com.smart.sport.repository.CategoryRepository;
import com.smart.sport.repository.ProductImageRepository;
import com.smart.sport.repository.ProductRepository;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Nap san pham mau (seed/catalog.json) khi database chua co san pham nao, de web moi deploy khong bi trong.
 * Anh nam trong frontend/public/catalog nen duong dan duoc ghep voi dia chi frontend.
 */
@Component
@Order(1)
@ConditionalOnProperty("app.seed-catalog")
public class CatalogSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CatalogSeeder.class);

    private final ProductRepository products;
    private final ProductImageRepository images;
    private final CategoryRepository categories;
    private final JsonMapper json;
    private final Resource catalog;
    private final String frontendUrl;

    public CatalogSeeder(ProductRepository products, ProductImageRepository images, CategoryRepository categories,
                         JsonMapper json, @Value("classpath:seed/catalog.json") Resource catalog,
                         @Value("${app.frontend-url}") String frontendUrl) {
        this.products = products;
        this.images = images;
        this.categories = categories;
        this.json = json;
        this.catalog = catalog;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        if (products.count() > 0) {
            return;
        }
        JsonNode data;
        try (InputStream in = catalog.getInputStream()) {
            data = json.readTree(in);
        }
        Map<String, Integer> categoryIds = saveCategories(data.get("categories"));

        // Web hien san pham moi nhat truoc, nen luu nguoc de giu dung thu tu trong file
        List<JsonNode> items = new ArrayList<>();
        data.get("products").forEach(items::add);
        for (JsonNode item : items.reversed()) {
            save(item, categoryIds);
        }
        log.info("Da nap {} san pham mau", items.size());
    }

    private Map<String, Integer> saveCategories(JsonNode nodes) {
        Map<String, Integer> ids = new HashMap<>();
        categories.findAll().forEach(c -> ids.put(c.getName(), c.getId()));
        List<JsonNode> items = new ArrayList<>();
        nodes.forEach(items::add);
        for (JsonNode node : items.reversed()) {
            String name = node.get("name").asString();
            ids.computeIfAbsent(name, key -> {
                Category category = new Category();
                category.setName(key);
                category.setDescription(node.get("description").asString());
                return categories.save(category).getId();
            });
        }
        return ids;
    }

    private void save(JsonNode item, Map<String, Integer> categoryIds) {
        String categoryName = item.get("category").asString();
        JsonNode variations = item.get("variations");
        int stock = 0;
        for (JsonNode variation : variations) {
            stock += variation.get("stock").asInt();
        }

        Product product = new Product();
        product.setSku(item.get("sku").asString());
        product.setName(item.get("name").asString());
        product.setBrand(item.get("brand").asString());
        product.setCategoryId(categoryIds.get(categoryName));
        product.setPrice(item.get("price").asDouble());
        product.setSalePrice(item.hasNonNull("salePrice") ? item.get("salePrice").asDouble() : null);
        product.setPinned(item.get("pinned").asBoolean());
        product.setDescription(item.get("description").asString());
        product.setVariations(json.writeValueAsString(variations));
        product.setStock(stock);
        product.setSearchText(SearchText.of(product, categoryName));

        JsonNode urls = item.get("images");
        product.setImageUrl(frontendUrl + urls.get(0).asString());
        products.save(product);
        for (int i = 1; i < urls.size(); i++) { // anh dau la anh chinh, trang chi tiet da tu hien
            ProductImage image = new ProductImage();
            image.setProductId(product.getId());
            image.setImageUrl(frontendUrl + urls.get(i).asString());
            images.save(image);
        }
    }
}
