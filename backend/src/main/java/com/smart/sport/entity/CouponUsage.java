package com.smart.sport.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "coupon_usages")
@Getter
@Setter
public class CouponUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer couponId;
    private Integer userId;
    private Integer orderId;
    private Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
}
