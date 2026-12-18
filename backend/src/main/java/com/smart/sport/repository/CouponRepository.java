package com.smart.sport.repository;

import com.smart.sport.entity.Coupon;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CouponRepository extends JpaRepository<Coupon, Integer> {

    Optional<Coupon> findFirstByCodeIgnoreCaseOrderById(String code);

    List<Coupon> findAllByOrderByIdDesc();

    List<Coupon> findByActiveTrueAndExpiryDateGreaterThanEqualAndQuantityGreaterThanOrderByIdDesc(LocalDate date,
                                                                                                 int quantity);

    /** Khoa dong ma giam gia va tru mot luot. Tra ve 0 neu vua het luot hoac vua bi tat. */
    @Modifying
    @Query("update Coupon c set c.quantity = c.quantity - 1 where c.id = :id and c.quantity > 0 and c.active = true")
    int takeOne(Integer id);

    @Modifying
    @Query("update Coupon c set c.quantity = c.quantity + 1 where c.id = :id")
    void giveBackOne(Integer id);
}
