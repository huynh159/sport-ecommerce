package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.exception.ApiException;
import com.smart.sport.security.AuthUser;
import com.smart.sport.service.CouponService;
import com.smart.sport.service.OrderService;
import com.smart.sport.service.ReturnService;
import com.smart.sport.service.StatsService;
import com.smart.sport.service.UserAdminService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final StatsService stats;
    private final UserAdminService users;
    private final OrderService orders;
    private final CouponService coupons;
    private final ReturnService returns;

    public AdminController(StatsService stats, UserAdminService users, OrderService orders, CouponService coupons,
                           ReturnService returns) {
        this.stats = stats;
        this.users = users;
        this.orders = orders;
        this.coupons = coupons;
        this.returns = returns;
    }

    @GetMapping("/stats")
    Map<String, Object> stats(@RequestParam(defaultValue = "") String year,
                              @RequestParam(defaultValue = "year") String range,
                              @RequestParam(defaultValue = "") String startDate,
                              @RequestParam(defaultValue = "") String endDate) {
        return stats.stats(Params.integer(year), range, startDate, endDate);
    }

    @GetMapping("/users")
    List<Map<String, Object>> users() {
        return users.list();
    }

    @PutMapping("/users/{id}/toggle-lock")
    Map<String, Object> toggleLock(@PathVariable Integer id) {
        return users.toggleLock(id);
    }

    @GetMapping("/orders")
    List<Map<String, Object>> orders() {
        return orders.listForAdmin();
    }

    @PutMapping("/orders/{id}/status")
    Map<String, Object> changeStatus(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id,
                                     @RequestBody Map<String, Object> request) {
        Body body = new Body(request);
        return orders.changeStatus(id, body.string("status"), body.text("reason"), me.userId());
    }

    @PutMapping("/orders/{id}/refund")
    Map<String, Object> confirmRefund(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id,
                                      @RequestBody(required = false) Map<String, Object> body) {
        return orders.confirmRefund(id, new Body(body).text("note"), me.userId());
    }

    /** action: approve, reject hoac receive. */
    @PutMapping("/returns/{id}/{action}")
    Map<String, Object> handleReturn(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id,
                                     @PathVariable String action,
                                     @RequestBody(required = false) Map<String, Object> request) {
        Body body = new Body(request);
        return switch (action) {
            case "approve" -> returns.approve(id, body, me.userId());
            case "reject" -> returns.reject(id, body, me.userId());
            case "receive" -> returns.receive(id, body, me.userId());
            default -> throw new ApiException(404, "Thao tác không tồn tại");
        };
    }

    @GetMapping("/coupons")
    List<Map<String, Object>> coupons() {
        return coupons.list();
    }

    @PostMapping("/coupons")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> createCoupon(@RequestBody Map<String, Object> body) {
        return coupons.create(new Body(body));
    }

    @PutMapping("/coupons/{id}")
    Map<String, Object> updateCoupon(@PathVariable Integer id, @RequestBody Map<String, Object> body) {
        return coupons.update(id, new Body(body));
    }

    @PutMapping("/coupons/{id}/toggle")
    Map<String, Object> toggleCoupon(@PathVariable Integer id) {
        return coupons.toggle(id);
    }
}
