package com.smart.sport.entity;

import java.util.Set;

public enum OrderStatus {
    PENDING, PAID, CONFIRMED, SHIPPING, DELIVERED, CANCELLED, RETURNED;

    /** Cac buoc nhan vien duoc phep chuyen. RETURNED chi dat duoc qua yeu cau tra hang. */
    public Set<OrderStatus> nextStatuses() {
        return switch (this) {
            case PENDING, PAID -> Set.of(CONFIRMED, CANCELLED);
            case CONFIRMED -> Set.of(SHIPPING, CANCELLED);
            case SHIPPING -> Set.of(DELIVERED, CANCELLED); // huy khi giao khong thanh cong
            case DELIVERED, CANCELLED, RETURNED -> Set.of();
        };
    }

    public boolean cancellableByCustomer() {
        return this == PENDING || this == PAID || this == CONFIRMED;
    }
}
