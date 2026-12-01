package com.shokkoh.vparser;

import java.util.List;
import java.util.Optional;

/**
 * The outcome of {@link Json5Reader#tryParse(String)}: a tree, errors, or a partial tree with errors.
 *
 * <p>When the parser recovers from errors it still builds the parts of the tree it could read, which
 * is useful for editors and for reporting several problems at once.
 */
public final class ParseResult {

    private final Json5Value value;
    private final List<ParseError> errors;
    private final String sourceName;

    ParseResult(Json5Value value, List<ParseError> errors, String sourceName) {
        this.value = value;
        this.errors = List.copyOf(errors);
        this.sourceName = sourceName;
    }

    /**
     * Tells whether the text was valid.
     *
     * @return {@code true} when there are no errors
     */
    public boolean isSuccess() {
        return errors.isEmpty();
    }

    /**
     * Returns the parsed tree. When there were errors this is the partial tree, if any.
     *
     * @return the tree, or empty
     */
    public Optional<Json5Value> value() {
        return Optional.ofNullable(value);
    }

    /**
     * Returns the errors in source order.
     *
     * @return an unmodifiable list, empty on success
     */
    public List<ParseError> errors() {
        return errors;
    }

    /**
     * Returns the tree or throws the collected errors.
     *
     * @return the tree
     * @throws Json5ParseException if there were errors
     */
    public Json5Value orElseThrow() {
        if (!errors.isEmpty()) {
            throw new Json5ParseException(sourceName, errors);
        }
        return value;
    }
}
