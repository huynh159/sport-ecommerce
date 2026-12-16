package com.smart.sport.service;

import com.smart.sport.dto.Views;
import com.smart.sport.entity.OrderItem;
import com.smart.sport.entity.OrderStatus;
import com.smart.sport.repository.OrderRepository;
import com.smart.sport.repository.ProductRepository;
import com.smart.sport.repository.StatsRepository;
import com.smart.sport.repository.UserRepository;
import com.smart.sport.util.Dates;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** So lieu trang tong quan. Ngay va thang tinh theo gio Viet Nam, trong DB luu gio UTC. */
@Service
public class StatsService {

    private final StatsRepository stats;
    private final OrderRepository orders;
    private final ProductRepository products;
    private final UserRepository users;

    public StatsService(StatsRepository stats, OrderRepository orders, ProductRepository products,
                        UserRepository users) {
        this.stats = stats;
        this.orders = orders;
        this.products = products;
        this.users = users;
    }

    /** Khoang thoi gian dong hai dau, gio UTC nhu trong DB. */
    private record Period(LocalDateTime from, LocalDateTime to) {

        static Period days(LocalDate first, LocalDate last) {
            return new Period(first.atStartOfDay().minusHours(7), last.atTime(23, 59, 59, 999_000_000).minusHours(7));
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> stats(Integer requestedYear, String range, String startDate, String endDate) {
        LocalDate today = LocalDate.now(Dates.VIETNAM);
        int year = requestedYear == null || requestedYear == 0 ? today.getYear() : requestedYear;
        Period period = switch (range) {
            case "today" -> Period.days(today, today);
            case "7d" -> Period.days(today.minusDays(7), today);
            case "30d" -> Period.days(today.minusDays(30), today);
            case "custom" -> new Period(
                    startDate.isEmpty() ? Period.days(today.withDayOfYear(1), today).from() : utc(startDate),
                    endDate.isEmpty() ? Period.days(today, today).to() : utc(endDate));
            default -> Period.days(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
        };
        Period todayOnly = Period.days(today, today);

        Map<String, Object> result = Views.map();
        result.put("totalRevenue", stats.revenue(period.from(), period.to()));
        result.put("todayRevenue", stats.revenue(todayOnly.from(), todayOnly.to()));
        result.put("totalOrders", stats.countOrders(period.from(), period.to()));
        result.put("todayOrders", stats.countOrders(todayOnly.from(), todayOnly.to()));
        result.put("pendingOrders", stats.countPendingOrders());
        result.put("totalProducts", products.count());
        result.put("totalUsers", users.count());
        result.put("newCustomers7d", users.countByCreatedAtGreaterThanEqual(Instant.now().minus(Duration.ofDays(7))));
        result.put("orderStatusStats", stats.countByStatus(period.from(), period.to()));
        result.put("revenueByMonth", revenueByMonth(year));
        result.put("availableYears", stats.yearsWithOrders());
        result.put("selectedYear", year);
        result.put("topProducts", stats.topProducts(period.from(), period.to()));
        result.put("recentOrders", orders.findVisibleToAdmin(OrderStatus.PENDING, Limit.of(8)).stream()
                .map(o -> Views.map("id", o.getId(), "email", o.getUser().getEmail(), "total", o.getTotal(),
                        "status", o.getStatus(), "paymentMethod", o.getPaymentMethod(),
                        "createdAt", o.getCreatedAt(),
                        "itemCount", o.getOrderItems().stream().mapToInt(OrderItem::getQuantity).sum())).toList());
        result.put("lowStockProducts", products.findByStatusAndStockLessThanOrderByStockAsc("ACTIVE", 20, Limit.of(8))
                .stream().map(p -> Views.map("id", p.getId(), "name", p.getName(), "stock", p.getStock(),
                        "imageUrl", p.getImageUrl())).toList());
        result.put("topCustomers", stats.topCustomers());
        return result;
    }

    private List<Map<String, Object>> revenueByMonth(int year) {
        Period period = Period.days(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
        Map<Integer, Double> byMonth = stats.revenueByMonth(period.from(), period.to());
        return IntStream.rangeClosed(1, 12)
                .mapToObj(m -> Views.map("month", "T" + m, "revenue", byMonth.getOrDefault(m, 0.0))).toList();
    }

    private static LocalDateTime utc(String text) {
        return LocalDateTime.ofInstant(Dates.parse(text), ZoneOffset.UTC);
    }
}
