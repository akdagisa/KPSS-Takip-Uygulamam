package com.kpssprep.common;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;

/** Native SQL sorgularından dönen ham değerleri güvenli şekilde Java tiplerine çevirir. */
public final class SqlValues {

    private SqlValues() {
    }

    public static long toLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    public static Instant toInstant(Object value) {
        if (value == null) return null;
        if (value instanceof Instant i) return i;
        if (value instanceof OffsetDateTime o) return o.toInstant();
        if (value instanceof ZonedDateTime z) return z.toInstant();
        if (value instanceof Timestamp t) return t.toInstant();
        throw new IllegalArgumentException("Beklenmeyen zaman tipi: " + value.getClass());
    }
}
