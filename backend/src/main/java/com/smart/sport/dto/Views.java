package com.smart.sport.dto;

import com.smart.sport.entity.CartItem;
import com.smart.sport.entity.Category;
import com.smart.sport.entity.Coupon;
import com.smart.sport.entity.Message;
import com.smart.sport.entity.Notification;
import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderItem;
import com.smart.sport.entity.OrderStatusHistory;
import com.smart.sport.entity.Product;
import com.smart.sport.entity.ProductImage;
import com.smart.sport.entity.ReturnRequest;
import com.smart.sport.entity.Review;
import com.smart.sport.entity.User;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dang JSON tra ve client. Frontend doc dung cac ten truong nay.
 * Moi ham chi chua cac cot cua bang; noi goi tu put() them quan he can thiet.
 */
public final class Views {

    private Views() {
    }

    public static Map<String, Object> category(Category c) {
        return map("id", c.getId(), "name", c.getName(), "description", c.getDescription());
    }

    public static Map<String, Object> product(Product p) {
        return map("id", p.getId(), "name", p.getName(), "price", p.getPrice(), "description", p.getDescription(),
                "stock", p.getStock(), "imageUrl", p.getImageUrl(), "brand", p.getBrand(),
                "salePrice", p.getSalePrice(), "sku", p.getSku(), "status", p.getStatus(),
                "variations", p.getVariations(), "categoryId", p.getCategoryId(), "searchText", p.getSearchText(),
                "isPinned", p.isPinned());
    }

    public static List<Map<String, Object>> images(Product p) {
        return p.getImages().stream().map(Views::image).toList();
    }

    private static Map<String, Object> image(ProductImage i) {
        return map("id", i.getId(), "productId", i.getProductId(), "imageUrl", i.getImageUrl());
    }

    public static Map<String, Object> coupon(Coupon c) {
        return c == null ? null : map("id", c.getId(), "code", c.getCode(), "discountPercent", c.getDiscountPercent(),
                "expiryDate", c.getExpiryDate().atStartOfDay(ZoneOffset.UTC).toInstant(), "isActive", c.isActive(), "quantity", c.getQuantity(),
                "name", c.getName(), "type", c.getType(), "discountAmount", c.getDiscountAmount(),
                "maxDiscount", c.getMaxDiscount(), "minOrderAmount", c.getMinOrderAmount(),
                "startAt", c.getStartAt(), "expiresAt", c.expiresAt(), "perUserLimit", c.getPerUserLimit());
    }

    public static Map<String, Object> order(Order o) {
        return map("id", o.getId(), "userId", o.getUserId(), "couponId", o.getCouponId(), "total", o.getTotal(),
                "shippingFee", o.getShippingFee(), "address", o.getAddress(), "phone", o.getPhone(),
                "note", o.getNote(), "paymentMethod", o.getPaymentMethod(), "status", o.getStatus(),
                "createdAt", o.getCreatedAt(), "subtotal", o.getSubtotal(), "discount", o.getDiscount(),
                "shippingDiscount", o.getShippingDiscount(), "couponCode", o.getCouponCode(),
                "shippingCouponCode", o.getShippingCouponCode(), "paymentStatus", o.getPaymentStatus(),
                "paidAt", o.getPaidAt(), "deliveredAt", o.getDeliveredAt(), "cancelReason", o.getCancelReason(),
                "refundAmount", o.getRefundAmount(), "refundedAt", o.getRefundedAt(),
                "refundNote", o.getRefundNote());
    }

    public static Map<String, Object> history(OrderStatusHistory h) {
        return map("status", h.getStatus(), "note", h.getNote(), "createdAt", h.getCreatedAt());
    }

    public static Map<String, Object> returnRequest(ReturnRequest r) {
        return r == null ? null : map("id", r.getId(), "orderId", r.getOrderId(), "userId", r.getUserId(),
                "reason", r.getReason(), "images", r.getImages(), "status", r.getStatus(),
                "refundAmount", r.getRefundAmount(), "adminNote", r.getAdminNote(), "createdAt", r.getCreatedAt(),
                "updatedAt", r.getUpdatedAt());
    }

    /** Don hang kem san pham va ma giam gia. */
    public static Map<String, Object> orderWithItems(Order o) {
        Map<String, Object> view = order(o);
        view.put("orderItems", o.getOrderItems().stream().map(Views::orderItem).toList());
        view.put("coupon", coupon(o.getCoupon()));
        return view;
    }

    private static Map<String, Object> orderItem(OrderItem i) {
        return map("id", i.getId(), "orderId", i.getOrderId(), "productId", i.getProductId(),
                "quantity", i.getQuantity(), "color", i.getColor(), "size", i.getSize(), "price", i.getPrice(),
                "isFlashSale", i.getFlashSaleItemId() != null, "product", product(i.getProduct()));
    }

    public static Map<String, Object> cartItem(CartItem i) {
        return map("id", i.getId(), "userId", i.getUserId(), "productId", i.getProductId(),
                "quantity", i.getQuantity(), "color", i.getColor(), "size", i.getSize(), "price", i.getPrice());
    }

    public static Map<String, Object> review(Review r) {
        return map("id", r.getId(), "userId", r.getUserId(), "productId", r.getProductId(), "rating", r.getRating(),
                "comment", r.getComment(), "images", r.getImages(), "variation", r.getVariation(),
                "likes", r.getLikes(), "orderItemId", r.getOrderItemId(), "createdAt", r.getCreatedAt());
    }

    public static Map<String, Object> reviewWithUser(Review r) {
        Map<String, Object> view = review(r);
        // API cong khai nen khong de lo email day du cua khach
        view.put("user", map("id", r.getUserId(), "email", maskEmail(r.getUser().getEmail())));
        return view;
    }

    private static String maskEmail(String email) {
        return email.substring(0, Math.min(2, email.indexOf('@') < 0 ? 0 : email.indexOf('@'))) + "***@***";
    }

    public static Map<String, Object> message(Message m) {
        return map("id", m.getId(), "senderId", m.getSenderId(), "receiverId", m.getReceiverId(),
                "customerId", m.getCustomerId(),
                "content", m.getContent(), "status", m.getStatus(), "createdAt", m.getCreatedAt());
    }

    public static Map<String, Object> notification(Notification n) {
        return map("id", n.getId(), "userId", n.getUserId(), "content", n.getContent(), "link", n.getLink(),
                "isRead", n.isRead(), "createdAt", n.getCreatedAt());
    }

    public static Map<String, Object> userRef(User u) {
        return map("id", u.getId(), "email", u.getEmail());
    }

    /** Khong bao gio chua mat khau hoac OTP. */
    public static Map<String, Object> user(User u) {
        return map("id", u.getId(), "email", u.getEmail(), "role", u.getRole(), "status", u.getStatus(),
                "isVerified", u.isVerified(), "createdAt", u.getCreatedAt());
    }

    public static Map<String, Object> map(Object... keysAndValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            result.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return result;
    }
}
