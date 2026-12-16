package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.smart.sport.scheduler.OrderCleanupJob;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

/** Thanh toan VNPay, huy don, hoan tien, tra hang, danh gia, gio hang. */
class OrderLifecycleTest extends ApiTest {

    private static final String VNPAY = ",\"paymentMethod\":\"VNPAY\"";

    @Autowired OrderCleanupJob cleanup;

    Integer customer;
    Integer admin;
    Integer staff;
    Integer product;

    @BeforeEach
    void seed() {
        customer = newUser("CUSTOMER");
        admin = newUser("ADMIN");
        staff = newUser("STAFF");
        product = newProduct(10);
    }

    // ===== VNPay =====

    @Test
    void paymentIsRecordedOnceEvenWhenVnpayRepeatsTheResult() throws Exception {
        int id = order(customer, product, 1, VNPAY).id();

        assertThat(ipn(id, "t1", 120_000, "00")).isEqualTo("00");
        assertThat(orderStatus(id)).isEqualTo("PAID");
        advance(id, "CONFIRMED", "SHIPPING");

        assertThat(ipn(id, "t1", 120_000, "00")).isEqualTo("02");
        assertThat(returnPage(id, "t1", 120_000, "00")).contains("status=SUCCESS");
        assertThat(orderStatus(id)).as("gui lap khong duoc keo don lui ve PAID").isEqualTo("SHIPPING");
        assertThat(count("select count(*) from payment_transactions where order_id = ?", id)).isEqualTo(1);
    }

    @Test
    void rejectsForgedSignatureAndWrongAmount() throws Exception {
        int id = order(customer, product, 1, VNPAY).id();
        assertThat(ipn(id, "t1", 1_000, "00")).isEqualTo("04");
        assertThat(ipn(99_999_999, "t1", 1_000, "00")).isEqualTo("01");
        assertThat(mvc.perform(get("/api/payment/vnpay-ipn").param("vnp_TxnRef", id + "_1")
                .param("vnp_ResponseCode", "00").param("vnp_SecureHash", "abc")).andReturn().getResponse()
                .getContentAsString()).contains("97");
        assertThat(orderStatus(id)).isEqualTo("PENDING");
    }

    @Test
    void failedPaymentCanBeRetriedWithinTheWindow() throws Exception {
        int id = order(customer, product, 1, VNPAY).id();
        assertThat(returnPage(id, "t1", 120_000, "24")).contains("status=FAILED");
        assertThat(orderStatus(id)).isEqualTo("PENDING");
        assertThat(createPayment(id).body().get("paymentUrl").asString()).contains("vnp_ExpireDate=");
        assertThat(returnPage(id, "t2", 120_000, "00")).contains("status=SUCCESS");
        assertThat(createPayment(id).status()).isEqualTo(400); // da thanh toan roi
    }

    @Test
    void moneyArrivingAfterCancellationIsRefundedNotRevived() throws Exception {
        int id = order(customer, product, 1, VNPAY).id();
        db.update("update orders set created_at = created_at - interval '20 minutes' where id = ?", id);
        assertThat(createPayment(id).status()).isEqualTo(400);
        cleanup.cancelExpired();
        assertThat(stock()).isEqualTo(10);

        assertThat(returnPage(id, "t1", 120_000, "00")).contains("status=REFUND");

        assertThat(orderStatus(id)).isEqualTo("CANCELLED");
        assertThat(paymentStatus(id)).isEqualTo("REFUND_PENDING");
        assertThat(stock()).isEqualTo(10);
        assertThat(count("select count(*) from notifications where user_id = ? and content like '%cần hoàn tiền%'",
                admin)).isEqualTo(1);
    }

    @Test
    void unpaidVnpayOrderCannotBeConfirmed() throws Exception {
        int id = order(customer, product, 1, VNPAY).id();
        assertThat(changeStatus(id, admin, "CONFIRMED").status()).isEqualTo(400);
    }

    @Test
    void partialRefundOnlyReducesRevenueByTheRefundedAmount() throws Exception {
        double before = revenue();
        int id = order(customer, product, 1, "").id(); // 120.000
        advance(id, "CONFIRMED", "SHIPPING", "DELIVERED");
        assertThat(revenue() - before).isEqualTo(120_000);

        int request = call("POST", "/api/orders/" + id + "/return", customer, "{\"reason\":\"loi\"}").id();
        call("PUT", "/api/admin/returns/" + request + "/approve", admin, "{\"refundAmount\":20000}");
        assertThat(call("PUT", "/api/admin/returns/" + request + "/receive", admin, "{}").status()).isEqualTo(200);
        assertThat(orderStatus(id)).isEqualTo("RETURNED");
        assertThat(revenue() - before).isEqualTo(100_000);
    }

