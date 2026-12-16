package com.smart.sport.socket;

import com.smart.sport.entity.UserStatus;
import com.smart.sport.repository.UserRepository;
import com.smart.sport.security.AuthUser;
import com.smart.sport.security.JwtService;
import io.socket.engineio.server.EngineIoServer;
import io.socket.socketio.server.SocketIoNamespace;
import io.socket.socketio.server.SocketIoServer;
import io.socket.socketio.server.SocketIoSocket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Gui su kien real-time. Moi user co mot room rieng nen mo nhieu tab van nhan du. */
@Component
public class RealtimeGateway {

    private static final String SIGNED_IN = "signed_in";
    private static final String MANAGERS = "managers";
    private static final Logger log = LoggerFactory.getLogger(RealtimeGateway.class);

    private final Map<Integer, String> onlineUsers = new ConcurrentHashMap<>(); // userId -> socketId
    private final SocketIoNamespace namespace;
    private final JsonMapper json;
    private final JwtService jwt;
    private final UserRepository users;

    public RealtimeGateway(EngineIoServer engine, JsonMapper json, JwtService jwt, UserRepository users) {
        this.json = json;
        this.jwt = jwt;
        this.users = users;
        this.namespace = new SocketIoServer(engine).namespace("/");
        namespace.on("connection", args -> onConnection((SocketIoSocket) args[0]));
    }

    public void toUser(Integer userId, String event, Map<String, Object> payload) {
        emit("user_" + userId, event, toJson(payload));
    }

    public void toManagers(String event, Map<String, Object> payload) {
        emit(MANAGERS, event, toJson(payload));
    }

    /** Ngat moi ket noi cua user tu phia server, khong cho trinh duyet tu thoat. */
    public void disconnectUser(Integer userId) {
        for (SocketIoSocket socket : namespace.getAdapter().listClients("user_" + userId)) {
            try {
                socket.disconnect(false);
            } catch (RuntimeException e) {
                log.warn("Khong ngat duoc socket {}", socket.getId(), e);
            }
        }
    }

    /** Danh tinh lay tu JWT gui luc ket noi, khong tin userId trong su kien "register" cua client. */
    private void onConnection(SocketIoSocket socket) {
        AuthUser user = authenticate(socket.getConnectData());
        if (user == null) {
            return; // van cho ket noi nhung khong nhan duoc su kien nao
        }
        socket.joinRoom(SIGNED_IN, "user_" + user.userId());
        if (user.isManager()) {
            socket.joinRoom(MANAGERS);
        }
        onlineUsers.put(user.userId(), socket.getId());
        emitOnlineUsers();
        socket.on("register", args -> emitOnlineUsers());
        socket.on("disconnect", args -> {
            onlineUsers.values().removeIf(socket.getId()::equals);
            emitOnlineUsers();
        });
    }

    private void emitOnlineUsers() {
        emit(SIGNED_IN, "onlineUsers", new JSONArray(onlineUsers.keySet()));
    }

    /** Loi gui su kien khong duoc lam hong request da luu xong du lieu. */
    private void emit(String room, String event, Object payload) {
        try {
            namespace.broadcast(room, event, payload);
        } catch (RuntimeException e) {
            log.warn("Khong gui duoc su kien {}", event, e);
        }
    }

    private JSONObject toJson(Map<String, Object> payload) {
        return new JSONObject(json.writeValueAsString(payload));
    }

    private AuthUser authenticate(Object connectData) {
        try {
            Integer userId = jwt.verify(((JSONObject) connectData).getString("token")).userId();
            return users.findAccessById(userId).filter(a -> a.getStatus() != UserStatus.LOCKED)
                    .map(a -> new AuthUser(userId, a.getRole().name())).orElse(null);
        } catch (RuntimeException e) {
            return null; // thieu token, token sai hoac het han
        }
    }
}
