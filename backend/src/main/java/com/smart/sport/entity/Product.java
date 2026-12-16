package com.smart.sport.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

/** Cot vector_data rat lon nen khong map o day, xem ProductVectorRepository. */
@Entity
@Table(name = "products")
@DynamicUpdate
@Getter
@Setter
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private String name;
    private Double price;
    private String description;
    private int stock;
    private String imageUrl;
    private String brand;
    private Double salePrice;
    private String sku;
    private String status = "ACTIVE";
    /** Mang JSON cac bien the: [{color, size, stock, ...}]. */
    private String variations;

    @Column(name = "category_id")
    private Integer categoryId;

    private String searchText;

    @Column(name = "is_pinned")
    private boolean pinned;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", insertable = false, updatable = false)
    private Category category;

    @OneToMany
    @JoinColumn(name = "product_id", insertable = false, updatable = false)
    @OrderBy("id")
    private List<ProductImage> images = new ArrayList<>();

    public Double currentPrice() {
        return salePrice != null && salePrice > 0 ? salePrice : price;
    }
}
