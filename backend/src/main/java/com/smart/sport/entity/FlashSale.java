package com.smart.sport.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "flash_sales")
@Getter
@Setter
public class FlashSale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String name;
    private Instant startAt;
    private Instant endAt;

    @Column(name = "is_active")
    private boolean active = true;

    private Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    @OneToMany(mappedBy = "flashSale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<FlashSaleItem> items = new ArrayList<>();

    public boolean isRunning(Instant now) {
        return active && !startAt.isAfter(now) && endAt.isAfter(now);
    }
}
