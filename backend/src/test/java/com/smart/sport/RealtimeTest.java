package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smart.sport.socket.RealtimeGateway;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Socket.IO qua WebSocket that, tu ten mien khac giong luc chay tren Vercel va Render. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.cors-origins=https://shop.vercel.app")
class RealtimeTest extends ApiTest {

    @LocalServerPort int port;
    @Autowired RealtimeGateway gateway;

    @Test
    void frontendOnAnotherDomainReceivesOnlyItsOwnEvents() throws Exception {
        Integer alice = newUser("CUSTOMER");
        Integer bob = newUser("CUSTOMER");
        BlockingQueue<String> aliceGets = signIn(jwt.generate(alice, "CUSTOMER"));
        BlockingQueue<String> bobGets = signIn(jwt.generate(bob, "CUSTOMER"));
        BlockingQueue<String> strangerGets = signIn("token-gia");

        gateway.toUser(alice, "receiveNotification", Map.of("content", "xin chao"));

        assertThat(aliceGets.poll(5, TimeUnit.SECONDS)).startsWith("42").contains("receiveNotification", "xin chao");
        assertThat(bobGets.poll(500, TimeUnit.MILLISECONDS)).isNull();
        assertThat(strangerGets.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void customerMessageReachesEveryManagerButNoOtherCustomer() throws Exception {
        Integer customer = newUser("CUSTOMER");
        Integer admin = newUser("ADMIN");
        Integer staff = newUser("STAFF");
        BlockingQueue<String> adminGets = signIn(jwt.generate(admin, "ADMIN"));
        BlockingQueue<String> staffGets = signIn(jwt.generate(staff, "STAFF"));
        BlockingQueue<String> customerGets = signIn(jwt.generate(customer, "CUSTOMER"));
        BlockingQueue<String> otherGets = signIn(jwt.generate(newUser("CUSTOMER"), "CUSTOMER"));

        call("POST", "/api/chat/send", customer, "{\"content\":\"con size 42\"}");
        assertThat(adminGets.poll(5, TimeUnit.SECONDS)).contains("receiveMessage", "con size 42");
        assertThat(staffGets.poll(5, TimeUnit.SECONDS)).contains("receiveMessage", "con size 42");
        assertThat(customerGets.poll(5, TimeUnit.SECONDS)).contains("con size 42");

        call("POST", "/api/chat/send", staff, "{\"receiverId\":%d,\"content\":\"con nhe\"}".formatted(customer));
        assertThat(adminGets.poll(5, TimeUnit.SECONDS)).contains("con nhe", "@test.local");
        assertThat(customerGets.poll(5, TimeUnit.SECONDS)).contains("con nhe").doesNotContain("@test.local");
        assertThat(otherGets.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void lockingAnAccountCutsItsSocket() throws Exception {
        Integer staff = newUser("STAFF");
        BlockingQueue<String> gets = signIn(jwt.generate(staff, "STAFF"));

        assertThat(call("PUT", "/api/admin/users/" + staff + "/toggle-lock", newUser("ADMIN"), null).status())
                .isEqualTo(200);
        assertThat(gets.poll(5, TimeUnit.SECONDS)).contains("forceLogout");
        assertThat(gets.poll(5, TimeUnit.SECONDS)).startsWith("41"); // goi DISCONNECT cua Socket.IO

        call("POST", "/api/chat/send", newUser("CUSTOMER"), "{\"content\":\"bi mat\"}");
        assertThat(gets.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void unknownDomainCannotOpenWebSocket() {
        assertThatThrownBy(() -> open("https://trang-la.example", new LinkedBlockingQueue<>()))
                .hasCauseInstanceOf(WebSocketHandshakeException.class);
    }

    private BlockingQueue<String> signIn(String token) throws Exception {
        BlockingQueue<String> received = new LinkedBlockingQueue<>();
        WebSocket socket = open("https://shop.vercel.app", received);
        assertThat(received.poll(5, TimeUnit.SECONDS)).startsWith("0{");
        socket.sendText("40{\"token\":\"" + token + "\"}", true);
        String reply = received.poll(5, TimeUnit.SECONDS);
        assertThat(reply).startsWith("40");
        return received;
    }

    private WebSocket open(String origin, BlockingQueue<String> received) {
        return HttpClient.newHttpClient().newWebSocketBuilder().header("Origin", origin)
                .buildAsync(URI.create("ws://localhost:" + port + "/socket.io/?EIO=4&transport=websocket"),
                        new WebSocket.Listener() {
                            private final StringBuilder text = new StringBuilder();

                            @Override
                            public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                                text.append(data);
                                if (last) {
                                    // Danh sach ai dang online gui cho moi nguoi, khong lien quan bai test
                                    if (text.indexOf("onlineUsers") < 0) {
                                        received.add(text.toString());
                                    }
                                    text.setLength(0);
                                }
                                ws.request(1);
                                return null;
                            }
                        }).join();
    }
}
