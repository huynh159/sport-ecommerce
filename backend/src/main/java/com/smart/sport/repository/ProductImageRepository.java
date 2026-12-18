package com.smart.sport.repository;

import com.smart.sport.entity.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProductImageRepository extends JpaRepository<ProductImage, Integer> {
    @Modifying
    @Query("delete from ProductImage i where i.productId = :productId")
    void deleteByProductId(Integer productId);
}
