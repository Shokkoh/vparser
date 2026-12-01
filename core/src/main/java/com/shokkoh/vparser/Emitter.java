package com.shokkoh.vparser;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

final class Emitter {

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private final WriteOptions options;
    private final StringBuilder out;
    private final boolean strict;
    private final boolean pretty;
    private final boolean comments;
    private final boolean trailingCommas;
    private final String newline;
    private final String indent;

    Emitter(WriteOptions options, StringBuilder out) {
        this.options = options;
        this.out = out;
        this.strict = options.strictJson();
        this.pretty = options.pretty();
        this.comments = options.comments() && !strict;
        this.trailingCommas = options.trailingCommas() && !strict;
        this.newline = options.lineSeparator();
        this.indent = options.indent();
    }

    void writeDocument(Json5Value root) {
        if (comments && !root.comments().isEmpty()) {
            writeComments(root.comments(), 0, true);
        }
        writeValue(root, 0);
        if (options.finalNewline()) {
            out.append(newline);
        }
    }

    private void indent(int level) {
        for (int i = 0; i < level; i++) {
            out.append(indent);
        }
    }

    private void writeComments(List<Comment> list, int level, boolean lineAfterEach) {
        for (Comment comment : list) {
            if (pretty) {
                for (String text : renderPretty(comment)) {
                    if (!lineAfterEach) {
                        out.append(newline);
                    }
                    indent(level);
                    out.append(text);
                    if (lineAfterEach) {
                        out.append(newline);
                    }
                }
            } else {
                String inline = renderInline(comment);
                if (inline != null) {
                    out.append(inline);
                }
            }
        }
    }

    private static List<String> renderPretty(Comment comment) {
        List<String> lines = new ArrayList<>(1);
        String text = comment.text();
        if (comment.style() == CommentStyle.BLOCK && !text.contains("*/")) {
            lines.add(text.isEmpty() ? "/**/" : "/* " + text + " */");
            return lines;
        }
        for (String part : text.split("\r\n|[\r\n\u2028\u2029]", -1)) {
            lines.add(part.isEmpty() ? "//" : "// " + part);
        }
        return lines;
    }

    private static String renderInline(Comment comment) {
        String text = comment.text();
        if (text.contains("*/")) {
            return null;
        }
        return text.isEmpty() ? "/**/" : "/* " + text + " */";
    }

    private void writeValue(Json5Value value, int level) {
        switch (value) {
            case Json5Object object -> writeObject(object, level);
            case Json5Array array -> writeArray(array, level);
            case Json5String string -> writeString(string.value());
            case Json5Number number -> writeNumber(number);
            case Json5Boolean bool -> out.append(bool.value() ? "true" : "false");
            case Json5Null ignored -> out.append("null");
        }
    }

    private Collection<Json5Object.Member> ordered(Json5Object object) {
        if (options.keyOrder() == WriteOptions.KeyOrder.INSERTION || object.size() < 2) {
            return object.members();
        }
        List<Json5Object.Member> sorted = new ArrayList<>(object.members());
        sorted.sort(Comparator.comparing(Json5Object.Member::key));
        return sorted;
    }

    private void writeObject(Json5Object object, int level) {
        boolean inner = comments && !object.innerComments().isEmpty();
        if (object.isEmpty() && !inner) {
            out.append("{}");
            return;
        }
        out.append('{');
        int remaining = object.size();
        for (Json5Object.Member member : ordered(object)) {
            remaining--;
            Json5Value value = member.value();
            if (pretty) {
                out.append(newline);
                if (comments && !value.comments().isEmpty()) {
                    writeComments(value.comments(), level + 1, true);
                }
                indent(level + 1);
            } else if (comments && !value.comments().isEmpty()) {
                writeComments(value.comments(), level + 1, true);
            }
            writeKey(member.key());
            out.append(pretty ? ": " : ":");
            writeValue(value, level + 1);
            if (remaining > 0 || trailingCommas) {
                out.append(',');
            }
        }
        close(object.innerComments(), inner, level, '}');
    }

