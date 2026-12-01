package com.shokkoh.vparser;

import java.util.Objects;

/**
 * A comment attached to a value or an object member.
 *
 * <p>The text never contains the comment delimiters. When a comment is parsed, one space after
 * {@code //} or {@code /*} and one space before the closing delimiter of a block comment are
 * removed, and the writer adds them back, so comment text survives a round trip unchanged.
 *
 * <p>A line comment whose text spans several lines is written as several {@code //} lines. A block
 * comment whose text contains the closing delimiter is written as line comments.
 *
 * @param style the comment style
 * @param text  the comment text without delimiters
 */
public record Comment(CommentStyle style, String text) {

    /**
     * Creates a comment.
     *
     * @param style the comment style
     * @param text  the comment text without delimiters
     */
    public Comment {
        Objects.requireNonNull(style, "style");
        Objects.requireNonNull(text, "text");
    }

    /**
     * Creates a line comment ({@code // text}).
     *
     * @param text the comment text; line breaks produce several comment lines
     * @return the comment
     */
    public static Comment line(String text) {
        return new Comment(CommentStyle.LINE, text);
    }

    /**
     * Creates a block comment (<code>/* text *&#47;</code>).
     *
     * @param text the comment text, which may span several lines
     * @return the comment
     */
    public static Comment block(String text) {
        return new Comment(CommentStyle.BLOCK, text);
    }
}
