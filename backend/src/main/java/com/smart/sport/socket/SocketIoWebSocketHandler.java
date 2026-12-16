package com.smart.sport.socket;

import io.socket.engineio.server.EngineIoServer;
import io.socket.engineio.server.EngineIoWebSocket;
import io.socket.engineio.server.utils.ParseQS;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** Cau noi giua WebSocket cua Spring va Engine.IO. */
class SocketIoWebSocketHandler extends TextWebSocketHandler {

    private static final String BRIDGE = "engineIoBridge";
    private static final int SEND_TIMEOUT_MS = 10_000;
    private static final int SEND_BUFFER_BYTES = 512 * 1024;

    private final EngineIoServer engine;

    SocketIoWebSocketHandler(EngineIoServer engine) {
        this.engine = engine;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Bridge bridge = new Bridge(session);
        session.getAttributes().put(BRIDGE, bridge);
        engine.handleWebSocket(bridge);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        bridge(session).emit("message", message.getPayload());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable error) {
        bridge(session).emit("error", "transport error", String.valueOf(error.getMessage()));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        bridge(session).emit("close");
    }

    private static Bridge bridge(WebSocketSession session) {
        return (Bridge) session.getAttributes().get(BRIDGE);
    }

    private static final class Bridge extends EngineIoWebSocket {

        private final WebSocketSession session;
        private final Map<String, String> query;
        private final Map<String, List<String>> headers = new HashMap<>();

        Bridge(WebSocketSession session) {
            this.session = new ConcurrentWebSocketSessionDecorator(session, SEND_TIMEOUT_MS, SEND_BUFFER_BYTES);
            this.query = ParseQS.decode(session.getUri().getRawQuery());
            session.getHandshakeHeaders().forEach(headers::put);
        }

        @Override
        public Map<String, String> getQuery() {
            return query;
        }

        @Override
        public Map<String, List<String>> getConnectionHeaders() {
            return headers;
        }

        @Override
        public void write(String message) throws IOException {
            session.sendMessage(new TextMessage(message));
        }

        @Override
        public void write(byte[] message) throws IOException {
            session.sendMessage(new BinaryMessage(message));
        }

        @Override
        public void close() {
            try {
                session.close();
            } catch (IOException ignored) {
                // ket noi da dong san
            }
        }
    }
}
