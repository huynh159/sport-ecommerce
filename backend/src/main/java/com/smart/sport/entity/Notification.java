package com.smart.sport.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "notifications")
@Getter
@Setter
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id")
    private Integer userId;

    private String content;
    private String link;

    @Column(name = "is_read")
    private boolean read;

    private Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
}
