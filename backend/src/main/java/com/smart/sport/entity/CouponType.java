package com.smart.sport.entity;

public enum CouponType {
    /** Giam theo phan tram, co the gioi han so tien giam toi da. */
    PERCENT,
    /** Giam so tien co dinh. */
    FIXED,
    /** Giam phi van chuyen, dung chung duoc voi mot ma PERCENT hoac FIXED. */
    FREE_SHIPPING
}
