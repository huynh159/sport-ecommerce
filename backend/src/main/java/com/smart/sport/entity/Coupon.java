package com.smart.sport.entity;

import com.smart.sport.util.Dates;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@Table(name = "coupons")
@DynamicUpdate
@Getter
@Setter
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private String code;
    private String name;

    @Enumerated(EnumType.STRING)
    private CouponType type = CouponType.PERCENT;

    /** Chi dung cho PERCENT, cac loai khac la 0. */
    private Integer discountPercent = 0;
    /** Chi dung cho FIXED. */
    private Double discountAmount;
    /** Tran giam cua PERCENT va FREE_SHIPPING, null = khong gioi han. */
    private Double maxDiscount;
    private double minOrderAmount;
    private Instant startAt;
    private LocalDate expiryDate;

    @Column(name = "is_active")
    private boolean active = true;

    /** So luot con lai. */
    private int quantity = 100;
    /** null = khong gioi han moi khach. */
    private Integer perUserLimit;

    /** Ma dung duoc den het ngay expiryDate theo gio Viet Nam. */
    public Instant expiresAt() {
        return expiryDate.plusDays(1).atStartOfDay(Dates.VIETNAM).toInstant();
    }

    public boolean isStarted(Instant now) {
        return startAt == null || !startAt.isAfter(now);
    }

    public boolean isExpired(Instant now) {
        return !expiresAt().isAfter(now);
    }

    /** So tien duoc giam, khong bao gio vuot qua tien hang hoac phi van chuyen. */
    public double discountFor(double subtotal, double shippingFee) {
        double base = type == CouponType.FREE_SHIPPING ? shippingFee : subtotal;
        double amount = switch (type) {
            case PERCENT -> Math.round(subtotal * discountPercent / 100);
            case FIXED -> discountAmount == null ? 0 : discountAmount;
            case FREE_SHIPPING -> shippingFee;
        };
        if (type != CouponType.FIXED && maxDiscount != null) {
            amount = Math.min(amount, maxDiscount);
        }
        return Math.clamp(amount, 0, Math.max(0, base));
    }
}
