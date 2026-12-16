package com.smart.sport.repository;

import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<Order, Integer> {

    List<Order> findByUserIdOrderByCreatedAtDesc(Integer userId);

    Optional<Order> findByUserIdAndIdempotencyKey(Integer userId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> lock(Integer id);

    /** An don VNPay chua thanh toan khoi trang quan tri. */
    @Query("select o from Order o where not (o.paymentMethod = 'VNPAY' and o.status = :pending) order by o.createdAt desc")
    List<Order> findVisibleToAdmin(OrderStatus pending, Limit limit);

    @Query("select o.id from Order o where o.paymentMethod = 'VNPAY' and o.status = :pending and o.createdAt < :before")
    List<Integer> findExpiredVnpayIds(OrderStatus pending, Instant before);
}
