package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.service.CategoryService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categories;

    public CategoryController(CategoryService categories) {
        this.categories = categories;
    }

    @GetMapping
    List<Map<String, Object>> list() {
        return categories.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return categories.create(new Body(body));
    }

    @PutMapping("/{id}")
    Map<String, Object> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        return categories.update(id, new Body(body));
    }

    @DeleteMapping("/{id}")
    Map<String, String> delete(@PathVariable Integer id) {
        categories.delete(id);
        return Map.of("message", "Đã xóa danh mục thành công");
    }
}
