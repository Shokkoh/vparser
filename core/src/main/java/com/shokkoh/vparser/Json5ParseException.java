package com.shokkoh.vparser;

import java.io.Serial;
import java.util.List;

/**
 * Thrown when text is not valid JSON5. It carries every error the parser collected, in source order.
 */
public final class Json5ParseException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final int LISTED_ERRORS = 10;

    private final transient List<ParseError> errors;
    private final String sourceName;

    /**
     * Creates the exception.
     *
     * @param sourceName a name for the input such as a file name, or {@code null}
     * @param errors     the errors, at least one
     */
    public Json5ParseException(String sourceName, List<ParseError> errors) {
        super(format(sourceName, errors));
        this.errors = List.copyOf(errors);
        this.sourceName = sourceName;
    }

    private static String format(String sourceName, List<ParseError> errors) {
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("errors must not be empty");
        }
        StringBuilder text = new StringBuilder("Invalid JSON5");
        if (sourceName != null) {
            text.append(" in ").append(sourceName);
        }
        if (errors.size() == 1) {
            return text.append(" at ").append(errors.get(0)).toString();
        }
        text.append(": ").append(errors.size()).append(" errors");
        for (int i = 0; i < Math.min(LISTED_ERRORS, errors.size()); i++) {
            text.append(System.lineSeparator()).append("  ").append(errors.get(i));
        }
        if (errors.size() > LISTED_ERRORS) {
            text.append(System.lineSeparator()).append("  ... and ").append(errors.size() - LISTED_ERRORS)
                    .append(" more");
        }
        return text.toString();
    }

    /**
     * Returns every collected error in source order.
     *
     * @return an unmodifiable, non-empty list
     */
    public List<ParseError> errors() {
        return errors;
    }

    /**
     * Returns the first error.
     *
     * @return the first error
     */
    public ParseError firstError() {
        return errors.get(0);
    }

    /**
     * Returns the name given to the input.
     *
     * @return the source name, or {@code null}
     */
    public String sourceName() {
        return sourceName;
    }
}
