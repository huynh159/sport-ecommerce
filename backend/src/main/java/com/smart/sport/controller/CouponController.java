package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.security.AuthUser;
import com.smart.sport.service.CouponService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/coupons")
public class CouponController {

    private final CouponService coupons;

    public CouponController(CouponService coupons) {
        this.coupons = coupons;
    }

    @GetMapping
    List<Map<String, Object>> list() {
        return coupons.list();
    }

    @GetMapping("/public")
    List<Map<String, Object>> listPublic() {
        return coupons.listPublic();
    }

    @GetMapping("/apply/{code}")
    Map<String, Object> apply(@AuthenticationPrincipal AuthUser me, @PathVariable String code) {
        return coupons.check(code, me.userId());
    }

    @GetMapping("/available")
    List<Map<String, Object>> available(@AuthenticationPrincipal AuthUser me, @RequestParam double subtotal,
                                        @RequestParam(required = false) Double shippingFee) {
        return coupons.available(me.userId(), subtotal, shippingFee);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@RequestBody Map<String, Object> body) {
        return coupons.create(new Body(body));
    }

    @PutMapping("/{id}")
    Map<String, Object> update(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        return coupons.update(id, new Body(body));
    }

    @DeleteMapping("/{id}")
    Map<String, String> delete(@PathVariable Integer id) {
        coupons.delete(id);
        return Map.of("message", "Đã xóa mã giảm giá");
    }
}
