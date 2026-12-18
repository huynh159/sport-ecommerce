package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.service.FlashSaleService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class FlashSaleController {

    private final FlashSaleService flashSales;

    public FlashSaleController(FlashSaleService flashSales) {
        this.flashSales = flashSales;
    }

    @GetMapping("/api/flash-sales")
    List<Map<String, Object>> current() {
        return flashSales.current();
    }

    @GetMapping("/api/admin/flash-sales")
    List<Map<String, Object>> list() {
        return flashSales.list();
    }

    @PostMapping("/api/admin/flash-sales")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return flashSales.create(new Body(body));
    }

    @PutMapping("/api/admin/flash-sales/{id}")
    Map<String, Object> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        return flashSales.update(id, new Body(body));
    }

    @DeleteMapping("/api/admin/flash-sales/{id}")
    Map<String, String> delete(@PathVariable Integer id) {
        flashSales.delete(id);
        return Map.of("message", "Đã xóa flash sale");
    }
}
