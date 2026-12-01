package com.shokkoh.vparser;

import java.util.Objects;

/**
 * Immutable parser settings. Start from {@link #defaults()} or {@link #builder()}.
 *
 * <p>Defaults: collect up to 20 errors, maximum nesting depth 512, no input size limit, comments
 * captured, positions tracked, duplicate keys resolved with the last value winning.
 */
public final class ParseOptions {

    /** What to do when an object repeats a key. */
    public enum DuplicateKeys {
        /** Keep the first position of the key and the last value, like JavaScript. */
        LAST_WINS,
        /** Keep the first value and ignore later ones. */
        FIRST_WINS,
        /** Report a parse error. */
        ERROR
    }

    private static final ParseOptions DEFAULTS = builder().build();

    private final boolean failFast;
    private final int maxErrors;
    private final int maxDepth;
    private final long maxInputLength;
    private final boolean captureComments;
    private final boolean trackPositions;
    private final DuplicateKeys duplicateKeys;

    private ParseOptions(Builder builder) {
        this.failFast = builder.failFast;
        this.maxErrors = builder.maxErrors;
        this.maxDepth = builder.maxDepth;
        this.maxInputLength = builder.maxInputLength;
        this.captureComments = builder.captureComments;
        this.trackPositions = builder.trackPositions;
        this.duplicateKeys = builder.duplicateKeys;
    }

    /**
     * Returns the default settings.
     *
     * @return the defaults
     */
    public static ParseOptions defaults() {
        return DEFAULTS;
    }

    /**
     * Starts a builder with the default settings.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Starts a builder holding these settings.
     *
     * @return a new builder
     */
    public Builder toBuilder() {
        Builder builder = new Builder();
        builder.failFast = failFast;
        builder.maxErrors = maxErrors;
        builder.maxDepth = maxDepth;
        builder.maxInputLength = maxInputLength;
        builder.captureComments = captureComments;
        builder.trackPositions = trackPositions;
        builder.duplicateKeys = duplicateKeys;
        return builder;
    }

    /**
     * Tells whether parsing stops at the first error.
     *
     * @return {@code true} in fail-fast mode
     */
    public boolean failFast() {
        return failFast;
    }

    /**
     * Returns how many errors are collected before parsing stops.
     *
     * @return the error limit
     */
    public int maxErrors() {
        return maxErrors;
    }

    /**
     * Returns the deepest allowed nesting of objects and arrays.
     *
     * @return the depth limit
     */
    public int maxDepth() {
        return maxDepth;
    }

    /**
     * Returns the longest accepted input, in characters.
     *
     * @return the size limit
     */
    public long maxInputLength() {
        return maxInputLength;
    }

    /**
     * Tells whether comments are attached to the tree.
     *
     * @return {@code true} when comments are kept
     */
    public boolean captureComments() {
        return captureComments;
    }

    /**
     * Tells whether values record their source position.
     *
     * @return {@code true} when positions are kept
     */
    public boolean trackPositions() {
        return trackPositions;
    }

    /**
     * Returns the duplicate key policy.
     *
     * @return the policy
     */
    public DuplicateKeys duplicateKeys() {
        return duplicateKeys;
    }

    /** A mutable builder for {@link ParseOptions}. */
    public static final class Builder {

        private boolean failFast;
        private int maxErrors = 20;
        private int maxDepth = 512;
        private long maxInputLength = Long.MAX_VALUE;
        private boolean captureComments = true;
        private boolean trackPositions = true;
        private DuplicateKeys duplicateKeys = DuplicateKeys.LAST_WINS;

        private Builder() {
        }

        /**
         * Stops at the first error instead of recovering and collecting more.
         *
         * @param value {@code true} for fail-fast mode
         * @return this builder
         */
        public Builder failFast(boolean value) {
            this.failFast = value;
            return this;
        }

        /**
         * Sets how many errors are collected before parsing stops.
         *
         * @param value at least 1
         * @return this builder
         */
        public Builder maxErrors(int value) {
            if (value < 1) {
                throw new IllegalArgumentException("maxErrors must be at least 1");
            }
            this.maxErrors = value;
            return this;
        }

        /**
         * Sets the deepest allowed nesting of objects and arrays. Deeper input is rejected with an
         * error instead of risking a stack overflow.
         *
         * @param value at least 1
         * @return this builder
         */
        public Builder maxDepth(int value) {
            if (value < 1) {
                throw new IllegalArgumentException("maxDepth must be at least 1");
            }
            this.maxDepth = value;
            return this;
        }

        /**
         * Sets the longest accepted input, in characters. Readers and files stop reading as soon as
         * the limit is passed.
         *
         * @param value at least 1
         * @return this builder
         */
        public Builder maxInputLength(long value) {
            if (value < 1) {
                throw new IllegalArgumentException("maxInputLength must be at least 1");
            }
            this.maxInputLength = value;
            return this;
        }

        /**
         * Chooses whether comments are attached to the tree. Turning it off saves a little memory.
         *
         * @param value {@code true} to keep comments
         * @return this builder
         */
        public Builder captureComments(boolean value) {
            this.captureComments = value;
            return this;
        }

        /**
         * Chooses whether values record their source position.
         *
         * @param value {@code true} to keep positions
         * @return this builder
         */
        public Builder trackPositions(boolean value) {
            this.trackPositions = value;
            return this;
        }

        /**
         * Sets the duplicate key policy.
         *
         * @param value the policy
         * @return this builder
         */
        public Builder duplicateKeys(DuplicateKeys value) {
            this.duplicateKeys = Objects.requireNonNull(value, "duplicateKeys");
            return this;
        }

        /**
         * Builds the immutable settings.
         *
         * @return the settings
         */
        public ParseOptions build() {
            return new ParseOptions(this);
        }
    }
}
