package com.smart.sport.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

/** sold chi duoc sua bang cau lenh trong FlashSaleItemRepository de khong ban vuot so suat. */
@Entity
@Table(name = "flash_sale_items")
@DynamicUpdate
@Getter
@Setter
public class FlashSaleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flash_sale_id")
    private FlashSale flashSale;

    @Column(name = "product_id")
    private Integer productId;

    private Double salePrice;
    private int quantity;
    private int sold;
    /** null = khong gioi han moi khach. */
    private Integer perUserLimit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", insertable = false, updatable = false)
    private Product product;

    public int remaining() {
        return Math.max(0, quantity - sold);
    }
}
