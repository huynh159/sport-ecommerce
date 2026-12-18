package com.smart.sport.dto;

import com.smart.sport.exception.ApiException;
import java.util.List;
import java.util.Map;

/** Doc JSON body ma van phan biet duoc "khong gui truong nay" voi "gui null" khi cap nhat mot phan. */
public class Body {

    private final Map<String, Object> values;

    public Body(Map<String, Object> values) {
        this.values = values == null ? Map.of() : values;
    }

    public boolean has(String key) {
        return values.containsKey(key);
    }

    public Object raw(String key) {
        return values.get(key);
    }

    public String string(String key) {
        Object value = values.get(key);
        return value == null ? null : value.toString();
    }

    /** Chuoi rong duoc coi nhu khong co. */
    public String text(String key) {
        String value = string(key);
        return value == null || value.isEmpty() ? null : value;
    }

    public Double decimal(String key) {
        Object value = values.get(key);
        if (value == null || "".equals(value)) {
            return null;
        }
        try {
            double number = value instanceof Number n ? n.doubleValue() : Double.parseDouble(value.toString().trim());
            if (Double.isFinite(number)) {
                return number;
            }
        } catch (NumberFormatException ignored) {
            // bao loi ben duoi
        }
        throw new ApiException(400, key + " không hợp lệ");
    }

    public Integer integer(String key) {
        Double value = decimal(key);
        if (value == null) {
            return null;
        }
        if (value != Math.rint(value) || Math.abs(value) > Integer.MAX_VALUE) {
            throw new ApiException(400, key + " không hợp lệ");
        }
        return value.intValue();
    }

    public List<?> list(String key) {
        return values.get(key) instanceof List<?> list ? list : List.of();
    }

    @SuppressWarnings("unchecked")
    public List<Body> objects(String key) {
        return list(key).stream()
                .filter(Map.class::isInstance)
                .map(item -> new Body((Map<String, Object>) item))
                .toList();
    }

    /** Bo qua phan tu khong phai so. */
    public List<Integer> ids(String key) {
        return list(key).stream()
                .map(String::valueOf)
                .filter(id -> id.matches("\\d{1,9}"))
                .map(Integer::valueOf)
                .toList();
    }
}
