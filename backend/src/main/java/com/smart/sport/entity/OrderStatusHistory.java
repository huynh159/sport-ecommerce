package com.smart.sport.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "order_status_history")
@Getter
@Setter
public class OrderStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer orderId;
    private String status;
    private String note;
    /** null = he thong tu dong. */
    private Integer actorId;
    private Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
}
