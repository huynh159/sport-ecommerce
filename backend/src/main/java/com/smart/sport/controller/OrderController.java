package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.integration.ShippingFeeClient;
import com.smart.sport.security.AuthUser;
import com.smart.sport.service.OrderService;
import com.smart.sport.service.ReturnService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orders;
    private final ShippingFeeClient shipping;
    private final ReturnService returns;

    public OrderController(OrderService orders, ShippingFeeClient shipping, ReturnService returns) {
        this.returns = returns;
        this.orders = orders;
        this.shipping = shipping;
    }

    @PostMapping("/calculate-fee")
    Map<String, Object> calculateFee(@RequestBody Map<String, Object> request) {
        Body body = new Body(request);
        String weight = body.text("weight") == null ? "500" : body.text("weight");
        Double fee = shipping.calculate(body.text("province"), body.text("district"), body.text("ward"), weight);
        return Views.map("shippingFee", fee, "estimatedTime", "2-3 ngày");
    }

    @GetMapping
    List<Map<String, Object>> list(@AuthenticationPrincipal AuthUser me) {
        return orders.listMine(me.userId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@AuthenticationPrincipal AuthUser me, @RequestBody Map<String, Object> body) {
        return orders.create(me.userId(), new Body(body));
    }

    /** Xem truoc gia, flash sale, ma giam gia va phi ship; body giong het luc dat hang. */
    @PostMapping("/quote")
    Map<String, Object> quote(@AuthenticationPrincipal AuthUser me, @RequestBody Map<String, Object> body) {
        return orders.quote(me.userId(), new Body(body));
    }

    @GetMapping("/{id}")
    Map<String, Object> get(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id) {
        return orders.get(id, me.userId(), "ADMIN".equals(me.role()) || "STAFF".equals(me.role()));
    }

    @PutMapping("/{id}/cancel")
    Map<String, Object> cancel(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id,
                               @RequestBody(required = false) Map<String, Object> body) {
        return orders.cancelByCustomer(id, me.userId(), new Body(body).text("reason"));
    }

    @PostMapping("/{id}/return")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> requestReturn(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id,
                                      @RequestBody Map<String, Object> body) {
        return returns.request(id, me.userId(), new Body(body));
    }
}
