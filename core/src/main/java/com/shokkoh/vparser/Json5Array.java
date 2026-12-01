package com.shokkoh.vparser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * An immutable JSON5 array.
 *
 * <p>Equality compares elements in order and ignores comments and positions.
 */
public final class Json5Array extends Json5Value implements Iterable<Json5Value> {

    private static final Json5Array EMPTY = new Json5Array(new ArrayList<>(), NO_COMMENTS, NO_COMMENTS,
            SourcePosition.UNKNOWN);

    private final List<Json5Value> elements;
    private final List<Comment> innerComments;

    Json5Array(ArrayList<Json5Value> elements, List<Comment> comments, List<Comment> innerComments,
            SourcePosition position) {
        super(comments, position);
        this.elements = Collections.unmodifiableList(elements);
        this.innerComments = innerComments;
    }

    /**
     * Returns the empty array.
     *
     * @return an array without elements or comments
     */
    public static Json5Array empty() {
        return EMPTY;
    }

    /**
     * Creates an array from values.
     *
     * @param values the elements
     * @return the array
     */
    public static Json5Array of(Json5Value... values) {
        return of(Arrays.asList(values));
    }

    /**
     * Creates an array from values.
     *
     * @param values the elements
     * @return the array
     */
    public static Json5Array of(Collection<? extends Json5Value> values) {
        ArrayList<Json5Value> copy = new ArrayList<>(values.size());
        for (Json5Value value : values) {
            copy.add(Objects.requireNonNull(value, "element"));
        }
        return new Json5Array(copy, NO_COMMENTS, NO_COMMENTS, SourcePosition.UNKNOWN);
    }

    /**
     * Starts building an array.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    @Override
    public Json5Type type() {
        return Json5Type.ARRAY;
    }

    /**
     * Returns the number of elements.
     *
     * @return the element count
     */
    public int size() {
        return elements.size();
    }

    /**
     * Tells whether the array has no elements.
     *
     * @return {@code true} when empty
     */
    public boolean isEmpty() {
        return elements.isEmpty();
    }

    /**
     * Returns an element.
     *
     * @param index the 0-based index
     * @return the element
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    public Json5Value get(int index) {
        return elements.get(index);
    }

    /**
     * Returns the elements.
     *
     * @return an unmodifiable list
     */
    public List<Json5Value> elements() {
        return elements;
    }

    /**
     * Returns the elements as a stream.
     *
     * @return a sequential stream
     */
    public Stream<Json5Value> stream() {
        return elements.stream();
    }

    @Override
    public Iterator<Json5Value> iterator() {
        return elements.iterator();
    }

    /**
     * Returns the comments written inside the brackets after the last element.
     *
     * @return an unmodifiable list, empty when there are none
     */
    public List<Comment> innerComments() {
        return innerComments;
    }

    /**
     * Returns a copy with an element replaced.
     *
     * @param index the 0-based index
     * @param value the new element
     * @return the new array
     */
    public Json5Array with(int index, Json5Value value) {
        ArrayList<Json5Value> copy = new ArrayList<>(elements);
        copy.set(index, Objects.requireNonNull(value, "value"));
        return new Json5Array(copy, comments(), innerComments, position());
    }

    /**
     * Returns a copy with an element appended.
     *
     * @param value the new element
     * @return the new array
     */
    public Json5Array withAppended(Json5Value value) {
        ArrayList<Json5Value> copy = new ArrayList<>(elements.size() + 1);
        copy.addAll(elements);
        copy.add(Objects.requireNonNull(value, "value"));
        return new Json5Array(copy, comments(), innerComments, position());
    }

    /**
     * Returns a copy whose inner comments are replaced.
     *
     * @param comments the comments written after the last element
     * @return the new array
     */
    public Json5Array withInnerComments(List<Comment> comments) {
        return new Json5Array(new ArrayList<>(elements), comments(), copyComments(comments), position());
    }

    @Override
    public Json5Array withComments(List<Comment> comments) {
        return new Json5Array(new ArrayList<>(elements), copyComments(comments), innerComments, position());
    }

    @Override
    public Json5Array withComments(Comment... comments) {
        return withComments(Arrays.asList(comments));
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Json5Array that && elements.equals(that.elements);
    }

    @Override
    public int hashCode() {
        return elements.hashCode();
    }

    /** A mutable builder for {@link Json5Array}. Not thread-safe. */
    public static final class Builder {

        private final ArrayList<Json5Value> elements = new ArrayList<>();
        private final List<Comment> comments = new ArrayList<>();
        private final List<Comment> innerComments = new ArrayList<>();

        private Builder() {
        }

        /**
         * Appends an element.
         *
         * @param value the element
         * @return this builder
         */
        public Builder add(Json5Value value) {
            elements.add(Objects.requireNonNull(value, "value"));
            return this;
        }

        /**
         * Appends an element with comments printed above it.
         *
         * @param value    the element
         * @param comments the comments; they replace the value's own comments
         * @return this builder
         */
        public Builder add(Json5Value value, Comment... comments) {
            return add(value.withComments(comments));
        }

        /**
         * Appends a string element.
         *
         * @param value the string
         * @return this builder
         */
        public Builder add(String value) {
            return add(Json5String.of(value));
        }

        /**
         * Appends a number element.
         *
         * @param value the number
         * @return this builder
         */
        public Builder add(long value) {
            return add(Json5Number.of(value));
        }

        /**
         * Appends a number element.
         *
         * @param value the number
         * @return this builder
         */
        public Builder add(double value) {
            return add(Json5Number.of(value));
        }

        /**
         * Appends a boolean element.
         *
         * @param value the boolean
         * @return this builder
         */
        public Builder add(boolean value) {
            return add(Json5Boolean.of(value));
        }

        /**
         * Adds comments printed above the array itself.
         *
         * @param extra the comments
         * @return this builder
         */
        public Builder comment(Comment... extra) {
            comments.addAll(Arrays.asList(extra));
            return this;
        }

        /**
         * Adds comments printed inside the brackets after the last element.
         *
         * @param extra the comments
         * @return this builder
         */
        public Builder innerComment(Comment... extra) {
            innerComments.addAll(Arrays.asList(extra));
            return this;
        }

        /**
         * Builds the immutable array.
         *
         * @return the array
         */
        public Json5Array build() {
            return new Json5Array(new ArrayList<>(elements), copyComments(comments), copyComments(innerComments),
                    SourcePosition.UNKNOWN);
        }
    }
}
