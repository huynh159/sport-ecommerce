package com.smart.sport.scheduler;

import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderStatus;
import com.smart.sport.repository.OrderRepository;
import com.smart.sport.service.NotificationService;
import com.smart.sport.service.OrderWorkflow;
import com.smart.sport.service.PaymentService;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Huy don VNPay qua han thanh toan va hoan kho. */
@Component
@ConditionalOnProperty(name = "app.disable-order-cleanup", havingValue = "false", matchIfMissing = true)
public class OrderCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(OrderCleanupJob.class);
    /** Cho them 2 phut vi ket qua VNPay co the ve tre. */
    private static final Duration EXPIRY = PaymentService.PAYMENT_WINDOW.plusMinutes(2);

    private final OrderRepository orders;
    private final OrderWorkflow workflow;
    private final NotificationService notifications;
    private final TransactionTemplate tx;

    public OrderCleanupJob(OrderRepository orders, OrderWorkflow workflow, NotificationService notifications,
                           TransactionTemplate tx) {
        this.orders = orders;
        this.workflow = workflow;
        this.notifications = notifications;
        this.tx = tx;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    public void cancelExpired() {
        for (Integer id : orders.findExpiredVnpayIds(OrderStatus.PENDING, Instant.now().minus(EXPIRY))) {
            try {
                tx.executeWithoutResult(status -> orders.lock(id)
                        .filter(order -> order.getStatus() == OrderStatus.PENDING) // co the vua duoc thanh toan
                        .ifPresent(this::cancel));
            } catch (RuntimeException e) {
                log.error("Khong huy duoc don qua han #{}", id, e);
            }
        }
    }

    private void cancel(Order order) {
        workflow.cancel(order, "Quá hạn thanh toán", null);
        notifications.save(order.getUserId(), "Đơn hàng #" + order.getId()
                + " của bạn đã bị hủy do hết hạn thanh toán (15 phút).", "/orders");
        log.info("Don #{} qua han thanh toan, da huy va hoan kho", order.getId());
    }
}
