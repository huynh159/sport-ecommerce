package com.smart.sport;

import static org.assertj.core.api.Assertions.assertThat;

import com.smart.sport.repository.CategoryRepository;
import com.smart.sport.repository.ProductImageRepository;
import com.smart.sport.repository.ProductRepository;
import com.smart.sport.service.CatalogSeeder;
import com.smart.sport.service.DemoDataSeeder;
import jakarta.persistence.EntityManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Transactional // tra database ve nhu cu de khong anh huong test khac
class CatalogSeederTest extends ApiTest {

    @Autowired ProductRepository products;
    @Autowired ProductImageRepository images;
    @Autowired CategoryRepository categories;
    @Autowired EntityManager em;

    private CatalogSeeder seeder() {
        return new CatalogSeeder(products, images, categories, json, new ClassPathResource("seed/catalog.json"),
                "https://shop.example/");
    }

    @Test
    void fillsAnEmptyShopOnlyOnce() throws Exception {
        db.execute("truncate products, categories restart identity cascade");

        seeder().run(null);
        long count = products.count();
        seeder().run(null);
        em.flush();
        em.clear(); // request that doc lai tu database, khong dung chung phien voi seeder

        assertThat(products.count()).isEqualTo(count).isGreaterThan(100);
        JsonNode page = call("GET", "/api/products?size=12", null, null).body();
        assertThat(page.get("content").size()).isEqualTo(12);
        JsonNode first = page.get("content").get(0);
        assertThat(first.get("imageUrl").asString()).startsWith("https://shop.example/catalog/");
        assertThat(first.get("category").get("name").asString()).isEqualTo("Giày Chạy Bộ");
    }

    @Test
    void demoDataFollowsShopRules() throws Exception {
        db.execute("truncate products, categories, users, coupons, flash_sales restart identity cascade");
        seeder().run(null);
        em.flush();
        DemoDataSeeder demo = new DemoDataSeeder(db, new ClassPathResource("seed/demo.sql"));
        demo.run(null);
        demo.run(null); // lan hai khong nap them

        assertThat(count("orders")).isEqualTo(240);
        for (String table : new String[] {"reviews", "coupons", "flash_sale_items", "messages", "notifications",
                "cart_items", "return_requests", "payment_transactions", "review_likes", "order_status_history"}) {
            assertThat(count(table)).as(table).isPositive();
        }
        assertThat(count("orders where total <> subtotal - discount + shipping_fee - shipping_discount")).isZero();
        assertThat(count("orders o where subtotal <> (select sum(quantity * price) from order_items where order_id = o.id)"))
                .isZero();
        assertThat(count("orders o where status::text <> (select status from order_status_history where order_id = o.id "
                + "and status not in ('REFUNDED', 'RETURN_REQUESTED') order by id desc limit 1)")).isZero();
        assertThat(count("orders where created_at > now() at time zone 'utc'")).isZero();
        assertThat(count("order_status_history where created_at > now() at time zone 'utc'")).isZero();
        assertThat(count("reviews where created_at > now() at time zone 'utc'")).isZero();
        assertThat(count("reviews r join order_items i on i.id = r.order_item_id join orders o on o.id = i.order_id "
                + "where o.status <> 'DELIVERED' or o.user_id <> r.user_id")).isZero();
        assertThat(count("orders where status = 'PENDING' and payment_method = 'VNPAY'")).isZero();
        assertThat(count("flash_sale_items f join products p on p.id = f.product_id "
                + "where f.sale_price >= coalesce(p.sale_price, p.price)")).isZero();
        assertThat(count("users where password <> ''")).isZero();
    }

    private long count(String from) {
        return db.queryForObject("select count(*) from " + from, Long.class);
    }

    @Test
    void leavesExistingProductsAlone() throws Exception {
        db.execute("truncate products, categories restart identity cascade");
        db.update("insert into categories (name) values ('Cu')");
        db.update("insert into products (name, price, category_id) select 'San pham cu', 1000, id from categories");

        seeder().run(null);

        assertThat(products.count()).isEqualTo(1);
    }

    @Test
    void catalogIsConsistent() throws Exception {
        JsonNode data = json.readTree(new ClassPathResource("seed/catalog.json").getContentAsByteArray());
        Set<String> names = new HashSet<>();
        data.get("categories").forEach(c -> names.add(c.get("name").asString()));
        Set<String> skus = new HashSet<>();
        for (JsonNode p : data.get("products")) {
            String sku = p.get("sku").asString();
            assertThat(skus.add(sku)).as("SKU trung: %s", sku).isTrue();
            assertThat(names).contains(p.get("category").asString());
            assertThat(p.get("variations").size()).as(sku).isPositive();
            if (p.hasNonNull("salePrice")) {
                assertThat(p.get("salePrice").asDouble()).as(sku).isLessThan(p.get("price").asDouble());
            }
            for (JsonNode image : p.get("images")) {
                assertThat(Files.exists(Path.of("../frontend/public" + image.asString()))).as(image.asString()).isTrue();
            }
        }
    }
}
