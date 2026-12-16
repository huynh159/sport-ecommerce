package com.smart.sport.service;

import com.smart.sport.dto.Views;
import com.smart.sport.entity.Message;
import com.smart.sport.entity.User;
import com.smart.sport.entity.UserRole;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.MessageRepository;
import com.smart.sport.repository.UserRepository;
import com.smart.sport.security.AuthUser;
import com.smart.sport.socket.RealtimeGateway;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ChatService {

    private final MessageRepository messages;
    private final UserRepository users;
    private final RealtimeGateway realtime;
    private final TransactionTemplate tx;

    public ChatService(MessageRepository messages, UserRepository users, RealtimeGateway realtime,
                       TransactionTemplate tx) {
        this.messages = messages;
        this.users = users;
        this.realtime = realtime;
        this.tx = tx;
    }

    public Integer adminId() {
        return users.findFirstByRoleOrderById(UserRole.ADMIN).map(User::getId).orElse(1);
    }

    /** Khach luon nhan cho cua hang; admin va nhan vien chi nhan cho khach. */
    public Map<String, Object> send(AuthUser me, Integer receiverId, String content) {
        if (content == null || content.isBlank()) {
            throw new ApiException(400, "Nội dung tin nhắn là bắt buộc");
        }
        Integer receiver = me.isManager() ? receiverId : adminId();
        if (receiver == null || users.findById(receiver)
                .filter(u -> !me.isManager() || u.getRole() == UserRole.CUSTOMER).isEmpty()) {
            throw new ApiException(400, "receiverId không hợp lệ");
        }
        Message message = new Message();
        message.setSenderId(me.userId());
        message.setReceiverId(receiver);
        message.setCustomerId(me.isManager() ? receiver : me.userId());
        message.setContent(content);
        return publish("receiveMessage", me, messages.save(message));
    }

    /** Admin va nhan vien xem hoi thoai cua khach customerId; khach chi xem duoc cua chinh minh. */
    public List<Map<String, Object>> history(AuthUser me, Integer customerId) {
        if (!me.isManager()) {
            return messages.findConversation(me.userId()).stream().map(Views::message).toList();
        }
        return messages.findConversation(customerId).stream().map(m -> withSender(m, m.getSender())).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> conversations() {
        return messages.findLatestPerCustomer().stream().map(message -> {
            boolean fromCustomer = message.getSenderId().equals(message.getCustomerId());
            User customer = fromCustomer ? message.getSender() : message.getReceiver();
            return Views.map("user", Views.userRef(customer), "lastMessage", withSender(message, message.getSender()));
        }).toList();
    }

    public void markSeen(AuthUser me, Integer partnerId) {
        Integer customerId = me.isManager() ? partnerId : me.userId();
        int updated = tx.execute(status -> me.isManager() ? messages.markSeenByShop(customerId)
                : messages.markSeenByCustomer(customerId));
        if (updated > 0) {
            Map<String, Object> event = Map.of("customerId", customerId, "readerId", me.userId());
            realtime.toUser(customerId, "seenEvent", event);
            realtime.toManagers("seenEvent", event);
        }
    }

    public long unreadCount(AuthUser me) {
        return me.isManager() ? messages.countUnreadByShop() : messages.countUnreadByCustomer(me.userId());
    }

    public Map<String, Object> recall(Integer id, AuthUser me) {
        Message recalled = tx.execute(status -> {
            Message message = messages.findById(id)
                    .orElseThrow(() -> new ApiException(404, "Không tìm thấy tin nhắn"));
            if (!message.getSenderId().equals(me.userId())) {
                throw new ApiException(403, "Không có quyền thu hồi");
            }
            message.setContent("Tin nhắn đã bị thu hồi");
            message.setStatus("RECALLED");
            return message;
        });
        return publish("messageRecalled", me, recalled);
    }

    /** Gui cho moi tab cua khach va ca cua hang. Khach khong duoc thay email cua nhan vien. */
    private Map<String, Object> publish(String event, AuthUser me, Message message) {
        Map<String, Object> forShop = withSender(message, users.findById(me.userId()).orElseThrow());
        Map<String, Object> forCustomer = Views.message(message);
        if (message.getCustomerId() != null) {
            realtime.toUser(message.getCustomerId(), event, forCustomer);
            realtime.toManagers(event, forShop);
        }
        return me.isManager() ? forShop : forCustomer;
    }

    private static Map<String, Object> withSender(Message message, User sender) {
        Map<String, Object> view = Views.message(message);
        view.put("sender", Views.userRef(sender));
        return view;
    }
}
