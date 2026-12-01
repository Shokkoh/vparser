package com.shokkoh.vparser;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * An immutable JSON5 number that keeps the exact text it was written with.
 *
 * <p>{@link #raw()} returns the source form ({@code 0x1F}, {@code .5}, {@code +3}, {@code 1e-7},
 * {@code -Infinity}, {@code NaN}, ...), and the JSON5 writer prints it unchanged. Conversion methods
 * read the value lazily. Equality is numeric: {@code 0x10}, {@code 16}, {@code 16.0} and
 * {@code 1.6e1} are equal, {@code NaN} equals {@code NaN}, and {@code -0} equals {@code 0}.
 */
public final class Json5Number extends Json5Value {

    static final byte INTEGER = 0;
    static final byte DECIMAL = 1;
    static final byte HEX = 2;
    static final byte INFINITY = 3;
    static final byte NAN = 4;

    private final String raw;
    private final byte kind;
    private Object canonical;

    Json5Number(String raw, byte kind, List<Comment> comments, SourcePosition position) {
        super(comments, position);
        this.raw = raw;
        this.kind = kind;
    }

    /**
     * Creates a number from an {@code int}.
     *
     * @param value the value
     * @return the number
     */
    public static Json5Number of(int value) {
        return new Json5Number(Integer.toString(value), INTEGER, NO_COMMENTS, SourcePosition.UNKNOWN);
    }

    /**
     * Creates a number from a {@code long}.
     *
     * @param value the value
     * @return the number
     */
    public static Json5Number of(long value) {
        return new Json5Number(Long.toString(value), INTEGER, NO_COMMENTS, SourcePosition.UNKNOWN);
    }

    /**
     * Creates a number from a {@code double}. {@code NaN} and the infinities become the JSON5
     * literals {@code NaN}, {@code Infinity} and {@code -Infinity}.
     *
     * @param value the value
     * @return the number
     */
    public static Json5Number of(double value) {
        if (Double.isNaN(value)) {
            return new Json5Number("NaN", NAN, NO_COMMENTS, SourcePosition.UNKNOWN);
        }
        if (Double.isInfinite(value)) {
            return new Json5Number(value > 0 ? "Infinity" : "-Infinity", INFINITY, NO_COMMENTS,
                    SourcePosition.UNKNOWN);
        }
        return new Json5Number(Double.toString(value), DECIMAL, NO_COMMENTS, SourcePosition.UNKNOWN);
    }

    /**
     * Creates a number from a {@link BigInteger}.
     *
     * @param value the value
     * @return the number
     */
    public static Json5Number of(BigInteger value) {
        return new Json5Number(value.toString(), INTEGER, NO_COMMENTS, SourcePosition.UNKNOWN);
    }

    /**
     * Creates a number from a {@link BigDecimal}, keeping its scale.
     *
     * @param value the value
     * @return the number
     */
    public static Json5Number of(BigDecimal value) {
        String text = value.toString();
        boolean integral = text.indexOf('.') < 0 && text.indexOf('E') < 0;
        return new Json5Number(text, integral ? INTEGER : DECIMAL, NO_COMMENTS, SourcePosition.UNKNOWN);
    }

    /**
     * Creates a number from JSON5 number text, such as {@code 0xFF}, {@code .5} or {@code -Infinity}.
     *
     * @param text the number text, without surrounding whitespace
     * @return the number, keeping the text as its raw form
     * @throws IllegalArgumentException if the text is not exactly one JSON5 number
     */
    public static Json5Number ofRaw(String text) {
        Objects.requireNonNull(text, "text");
        ParseResult result = VParser.tryParse(text, ParseOptions.builder().failFast(true).captureComments(false)
                .trackPositions(false).build());
        if (result.isSuccess() && result.value().orElseThrow() instanceof Json5Number number
                && number.raw.length() == text.length()) {
            return number;
        }
        throw new IllegalArgumentException("Not a JSON5 number: " + text);
    }

    @Override
    public Json5Type type() {
        return Json5Type.NUMBER;
    }

    /**
     * Returns the number exactly as written.
     *
     * @return the raw text
     */
    public String raw() {
        return raw;
    }

    /**
     * Tells whether the number was written in hexadecimal ({@code 0x...}).
     *
     * @return {@code true} for hexadecimal numbers
     */
    public boolean isHexadecimal() {
        return kind == HEX;
    }

    /**
     * Tells whether the number was written as an integer: hexadecimal, or decimal without a
     * fraction or an exponent.
     *
     * @return {@code true} for integer text
     */
    public boolean isIntegral() {
        return kind == INTEGER || kind == HEX;
    }

    /**
     * Tells whether the number is {@code NaN}.
     *
     * @return {@code true} for {@code NaN}
     */
    public boolean isNaN() {
        return kind == NAN;
    }

    /**
     * Tells whether the number is {@code Infinity} or {@code -Infinity}.
     *
     * @return {@code true} for an infinity
     */
    public boolean isInfinite() {
        return kind == INFINITY;
    }

    /**
     * Tells whether the number is neither {@code NaN} nor an infinity.
     *
     * @return {@code true} for finite numbers
     */
    public boolean isFinite() {
        return kind != NAN && kind != INFINITY;
    }

    private boolean negative() {
        return raw.charAt(0) == '-';
    }

    private BigInteger hexValue() {
        int start = raw.charAt(0) == '-' || raw.charAt(0) == '+' ? 3 : 2;
        BigInteger magnitude = new BigInteger(raw.substring(start), 16);
        return negative() ? magnitude.negate() : magnitude;
    }

    /**
     * Returns the value as a {@code double}, rounding when needed.
     *
     * @return the value
     */
    public double doubleValue() {
        return switch (kind) {
            case NAN -> Double.NaN;
            case INFINITY -> negative() ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
            case HEX -> hexValue().doubleValue();
            default -> Double.parseDouble(raw);
        };
    }

