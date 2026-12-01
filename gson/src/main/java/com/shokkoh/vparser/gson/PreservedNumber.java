package com.shokkoh.vparser.gson;

import com.shokkoh.vparser.Json5Number;
import java.io.Serial;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * A finite number taken from a JSON5 tree and stored inside a Gson {@code JsonPrimitive}.
 *
 * <p>It behaves like the lazily parsed numbers Gson creates itself: {@link #toString()} is the number
 * in strict JSON form (so Gson writes {@code 0x1F} as {@code 31} and {@code .5} as {@code 0.5}), and
 * the conversion methods read that text. {@link #json5Text()} keeps the original JSON5 spelling, so
 * converting back with {@link Json5Gson#fromGson} restores it.
 */
public final class PreservedNumber extends Number {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String json5Text;
    private final String jsonText;
    private final transient Json5Number number;

    PreservedNumber(Json5Number number) {
        this.number = number;
        this.json5Text = number.raw();
        this.jsonText = number.toStrictJsonText();
    }

    /**
     * Returns the number as originally written in JSON5.
     *
     * @return the JSON5 text, such as {@code 0x1F}
     */
    public String json5Text() {
        return json5Text;
    }

    Json5Number number() {
        return number != null ? number : Json5Number.ofRaw(json5Text);
    }

    @Override
    public int intValue() {
        return number().intValue();
    }

    @Override
    public long longValue() {
        return number().longValue();
    }

    @Override
    public float floatValue() {
        return number().floatValue();
    }

    @Override
    public double doubleValue() {
        return number().doubleValue();
    }

    /**
     * Returns the exact value.
     *
     * @return the value as a {@link BigDecimal}
     */
    public BigDecimal bigDecimalValue() {
        return number().bigDecimalValue();
    }

    /**
     * Returns the number in strict JSON form, which is what Gson writes.
     *
     * @return the JSON text, such as {@code 31}
     */
    @Override
    public String toString() {
        return jsonText;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PreservedNumber that && number().equals(that.number());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(number());
    }
}
