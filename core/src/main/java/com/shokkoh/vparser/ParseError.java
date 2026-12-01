package com.shokkoh.vparser;

import java.util.Objects;

/**
 * One problem found while parsing.
 *
 * @param position where the problem was found
 * @param message  what is wrong, for example {@code Unexpected ']'}
 * @param expected what the parser expected instead, for example {@code a value}; empty when not
 *     applicable
 */
public record ParseError(SourcePosition position, String message, String expected) {

    /**
     * Creates an error.
     *
     * @param position where the problem was found
     * @param message  what is wrong
     * @param expected what was expected, or an empty string
     */
    public ParseError {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(expected, "expected");
    }

    /**
     * Returns the error as {@code line L, column C: message (expected ...)}.
     *
     * @return the formatted error
     */
    @Override
    public String toString() {
        String text = position + ": " + message;
        return expected.isEmpty() ? text : text + " (expected " + expected + ")";
    }
}
