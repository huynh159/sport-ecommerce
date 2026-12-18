package com.smart.sport.service;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.entity.CartItem;
import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderItem;
import com.smart.sport.entity.OrderStatus;
import com.smart.sport.entity.PaymentStatus;
import com.smart.sport.entity.Product;
import com.smart.sport.entity.ReturnRequest;
import com.smart.sport.exception.ApiException;
import com.smart.sport.integration.ShippingFeeClient;
import com.smart.sport.repository.CartItemRepository;
import com.smart.sport.repository.OrderItemRepository;
import com.smart.sport.repository.OrderRepository;
import com.smart.sport.repository.OrderStatusHistoryRepository;
import com.smart.sport.repository.ProductRepository;
import com.smart.sport.repository.ReturnRequestRepository;
import com.smart.sport.service.CouponService.Applied;
import com.smart.sport.service.PricingService.PricedLine;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OrderService {

    private final OrderRepository orders;
    private final OrderItemRepository orderItems;
    private final CartItemRepository cartItems;
    private final ProductRepository products;
    private final ReturnRequestRepository returns;
    private final OrderStatusHistoryRepository history;
    private final StockService stock;
    private final PricingService pricing;
    private final FlashSaleService flashSales;
    private final CouponService coupons;
    private final OrderWorkflow workflow;
    private final ShippingFeeClient shipping;
    private final NotificationService notifications;
    private final TransactionTemplate tx;

    public OrderService(OrderRepository orders, OrderItemRepository orderItems, CartItemRepository cartItems,
                        ProductRepository products, ReturnRequestRepository returns,
                        OrderStatusHistoryRepository history, StockService stock, PricingService pricing,
                        FlashSaleService flashSales, CouponService coupons, OrderWorkflow workflow,
                        ShippingFeeClient shipping, NotificationService notifications, TransactionTemplate tx) {
        this.orders = orders;
        this.orderItems = orderItems;
        this.cartItems = cartItems;
        this.products = products;
        this.returns = returns;
        this.history = history;
        this.stock = stock;
        this.pricing = pricing;
        this.flashSales = flashSales;
        this.coupons = coupons;
        this.workflow = workflow;
        this.shipping = shipping;
        this.notifications = notifications;
        this.tx = tx;
    }

    /** Ket qua tinh tien day du cua mot don. shippingFee null khi khach chua chon dia chi. */
    private record Bill(List<PricedLine> lines, Double shippingFee, List<Applied> coupons) {

        double subtotal() {
            return lines.stream().mapToDouble(PricedLine::amount).sum();
        }

        double discount(boolean shipping) {
            return coupons.stream().filter(c -> c.isShipping() == shipping).mapToDouble(Applied::amount).sum();
        }

        double total() {
            return subtotal() - discount(false) + (shippingFee == null ? 0 : shippingFee) - discount(true);
        }
    }

    // ===== Doc don hang =====

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMine(Integer userId) {
        return withReturns(orders.findByUserIdOrderByCreatedAtDesc(userId),
                (order, view) -> view.put("orderDetails", view.get("orderItems"))); // ten cu frontend van dung
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForAdmin() {
        return withReturns(orders.findVisibleToAdmin(OrderStatus.PENDING, Limit.unlimited()),
                (order, view) -> view.put("user", Views.userRef(order.getUser())));
    }

    private List<Map<String, Object>> withReturns(List<Order> list, BiConsumer<Order, Map<String, Object>> extra) {
        Map<Integer, ReturnRequest> byOrder = returns.findByOrderIdIn(list.stream().map(Order::getId).toList())
                .stream().collect(Collectors.toMap(ReturnRequest::getOrderId, Function.identity()));
        return list.stream().map(order -> {
            Map<String, Object> view = Views.orderWithItems(order);
            view.put("returnRequest", Views.returnRequest(byOrder.get(order.getId())));
            extra.accept(order, view);
            return view;
        }).toList();
    }

    /** Khach chi xem duoc don cua minh, nhan vien xem duoc moi don. */
    @Transactional(readOnly = true)
    public Map<String, Object> get(Integer id, Integer userId, boolean manager) {
        Order order = orders.findById(id).filter(o -> manager || o.getUserId().equals(userId))
                .orElseThrow(() -> new ApiException(404, "Không tìm thấy đơn hàng"));
        Map<String, Object> view = Views.orderWithItems(order);
        view.put("user", Views.userRef(order.getUser()));
        view.put("returnRequest", Views.returnRequest(returns.findByOrderId(id).orElse(null)));
        view.put("history", history.findByOrderIdOrderById(id).stream().map(Views::history).toList());
        return view;
    }

    // ===== Tinh tien va dat hang =====

    /** Tinh thu toan bo don (gia, flash sale, ma giam gia, phi ship) ma khong giu hang. */
    public Map<String, Object> quote(Integer userId, Body body) {
        List<OrderItem> items = readItems(userId, body);
        Double fee = body.text("province") == null ? null : Double.valueOf(shippingFee(body));
        return tx.execute(status -> {
            Map<Integer, Product> byId = products.findAllById(items.stream().map(OrderItem::getProductId).toList())
                    .stream().collect(Collectors.toMap(Product::getId, Function.identity()));
            Bill bill = bill(userId, body, items, byId, fee);
            return Views.map("items", bill.lines().stream().map(OrderService::lineView).toList(),
                    "subtotal", bill.subtotal(), "discount", bill.discount(false),
                    "shippingFee", bill.shippingFee(), "shippingDiscount", bill.discount(true),
                    "total", bill.total(),
                    "coupons", bill.coupons().stream().map(c -> Views.map("code", c.code(),
                            "type", c.coupon() == null ? null : c.coupon().getType(), "valid", c.error() == null,
                            "message", c.error(), "discount", c.amount())).toList());
        });
    }

    private static Map<String, Object> lineView(PricedLine line) {
        OrderItem i = line.item();
        return Views.map("productId", i.getProductId(), "name", line.product().getName(),
                "imageUrl", line.product().getImageUrl(), "color", i.getColor(), "size", i.getSize(),
                "quantity", i.getQuantity(), "price", i.getPrice(), "regularPrice", line.regularPrice(),
                "isFlashSale", i.getFlashSaleItemId() != null, "note", line.note(), "amount", line.amount());
    }

    public Map<String, Object> create(Integer userId, Body body) {
        if (body.text("address") == null || body.text("phone") == null) {
            throw new ApiException(400, "Thiếu thông tin giao hàng");
        }
        String method = body.text("paymentMethod") == null ? "COD" : body.text("paymentMethod");
        if (!Set.of("COD", "VNPAY").contains(method)) {
            throw new ApiException(400, "Phương thức thanh toán không hợp lệ");
        }
        String key = body.text("idempotencyKey");
        Optional<Order> existing = findByKey(userId, key);
        if (existing.isPresent()) {
            return Views.order(existing.get());
        }
        Order order;
        try {
            List<OrderItem> items = readItems(userId, body);
            double fee = shippingFee(body); // co the goi GHTK nen phai lam truoc khi khoa san pham
            order = tx.execute(status -> place(userId, body, method, items, fee));
        } catch (ApiException | DataIntegrityViolationException e) {
            // Hai request giong nhau chay cung luc: request sau bi tu choi (trung khoa, gio hang da trong, het hang...)
            // nhung don da duoc request truoc tao xong thi tra lai don do
            return Views.order(findByKey(userId, key).orElseThrow(() -> e));
        }

        // Don VNPay chi thong bao sau khi thanh toan thanh cong
        if (!order.isVnpay() || order.getPaymentStatus() == PaymentStatus.PAID) {
            notifications.notifyUser(userId, "Đơn hàng #" + order.getId() + " đã được đặt thành công! Cảm ơn bạn.",
                    "/orders");
            String message = "Đơn hàng mới #" + order.getId() + " vừa được đặt!";
            notifications.notifyManagers(message, message);
        }
        return Views.order(order);
    }

    private Optional<Order> findByKey(Integer userId, String key) {
        return key == null ? Optional.empty() : orders.findByUserIdAndIdempotencyKey(userId, key);
    }

    private Order place(Integer userId, Body body, String method, List<OrderItem> items, double fee) {
        Map<Integer, Product> locked = stock.lock(items.stream().map(OrderItem::getProductId).toList());
        Bill bill = bill(userId, body, items, locked, fee);
        for (Applied coupon : bill.coupons()) {
            if (coupon.error() != null) {
                throw new ApiException(400, coupon.error());
            }
        }
        // Gia tang len so voi luc khach xem (het flash sale, admin sua gia...): bat khach xac nhan lai
        Double expected = body.decimal("expectedTotal");
        if (expected != null && bill.total() > expected + 1) {
            throw new ApiException(409, "Giá đơn hàng đã thay đổi, vui lòng kiểm tra lại trước khi đặt");
        }

        Order order = new Order();
        order.setUserId(userId);
        order.setSubtotal(bill.subtotal());
        order.setDiscount(bill.discount(false));
        order.setShippingFee(fee);
        order.setShippingDiscount(bill.discount(true));
        order.setTotal(bill.total());
        order.setAddress(body.string("address"));
        order.setPhone(body.string("phone"));
        order.setNote(body.string("note"));
        order.setPaymentMethod(method);
        order.setIdempotencyKey(body.text("idempotencyKey"));
        for (Applied applied : bill.coupons()) {
            if (applied.isShipping()) {
                order.setShippingCouponId(applied.coupon().getId());
                order.setShippingCouponCode(applied.coupon().getCode());
            } else {
                order.setCouponId(applied.coupon().getId());
                order.setCouponCode(applied.coupon().getCode());
            }
        }
        orders.save(order);

        for (OrderItem item : items) {
            stock.reserve(locked.get(item.getProductId()), item);
            flashSales.take(item);
            item.setOrderId(order.getId());
        }
        orderItems.saveAll(items);
        bill.coupons().forEach(applied -> coupons.redeem(applied.coupon(), order));
        workflow.record(order, OrderStatus.PENDING.name(), "Đặt hàng", userId);
        if (order.isVnpay() && Math.round(order.getTotal()) <= 0) {
            // VNPay khong nhan giao dich 0 dong
            workflow.markPaid(order);
            workflow.move(order, OrderStatus.PAID, "Đơn 0đ, không cần thanh toán", null);
        }

        List<Integer> cartItemIds = body.ids("cartItemIds");
        if (!cartItemIds.isEmpty()) {
            cartItems.deleteByUserIdAndIdIn(userId, cartItemIds);
        }
        return order;
    }

    /** Gia luon lay tu DB, khong tin gia, phi ship hay tong tien client gui len. */
    private Bill bill(Integer userId, Body body, List<OrderItem> items, Map<Integer, Product> byId, Double fee) {
        for (OrderItem item : items) {
            Product product = byId.get(item.getProductId());
            if (product == null) {
                throw new ApiException(409, "Sản phẩm #" + item.getProductId() + " không tồn tại");
            }
            StockService.checkAvailable(product, item);
        }
        List<PricedLine> lines = pricing.price(userId, items, byId);
        double subtotal = lines.stream().mapToDouble(PricedLine::amount).sum();
        return new Bill(lines, fee,
                coupons.apply(userId, subtotal, fee, body.text("couponCode"), body.text("shippingCouponCode")));
    }

    private double shippingFee(Body body) {
        String province = body.text("province");
        String address = body.text("address");
        if (province != null && address != null && !address.contains(province)) {
            throw new ApiException(400, "Địa chỉ giao hàng không khớp với tỉnh/thành đã chọn");
        }
        return shipping.calculate(province == null ? address : province, body.text("district"), body.text("ward"),
                "500");
    }

    private List<OrderItem> readItems(Integer userId, Body body) {
        List<Body> direct = body.objects("items");
        if (direct.isEmpty()) {
            direct = body.objects("directItems");
        }
        List<OrderItem> items;
        if (!direct.isEmpty()) {
            items = direct.stream().map(i -> {
                Integer quantity = i.integer("quantity");
                return item(i.integer("productId"), quantity == null || quantity == 0 ? 1 : quantity,
                        i.text("color"), i.text("size"));
            }).toList();
        } else if (!body.list("cartItemIds").isEmpty()) {
            List<Integer> ids = body.ids("cartItemIds").stream().distinct().toList();
            List<CartItem> selected = cartItems.findByUserIdAndIdInOrderById(userId, ids);
            if (selected.isEmpty() || selected.size() < ids.size()) {
                throw new ApiException(400, "Giỏ hàng đã thay đổi, vui lòng quay lại giỏ hàng và chọn lại sản phẩm");
            }
            items = selected.stream().map(c -> item(c.getProductId(), c.getQuantity(),
                    emptyToNull(c.getColor()), emptyToNull(c.getSize()))).toList();
        } else {
            throw new ApiException(400, "Đơn hàng không có sản phẩm");
        }
        // So luong am se lam giam tong tien va tang ton kho
        if (items.stream().anyMatch(i -> i.getProductId() == null || i.getQuantity() <= 0)) {
            throw new ApiException(400, "Sản phẩm hoặc số lượng không hợp lệ");
        }
        return items;
    }

    private static OrderItem item(Integer productId, int quantity, String color, String size) {
        OrderItem item = new OrderItem();
        item.setProductId(productId);
        item.setQuantity(quantity);
        item.setColor(color);
        item.setSize(size);
        return item;
    }

    // ===== Doi trang thai =====

    public Map<String, Object> cancelByCustomer(Integer orderId, Integer userId, String reason) {
        Map<String, Object> view = tx.execute(status -> {
            Order order = orders.lock(orderId)
                    .orElseThrow(() -> new ApiException(404, "Không tìm thấy đơn hàng"));
            if (!order.getUserId().equals(userId)) {
                throw new ApiException(403, "Không có quyền thao tác đơn hàng này");
            }
            if (!order.getStatus().cancellableByCustomer()) {
                throw new ApiException(400, "Không thể hủy đơn hàng ở trạng thái hiện tại");
            }
            workflow.cancel(order, reason == null ? "Khách hàng hủy đơn" : reason, userId);
            return Views.orderWithItems(order);
        });
        boolean refund = view.get("paymentStatus") == PaymentStatus.REFUND_PENDING;
        notifications.notifyUser(userId, "Đơn hàng #" + orderId + " đã được hủy thành công."
                + (refund ? " Cửa hàng sẽ hoàn tiền cho bạn sớm nhất." : ""), "/orders");
        // Don VNPay chua thanh toan thi cua hang chua tung thay nen khong can bao
        if (view.get("paymentStatus") != PaymentStatus.UNPAID || !"VNPAY".equals(view.get("paymentMethod"))) {
            String message = "Khách đã hủy đơn hàng #" + orderId + (refund ? ", cần hoàn tiền." : ".");
            notifications.notifyManagers(message, message);
        }
        return view;
    }

    public Map<String, Object> changeStatus(Integer orderId, String requested, String reason, Integer actorId) {
        Order updated = tx.execute(status -> {
            Order order = orders.lock(orderId).orElseThrow(() -> new ApiException(404, "Không tìm thấy đơn hàng"));
            OrderStatus next = order.getStatus().nextStatuses().stream()
                    .filter(s -> s.name().equals(requested)).findFirst()
                    .orElseThrow(() -> new ApiException(400,
                            "Không thể chuyển từ " + order.getStatus() + " sang " + requested));
            if (next == OrderStatus.CANCELLED) {
                workflow.cancel(order, reason == null ? "Cửa hàng hủy đơn" : reason, actorId);
                return order;
            }
            if (order.isVnpay() && order.getPaymentStatus() == PaymentStatus.UNPAID) {
                throw new ApiException(400, "Đơn VNPay chưa thanh toán, chưa thể xử lý");
            }
            if (next == OrderStatus.DELIVERED) {
                order.setDeliveredAt(OrderWorkflow.now());
                if (order.getPaymentStatus() == PaymentStatus.UNPAID) {
                    workflow.markPaid(order); // COD: thu tien khi giao
                }
            }
            workflow.move(order, next, reason, actorId);
            return order;
        });
        String message = "Đơn hàng #" + orderId + switch (updated.getStatus()) {
            case CONFIRMED -> " của bạn đã được xác nhận và đang chuẩn bị.";
            case SHIPPING -> " của bạn đang được giao.";
            case DELIVERED -> " của bạn đã giao thành công.";
            case CANCELLED -> " của bạn đã bị hủy. Lý do: " + updated.getCancelReason() + "."
                    + (updated.getPaymentStatus() == PaymentStatus.REFUND_PENDING
                    ? " Cửa hàng sẽ hoàn tiền cho bạn sớm nhất." : "");
            default -> " đã được cập nhật trạng thái mới.";
        };
        notifications.notifyUser(updated.getUserId(), message, "/orders");
        return Views.order(updated);
    }

    /** Nhan vien xac nhan da chuyen tien hoan cho khach (chuyen khoan tay hoac tren trang VNPay). */
    public Map<String, Object> confirmRefund(Integer orderId, String note, Integer actorId) {
        Order updated = tx.execute(status -> {
            Order order = orders.lock(orderId).orElseThrow(() -> new ApiException(404, "Không tìm thấy đơn hàng"));
            if (order.getPaymentStatus() != PaymentStatus.REFUND_PENDING) {
                throw new ApiException(400, "Đơn hàng không ở trạng thái chờ hoàn tiền");
            }
            workflow.markRefunded(order, note, actorId);
            return order;
        });
        notifications.notifyUser(updated.getUserId(), "Đơn hàng #" + orderId + " đã được hoàn tiền.", "/orders");
        return Views.order(updated);
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}
