package com.smart.sport.repository;

import com.smart.sport.entity.CouponUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CouponUsageRepository extends JpaRepository<CouponUsage, Integer> {

    long countByCouponIdAndUserId(Integer couponId, Integer userId);

    @Modifying
    @Query("delete from CouponUsage u where u.orderId = :orderId")
    void deleteByOrderId(Integer orderId);
}
