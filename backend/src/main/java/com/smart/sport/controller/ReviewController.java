package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.security.AuthUser;
import com.smart.sport.service.ReviewService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviews;

    public ReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping("/product/{productId}")
    List<Map<String, Object>> byProduct(@PathVariable Integer productId) {
        return reviews.byProduct(productId);
    }

    @GetMapping("/product/{productId}/stats")
    Map<String, Object> stats(@PathVariable Integer productId) {
        return reviews.stats(productId);
    }

    @GetMapping("/my")
    List<Map<String, Object>> mine(@AuthenticationPrincipal AuthUser me) {
        return reviews.mine(me.userId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@AuthenticationPrincipal AuthUser me, @RequestBody Map<String, Object> body) {
        return reviews.create(me.userId(), new Body(body));
    }

    @PutMapping("/{id}")
    Map<String, Object> update(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id,
                               @RequestBody Map<String, Object> body) {
        return reviews.update(id, me.userId(), new Body(body));
    }

    @PutMapping("/{id}/like")
    Map<String, Object> like(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id) {
        return reviews.toggleLike(id, me.userId());
    }
}
