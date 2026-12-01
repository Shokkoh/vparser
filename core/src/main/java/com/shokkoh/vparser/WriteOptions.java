package com.shokkoh.vparser;

import java.util.Objects;

/**
 * Immutable writer settings. Start from a preset ({@link #defaults()}, {@link #compact()},
 * {@link #json()}) or from {@link #builder()}.
 *
 * <p>Defaults: pretty output with two-space indentation, {@code \n} line breaks, double quotes,
 * unquoted keys when they are valid identifiers, no trailing commas, comments written above each
 * entry, insertion key order, no final line break.
 */
public final class WriteOptions {

    /** How strings and quoted keys are quoted. */
    public enum QuoteStyle {
        /** Always {@code "..."}. */
        DOUBLE,
        /** Always {@code '...'}. Ignored in strict JSON mode. */
        SINGLE,
        /** Double quotes, unless single quotes need fewer escapes. Ignored in strict JSON mode. */
        AUTO
    }

    /** The order in which object members are written. */
    public enum KeyOrder {
        /** The order of the tree, which is the source or insertion order. */
        INSERTION,
        /** Sorted by key, comparing UTF-16 code units, so output is stable across runs. */
        SORTED
    }

    /** What strict JSON output does with {@code NaN} and infinities, which JSON cannot represent. */
    public enum NonFinite {
        /** Throw an {@link IllegalArgumentException}. */
        FAIL,
        /** Write {@code null}. */
        NULL,
        /** Write the text as a string, such as {@code "NaN"} or {@code "-Infinity"}. */
        STRING
    }

    private static final WriteOptions DEFAULTS = builder().build();
    private static final WriteOptions COMPACT = builder().pretty(false).build();
    private static final WriteOptions STRICT_JSON = builder().strictJson(true).build();

    private final boolean pretty;
    private final String indent;
    private final String lineSeparator;
    private final QuoteStyle quoteStyle;
    private final boolean unquotedKeys;
    private final boolean trailingCommas;
    private final boolean comments;
    private final KeyOrder keyOrder;
    private final boolean strictJson;
    private final NonFinite nonFinite;
    private final boolean escapeNonAscii;
    private final boolean finalNewline;

    private WriteOptions(Builder builder) {
        this.pretty = builder.pretty;
        this.indent = builder.indent;
        this.lineSeparator = builder.lineSeparator;
        this.quoteStyle = builder.quoteStyle;
        this.unquotedKeys = builder.unquotedKeys;
        this.trailingCommas = builder.trailingCommas;
        this.comments = builder.comments;
        this.keyOrder = builder.keyOrder;
        this.strictJson = builder.strictJson;
        this.nonFinite = builder.nonFinite;
        this.escapeNonAscii = builder.escapeNonAscii;
        this.finalNewline = builder.finalNewline;
    }

    /**
     * Returns pretty JSON5 with the default settings.
     *
     * @return the defaults
     */
    public static WriteOptions defaults() {
        return DEFAULTS;
    }

    /**
     * Returns compact JSON5 on one line, with comments as inline block comments.
     *
     * @return the compact preset
     */
    public static WriteOptions compact() {
        return COMPACT;
    }

    /**
     * Returns pretty strict JSON: double quotes, quoted keys, no comments, no trailing commas,
     * JSON-only escapes and numbers.
     *
     * @return the strict JSON preset
     */
    public static WriteOptions json() {
        return STRICT_JSON;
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
        builder.pretty = pretty;
        builder.indent = indent;
        builder.lineSeparator = lineSeparator;
        builder.quoteStyle = quoteStyle;
        builder.unquotedKeys = unquotedKeys;
        builder.trailingCommas = trailingCommas;
        builder.comments = comments;
        builder.keyOrder = keyOrder;
        builder.strictJson = strictJson;
        builder.nonFinite = nonFinite;
        builder.escapeNonAscii = escapeNonAscii;
        builder.finalNewline = finalNewline;
        return builder;
    }

    /**
     * Tells whether output spans several indented lines.
     *
     * @return {@code true} for pretty output
     */
    public boolean pretty() {
        return pretty;
    }

    /**
     * Returns the text used for one indentation level.
     *
     * @return spaces or tabs
     */
    public String indent() {
        return indent;
    }

    /**
     * Returns the line break used in pretty output.
     *
     * @return the line separator
     */
    public String lineSeparator() {
        return lineSeparator;
    }

    /**
     * Returns the quote style.
     *
     * @return the quote style
     */
    public QuoteStyle quoteStyle() {
        return quoteStyle;
    }

    /**
     * Tells whether keys that are valid identifiers are written without quotes.
     *
     * @return {@code true} when identifier keys are unquoted
     */
    public boolean unquotedKeys() {
        return unquotedKeys;
    }

    /**
     * Tells whether the last member or element is followed by a comma.
     *
     * @return {@code true} when trailing commas are written
     */
    public boolean trailingCommas() {
        return trailingCommas;
    }

    /**
     * Tells whether comments in the tree are written.
     *
     * @return {@code true} when comments are written
     */
    public boolean comments() {
        return comments;
    }

    /**
     * Returns the member order.
     *
     * @return the key order
     */
    public KeyOrder keyOrder() {
        return keyOrder;
    }

