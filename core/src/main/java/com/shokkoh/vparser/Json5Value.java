package com.shokkoh.vparser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * An immutable node of a JSON5 document tree.
 *
 * <p>Every value can carry comments, which the writer prints above the value (or above the object
 * member that holds it), and the position where the parser found it. Comments and positions never
 * take part in {@link #equals(Object)}: two trees are equal when they hold the same data.
 *
 * <p>The tree is a closed hierarchy, so a {@code switch} over the subclasses is exhaustive:
 * {@link Json5Object}, {@link Json5Array}, {@link Json5String}, {@link Json5Number},
 * {@link Json5Boolean} and {@link Json5Null}.
 */
public abstract sealed class Json5Value
        permits Json5Object, Json5Array, Json5String, Json5Number, Json5Boolean, Json5Null {

    static final List<Comment> NO_COMMENTS = List.of();

    private final List<Comment> comments;
    private final SourcePosition position;

    Json5Value(List<Comment> comments, SourcePosition position) {
        this.comments = comments;
        this.position = position;
    }

    static List<Comment> copyComments(List<Comment> comments) {
        Objects.requireNonNull(comments, "comments");
        return comments.isEmpty() ? NO_COMMENTS : List.copyOf(comments);
    }

    /**
     * Returns the kind of this value.
     *
     * @return the type
     */
    public abstract Json5Type type();

    /**
     * Returns the comments attached to this value, in source order.
     *
     * @return an unmodifiable list, empty when there are none
     */
    public final List<Comment> comments() {
        return comments;
    }

    /**
     * Returns where the parser found this value.
     *
     * @return the position, or {@link SourcePosition#UNKNOWN} for values built by code or parsed
     *     with position tracking turned off
     */
    public final SourcePosition position() {
        return position;
    }

    /**
     * Returns a copy of this value whose comments are replaced by the given ones.
     *
     * @param comments the new comments
     * @return a value equal to this one with the new comments
     */
    public abstract Json5Value withComments(List<Comment> comments);

    /**
     * Returns a copy of this value whose comments are replaced by the given ones.
     *
     * @param comments the new comments
     * @return a value equal to this one with the new comments
     */
    public Json5Value withComments(Comment... comments) {
        return withComments(Arrays.asList(comments));
    }

    /**
     * Returns a copy of this value with line comments appended, one per argument.
     *
     * @param lines the comment texts
     * @return a value equal to this one with the extra comments
     */
    public Json5Value withLineComments(String... lines) {
        List<Comment> merged = new ArrayList<>(comments);
        for (String line : lines) {
            merged.add(Comment.line(line));
        }
        return withComments(merged);
    }

    /**
     * Returns a copy of this value with comments appended after the existing ones.
     *
     * @param extra the comments to append
     * @return a value equal to this one with the extra comments
     */
    public Json5Value withAddedComments(List<Comment> extra) {
        if (extra.isEmpty()) {
            return this;
        }
        List<Comment> merged = new ArrayList<>(comments.size() + extra.size());
        merged.addAll(comments);
        merged.addAll(extra);
        return withComments(merged);
    }

    /**
     * Tells whether this value is an object.
     *
     * @return {@code true} for a {@link Json5Object}
     */
    public final boolean isObject() {
        return this instanceof Json5Object;
    }

    /**
     * Tells whether this value is an array.
     *
     * @return {@code true} for a {@link Json5Array}
     */
    public final boolean isArray() {
        return this instanceof Json5Array;
    }

    /**
     * Tells whether this value is a string.
     *
     * @return {@code true} for a {@link Json5String}
     */
    public final boolean isString() {
        return this instanceof Json5String;
    }

    /**
     * Tells whether this value is a number.
     *
     * @return {@code true} for a {@link Json5Number}
     */
    public final boolean isNumber() {
        return this instanceof Json5Number;
    }

    /**
     * Tells whether this value is a boolean.
     *
     * @return {@code true} for a {@link Json5Boolean}
     */
    public final boolean isBoolean() {
        return this instanceof Json5Boolean;
    }

    /**
     * Tells whether this value is {@code null}.
     *
     * @return {@code true} for a {@link Json5Null}
     */
    public final boolean isNull() {
        return this instanceof Json5Null;
    }

    /**
     * Returns this value as an object.
     *
     * @return this value
     * @throws IllegalStateException if this value is not an object; the message names its position
     */
    public final Json5Object asObject() {
        if (this instanceof Json5Object object) {
            return object;
        }
        throw mismatch(Json5Type.OBJECT);
    }

    /**
     * Returns this value as an array.
     *
     * @return this value
     * @throws IllegalStateException if this value is not an array; the message names its position
     */
    public final Json5Array asArray() {
        if (this instanceof Json5Array array) {
            return array;
        }
        throw mismatch(Json5Type.ARRAY);
    }

    /**
     * Returns this value as a string node.
     *
     * @return this value
     * @throws IllegalStateException if this value is not a string; the message names its position
     */
    public final Json5String asString() {
        if (this instanceof Json5String string) {
            return string;
        }
        throw mismatch(Json5Type.STRING);
    }

    /**
     * Returns this value as a number.
     *
     * @return this value
     * @throws IllegalStateException if this value is not a number; the message names its position
     */
    public final Json5Number asNumber() {
        if (this instanceof Json5Number number) {
            return number;
        }
        throw mismatch(Json5Type.NUMBER);
    }

    /**
     * Returns this value as a boolean node.
     *
     * @return this value
     * @throws IllegalStateException if this value is not a boolean; the message names its position
     */
    public final Json5Boolean asBoolean() {
        if (this instanceof Json5Boolean bool) {
            return bool;
        }
        throw mismatch(Json5Type.BOOLEAN);
    }

    private IllegalStateException mismatch(Json5Type expected) {
        String where = position.isKnown() ? " at " + position : "";
        return new IllegalStateException("Expected " + expected.article() + " but found "
                + type().article() + where);
    }

    /**
     * Returns the value as compact JSON5 text, mainly for debugging.
     *
     * @return the compact text
     */
    @Override
    public String toString() {
        return VParser.write(this, WriteOptions.compact());
    }
}
