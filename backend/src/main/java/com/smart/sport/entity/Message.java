package com.smart.sport.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "messages")
@Getter
@Setter
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "sender_id")
    private Integer senderId;

    @Column(name = "receiver_id")
    private Integer receiverId;

    /** Khach cua hoi thoai. Null voi tin cu khong phai giua khach va cua hang. */
    @Column(name = "customer_id")
    private Integer customerId;

    private String content;
    /** SENT, SEEN hoac RECALLED. */
    private String status = "SENT";
    private Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", insertable = false, updatable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_id", insertable = false, updatable = false)
    private User receiver;
}
