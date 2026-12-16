package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.security.AuthUser;
import com.smart.sport.service.CartService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cart;

    public CartController(CartService cart) {
        this.cart = cart;
    }

    @GetMapping
    List<Map<String, Object>> list(@AuthenticationPrincipal AuthUser me) {
        return cart.list(me.userId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> add(@AuthenticationPrincipal AuthUser me, @RequestBody Map<String, Object> body) {
        return cart.add(me.userId(), new Body(body));
    }

    @PutMapping("/{id}")
    Map<String, Object> changeQuantity(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id,
                                       @RequestParam Integer quantity) {
        return cart.changeQuantity(id, me.userId(), quantity);
    }

    @DeleteMapping("/{id}")
    Map<String, String> remove(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id) {
        cart.remove(id, me.userId());
        return Map.of("message", "Đã xóa khỏi giỏ hàng");
    }

    @DeleteMapping("/clear")
    Map<String, String> clear(@AuthenticationPrincipal AuthUser me) {
        cart.clear(me.userId());
        return Map.of("message", "Đã xóa toàn bộ giỏ hàng");
    }
}
