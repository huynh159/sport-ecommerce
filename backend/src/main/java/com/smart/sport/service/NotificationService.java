package com.smart.sport.service;

import com.smart.sport.dto.Views;
import com.smart.sport.entity.Notification;
import com.smart.sport.entity.User;
import com.smart.sport.entity.UserRole;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.NotificationRepository;
import com.smart.sport.repository.UserRepository;
import com.smart.sport.socket.RealtimeGateway;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final RealtimeGateway realtime;

    public NotificationService(NotificationRepository notifications, UserRepository users, RealtimeGateway realtime) {
        this.notifications = notifications;
        this.users = users;
        this.realtime = realtime;
    }

    public List<Map<String, Object>> list(Integer userId) {
        return notifications.findByUserIdOrderByCreatedAtDesc(userId).stream().map(Views::notification).toList();
    }

    public Map<String, Object> markRead(Integer id, Integer userId) {
        Notification notification = notifications.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(404, "Không tìm thấy thông báo"));
        notification.setRead(true);
        return Views.notification(notifications.save(notification));
    }

    @Transactional
    public void delete(Integer id, Integer userId) {
        notifications.delete(notifications.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(404, "Không tìm thấy thông báo")));
    }

    /** Chi luu, khong gui real-time. An toan khi goi trong transaction. */
    public Notification save(Integer userId, String content, String link) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setContent(content);
        notification.setLink(link);
        return notifications.save(notification);
    }

    /** Luu va gui ngay. Chi goi sau khi transaction nghiep vu da commit. */
    public void notifyUser(Integer userId, String content, String link) {
        realtime.toUser(userId, "receiveNotification", Views.notification(save(userId, content, link)));
    }

    public void notifyManagers(String content, String announcement) {
        for (User manager : users.findByRoleIn(List.of(UserRole.ADMIN, UserRole.STAFF))) {
            notifyUser(manager.getId(), content, "/admin/orders");
        }
        realtime.toManagers("adminNotification", Map.of("content", announcement));
    }
}
