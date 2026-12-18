package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Ma giam gia va flash sale. Phi ship trong cac test nay luon la 20.000 (Da Nang). */
class PromotionTest extends ApiTest {

    Integer customer;
    Integer admin;
    Integer product;

    @BeforeEach
    void seed() {
        customer = newUser("CUSTOMER");
        admin = newUser("ADMIN");
        product = newProduct(50);
    }

    // ===== Ma giam gia =====

    @Test
    void percentVoucherIsCappedAndRequiresMinimumOrder() throws Exception {
        String code = voucher("""
                "type":"PERCENT","discountPercent":50,"maxDiscount":30000,"minOrderAmount":200000""");

        Reply tooSmall = order(customer, product, 1, coupon(code));
        assertThat(tooSmall.status()).isEqualTo(400);
        assertThat(tooSmall.error()).contains("200.000");

        Reply placed = order(customer, product, 2, coupon(code));
        assertThat(placed.number("discount")).isEqualTo(30_000);
        assertThat(placed.number("total")).isEqualTo(200_000 - 30_000 + 20_000);
    }

    @Test
    void discountAndFreeShippingVouchersCanBeCombinedButNotTwoOfTheSameKind() throws Exception {
        String fixed = voucher("\"type\":\"FIXED\",\"discountAmount\":15000");
        String other = voucher("\"type\":\"FIXED\",\"discountAmount\":5000");
        String shipping = voucher("\"type\":\"FREE_SHIPPING\",\"maxDiscount\":12000");

        Reply placed = order(customer, product, 1, coupon(fixed) + ",\"shippingCouponCode\":\"" + shipping + "\"");
        assertThat(placed.number("total")).isEqualTo(100_000 - 15_000 + 20_000 - 12_000);
        assertThat(placed.number("shippingDiscount")).isEqualTo(12_000);

        assertThat(order(newUser("CUSTOMER"), product, 1, coupon(fixed) + ",\"shippingCouponCode\":\"" + other + "\"")
                .status()).isEqualTo(400);
    }

    @Test
    void fixedVoucherNeverMakesTheOrderNegative() throws Exception {
        String code = voucher("\"type\":\"FIXED\",\"discountAmount\":999999");
        assertThat(order(customer, product, 1, coupon(code)).number("total")).isEqualTo(20_000);
    }

    @Test
    void voucherLimitPerCustomerHoldsUnderConcurrencyAndIsReleasedOnCancel() throws Exception {
        String code = voucher("\"type\":\"FIXED\",\"discountAmount\":10000,\"quantity\":10");

        List<Reply> replies = inParallel(6, () -> order(customer, product, 1, coupon(code)));

        assertThat(replies).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(count("select quantity from coupons where code = ?", code)).isEqualTo(9);
        assertThat(count("select stock from products where id = ?", product)).isEqualTo(49);

        int id = replies.stream().filter(r -> r.status() == 201).findFirst().orElseThrow().id();
        assertThat(call("PUT", "/api/orders/" + id + "/cancel", customer, null).status()).isEqualTo(200);
        assertThat(count("select quantity from coupons where code = ?", code)).isEqualTo(10);
        assertThat(order(customer, product, 1, coupon(code)).status()).isEqualTo(201);
    }

    @Test
    void lastVoucherIsUsedByOnlyOneCustomer() throws Exception {
        String code = voucher("\"type\":\"FIXED\",\"discountAmount\":10000,\"quantity\":1");
        List<Integer> statuses = inParallel(6, () -> order(newUser("CUSTOMER"), product, 1, coupon(code)).status());
        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(count("select quantity from coupons where code = ?", code)).isZero();
    }