    private double revenue() throws Exception {
        JsonNode stats = call("GET", "/api/admin/stats", admin, null).body();
        double months = 0;
        for (JsonNode month : stats.get("revenueByMonth")) {
            months += month.get("revenue").asDouble();
        }
        assertThat(stats.get("totalRevenue").asDouble()).isEqualTo(months);
        assertThat(stats.get("topCustomers").isArray()).isTrue();
        return months;
    }

    // ===== Dat trung, gia doi =====

    @Test
    void doubleClickCreatesOnlyOneOrder() throws Exception {
        String key = ",\"idempotencyKey\":\"" + UUID.randomUUID() + "\"";
        List<Reply> replies = inParallel(6, () -> order(customer, product, 1, key));
        assertThat(replies).allMatch(r -> r.status() == 201);
        assertThat(replies.stream().map(Reply::id).distinct()).hasSize(1);
        assertThat(stock()).isEqualTo(9);
    }

    @Test
    void doubleClickFromCartReturnsTheSameOrder() throws Exception {
        int item = call("POST", "/api/cart", customer, "{\"productId\":%d,\"quantity\":10}".formatted(product)).id();
        String body = """
                {"address":"a","phone":"1","cartItemIds":[%d],"idempotencyKey":"%s"}"""
                .formatted(item, UUID.randomUUID());
        List<Reply> replies = inParallel(4, () -> call("POST", "/api/orders", customer, body));
        assertThat(replies.stream().map(Reply::status).distinct()).containsExactly(201);
        assertThat(replies.stream().map(Reply::id).distinct()).hasSize(1);
        assertThat(call("GET", "/api/cart", customer, null).body().size()).isZero();
    }

    @Test
    void priceIncreaseAfterTheQuoteNeedsConfirmation() throws Exception {
        double quoted = call("POST", "/api/orders/quote", customer, """
                {"province":"Đà Nẵng","items":[{"productId":%d,"quantity":1}]}""".formatted(product)).number("total");
        db.update("update products set price = 130000 where id = ?", product);
        assertThat(order(customer, product, 1, ",\"expectedTotal\":" + quoted).status()).isEqualTo(409);
        db.update("update products set price = 80000 where id = ?", product);
        assertThat(order(customer, product, 1, ",\"expectedTotal\":" + quoted).number("total")).isEqualTo(100_000);
    }

    @Test
    void variantWithItsOwnPriceIsChargedAtThatPrice() throws Exception {
        db.update("update products set sale_price = 90000, variations = ? where id = ?", """
                [{"color":"Đỏ","size":"L","stock":"5","price":"150000"},{"color":"Đỏ","size":"M","stock":5,"price":100000}]""",
                product);
        Reply quote = call("POST", "/api/orders/quote", customer, """
                {"items":[{"productId":%1$d,"color":"Đỏ","size":"L"},{"productId":%1$d,"color":"Đỏ","size":"M"}]}"""
                .formatted(product));
        assertThat(quote.body().at("/items/0/price").asDouble()).isEqualTo(150_000);
        assertThat(quote.body().at("/items/1/price").asDouble()).isEqualTo(90_000);
    }

    // ===== Huy, hoan tien, tra hang =====

    @Test
    void shopCancellingAPaidOrderRestocksAndOwesARefund() throws Exception {
        int id = order(customer, product, 3, VNPAY).id();
        ipn(id, "t1", 320_000, "00");
        assertThat(stock()).isEqualTo(7);

        assertThat(call("PUT", "/api/admin/orders/" + id + "/status", staff,
                "{\"status\":\"CANCELLED\",\"reason\":\"Hết hàng\"}").status()).isEqualTo(200);

        assertThat(stock()).isEqualTo(10);
        assertThat(paymentStatus(id)).isEqualTo("REFUND_PENDING");
        JsonNode view = call("GET", "/api/orders/" + id, customer, null).body();
        assertThat(view.get("cancelReason").asString()).isEqualTo("Hết hàng");
        assertThat(view.get("refundAmount").asDouble()).isEqualTo(320_000);

        String refund = "/api/admin/orders/" + id + "/refund";
        assertThat(call("PUT", refund, customer, null).status()).isEqualTo(403);
        assertThat(call("PUT", refund, admin, "{\"note\":\"CK 123\"}").status()).isEqualTo(200);
        assertThat(call("PUT", refund, admin, null).status()).isEqualTo(400); // khong hoan hai lan
        assertThat(paymentStatus(id)).isEqualTo("REFUNDED");
        assertThat(call("GET", "/api/orders/" + id, customer, null).body().get("history").findValuesAsString("status"))
                .containsExactly("PENDING", "PAID", "CANCELLED", "REFUNDED");
    }

    @Test
    void cancellingAnUnpaidCodOrderOwesNothing() throws Exception {
        int id = order(customer, product, 1, "").id();
        call("PUT", "/api/orders/" + id + "/cancel", customer, "{\"reason\":\"Đổi ý\"}");
        assertThat(paymentStatus(id)).isEqualTo("UNPAID");
    }

