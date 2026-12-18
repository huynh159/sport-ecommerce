package com.smart.sport.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "orders")
@DynamicUpdate
@Getter
@Setter
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id")
    private Integer userId;

    @Column(name = "coupon_id")
    private Integer couponId;

    private Double total;
    /** Tien hang truoc khi giam. */
    private double subtotal;
    private double discount;
    private Double shippingFee = 0.0;
    private double shippingDiscount;
    private String couponCode;

    @Column(name = "shipping_coupon_id")
    private Integer shippingCouponId;

    private String shippingCouponCode;
    /** Khoa client sinh ra cho moi lan bam dat hang, gui lap thi khong tao don thu hai. */
    private String idempotencyKey;
    private String address;
    private String phone;
    private String note;
    private String paymentMethod = "COD";

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "\"OrderStatus\"")
    private OrderStatus status = OrderStatus.PENDING;

    @Enumerated(EnumType.STRING)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    private Instant paidAt;
    private Instant deliveredAt;
    private String cancelReason;
    private Double refundAmount;
    private Instant refundedAt;
    private String refundNote;

    private Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "coupon_id", insertable = false, updatable = false)
    private Coupon coupon;

    @OneToMany
    @JoinColumn(name = "order_id", insertable = false, updatable = false)
    @OrderBy("id")
    private List<OrderItem> orderItems = new ArrayList<>();

    public boolean isVnpay() {
        return "VNPAY".equals(paymentMethod);
    }
}
