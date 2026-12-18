package com.smart.sport.config;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Doi DATABASE_URL dang postgresql://user:pass@host/db sang JDBC URL. */
@Configuration
public class DataSourceConfig {

    @Bean
    public HikariDataSource dataSource(@Value("${app.database-url}") String databaseUrl,
                                       @Value("${app.db-pool-size}") int poolSize) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setMaximumPoolSize(poolSize);
        configure(dataSource, databaseUrl);
        return dataSource;
    }

    static void configure(HikariDataSource dataSource, String databaseUrl) {
        if (databaseUrl.startsWith("jdbc:")) {
            dataSource.setJdbcUrl(databaseUrl);
            return;
        }
        URI uri = URI.create(databaseUrl);
        String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
        // JDBC cua PostgreSQL khong hieu tham so "schema"
        String query = uri.getRawQuery() == null ? "" : Arrays.stream(uri.getRawQuery().split("&"))
                .filter(p -> !p.startsWith("schema="))
                .collect(Collectors.joining("&"));
        dataSource.setJdbcUrl("jdbc:postgresql://" + uri.getHost() + port + uri.getRawPath()
                + (query.isEmpty() ? "" : "?" + query));

        if (uri.getRawUserInfo() != null) {
            String[] credentials = uri.getRawUserInfo().split(":", 2);
            dataSource.setUsername(decode(credentials[0]));
            if (credentials.length == 2) {
                dataSource.setPassword(decode(credentials[1]));
            }
        }
    }

    private static String decode(String value) {
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
