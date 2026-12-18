package com.smart.sport.controller;

/** Tham so query khong phai so thi dung mac dinh thay vi bao loi. */
final class Params {

    private Params() {
    }

    static Integer integer(String value) {
        return value.matches("-?\\d{1,9}") ? Integer.valueOf(value) : null;
    }

    static int positive(String value, int fallback) {
        Integer number = integer(value);
        return number == null || number <= 0 ? fallback : number;
    }

    static int page(String value) {
        Integer number = integer(value);
        return number == null ? 0 : Math.max(0, number);
    }
}