    /**
     * Returns the value as a {@code float}, rounding when needed.
     *
     * @return the value
     */
    public float floatValue() {
        return kind == INTEGER || kind == DECIMAL ? Float.parseFloat(raw) : (float) doubleValue();
    }

    /**
     * Returns the value as a {@code long}. Fractions are truncated toward zero, values outside the
     * {@code long} range are clamped to {@link Long#MIN_VALUE} or {@link Long#MAX_VALUE}, and
     * {@code NaN} becomes 0.
     *
     * @return the value
     */
    public long longValue() {
        switch (kind) {
            case INTEGER:
                try {
                    return Long.parseLong(raw);
                } catch (NumberFormatException overflow) {
                    return negative() ? Long.MIN_VALUE : Long.MAX_VALUE;
                }
            case HEX:
                BigInteger hex = hexValue();
                if (hex.bitLength() > 63) {
                    return hex.signum() < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
                }
                return hex.longValue();
            case DECIMAL:
                double approximate = doubleValue();
                if (Math.abs(approximate) < 1.0) {
                    return 0L;
                }
                if (Math.abs(approximate) >= 0x1p63) {
                    return (long) approximate;
                }
                try {
                    return new BigDecimal(raw).longValue();
                } catch (NumberFormatException | ArithmeticException tooLarge) {
                    return (long) approximate;
                }
            default:
                return (long) doubleValue();
        }
    }

    /**
     * Returns the value as an {@code int}, with the same rules as {@link #longValue()} and clamping
     * to the {@code int} range.
     *
     * @return the value
     */
    public int intValue() {
        if (kind == INTEGER) {
            try {
                return Integer.parseInt(raw);
            } catch (NumberFormatException overflow) {
                return clampToInt(longValue());
            }
        }
        return clampToInt(longValue());
    }

    private static int clampToInt(long value) {
        if (value > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return value < Integer.MIN_VALUE ? Integer.MIN_VALUE : (int) value;
    }

    /**
     * Returns the exact value as a {@link BigDecimal}.
     *
     * @return the value
     * @throws ArithmeticException if the number is {@code NaN} or infinite
     */
    public BigDecimal bigDecimalValue() {
        return switch (kind) {
            case NAN, INFINITY -> throw new ArithmeticException(raw + " has no exact decimal value");
            case HEX -> new BigDecimal(hexValue());
            default -> new BigDecimal(raw);
        };
    }

    /**
     * Returns the value as a {@link BigInteger}, truncating any fraction toward zero.
     *
     * @return the value
     * @throws ArithmeticException if the number is {@code NaN} or infinite
     */
    public BigInteger bigIntegerValue() {
        return switch (kind) {
            case HEX -> hexValue();
            case INTEGER -> new BigInteger(raw);
            default -> bigDecimalValue().toBigInteger();
        };
    }

    /**
     * Returns the value as a standard Java number: {@link Integer}, {@link Long} or {@link BigInteger}
     * for integer text, and {@link Double} otherwise.
     *
     * @return the value
     */
    public Number toNumber() {
        if (kind == INTEGER || kind == HEX) {
            BigInteger value = bigIntegerValue();
            int bits = value.bitLength();
            if (bits < 32) {
                return value.intValue();
            }
            return bits < 64 ? (Number) value.longValue() : value;
        }
        return doubleValue();
    }

    /**
     * Returns the number as text that strict JSON accepts: no {@code +} sign, no hexadecimal, and no
     * leading or trailing decimal point. Decimal text is otherwise kept as written.
     *
     * @return the strict JSON text
     * @throws ArithmeticException if the number is {@code NaN} or infinite, which JSON cannot represent
     */
    public String toStrictJsonText() {
        switch (kind) {
            case NAN:
            case INFINITY:
                throw new ArithmeticException(raw + " cannot be written as strict JSON");
            case HEX:
                return hexValue().toString().equals("0") && negative() ? "-0" : hexValue().toString();
            default:
                return normalizeDecimal(raw);
        }
    }

    static String normalizeDecimal(String text) {
        int start = text.charAt(0) == '+' ? 1 : 0;
        boolean negative = text.charAt(0) == '-';
        int bodyStart = negative ? 1 : start;
        int point = text.indexOf('.');
        boolean simple = start == 0 && (point < 0 || point > bodyStart && point + 1 < text.length()
                && Character.isDigit(text.charAt(point + 1)));
        if (simple) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length() + 1);
        if (negative) {
            out.append('-');
        }
        for (int i = bodyStart; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '.') {
                if (i == bodyStart) {
                    out.append('0');
                }
                boolean digitFollows = i + 1 < text.length() && Character.isDigit(text.charAt(i + 1));
                if (digitFollows) {
                    out.append('.');
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private Object canonical() {
        Object c = canonical;
        if (c == null) {
            if (kind == NAN) {
                c = "NaN";
            } else if (kind == INFINITY) {
                c = negative() ? "-Infinity" : "Infinity";
            } else {
                try {
                    c = bigDecimalValue().stripTrailingZeros();
                } catch (NumberFormatException | ArithmeticException tooLarge) {
                    c = doubleValue();
                }
            }
            canonical = c;
        }
        return c;
    }

    @Override
    public Json5Number withComments(List<Comment> comments) {
        return new Json5Number(raw, kind, copyComments(comments), position());
    }

    @Override
    public Json5Number withComments(Comment... comments) {
        return withComments(Arrays.asList(comments));
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Json5Number that)) {
            return false;
        }
        return raw.equals(that.raw) || canonical().equals(that.canonical());
    }

    @Override
    public int hashCode() {
        return canonical().hashCode();
    }
}