    @Test
    void returnGoesFromRequestToRefund() throws Exception {
        int id = order(customer, product, 2, "").id();
        String request = "/api/orders/" + id + "/return";
        assertThat(call("POST", request, customer, "{\"reason\":\"Rách\"}").status()).isEqualTo(400); // chua giao
        advance(id, "CONFIRMED", "SHIPPING", "DELIVERED");
        assertThat(paymentStatus(id)).as("COD giao xong la da thu tien").isEqualTo("PAID");
        assertThat(call("POST", request, newUser("CUSTOMER"), "{\"reason\":\"Rách\"}").status()).isEqualTo(404);

        int returnId = call("POST", request, customer, "{\"reason\":\"Rách\"}").id();
        assertThat(call("POST", request, customer, "{\"reason\":\"Rách\"}").status()).isEqualTo(409);
        assertThat(handle(returnId, "receive", "{}").status()).isEqualTo(409); // chua duyet
        assertThat(handle(returnId, "approve", "{\"refundAmount\":999999999}").status()).isEqualTo(400);
        assertThat(handle(returnId, "approve", "{\"refundAmount\":200000}").status()).isEqualTo(200);
        assertThat(orderStatus(id)).isEqualTo("DELIVERED");
        assertThat(stock()).isEqualTo(8);

        assertThat(handle(returnId, "receive", "{}").status()).isEqualTo(200);
        assertThat(handle(returnId, "receive", "{}").status()).isEqualTo(409); // khong nhap kho hai lan
        assertThat(orderStatus(id)).isEqualTo("RETURNED");
        assertThat(stock()).isEqualTo(10);
        assertThat(paymentStatus(id)).isEqualTo("REFUND_PENDING");
        assertThat(call("GET", "/api/orders", customer, null).body().get(0).get("refundAmount").asDouble())
                .isEqualTo(200_000);
    }

    @Test
    void returnWindowAndRejection() throws Exception {
        int old = order(customer, product, 1, "").id();
        int recent = order(customer, product, 1, "").id();
        advance(old, "CONFIRMED", "SHIPPING", "DELIVERED");
        advance(recent, "CONFIRMED", "SHIPPING", "DELIVERED");
        db.update("update orders set delivered_at = delivered_at - interval '8 days' where id = ?", old);
        assertThat(call("POST", "/api/orders/" + old + "/return", customer, "{\"reason\":\"x\"}").status()).isEqualTo(400);

        int returnId = call("POST", "/api/orders/" + recent + "/return", customer, "{\"reason\":\"x\"}").id();
        assertThat(handle(returnId, "reject", "{}").status()).isEqualTo(400); // phai co ly do
        assertThat(handle(returnId, "reject", "{\"note\":\"Đã sử dụng\"}").status()).isEqualTo(200);
        assertThat(orderStatus(recent)).isEqualTo("DELIVERED");
        assertThat(stock()).isEqualTo(8);
    }

    // ===== Quyen, danh gia, gio hang, ton kho =====

    @Test
    void staffCanHandleOrdersButNotProductsOrUsers() throws Exception {
        assertThat(call("GET", "/api/admin/orders", staff, null).status()).isEqualTo(200);
        assertThat(call("GET", "/api/admin/users", staff, null).status()).isEqualTo(403);
        assertThat(call("GET", "/api/admin/stats", staff, null).status()).isEqualTo(403);
        assertThat(call("POST", "/api/products", staff, "{}").status()).isEqualTo(403);
        int id = order(customer, product, 1, "").id();
        assertThat(call("GET", "/api/orders/" + id, staff, null).status()).isEqualTo(200);
        assertThat(call("GET", "/api/orders/" + id, newUser("CUSTOMER"), null).status()).isEqualTo(404);
        assertThat(call("GET", "/api/admin/stats", admin, null).status()).isEqualTo(200);
    }

    @Test
    void onlyDeliveredPurchasesCanBeReviewedOnce() throws Exception {
        int id = order(customer, product, 1, "").id();
        int item = count("select id from order_items where order_id = ?", id);
        String review = "{\"productId\":1,\"orderItemId\":%d,\"rating\":%d,\"comment\":\"ok\"}";
        assertThat(call("POST", "/api/reviews", customer, review.formatted(item, 5)).status()).isEqualTo(400);
        advance(id, "CONFIRMED", "SHIPPING", "DELIVERED");
        assertThat(call("POST", "/api/reviews", newUser("CUSTOMER"), review.formatted(item, 5)).status()).isEqualTo(404);
        assertThat(call("POST", "/api/reviews", customer, review.formatted(item, 9)).status()).isEqualTo(400);

        List<Reply> replies = inParallel(4, () -> call("POST", "/api/reviews", customer, review.formatted(item, 5)));
        assertThat(replies).filteredOn(r -> r.status() == 201).hasSize(1);
        JsonNode shown = call("GET", "/api/reviews/product/" + product, null, null).body().get(0);
        assertThat(shown.at("/user/email").asString()).endsWith("***@***");

        String like = "/api/reviews/" + shown.get("id").asInt() + "/like";
        assertThat(call("PUT", like, admin, null).body().get("likes").asInt()).isEqualTo(1);
        assertThat(call("PUT", like, staff, null).body().get("likes").asInt()).isEqualTo(2);
        assertThat(call("PUT", like, admin, null).body().get("likes").asInt()).isEqualTo(1);
        assertThat(call("GET", "/api/products/" + product, null, null).body().get("totalSold").asInt()).isEqualTo(1);
    }

