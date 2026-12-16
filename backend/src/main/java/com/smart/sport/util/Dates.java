package com.smart.sport.util;

import com.smart.sport.exception.ApiException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

public final class Dates {

    public static final ZoneOffset VIETNAM = ZoneOffset.ofHours(7);

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd['T'HH:mm[:ss][.SSS][XXX]]");

    private Dates() {
    }

    /** Nhan ngay (2026-12-31) hoac ngay gio ISO; khong ghi mui gio thi hieu la UTC. */
    public static Instant parse(String text) {
        try {
            return switch (FORMAT.parseBest(text, OffsetDateTime::from, LocalDateTime::from, LocalDate::from)) {
                case OffsetDateTime value -> value.toInstant();
                case LocalDateTime value -> value.toInstant(ZoneOffset.UTC);
                case LocalDate value -> value.atStartOfDay(ZoneOffset.UTC).toInstant();
                default -> throw new DateTimeException(text);
            };
        } catch (DateTimeException e) {
            throw new ApiException(400, "Ngày không hợp lệ: " + text);
        }
    }
}
