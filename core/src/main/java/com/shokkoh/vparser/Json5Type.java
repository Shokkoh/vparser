package com.shokkoh.vparser;

/** The kind of a {@link Json5Value}. */
public enum Json5Type {
    /** A {@link Json5Object}. */
    OBJECT,
    /** A {@link Json5Array}. */
    ARRAY,
    /** A {@link Json5String}. */
    STRING,
    /** A {@link Json5Number}. */
    NUMBER,
    /** A {@link Json5Boolean}. */
    BOOLEAN,
    /** A {@link Json5Null}. */
    NULL;

    String article() {
        return this == OBJECT || this == ARRAY ? "an " + name().toLowerCase() : "a " + name().toLowerCase();
    }
}
