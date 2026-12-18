package com.smart.sport.service;

import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderStatus;
import com.smart.sport.entity.OrderStatusHistory;
import com.smart.sport.entity.PaymentStatus;
import com.smart.sport.repository.OrderStatusHistoryRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cac buoc doi trang thai don, moi buoc deu ghi lich su. Noi goi phai khoa don (OrderRepository.lock)
 * va kiem tra dieu kien truoc.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class OrderWorkflow {

    private final OrderStatusHistoryRepository history;
    private final StockService stock;
    private final FlashSaleService flashSales;
    private final CouponService coupons;

    public OrderWorkflow(OrderStatusHistoryRepository history, StockService stock, FlashSaleService flashSales,
                         CouponService coupons) {
        this.history = history;
        this.stock = stock;
        this.flashSales = flashSales;
        this.coupons = coupons;
    }

    public void move(Order order, OrderStatus next, String note, Integer actorId) {
        order.setStatus(next);
        record(order, next.name(), note, actorId);
    }

    /** Huy don: hoan kho, suat flash sale, luot ma giam gia; da tra tien thi chuyen sang cho hoan tien. */
    public void cancel(Order order, String reason, Integer actorId) {
        stock.restore(order);
        flashSales.giveBack(order.getOrderItems());
        coupons.release(order);
        order.setCancelReason(reason);
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            requestRefund(order, order.getTotal());
        }
        move(order, OrderStatus.CANCELLED, reason, actorId);
    }

    public void markPaid(Order order) {
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaidAt(now());
    }

    public void requestRefund(Order order, double amount) {
        order.setRefundAmount(amount);
        if (Math.round(amount) > 0) { // don 0 dong thi khong co gi de hoan
            order.setPaymentStatus(PaymentStatus.REFUND_PENDING);
        }
    }

    public void markRefunded(Order order, String note, Integer actorId) {
        order.setPaymentStatus(PaymentStatus.REFUNDED);
        order.setRefundedAt(now());
        order.setRefundNote(note);
        record(order, "REFUNDED", note, actorId);
    }

    /** status co the la ten su kien khong nam trong OrderStatus, vi du RETURN_REQUESTED. */
    public void record(Order order, String status, String note, Integer actorId) {
        OrderStatusHistory entry = new OrderStatusHistory();
        entry.setOrderId(order.getId());
        entry.setStatus(status);
        entry.setNote(note);
        entry.setActorId(actorId);
        history.save(entry);
    }

    static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
