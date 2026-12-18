package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.exception.ApiException;
import com.smart.sport.service.EmbeddingService;
import com.smart.sport.service.ProductService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService products;
    private final EmbeddingService embeddings;

    public ProductController(ProductService products, EmbeddingService embeddings) {
        this.products = products;
        this.embeddings = embeddings;
    }

    @GetMapping
    Map<String, Object> list(@RequestParam(defaultValue = "") String page, @RequestParam(defaultValue = "") String size,
                             @RequestParam(defaultValue = "") String search,
                             @RequestParam(defaultValue = "") String categoryId) {
        return products.list(Params.page(page), Params.positive(size, 12), search, Params.integer(categoryId), false,
                baseUrl());
    }

    @GetMapping("/admin/all")
    Map<String, Object> listAll(@RequestParam(defaultValue = "") String page,
                                @RequestParam(defaultValue = "") String size,
                                @RequestParam(defaultValue = "") String search,
                                @RequestParam(defaultValue = "") String categoryId) {
        return products.list(Params.page(page), Params.positive(size, 500), search, Params.integer(categoryId), true,
                baseUrl());
    }

    @GetMapping("/search/ai")
    Map<String, Object> searchByAi(@RequestParam(defaultValue = "") String q,
                                   @RequestParam(defaultValue = "") String limit) {
        if (q.isBlank()) {
            throw new ApiException(400, "Vui lòng nhập nội dung cần tìm");
        }
        return products.searchByAi(q, Math.min(Params.positive(limit, 12), 50), baseUrl());
    }

    @PostMapping("/embed-all")
    Map<String, Object> embedAll() {
        return embeddings.embedAll();
    }

    @GetMapping("/embed-status")
    Map<String, Object> embedStatus() {
        return embeddings.status();
    }

    @GetMapping("/pinned")
    List<Map<String, Object>> pinned() {
        return products.pinned(baseUrl());
    }

    @GetMapping("/category/{categoryId}")
    List<Map<String, Object>> byCategory(@PathVariable Integer categoryId) {
        return products.byCategory(categoryId, baseUrl());
    }

    @GetMapping("/{id}")
    Map<String, Object> get(@PathVariable Integer id) {
        return products.get(id, baseUrl());
    }

    @GetMapping("/{id}/detail")
    Map<String, Object> detail(@PathVariable Integer id) {
        return products.detail(id, baseUrl());
    }

    @GetMapping("/{id}/recommend")
    List<Map<String, Object>> recommend(@PathVariable Integer id) {
        return products.recommend(id, baseUrl());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return products.create(new Body(body));
    }

    @PutMapping("/{id}")
    Map<String, Object> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        return products.update(id, new Body(body));
    }

    @PutMapping("/{id}/pin")
    Map<String, Object> togglePin(@PathVariable Integer id) {
        return products.togglePin(id);
    }

    @DeleteMapping("/{id}")
    Map<String, String> delete(@PathVariable Integer id) {
        return Map.of("message", products.delete(id));
    }

    private static String baseUrl() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }
}