    private void writeArray(Json5Array array, int level) {
        boolean inner = comments && !array.innerComments().isEmpty();
        if (array.isEmpty() && !inner) {
            out.append("[]");
            return;
        }
        out.append('[');
        int remaining = array.size();
        for (Json5Value value : array) {
            remaining--;
            if (pretty) {
                out.append(newline);
                if (comments && !value.comments().isEmpty()) {
                    writeComments(value.comments(), level + 1, true);
                }
                indent(level + 1);
            } else if (comments && !value.comments().isEmpty()) {
                writeComments(value.comments(), level + 1, true);
            }
            writeValue(value, level + 1);
            if (remaining > 0 || trailingCommas) {
                out.append(',');
            }
        }
        close(array.innerComments(), inner, level, ']');
    }

    private void close(List<Comment> innerComments, boolean inner, int level, char bracket) {
        if (inner) {
            writeComments(innerComments, level + 1, false);
        }
        if (pretty) {
            out.append(newline);
            indent(level);
        }
        out.append(bracket);
    }

    private void writeKey(String key) {
        if (!strict && options.unquotedKeys() && Identifiers.isIdentifierName(key)
                && !(options.escapeNonAscii() && !isAscii(key))) {
            out.append(key);
        } else {
            writeString(key);
        }
    }

    private static boolean isAscii(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) > 0x7E) {
                return false;
            }
        }
        return true;
    }

    private char quoteFor(String text) {
        if (strict) {
            return '"';
        }
        return switch (options.quoteStyle()) {
            case DOUBLE -> '"';
            case SINGLE -> '\'';
            case AUTO -> {
                int doubles = 0;
                int singles = 0;
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    if (c == '"') {
                        doubles++;
                    } else if (c == '\'') {
                        singles++;
                    }
                }
                yield doubles > singles ? '\'' : '"';
            }
        };
    }

    private boolean needsEscape(char c, char quote) {
        return c == quote || c == '\\' || c < 0x20 || c == '\u2028' || c == '\u2029' || Character.isSurrogate(c)
                || options.escapeNonAscii() && c > 0x7E;
    }

    private void writeString(String text) {
        char quote = quoteFor(text);
        out.append(quote);
        int length = text.length();
        int run = 0;
        for (int i = 0; i < length; i++) {
            char c = text.charAt(i);
            if (!needsEscape(c, quote)) {
                continue;
            }
            if (Character.isHighSurrogate(c) && !options.escapeNonAscii() && i + 1 < length
                    && Character.isLowSurrogate(text.charAt(i + 1))) {
                i++;
                continue;
            }
            out.append(text, run, i);
            run = i + 1;
            switch (c) {
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\'' -> out.append("\\'");
                default -> unicodeEscape(c);
            }
        }
        out.append(text, run, length);
        out.append(quote);
    }

    private void unicodeEscape(char c) {
        out.append('\\').append('u').append(HEX[c >> 12 & 0xF]).append(HEX[c >> 8 & 0xF]).append(HEX[c >> 4 & 0xF])
                .append(HEX[c & 0xF]);
    }

    private void writeNumber(Json5Number number) {
        if (!strict) {
            out.append(number.raw());
            return;
        }
        if (number.isFinite()) {
            out.append(number.toStrictJsonText());
            return;
        }
        String text = number.raw().charAt(0) == '+' ? number.raw().substring(1) : number.raw();
        if (number.isNaN()) {
            text = "NaN";
        }
        switch (options.nonFinite()) {
            case NULL -> out.append("null");
            case STRING -> writeString(text);
            default -> {
                String where = number.position().isKnown() ? " (at " + number.position() + ")" : "";
                throw new IllegalArgumentException(number.raw() + where + " cannot be written as strict JSON");
            }
        }
    }
}
