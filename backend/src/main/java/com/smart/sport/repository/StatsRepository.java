package com.smart.sport.repository;

import com.smart.sport.dto.Views;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Cau truy van tong hop cho trang tong quan. Khoang from - to dong hai dau, theo gio UTC nhu trong DB. */
@Repository
public class StatsRepository {

    private static final String NOT_UNPAID_VNPAY = " not (payment_method = 'VNPAY' and status = 'PENDING') ";

    /** Tien cua hang thuc giu: don da tra hang thi tru phan hoan cho khach. */
    private static final String KEPT = " (case when status = 'RETURNED' then total - coalesce(refund_amount, total) "
            + "else total end) ";
    private static final String SOLD = " status in ('DELIVERED', 'RETURNED') ";

    private final JdbcClient db;

    public StatsRepository(JdbcClient db) {
        this.db = db;
    }

    public Double revenue(LocalDateTime from, LocalDateTime to) {
        return query("select coalesce(sum(" + KEPT + "), 0) from orders where" + SOLD
                + "and created_at between :from and :to", from, to, (row, n) -> row.getDouble(1)).getFirst();
    }

    public Long countOrders(LocalDateTime from, LocalDateTime to) {
        return query("select count(*) from orders where" + NOT_UNPAID_VNPAY + "and created_at between :from and :to",
                from, to, (row, n) -> row.getLong(1)).getFirst();
    }

    public Long countPendingOrders() {
        return db.sql("select count(*) from orders where status in ('PENDING', 'PAID') and" + NOT_UNPAID_VNPAY)
                .query(Long.class).single();
    }

    public List<Map<String, Object>> countByStatus(LocalDateTime from, LocalDateTime to) {
        return query("select status, count(*) from orders where" + NOT_UNPAID_VNPAY
                        + "and created_at between :from and :to group by status order by status", from, to,
                (row, n) -> Views.map("name", row.getString(1), "value", row.getLong(2)));
    }

    /** Thang (1-12, gio Viet Nam) -> doanh thu. Thang khong co don thi khong co trong ket qua. */
    public Map<Integer, Double> revenueByMonth(LocalDateTime from, LocalDateTime to) {
        return query("""
                select extract(month from created_at + interval '7 hours')::int, sum(%s) from orders
                where %s and created_at between :from and :to group by 1""".formatted(KEPT, SOLD), from, to,
                (row, n) -> Map.entry(row.getInt(1), row.getDouble(2))).stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public List<Integer> yearsWithOrders() {
        return db.sql("select distinct extract(year from created_at + interval '7 hours')::int as y from orders "
                + "order by y desc").query(Integer.class).list();
    }

    public List<Map<String, Object>> topProducts(LocalDateTime from, LocalDateTime to) {
        return query("""
                select p.id, p.name, p.image_url, sum(oi.quantity) as sold, sum(oi.quantity * oi.price) as revenue
                from products p join order_items oi on oi.product_id = p.id join orders o on o.id = oi.order_id
                where o.status = 'DELIVERED' and o.created_at between :from and :to
                group by p.id order by sold desc, p.id limit 5""", from, to,
                (row, n) -> Views.map("id", row.getInt("id"), "name", row.getString("name"),
                        "imageUrl", row.getString("image_url"), "totalSold", row.getLong("sold"),
                        "totalRevenue", row.getDouble("revenue")));
    }

    public List<Map<String, Object>> topCustomers() {
        return db.sql("""
                select u.id, u.email, count(*) as orders, sum(o.kept) as spent
                from users u join (select user_id, %s as kept from orders where %s) o on o.user_id = u.id
                where o.kept > 0
                group by u.id order by spent desc, u.id limit 5""".formatted(KEPT, SOLD))
                .query((row, n) -> Views.map("id", row.getInt("id"), "email", row.getString("email"),
                        "orderCount", row.getLong("orders"), "totalSpent", row.getDouble("spent"))).list();
    }

    private <T> List<T> query(String sql, LocalDateTime from, LocalDateTime to, RowMapper<T> mapper) {
        return db.sql(sql).param("from", from).param("to", to).query(mapper).list();
    }
}
