package com.smart.sport.service;

import com.smart.sport.dto.Views;
import com.smart.sport.entity.User;
import com.smart.sport.entity.UserStatus;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.UserRepository;
import com.smart.sport.socket.RealtimeGateway;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class UserAdminService {

    private final UserRepository users;
    private final RealtimeGateway realtime;

    public UserAdminService(UserRepository users, RealtimeGateway realtime) {
        this.users = users;
        this.realtime = realtime;
    }

    public List<Map<String, Object>> list() {
        return users.findAllByOrderByCreatedAtDesc().stream().map(Views::user).toList();
    }

    public Map<String, Object> toggleLock(Integer id) {
        User user = users.findById(id).orElseThrow(() -> new ApiException(404, "User không tồn tại"));
        UserStatus next = user.getStatus() == UserStatus.ACTIVE ? UserStatus.LOCKED : UserStatus.ACTIVE;
        users.updateStatus(id, next);
        if (next == UserStatus.LOCKED) {
            realtime.toUser(id, "forceLogout", Map.of("message", "Tài khoản của bạn đã bị khóa bởi Admin!"));
            realtime.disconnectUser(id);
        }
        Map<String, Object> view = Views.user(user);
        view.put("status", next);
        return view;
    }
}
