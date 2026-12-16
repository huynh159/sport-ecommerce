package com.smart.sport.socket;

import io.socket.engineio.server.EngineIoServer;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;
import org.springframework.web.socket.server.support.OriginHandshakeInterceptor;
import org.springframework.web.socket.server.support.WebSocketHttpRequestHandler;

/** Nhan ca long-polling lan WebSocket tai /socket.io/. */
class SocketIoServlet extends HttpServlet {

    private final transient EngineIoServer engine;
    private final transient OriginHandshakeInterceptor originCheck;
    private transient WebSocketHttpRequestHandler webSocketHandler;

    SocketIoServlet(EngineIoServer engine, OriginHandshakeInterceptor originCheck) {
        this.engine = engine;
        this.originCheck = originCheck;
    }

    @Override
    public void init() {
        webSocketHandler = new WebSocketHttpRequestHandler(new SocketIoWebSocketHandler(engine),
                new DefaultHandshakeHandler());
        webSocketHandler.setHandshakeInterceptors(List.of(originCheck));
        webSocketHandler.setServletContext(getServletContext());
        webSocketHandler.start();
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("websocket".equalsIgnoreCase(request.getHeader("Upgrade"))) {
            webSocketHandler.handleRequest(request, response);
        } else {
            engine.handleRequest(request, response);
        }
    }
}
