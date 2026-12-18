package com.smart.sport.controller;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.security.AuthUser;
import com.smart.sport.service.ChatService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    @GetMapping("/admin-id")
    Map<String, Integer> adminId() {
        return Map.of("adminId", chat.adminId());
    }

    @PostMapping("/send")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> send(@AuthenticationPrincipal AuthUser me, @RequestBody Map<String, Object> request) {
        Body body = new Body(request);
        return chat.send(me, body.integer("receiverId"), body.string("content"));
    }

    @GetMapping("/history/{partnerId}")
    List<Map<String, Object>> history(@AuthenticationPrincipal AuthUser me, @PathVariable Integer partnerId) {
        return chat.history(me, partnerId);
    }

    @GetMapping("/conversations")
    List<Map<String, Object>> conversations() {
        return chat.conversations();
    }

    @PutMapping("/mark-seen/{partnerId}")
    Map<String, String> markSeen(@AuthenticationPrincipal AuthUser me, @PathVariable Integer partnerId) {
        chat.markSeen(me, partnerId);
        return Map.of("message", "Đã đánh dấu đã xem");
    }

    @GetMapping("/unread-count")
    Map<String, Long> unreadCount(@AuthenticationPrincipal AuthUser me) {
        return Map.of("unreadCount", chat.unreadCount(me));
    }

    @PutMapping("/{id}/recall")
    Map<String, Object> recall(@AuthenticationPrincipal AuthUser me, @PathVariable Integer id) {
        return Views.map("message", "Đã thu hồi tin nhắn", "data", chat.recall(id, me));
    }
}
