package com.shokkoh.vparser;

import java.util.Arrays;
import java.util.List;

/** An immutable JSON5 boolean. Equality compares the value only. */
public final class Json5Boolean extends Json5Value {

    /** The value {@code true} without comments. */
    public static final Json5Boolean TRUE = new Json5Boolean(true, NO_COMMENTS, SourcePosition.UNKNOWN);

    /** The value {@code false} without comments. */
    public static final Json5Boolean FALSE = new Json5Boolean(false, NO_COMMENTS, SourcePosition.UNKNOWN);

    private final boolean value;

    Json5Boolean(boolean value, List<Comment> comments, SourcePosition position) {
        super(comments, position);
        this.value = value;
    }

    /**
     * Returns the boolean value without comments.
     *
     * @param value the value
     * @return {@link #TRUE} or {@link #FALSE}
     */
    public static Json5Boolean of(boolean value) {
        return value ? TRUE : FALSE;
    }

    @Override
    public Json5Type type() {
        return Json5Type.BOOLEAN;
    }

    /**
     * Returns the value.
     *
     * @return the boolean
     */
    public boolean value() {
        return value;
    }

    @Override
    public Json5Boolean withComments(List<Comment> comments) {
        return new Json5Boolean(value, copyComments(comments), position());
    }

    @Override
    public Json5Boolean withComments(Comment... comments) {
        return withComments(Arrays.asList(comments));
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Json5Boolean that && value == that.value;
    }

    @Override
    public int hashCode() {
        return Boolean.hashCode(value);
    }
}
