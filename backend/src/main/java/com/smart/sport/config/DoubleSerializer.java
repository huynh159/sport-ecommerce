package com.smart.sport.config;

import org.springframework.boot.jackson.JacksonComponent;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/** Viet 100000 thay vi 100000.0, giong JavaScript. */
@JacksonComponent
public class DoubleSerializer extends ValueSerializer<Double> {

    private static final double MAX_SAFE_INTEGER = 9_007_199_254_740_991d;

    @Override
    public void serialize(Double value, JsonGenerator generator, SerializationContext context) {
        if (value == Math.rint(value) && Math.abs(value) <= MAX_SAFE_INTEGER) {
            generator.writeNumber(value.longValue());
        } else {
            generator.writeNumber(value);
        }
    }
}
