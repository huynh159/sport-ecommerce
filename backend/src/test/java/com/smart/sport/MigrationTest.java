package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/** V3, V4 phai chay duoc tren DB dang co don hang cu va dien dung cac cot moi. */
class MigrationTest {

    @Test
    void upgradesExistingOrders() throws Exception {
        try (EmbeddedPostgres postgres = EmbeddedPostgres.start()) {
            JdbcTemplate db = new JdbcTemplate(postgres.getPostgresDatabase());
            Flyway.configure().dataSource(postgres.getPostgresDatabase()).target("2").load().migrate();
            db.execute("""
                    insert into users (id, email, password) values (1, 'a@test.local', '');
                    insert into users (id, email, password, role) values (2, 's@test.local', '', 'STAFF');
                    insert into messages (id, sender_id, receiver_id, content) values (1, 1, 2, 'hoi'), (2, 2, 1, 'dap');
                    insert into categories (id, name) values (1, 'c');
                    insert into products (id, name, price, category_id) values (1, 'p', 100000, 1);
                    insert into coupons (id, code, discount_percent, expiry_date) values (1, 'OLD10', 10, '2099-01-01');
                    insert into orders (id, user_id, coupon_id, total, shipping_fee, address, phone, payment_method, status)
                    values (1, 1, 1, 210000, 30000, 'a', '1', 'COD', 'DELIVERED'),
                           (2, 1, null, 130000, 30000, 'a', '1', 'VNPAY', 'PENDING'),
                           (3, 1, null, 130000, 30000, 'a', '1', 'VNPAY', 'SHIPPING');
                    insert into order_items (order_id, product_id, quantity, price)
                    values (1, 1, 2, 100000), (2, 1, 1, 100000), (3, 1, 1, 100000);
                    """);

            Flyway.configure().dataSource(postgres.getPostgresDatabase()).load().migrate();

            Map<String, Object> order = db.queryForMap("select * from orders where id = 1");
            assertThat(order).containsEntry("subtotal", 200_000.0).containsEntry("discount", 20_000.0)
                    .containsEntry("coupon_code", "OLD10").containsEntry("payment_status", "PAID");
            assertThat(db.queryForList("select payment_status from orders where id > 1 order by id", String.class))
                    .containsExactly("UNPAID", "PAID");
            assertThat(db.queryForMap("select * from coupons")).containsEntry("type", "PERCENT")
                    .containsEntry("per_user_limit", null);
            assertThat(db.queryForObject("select count(*) from coupon_usages", Integer.class)).isEqualTo(1);

            // V4: tin nhan cu gom vao hoi thoai cua khach
            assertThat(db.queryForList("select customer_id from messages order by id", Integer.class))
                    .containsExactly(1, 1);
        }
    }
}
