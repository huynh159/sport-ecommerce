package com.smart.sport.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nap don hang, danh gia, voucher... gia (seed/demo.sql) de trinh dien. Chi chay khi da co san pham mau
 * (CatalogSeeder) ma chua co don hang, danh gia hay flash sale nao.
 */
@Component
@Order(2)
@ConditionalOnProperty("app.seed-demo-data")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final JdbcTemplate db;
    private final Resource script;

    public DemoDataSeeder(JdbcTemplate db, @Value("classpath:seed/demo.sql") Resource script) {
        this.db = db;
        this.script = script;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        Boolean ready = db.queryForObject("""
                select exists (select 1 from products where image_url like '%/catalog/%')
                   and not exists (select 1 from orders) and not exists (select 1 from reviews)
                   and not exists (select 1 from flash_sales)""", Boolean.class);
        if (!Boolean.TRUE.equals(ready)) {
            return;
        }
        db.execute(script.getContentAsString(StandardCharsets.UTF_8));
        log.info("Da nap du lieu demo");
    }
}