    @Test
    void cartMergesTheSameProductAndRespectsStock() throws Exception {
        String add = "{\"productId\":%d,\"quantity\":%d}";
        int id = call("POST", "/api/cart", customer, add.formatted(product, 4)).id();
        assertThat(call("POST", "/api/cart", customer, add.formatted(product, 4)).body().get("quantity").asInt())
                .isEqualTo(8);
        assertThat(call("POST", "/api/cart", customer, add.formatted(product, 4)).status()).isEqualTo(400);
        assertThat(call("POST", "/api/cart", customer, add.formatted(product, -4)).status()).isEqualTo(400);
        assertThat(call("PUT", "/api/cart/" + id + "?quantity=11", customer, null).status()).isEqualTo(400);
        assertThat(call("PUT", "/api/cart/" + id + "?quantity=0", customer, null).status()).isEqualTo(400);
        db.update("update products set stock = 3 where id = ?", product);
        assertThat(call("GET", "/api/cart", customer, null).body().get(0).get("available").asBoolean()).isFalse();
        assertThat(call("PUT", "/api/cart/" + id + "?quantity=5", customer, null).status()).isEqualTo(200);
    }

    @Test
    void staleProductFormCannotOverwriteStock() throws Exception {
        order(customer, product, 4, "");
        String path = "/api/products/" + product;
        assertThat(call("PUT", path, admin, "{\"stock\":10,\"expectedStock\":10}").status()).isEqualTo(409);
        assertThat(call("PUT", path, admin, "{\"stock\":20,\"expectedStock\":6}").status()).isEqualTo(200);
        assertThat(stock()).isEqualTo(20);
        assertThat(call("PUT", path, admin, "{\"salePrice\":100000}").status()).isEqualTo(400);
    }

    private void advance(int id, String... statuses) throws Exception {
        for (String status : statuses) {
            assertThat(changeStatus(id, staff, status).status()).isEqualTo(200);
        }
    }

    private Reply changeStatus(int id, Integer actor, String status) throws Exception {
        return call("PUT", "/api/admin/orders/" + id + "/status", actor, "{\"status\":\"" + status + "\"}");
    }

    private Reply handle(int returnId, String action, String body) throws Exception {
        return call("PUT", "/api/admin/returns/" + returnId + "/" + action, staff, body);
    }

    private Reply createPayment(int id) throws Exception {
        return call("POST", "/api/payment/vnpay/create-payment?orderId=" + id, customer, null);
    }

    private String ipn(int id, String attempt, long amount, String code) throws Exception {
        return json.readTree(mvc.perform(vnpay("/api/payment/vnpay-ipn", id, attempt, amount, code)).andReturn()
                .getResponse().getContentAsString()).get("RspCode").asString();
    }

    private String returnPage(int id, String attempt, long amount, String code) throws Exception {
        return mvc.perform(vnpay("/api/payment/vnpay-callback", id, attempt, amount, code)).andReturn().getResponse()
                .getRedirectedUrl();
    }

    /** Gia lap ket qua VNPay, ky bang secret mac dinh trong application.properties. */
    private static MockHttpServletRequestBuilder vnpay(String path, int id, String attempt, long amount, String code)
            throws Exception {
        Map<String, String> params = new TreeMap<>(Map.of("vnp_TxnRef", id + "_" + attempt,
                "vnp_Amount", String.valueOf(amount * 100), "vnp_ResponseCode", code, "vnp_TransactionStatus", code,
                "vnp_TransactionNo", "14000001"));
        String data = params.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(new SecretKeySpec("sandbox-hash-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        params.put("vnp_SecureHash", HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8))));
        MockHttpServletRequestBuilder request = get(path);
        params.forEach(request::param);
        return request;
    }

    private int stock() {
        return count("select stock from products where id = ?", product);
    }

    private String orderStatus(int id) {
        return text("select status from orders where id = ?", id);
    }

    private String paymentStatus(int id) {
        return text("select payment_status from orders where id = ?", id);
    }
}
