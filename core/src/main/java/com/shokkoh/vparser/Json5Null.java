package com.shokkoh.vparser;

import java.util.Arrays;
import java.util.List;

/** The JSON5 {@code null} value. All instances are equal. */
public final class Json5Null extends Json5Value {

    /** The {@code null} value without comments. */
    public static final Json5Null INSTANCE = new Json5Null(NO_COMMENTS, SourcePosition.UNKNOWN);

    Json5Null(List<Comment> comments, SourcePosition position) {
        super(comments, position);
    }

    /**
     * Returns the {@code null} value without comments.
     *
     * @return {@link #INSTANCE}
     */
    public static Json5Null of() {
        return INSTANCE;
    }

    @Override
    public Json5Type type() {
        return Json5Type.NULL;
    }

    @Override
    public Json5Null withComments(List<Comment> comments) {
        return new Json5Null(copyComments(comments), position());
    }

    @Override
    public Json5Null withComments(Comment... comments) {
        return withComments(Arrays.asList(comments));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Json5Null;
    }

    @Override
    public int hashCode() {
        return 0x6e756c6c;
    }
}
