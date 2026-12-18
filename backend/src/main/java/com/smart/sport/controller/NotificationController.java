package com.smart.sport.controller;

import com.smart.sport.security.AuthUser;
import com.smart.sport.service.NotificationService;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    List<Map<String, Object>> list(@AuthenticationPrincipal AuthUser me) {
        return notifications.list(me.userId());
    }

    @PutMapping("/{id}/read")
    Map<String, Object> markRead(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id) {
        return notifications.markRead(id, me.userId());
    }

    @DeleteMapping("/{id}")
    Map<String, String> delete(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id) {
        notifications.delete(id, me.userId());
        return Map.of("message", "Đã xóa thông báo");
    }
}
