package com.shokkoh.vparser;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** An immutable JSON5 string. Equality compares the text only. */
public final class Json5String extends Json5Value {

    private static final Json5String EMPTY = new Json5String("", NO_COMMENTS, SourcePosition.UNKNOWN);

    private final String value;

    Json5String(String value, List<Comment> comments, SourcePosition position) {
        super(comments, position);
        this.value = value;
    }

    /**
     * Creates a string value.
     *
     * @param value the text
     * @return the value
     */
    public static Json5String of(String value) {
        Objects.requireNonNull(value, "value");
        return value.isEmpty() ? EMPTY : new Json5String(value, NO_COMMENTS, SourcePosition.UNKNOWN);
    }

    @Override
    public Json5Type type() {
        return Json5Type.STRING;
    }

    /**
     * Returns the text, with every escape sequence already resolved.
     *
     * @return the text
     */
    public String value() {
        return value;
    }

    @Override
    public Json5String withComments(List<Comment> comments) {
        return new Json5String(value, copyComments(comments), position());
    }

    @Override
    public Json5String withComments(Comment... comments) {
        return withComments(Arrays.asList(comments));
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Json5String that && value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
