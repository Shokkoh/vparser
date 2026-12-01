package com.shokkoh.vparser;

/**
 * A location inside a parsed JSON5 document.
 *
 * <p>Lines and columns are 1-based. Columns count UTF-16 code units from the start of the line,
 * which matches what most editors show for text without supplementary characters. The offset is the
 * 0-based index of the first character in the source text. Values built by code instead of parsed
 * from text use {@link #UNKNOWN}.
 *
 * @param line   1-based line number, or 0 when unknown
 * @param column 1-based column number, or 0 when unknown
 * @param offset 0-based character offset, or -1 when unknown
 */
public record SourcePosition(int line, int column, int offset) {

    /** The position of values that were not parsed from text. */
    public static final SourcePosition UNKNOWN = new SourcePosition(0, 0, -1);

    /**
     * Tells whether this position points into real source text.
     *
     * @return {@code true} unless this is {@link #UNKNOWN}
     */
    public boolean isKnown() {
        return offset >= 0;
    }

    /**
     * Returns a short human-readable form such as {@code line 3, column 7}.
     *
     * @return the formatted position, or {@code unknown position}
     */
    @Override
    public String toString() {
        return isKnown() ? "line " + line + ", column " + column : "unknown position";
    }
}
