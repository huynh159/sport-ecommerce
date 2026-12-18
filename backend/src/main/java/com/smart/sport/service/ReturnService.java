package com.smart.sport.service;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderStatus;
import com.smart.sport.entity.ReturnRequest;
import com.smart.sport.entity.ReturnStatus;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.OrderRepository;
import com.smart.sport.repository.ReturnRequestRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tra hang / hoan tien ca don: khach yeu cau -> cua hang duyet -> nhan lai hang -> hoan tien.
 * Buoc hoan tien dung chung voi don huy (OrderService.confirmRefund).
 */
@Service
public class ReturnService {

    private final OrderRepository orders;
    private final ReturnRequestRepository returns;
    private final OrderWorkflow workflow;
    private final StockService stock;
    private final NotificationService notifications;
    private final TransactionTemplate tx;
    private final Duration window;

    public ReturnService(OrderRepository orders, ReturnRequestRepository returns, OrderWorkflow workflow,
                         StockService stock, NotificationService notifications, TransactionTemplate tx,
                         @Value("${app.return-days}") int returnDays) {
        this.orders = orders;
        this.returns = returns;
        this.workflow = workflow;
        this.stock = stock;
        this.notifications = notifications;
        this.tx = tx;
        this.window = Duration.ofDays(returnDays);
    }

    public Map<String, Object> request(Integer orderId, Integer userId, Body body) {
        String reason = body.text("reason");
        if (reason == null || reason.isBlank()) {
            throw new ApiException(400, "Vui lòng nhập lý do trả hàng");
        }
        Map<String, Object> view = tx.execute(status -> {
            Order order = orders.lock(orderId).filter(o -> o.getUserId().equals(userId))
                    .orElseThrow(() -> new ApiException(404, "Không tìm thấy đơn hàng"));
            if (order.getStatus() != OrderStatus.DELIVERED) {
                throw new ApiException(400, "Chỉ có thể trả hàng với đơn đã giao");
            }
            // Don giao truoc khi co cot delivered_at thi tinh tu ngay dat
            Instant from = order.getDeliveredAt() == null ? order.getCreatedAt() : order.getDeliveredAt();
            if (from.plus(window).isBefore(Instant.now())) {
                throw new ApiException(400, "Đã quá thời hạn trả hàng (" + window.toDays() + " ngày)");
            }
            if (returns.findByOrderId(orderId).isPresent()) {
                throw new ApiException(409, "Đơn hàng này đã có yêu cầu trả hàng");
            }
            ReturnRequest request = new ReturnRequest();
            request.setOrderId(orderId);
            request.setUserId(userId);
            request.setReason(reason);
            request.setImages(body.text("images"));
            request.setRefundAmount(order.getTotal());
            workflow.record(order, "RETURN_REQUESTED", shorten(reason), userId);
            return Views.returnRequest(returns.save(request));
        });
        String message = "Khách yêu cầu trả hàng cho đơn #" + orderId + ".";
        notifications.notifyManagers(message, message);
        return view;
    }

    /** Co the duyet hoan mot phan bang cach gui refundAmount. */
    public Map<String, Object> approve(Integer id, Body body, Integer actorId) {
        return change(id, ReturnStatus.PENDING, ReturnStatus.APPROVED, body.text("note"), (request, order) -> {
            Double amount = body.decimal("refundAmount");
            if (amount != null) {
                if (amount < 0 || amount > order.getTotal() || amount == 0 && order.getTotal() > 0) {
                    throw new ApiException(400, "Số tiền hoàn phải lớn hơn 0 và không vượt quá tổng đơn");
                }
                request.setRefundAmount(amount);
            }
            workflow.record(order, "RETURN_APPROVED", body.text("note"), actorId);
        }, "đã được duyệt. Vui lòng gửi hàng về cho cửa hàng.");
    }

    public Map<String, Object> reject(Integer id, Body body, Integer actorId) {
        if (body.text("note") == null) {
            throw new ApiException(400, "Vui lòng nhập lý do từ chối");
        }
        return change(id, ReturnStatus.PENDING, ReturnStatus.REJECTED, body.text("note"), (request, order) ->
                workflow.record(order, "RETURN_REJECTED", body.text("note"), actorId),
                "đã bị từ chối. Lý do: " + body.text("note"));
    }

    /** Da nhan lai hang: cho hoan tien, va nhap lai kho tru khi hang loi (restock = false). */
    public Map<String, Object> receive(Integer id, Body body, Integer actorId) {
        return change(id, ReturnStatus.APPROVED, ReturnStatus.RECEIVED, body.text("note"), (request, order) -> {
            if (!Boolean.FALSE.equals(body.raw("restock"))) {
                stock.restore(order);
            }
            workflow.requestRefund(order, request.getRefundAmount());
            workflow.move(order, OrderStatus.RETURNED, body.text("note"), actorId);
        }, "đã hoàn tất kiểm tra. Cửa hàng sẽ hoàn tiền cho bạn sớm nhất.");
    }

    private interface Step {
        void run(ReturnRequest request, Order order);
    }

    private Map<String, Object> change(Integer id, ReturnStatus from, ReturnStatus to, String note,
                                       Step step, String message) {
        Integer orderId = returns.findById(id).map(ReturnRequest::getOrderId)
                .orElseThrow(() -> new ApiException(404, "Không tìm thấy yêu cầu trả hàng"));
        Map<String, Object> view = tx.execute(status -> {
            Order order = orders.lock(orderId).orElseThrow(); // khoa don de hai nhan vien khong cung xu ly
            ReturnRequest request = returns.findById(id).orElseThrow();
            if (request.getStatus() != from) {
                throw new ApiException(409, "Yêu cầu trả hàng đã được xử lý");
            }
            step.run(request, order);
            request.setStatus(to);
            if (note != null) {
                request.setAdminNote(note);
            }
            request.setUpdatedAt(OrderWorkflow.now());
            return Views.returnRequest(request);
        });
        notifications.notifyUser((Integer) view.get("userId"), "Yêu cầu trả hàng đơn #" + orderId + " " + message,
                "/orders");
        return view;
    }

    private static String shorten(String text) {
        return text.length() > 500 ? text.substring(0, 500) : text;
    }
}