    @Test
    void voucherWorksUntilTheEndOfItsLastDayInVietnam() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.ofHours(7));
        String lastDay = voucher("\"type\":\"FIXED\",\"discountAmount\":1000,\"expiryDate\":\"" + today + "\"");
        String expired = voucher("\"type\":\"FIXED\",\"discountAmount\":1000,\"expiryDate\":\"" + today.minusDays(1)
                + "\"");
        String upcoming = voucher("\"type\":\"FIXED\",\"discountAmount\":1000,\"startAt\":\"" + inHours(1) + "\"");

        assertThat(call("GET", "/api/coupons/apply/" + lastDay, customer, null).status()).isEqualTo(200);
        assertThat(order(customer, product, 1, coupon(lastDay)).status()).isEqualTo(201);
        assertThat(order(customer, product, 1, coupon(expired)).error()).contains("hết hạn");
        assertThat(order(customer, product, 1, coupon(upcoming)).error()).contains("chưa đến");
        String publicList = call("GET", "/api/coupons/public", null, null).body().toString();
        assertThat(publicList).contains(lastDay).doesNotContain(expired).doesNotContain(upcoming);
    }

    @Test
    void availableVouchersExplainWhyTheyCannotBeUsed() throws Exception {
        String good = voucher("\"type\":\"FIXED\",\"discountAmount\":7000");
        String tooHigh = voucher("\"type\":\"FIXED\",\"discountAmount\":7000,\"minOrderAmount\":9000000");

        JsonNode list = call("GET", "/api/coupons/available?subtotal=100000&shippingFee=20000", customer, null).body();

        assertThat(find(list, "code", good).get("usable").asBoolean()).isTrue();
        assertThat(find(list, "code", good).get("discount").asDouble()).isEqualTo(7_000);
        assertThat(find(list, "code", tooHigh).get("usable").asBoolean()).isFalse();
        assertThat(find(list, "code", tooHigh).get("reason").asString()).contains("9.000.000");
    }

    @Test
    void rejectsInvalidVoucherSettings() throws Exception {
        String base = "{\"code\":\"" + UUID.randomUUID() + "\",\"expiryDate\":\"2099-01-01\",";
        for (String bad : List.of("\"type\":\"PERCENT\",\"discountPercent\":120", "\"type\":\"FIXED\"", "\"type\":\"X\"",
                "\"discountPercent\":10,\"minOrderAmount\":-1", "\"discountPercent\":10,\"perUserLimit\":0")) {
            assertThat(call("POST", "/api/coupons", admin, base + bad + "}").status()).as(bad).isEqualTo(400);
        }
        assertThat(call("POST", "/api/coupons", customer, base + "\"discountPercent\":10}").status()).isEqualTo(403);
    }

    // ===== Flash sale =====

    @Test
    void flashPriceIsShownEverywhereAndCharged() throws Exception {
        flashSale(60_000, 10, null, -1, 1);

        JsonNode shown = call("GET", "/api/products/" + product + "/detail", null, null).body();
        assertThat(shown.get("salePrice").asDouble()).isEqualTo(60_000);
        assertThat(shown.at("/flashSale/remaining").asInt()).isEqualTo(10);
        call("POST", "/api/cart", customer, "{\"productId\":%d,\"quantity\":2}".formatted(product));
        JsonNode cart = call("GET", "/api/cart", customer, null).body().get(0);
        assertThat(cart.get("price").asDouble()).isEqualTo(60_000);
        assertThat(cart.get("regularPrice").asDouble()).isEqualTo(100_000);

        assertThat(order(customer, product, 2, "").number("subtotal")).isEqualTo(120_000);
        assertThat(sold()).isEqualTo(2);
        // Trang quan tri van thay gia goc de khong luu nham gia flash sale
        JsonNode adminList = call("GET", "/api/products/admin/all", admin, null).body().get("content");
        assertThat(find(adminList, "id", product.toString()).get("salePrice").isNull()).isTrue();
    }

    @Test
    void flashSlotsAreNeverOversold() throws Exception {
        flashSale(60_000, 3, null, -1, 1);

        // expectedTotal la gia flash khach dang thay: het suat thi bao 409 chu khong am tham tinh gia cao
        List<Reply> replies = inParallel(10, () -> order(newUser("CUSTOMER"), product, 1, ",\"expectedTotal\":80000"));

        assertThat(replies).filteredOn(r -> r.status() == 201).hasSize(3)
                .allMatch(r -> r.number("total") == 80_000);
        assertThat(replies).filteredOn(r -> r.status() == 409).hasSize(7);
        assertThat(sold()).isEqualTo(3);
        assertThat(count("select stock from products where id = ?", product)).isEqualTo(47);
        // Khach dong y gia thuong thi van mua duoc
        assertThat(order(customer, product, 1, ",\"expectedTotal\":120000").number("total")).isEqualTo(120_000);
    }

    @Test
    void flashLimitPerCustomerHoldsAndCancelGivesTheSlotBack() throws Exception {
        flashSale(60_000, 10, 2, -1, 1);

        assertThat(order(customer, product, 3, "").number("subtotal")).isEqualTo(300_000); // vuot gioi han: gia thuong
        Reply first = order(customer, product, 2, "");
        assertThat(first.number("subtotal")).isEqualTo(120_000);
        Reply quote = call("POST", "/api/orders/quote", customer,
                "{\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(product));
        assertThat(quote.number("subtotal")).isEqualTo(100_000);
        assertThat(quote.body().at("/items/0/note").asString()).contains("2 sản phẩm");

        call("PUT", "/api/orders/" + first.id() + "/cancel", customer, null);
        assertThat(sold()).isZero();
        assertThat(order(customer, product, 1, "").number("subtotal")).isEqualTo(60_000);
    }

    @Test
    void sameCustomerCannotBeatTheFlashLimitWithParallelOrders() throws Exception {
        flashSale(60_000, 10, 1, -1, 1);
        List<Reply> replies = inParallel(5, () -> order(customer, product, 1, ""));
        assertThat(replies).filteredOn(r -> r.number("subtotal") == 60_000).hasSize(1);
        assertThat(sold()).isEqualTo(1);
    }

    @Test
    void flashPriceOnlyAppliesInsideItsTimeWindow() throws Exception {
        flashSale(60_000, 10, null, 1, 2);
        assertThat(order(customer, product, 1, "").number("subtotal")).isEqualTo(100_000);
        JsonNode sale = find(call("GET", "/api/flash-sales", null, null).body(), "name", "Sale " + product);
        assertThat(sale.get("state").asString()).isEqualTo("UPCOMING");

        db.update("update flash_sales set start_at = start_at - interval '3 hours', end_at = end_at - interval '3 hours' "
                + "where name = ?", "Sale " + product);
        assertThat(order(customer, product, 1, "").number("subtotal")).isEqualTo(100_000);
    }

    @Test
    void rejectsOverlappingOrInvalidFlashSales() throws Exception {
        int id = flashSale(60_000, 10, null, -1, 2).id();
        assertThat(flashSale(50_000, 5, null, 1, 3).status()).isEqualTo(409);
        assertThat(flashSale(50_000, 5, null, 3, 4).status()).isEqualTo(201);
        assertThat(flashSale(150_000, 5, null, 5, 6).status()).isEqualTo(400); // cao hon gia goc
        assertThat(flashSale(50_000, 500, null, 5, 6).status()).isEqualTo(400); // nhieu hon ton kho
        assertThat(flashSale(50_000, 5, null, 6, 5).status()).isEqualTo(400);

        order(customer, product, 4, "");
        String path = "/api/admin/flash-sales/" + id;
        assertThat(call("DELETE", path, admin, null).status()).isEqualTo(409);
        assertThat(call("PUT", path, admin, """
                {"items":[{"productId":%d,"salePrice":55000,"quantity":3}]}""".formatted(product)).status())
                .isEqualTo(400); // da ban 4
        Reply updated = call("PUT", path, admin, """
                {"items":[{"productId":%d,"salePrice":55000,"quantity":6}]}""".formatted(product));
        assertThat(updated.body().at("/items/0/sold").asInt()).isEqualTo(4);
        assertThat(call("PUT", path, admin, "{\"isActive\":false}").status()).isEqualTo(200);
        assertThat(order(customer, product, 1, "").number("subtotal")).isEqualTo(100_000);
        assertThat(call("GET", "/api/admin/flash-sales", customer, null).status()).isEqualTo(403);
    }

    @Test
    void vnpayOrderDiscountedToZeroIsPaidImmediatelyAndNeedsNoRefund() throws Exception {
        String fixed = voucher("\"type\":\"FIXED\",\"discountAmount\":500000");
        String shipping = voucher("\"type\":\"FREE_SHIPPING\"");
        Reply placed = order(customer, product, 1, coupon(fixed) + ",\"shippingCouponCode\":\"" + shipping
                + "\",\"paymentMethod\":\"VNPAY\"");
        assertThat(placed.status()).as(placed.body().toString()).isEqualTo(201);
        assertThat(placed.number("total")).isZero();
        assertThat(placed.body().get("paymentStatus").asString()).isEqualTo("PAID");
        assertThat(placed.body().get("status").asString()).isEqualTo("PAID");

        assertThat(call("PUT", "/api/orders/" + placed.id() + "/cancel", customer, null).status()).isEqualTo(200);
        assertThat(text("select payment_status from orders where id = ?", placed.id())).isEqualTo("PAID");
    }

    private String voucher(String settings) throws Exception {
        String code = "V" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String expiry = settings.contains("expiryDate") ? "" : "\"expiryDate\":\"2099-12-31\",";
        Reply reply = call("POST", "/api/coupons", admin, "{\"code\":\"" + code + "\"," + expiry + settings + "}");
        assertThat(reply.status()).as(reply.body().toString()).isEqualTo(201);
        return code;
    }

    private static String coupon(String code) {
        return ",\"couponCode\":\"" + code + "\"";
    }

    private Reply flashSale(int price, int quantity, Integer limit, int fromHour, int toHour) throws Exception {
        return call("POST", "/api/admin/flash-sales", admin, """
                {"name":"Sale %d","startAt":"%s","endAt":"%s",
                 "items":[{"productId":%d,"salePrice":%d,"quantity":%d,"perUserLimit":%s}]}"""
                .formatted(product, inHours(fromHour), inHours(toHour), product, price, quantity, limit));
    }

    private static String inHours(int hours) {
        return Instant.now().plus(hours, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS).toString();
    }

    private int sold() {
        return count("select sum(sold) from flash_sale_items where product_id = ?", product);
    }

    private static JsonNode find(JsonNode list, String field, String value) {
        for (JsonNode node : list) {
            if (node.get(field).asString().equals(value)) {
                return node;
            }
        }
        throw new AssertionError("Khong co " + value);
    }
}
