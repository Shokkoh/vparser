package com.shokkoh.vparser;

/** The two comment forms of JSON5. */
public enum CommentStyle {
    /** A comment that runs from {@code //} to the end of the line. */
    LINE,
    /** A comment between <code>/*</code> and <code>*&#47;</code>, which may span several lines. */
    BLOCK
}
