package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;

import com.smart.sport.scheduler.OrderCleanupJob;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class ShopFlowTest extends ApiTest {

    private static final String VARIATIONS = "[{\"color\":\"Đỏ\",\"size\":\"40\",\"stock\":5}]";

    @Autowired OrderCleanupJob cleanup;

    Integer customer;
    Integer admin;
    Integer product;

    @BeforeEach
    void seed() {
        customer = newUser("CUSTOMER");
        admin = newUser("ADMIN");
        Integer category = insert("insert into categories (name) values (?)", UUID.randomUUID().toString());
        product = insert("insert into products (name, price, sale_price, stock, variations, category_id) "
                + "values ('Giay', 100000, 90000, 5, ?, ?)", VARIATIONS, category);
    }

    @Test
    void orderReservesStockAndCancelGivesItBackOnlyOnce() throws Exception {
        Integer coupon = insert("insert into coupons (code, discount_percent, expiry_date, quantity) "
                + "values (?, 10, current_date + 5, 1)", "C" + product);

        Reply order = call("POST", "/api/orders", customer, """
                {"address":"Hải Châu, Đà Nẵng","province":"Đà Nẵng","phone":"1","shippingFee":1,"total":1,"couponCode":"C%d",
                 "directItems":[{"productId":%d,"quantity":2,"color":"Đỏ","size":"40","price":1}]}"""
                .formatted(product, product));

        assertThat(order.status()).isEqualTo(201);
        assertThat(order.body().get("total").asDouble()).isEqualTo(182_000); // 2 x 90.000 - 10% + 20.000
        assertStock(3);
        assertThat(variationStock()).isEqualTo(3);
        assertThat(couponQuantity(coupon)).isZero();

        String cancel = "/api/orders/" + order.body().get("id").asInt() + "/cancel";
        List<Integer> statuses = inParallel(6, () -> call("PUT", cancel, customer, null).status());
        assertThat(statuses).containsOnlyOnce(200);
        assertStock(5);
        assertThat(variationStock()).isEqualTo(5);
        assertThat(couponQuantity(coupon)).isEqualTo(1);
    }

    @Test
    void concurrentOrdersNeverOversell() throws Exception {
        List<Integer> statuses = inParallel(12, () -> placeOrder("COD", 1).status());

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(5);
        assertStock(0);
    }

    @Test
    void rejectsInvalidOrders() throws Exception {
        assertThat(placeOrder("COD", -1).status()).isEqualTo(400);
        assertThat(placeOrder("CHUYEN_KHOAN", 1).status()).isEqualTo(400);
        // San pham co phan loai thi bat buoc chon dung phan loai
        assertThat(order(customer, product, 1, "").status()).isEqualTo(400);
        // Khong duoc khai tinh re hon dia chi that
        assertThat(call("POST", "/api/orders", customer, """
                {"address":"Cà Mau","province":"Đà Nẵng","phone":"1",
                 "directItems":[{"productId":%d,"color":"Đỏ","size":"40"}]}""".formatted(product)).status())
                .isEqualTo(400);
        db.update("update products set status = 'HIDDEN' where id = ?", product);
        assertThat(placeOrder("COD", 1).status()).isEqualTo(409);
        assertStock(5);
    }

    @Test
    void expiredVnpayOrderIsCancelledAndRestocked() throws Exception {
        int fresh = placeOrder("VNPAY", 1).body().get("id").asInt();
        int expired = placeOrder("VNPAY", 1).body().get("id").asInt();
        db.update("update orders set created_at = (now() at time zone 'UTC') - interval '20 minutes' where id = ?",
                expired);

        cleanup.cancelExpired();

        assertThat(orderStatus(expired)).isEqualTo("CANCELLED");
        assertThat(orderStatus(fresh)).isEqualTo("PENDING");
        assertStock(4);
    }

    @Test
    void orderStatusFollowsAllowedSteps() throws Exception {
        String path = "/api/admin/orders/" + placeOrder("COD", 1).body().get("id").asInt() + "/status";
        assertThat(call("PUT", path, customer, "{\"status\":\"CONFIRMED\"}").status()).isEqualTo(403);
        assertThat(call("PUT", path, admin, "{\"status\":\"DELIVERED\"}").status()).isEqualTo(400);
        for (String next : List.of("CONFIRMED", "SHIPPING", "DELIVERED")) {
            assertThat(call("PUT", path, admin, "{\"status\":\"" + next + "\"}").status()).isEqualTo(200);
        }
    }

    @Test
    void customersCannotTouchEachOthersData() throws Exception {
        Integer other = newUser("CUSTOMER");
        int order = placeOrder("VNPAY", 1).body().get("id").asInt();
        int cartItem = call("POST", "/api/cart", customer, """
                {"productId":%d,"quantity":1,"color":"Đỏ","size":"40"}""".formatted(product)).body().get("id").asInt();

        assertThat(call("PUT", "/api/orders/" + order + "/cancel", other, null).status()).isEqualTo(403);
        assertThat(call("DELETE", "/api/cart/" + cartItem, other, null).status()).isEqualTo(404);
        assertThat(call("POST", "/api/payment/vnpay/create-payment?orderId=" + order, other, null).status())
                .isEqualTo(404);
        assertThat(call("POST", "/api/upload/image", null, null).status()).isEqualTo(401);
    }

    @Test
    void conversationsShowLatestMessagePerCustomer() throws Exception {
        Integer other = newUser("CUSTOMER");
        for (Object[] message : new Object[][] {{customer, "mot"}, {other, "hai"}, {customer, "ba"}}) {
            call("POST", "/api/chat/send", (Integer) message[0],
                    "{\"receiverId\":%d,\"content\":\"%s\"}".formatted(admin, message[1]));
        }

        JsonNode conversations = call("GET", "/api/chat/conversations", admin, null).body();

        // Hop thu chung co the co khach tu test khac, nhung moi khach chi mot dong
        assertThat(conversations.findValues("user")).doesNotHaveDuplicates();
        assertThat(conversations.get(0).at("/user/id").asInt()).isEqualTo(customer);
        assertThat(conversations.get(0).at("/lastMessage/content").asString()).isEqualTo("ba");
        assertThat(conversations.get(1).at("/lastMessage/content").asString()).isEqualTo("hai");
    }

    @Test
    void adminAndStaffShareOneInbox() throws Exception {
        Integer staff = newUser("STAFF");
        Integer other = newUser("CUSTOMER");
        String history = "/api/chat/history/" + customer;
        send(customer, admin, "con hang khong");
        int unread = unread(staff);
        assertThat(unread(admin)).isEqualTo(unread);

        int reply = send(staff, customer, "con ban nhe").body().get("id").asInt();

        JsonNode shared = call("GET", history, admin, null).body();
        assertThat(shared.size()).isEqualTo(2);
        assertThat(shared.at("/1/sender/id").asInt()).isEqualTo(staff);
        // Nhan vien doc thi admin cung het bao chua doc
        call("PUT", "/api/chat/mark-seen/" + customer, staff, null);
        assertThat(unread(admin)).isEqualTo(unread - 1);
        // Khach thay cau tra loi nhung khong thay email nhan vien, khach khac khong xem duoc
        assertThat(unread(customer)).isEqualTo(1);
        JsonNode mine = call("GET", "/api/chat/history/" + admin, customer, null).body();
        assertThat(mine.at("/1/content").asString()).isEqualTo("con ban nhe");
        assertThat(mine.at("/1").has("sender")).isFalse();
        assertThat(call("GET", history, other, null).body().size()).isZero();
        assertThat(call("GET", "/api/chat/conversations", other, null).status()).isEqualTo(403);
        // Chi nguoi gui moi thu hoi duoc; tin da thu hoi khong quay lai trang thai da xem
        assertThat(call("PUT", "/api/chat/" + reply + "/recall", admin, null).status()).isEqualTo(403);
        assertThat(call("PUT", "/api/chat/" + reply + "/recall", staff, null).status()).isEqualTo(200);
        call("PUT", "/api/chat/mark-seen/" + admin, customer, null);
        assertThat(text("select status from messages where id = ?", reply)).isEqualTo("RECALLED");
    }

    @Test
    void chatAlwaysBelongsToACustomer() throws Exception {
        Integer staff = newUser("STAFF");
        Integer other = newUser("CUSTOMER");

        assertThat(send(admin, staff, "noi bo").status()).isEqualTo(400);
        assertThat(send(staff, null, "thieu nguoi nhan").status()).isEqualTo(400);
        assertThat(send(customer, admin, " ").status()).isEqualTo(400);
        // Khach khong nhan rieng cho khach khac duoc, tin luon vao hop thu cua hang
        assertThat(send(customer, other, "chao").body().get("customerId").asInt()).isEqualTo(customer);
        assertThat(call("GET", "/api/chat/history/" + customer, other, null).body().size()).isZero();
    }

    private Reply send(Integer from, Integer to, String content) throws Exception {
        return call("POST", "/api/chat/send", from, "{\"receiverId\":%s,\"content\":\"%s\"}".formatted(to, content));
    }

    private int unread(Integer userId) throws Exception {
        return call("GET", "/api/chat/unread-count", userId, null).body().get("unreadCount").asInt();
    }

    private Reply placeOrder(String method, int quantity) throws Exception {
        return call("POST", "/api/orders", customer, """
                {"address":"a","phone":"1","paymentMethod":"%s","directItems":[{"productId":%d,"quantity":%d,
                 "color":"Đỏ","size":"40"}]}"""
                .formatted(method, product, quantity));
    }

    private void assertStock(int expected) {
        assertThat(db.queryForObject("select stock from products where id = ?", Integer.class, product))
                .isEqualTo(expected);
    }

    private int variationStock() {
        return json.readTree(db.queryForObject("select variations from products where id = ?", String.class, product))
                .at("/0/stock").asInt();
    }

    private int couponQuantity(Integer id) {
        return db.queryForObject("select quantity from coupons where id = ?", Integer.class, id);
    }

    private String orderStatus(int id) {
        return db.queryForObject("select status from orders where id = ?", String.class, id);
    }
}
