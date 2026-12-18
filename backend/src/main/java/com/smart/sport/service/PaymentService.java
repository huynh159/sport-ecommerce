package com.smart.sport.service;

import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderStatus;
import com.smart.sport.entity.PaymentStatus;
import com.smart.sport.entity.PaymentTransaction;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.OrderRepository;
import com.smart.sport.repository.PaymentTransactionRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    public static final Duration PAYMENT_WINDOW = Duration.ofMinutes(15);
    private static final DateTimeFormatter VNPAY_DATE =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneOffset.ofHours(7));

    private final OrderRepository orders;
    private final PaymentTransactionRepository transactions;
    private final OrderWorkflow workflow;
    private final NotificationService notifications;
    private final TransactionTemplate tx;
    private final String tmnCode;
    private final String hashSecret;
    private final String payUrl;
    private final String returnUrl;
    private final String frontendUrl;

    public PaymentService(OrderRepository orders, PaymentTransactionRepository transactions,
                          OrderWorkflow workflow, NotificationService notifications, TransactionTemplate tx,
                          @Value("${app.vnpay.tmn-code}") String tmnCode,
                          @Value("${app.vnpay.hash-secret}") String hashSecret,
                          @Value("${app.vnpay.url}") String payUrl,
                          @Value("${app.vnpay.return-url}") String returnUrl,
                          @Value("${app.frontend-url}") String frontendUrl) {
        this.orders = orders;
        this.transactions = transactions;
        this.workflow = workflow;
        this.notifications = notifications;
        this.tx = tx;
        this.tmnCode = tmnCode.trim();
        this.hashSecret = hashSecret.trim();
        this.payUrl = payUrl;
        this.returnUrl = returnUrl.trim();
        this.frontendUrl = frontendUrl.trim();
    }

    /** Moi don chi nhan thanh toan trong 15 phut tu luc dat, qua han thi don bi huy (OrderCleanupJob). */
    public String createPaymentUrl(Integer orderId, Integer userId, String clientIp) {
        Order order = orders.findById(orderId).filter(o -> o.getUserId().equals(userId))
                .orElseThrow(() -> new ApiException(404, "Không tìm thấy đơn hàng"));
        if (!order.isVnpay() || order.getStatus() != OrderStatus.PENDING
                || order.getPaymentStatus() != PaymentStatus.UNPAID) {
            throw new ApiException(400, "Đơn hàng không ở trạng thái chờ thanh toán");
        }
        Instant now = Instant.now();
        Instant expiry = order.getCreatedAt().plus(PAYMENT_WINDOW);
        if (!expiry.isAfter(now)) {
            throw new ApiException(400, "Đơn hàng đã quá hạn thanh toán, vui lòng đặt lại");
        }
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        params.put("vnp_Amount", String.valueOf(Math.round(order.getTotal() * 100)));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", orderId + "_" + now.toEpochMilli());
        params.put("vnp_OrderInfo", "Thanh toan don hang " + orderId);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", clientIp);
        params.put("vnp_CreateDate", VNPAY_DATE.format(now));
        params.put("vnp_ExpireDate", VNPAY_DATE.format(expiry));
        String signature = sign(params);
        params.put("vnp_SecureHash", signature);
        return payUrl + "?" + encode(params);
    }

    /** Ma tra loi theo tai lieu IPN cua VNPay. */
    public enum Result {
        OK("00", "Confirm Success"), NOT_FOUND("01", "Order not found"), ALREADY("02", "Order already confirmed"),
        BAD_AMOUNT("04", "Invalid amount"), BAD_SIGNATURE("97", "Invalid signature");

        public final String code;
        public final String message;

        Result(String code, String message) {
            this.code = code;
            this.message = message;
        }
    }

    /**
     * Trinh duyet khach quay ve tu VNPay. Co the toi truoc hoac sau IPN nen xu ly giong nhau va khong bi lap.
     * Tra ve dia chi frontend can chuyen huong toi.
     */
    public String handleCallback(Map<String, String> query) {
        Result result = process(query);
        Integer orderId = result == Result.BAD_SIGNATURE ? null : orderId(query);
        if (orderId == null) {
            return frontendUrl + "/payment-status?status=FAILED";
        }
        String status = !isSuccess(query) || result == Result.BAD_AMOUNT ? "FAILED"
                : orders.findById(orderId).map(o -> switch (o.getPaymentStatus()) {
                    case PAID -> "SUCCESS";
                    case REFUND_PENDING, REFUNDED -> "REFUND";
                    case UNPAID -> "FAILED";
                }).orElse("FAILED");
        return frontendUrl + "/payment-status?status=" + status + "&orderId=" + orderId;
    }

    /** VNPay goi thang tu server, khong phu thuoc viec khach co quay lai trang hay khong. */
    public Result process(Map<String, String> query) {
        Map<String, String> params = new TreeMap<>(query);
        String received = params.remove("vnp_SecureHash");
        params.remove("vnp_SecureHashType");
        if (received == null || !MessageDigest.isEqual(sign(params).getBytes(StandardCharsets.US_ASCII),
                received.toLowerCase().getBytes(StandardCharsets.US_ASCII))) {
            log.warn("[VNPay] Chu ky khong hop le");
            return Result.BAD_SIGNATURE;
        }
        Integer orderId = orderId(params);
        return orderId == null ? Result.NOT_FOUND : record(orderId, params);
    }

    private enum Event { PAID, LATE, DUPLICATE }

    private Result record(Integer orderId, Map<String, String> params) {
        AtomicReference<Event> event = new AtomicReference<>();
        Result result = tx.execute(status -> {
            Order order = orders.lock(orderId).orElse(null);
            if (order == null) {
                return Result.NOT_FOUND;
            }
            if (!String.valueOf(Math.round(order.getTotal() * 100)).equals(params.get("vnp_Amount"))) {
                log.warn("[VNPay] Don #{} sai so tien {}", orderId, params.get("vnp_Amount"));
                return Result.BAD_AMOUNT;
            }
            String txnRef = params.get("vnp_TxnRef");
            if (transactions.existsByTxnRef(txnRef)) {
                return Result.ALREADY;
            }
            if (!isSuccess(params)) {
                // Giu don de khach thu lai trong han thanh toan
                log.info("[VNPay] Don #{} thanh toan that bai, ma {}", orderId, params.get("vnp_ResponseCode"));
                return Result.OK;
            }
            PaymentTransaction transaction = new PaymentTransaction();
            transaction.setOrderId(orderId);
            transaction.setTxnRef(txnRef);
            transaction.setTransactionNo(params.get("vnp_TransactionNo"));
            transaction.setAmount(order.getTotal());
            transactions.save(transaction);
            event.set(apply(order));
            return Result.OK;
        });
        if (event.get() != null) {
            notify(event.get(), orderId, params.get("vnp_TransactionNo"));
        }
        return result;
    }

    private Event apply(Order order) {
        if (order.getPaymentStatus() != PaymentStatus.UNPAID) {
            return Event.DUPLICATE;
        }
        workflow.markPaid(order);
        if (order.getStatus() == OrderStatus.PENDING) {
            workflow.move(order, OrderStatus.PAID, "Thanh toán VNPay", null);
            return Event.PAID;
        }
        // Tien ve sau khi don da huy: khong mo lai don vi kho da tra, chuyen sang hoan tien
        workflow.requestRefund(order, order.getTotal());
        workflow.record(order, "PAID_LATE", "Tiền về sau khi đơn đã hủy, chờ hoàn tiền", null);
        return Event.LATE;
    }

    private void notify(Event event, Integer orderId, String transactionNo) {
        try {
            Integer userId = orders.findById(orderId).orElseThrow().getUserId();
            switch (event) {
                case PAID -> {
                    notifications.notifyUser(userId, "Đơn hàng #" + orderId
                            + " đã thanh toán thành công! Đơn hàng đang chờ xác nhận từ cửa hàng.", "/orders");
                    notifications.notifyManagers("Đơn hàng #" + orderId + " đã thanh toán qua VNPay! Chờ xác nhận.",
                            "Đơn hàng #" + orderId + " đã thanh toán thành công!");
                }
                case LATE -> {
                    notifications.notifyUser(userId, "Đơn hàng #" + orderId
                            + " đã bị hủy trước khi nhận được thanh toán. Cửa hàng sẽ hoàn tiền cho bạn.", "/orders");
                    String message = "Đơn #" + orderId + " đã hủy nhưng khách vừa thanh toán VNPay, cần hoàn tiền.";
                    notifications.notifyManagers(message, message);
                }
                case DUPLICATE -> {
                    String message = "Đơn #" + orderId + " bị thanh toán trùng qua VNPay (giao dịch " + transactionNo
                            + "), cần hoàn lại giao dịch này.";
                    notifications.notifyManagers(message, message);
                }
            }
        } catch (RuntimeException e) {
            log.error("[VNPay] Khong gui duoc thong bao cho don #{}", orderId, e);
        }
    }

    private static boolean isSuccess(Map<String, String> params) {
        return "00".equals(params.get("vnp_ResponseCode"))
                && "00".equals(params.getOrDefault("vnp_TransactionStatus", "00"));
    }

    private static Integer orderId(Map<String, String> params) {
        String reference = params.getOrDefault("vnp_TxnRef", "").split("_", 2)[0];
        return reference.matches("\\d{1,9}") ? Integer.valueOf(reference) : null;
    }

    private String sign(Map<String, String> params) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(hashSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(encode(params).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(Map<String, String> sortedParams) {
        return sortedParams.entrySet().stream()
                .map(e -> e.getKey() + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&"));
    }

    /** Giong encodeURIComponent cua JavaScript, rieng dau cach thanh "+". */
    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("%21", "!").replace("%27", "'").replace("%28", "(").replace("%29", ")").replace("%7E", "~");
    }
}