    /**
     * Tells whether the output is strict JSON.
     *
     * @return {@code true} for strict JSON
     */
    public boolean strictJson() {
        return strictJson;
    }

    /**
     * Returns what strict JSON output does with {@code NaN} and infinities.
     *
     * @return the policy
     */
    public NonFinite nonFinite() {
        return nonFinite;
    }

    /**
     * Tells whether characters outside ASCII are written as {@code \}{@code uXXXX} escapes.
     *
     * @return {@code true} when non-ASCII text is escaped
     */
    public boolean escapeNonAscii() {
        return escapeNonAscii;
    }

    /**
     * Tells whether the output ends with a line break.
     *
     * @return {@code true} when a final line break is written
     */
    public boolean finalNewline() {
        return finalNewline;
    }

    /** A mutable builder for {@link WriteOptions}. */
    public static final class Builder {

        private boolean pretty = true;
        private String indent = "  ";
        private String lineSeparator = "\n";
        private QuoteStyle quoteStyle = QuoteStyle.DOUBLE;
        private boolean unquotedKeys = true;
        private boolean trailingCommas;
        private boolean comments = true;
        private KeyOrder keyOrder = KeyOrder.INSERTION;
        private boolean strictJson;
        private NonFinite nonFinite = NonFinite.FAIL;
        private boolean escapeNonAscii;
        private boolean finalNewline;

        private Builder() {
        }

        /**
         * Chooses pretty (multi-line, indented) or compact (single-line) output.
         *
         * @param value {@code true} for pretty output
         * @return this builder
         */
        public Builder pretty(boolean value) {
            this.pretty = value;
            return this;
        }

        /**
         * Indents with the given number of spaces per level.
         *
         * @param spaces 0 to 16
         * @return this builder
         */
        public Builder indent(int spaces) {
            if (spaces < 0 || spaces > 16) {
                throw new IllegalArgumentException("indent must be between 0 and 16 spaces");
            }
            this.indent = " ".repeat(spaces);
            return this;
        }

        /**
         * Indents with one tab per level.
         *
         * @return this builder
         */
        public Builder indentWithTabs() {
            this.indent = "\t";
            return this;
        }

        /**
         * Sets the line break of pretty output.
         *
         * @param value {@code "\n"}, {@code "\r\n"} or {@code "\r"}
         * @return this builder
         */
        public Builder lineSeparator(String value) {
            if (!value.equals("\n") && !value.equals("\r\n") && !value.equals("\r")) {
                throw new IllegalArgumentException("lineSeparator must be \\n, \\r\\n or \\r");
            }
            this.lineSeparator = value;
            return this;
        }

        /**
         * Sets the quote style.
         *
         * @param value the quote style
         * @return this builder
         */
        public Builder quoteStyle(QuoteStyle value) {
            this.quoteStyle = Objects.requireNonNull(value, "quoteStyle");
            return this;
        }

        /**
         * Chooses whether keys that are valid ECMAScript identifiers are written without quotes.
         *
         * @param value {@code true} to unquote identifier keys
         * @return this builder
         */
        public Builder unquotedKeys(boolean value) {
            this.unquotedKeys = value;
            return this;
        }

        /**
         * Chooses whether the last member or element is followed by a comma.
         *
         * @param value {@code true} to write trailing commas
         * @return this builder
         */
        public Builder trailingCommas(boolean value) {
            this.trailingCommas = value;
            return this;
        }

        /**
         * Chooses whether comments in the tree are written.
         *
         * @param value {@code true} to write comments
         * @return this builder
         */
        public Builder comments(boolean value) {
            this.comments = value;
            return this;
        }

        /**
         * Sets the member order.
         *
         * @param value the key order
         * @return this builder
         */
        public Builder keyOrder(KeyOrder value) {
            this.keyOrder = Objects.requireNonNull(value, "keyOrder");
            return this;
        }

        /**
         * Chooses strict JSON output. It overrides quotes, unquoted keys, trailing commas and comments,
         * and converts JSON5-only numbers ({@code 0x10}, {@code .5}, {@code +1}) to JSON form.
         *
         * @param value {@code true} for strict JSON
         * @return this builder
         */
        public Builder strictJson(boolean value) {
            this.strictJson = value;
            return this;
        }

        /**
         * Sets what strict JSON output does with {@code NaN} and infinities.
         *
         * @param value the policy
         * @return this builder
         */
        public Builder nonFinite(NonFinite value) {
            this.nonFinite = Objects.requireNonNull(value, "nonFinite");
            return this;
        }

        /**
         * Chooses whether characters outside ASCII are escaped.
         *
         * @param value {@code true} to escape non-ASCII text
         * @return this builder
         */
        public Builder escapeNonAscii(boolean value) {
            this.escapeNonAscii = value;
            return this;
        }

        /**
         * Chooses whether the output ends with a line break.
         *
         * @param value {@code true} to end with a line break
         * @return this builder
         */
        public Builder finalNewline(boolean value) {
            this.finalNewline = value;
            return this;
        }

        /**
         * Builds the immutable settings.
         *
         * @return the settings
         */
        public WriteOptions build() {
            return new WriteOptions(this);
        }
    }
}
