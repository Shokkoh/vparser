package com.shokkoh.vparser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

final class Parser<V, O, A> {

    private static final char LS = '\u2028';
    private static final char PS = '\u2029';

    private static final class Stop extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Stop() {
            super(null, null, false, false);
        }
    }

    private static final class Recover extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Recover() {
            super(null, null, false, false);
        }
    }

    private static final Stop STOP = new Stop();
    private static final Recover RECOVER = new Recover();

    private record Pending(Comment comment, int startLine, int endLine) {
    }

    private final String src;
    private final int len;
    private final ParseOptions options;
    private final Sink<V, O, A> sink;
    private final boolean capture;
    private final boolean positions;
    private final List<ParseError> errors = new ArrayList<>(0);
    private int pos;
    private int line = 1;
    private int lineStart;
    private int depth;
    private int lastErrorOffset = -1;
    private ArrayList<Pending> pending;

    Parser(String src, ParseOptions options, Sink<V, O, A> sink) {
        this.src = src;
        this.len = src.length();
        this.options = options;
        this.sink = sink;
        this.capture = options.captureComments() && sink.keepsComments();
        this.positions = options.trackPositions() && sink.keepsPositions();
    }

    static ParseResult parseTree(String src, ParseOptions options, String sourceName) {
        Parser<Json5Value, LinkedHashMap<String, Json5Object.Member>, ArrayList<Json5Value>> parser =
                new Parser<>(src, options, TreeSink.INSTANCE);
        Json5Value root = parser.run();
        return new ParseResult(root, parser.errors, sourceName);
    }

    static <V, O, A> V parseWith(String src, ParseOptions options, TreeFactory<V, O, A> factory, String sourceName) {
        Parser<V, O, A> parser = new Parser<>(src, options, new FactorySink<>(factory));
        V root = parser.run();
        if (!parser.errors.isEmpty()) {
            throw new Json5ParseException(sourceName, parser.errors);
        }
        return root;
    }

    private V run() {
        V root = null;
        try {
            if (len > options.maxInputLength()) {
                fatal(0, "Input is longer than the limit of " + options.maxInputLength() + " characters", "");
            }
            skipSpace();
            if (pos >= len) {
                error(pos, "The document is empty", "a JSON5 value");
            } else {
                List<Comment> leading = takeAllPending();
                boolean recovered = false;
                try {
                    root = parseValue();
                } catch (Recover recover) {
                    recovered = true;
                }
                skipSpace();
                if (!recovered && pos < len) {
                    error(pos, "Unexpected " + describe(pos) + " after the top-level value", "the end of the input");
                }
                if (root != null) {
                    List<Comment> all = merge(leading, takeAllPending());
                    if (!all.isEmpty()) {
                        root = sink.withComments(root, all);
                    }
                }
            }
        } catch (Stop stop) {
            pending = null;
        }
        return root;
    }

    private SourcePosition position() {
        return positions ? new SourcePosition(line, pos - lineStart + 1, pos) : SourcePosition.UNKNOWN;
    }

    private SourcePosition positionAt(int offset) {
        int currentLine = 1;
        int currentStart = 0;
        int limit = Math.min(offset, len);
        for (int i = 0; i < limit; i++) {
            char c = src.charAt(i);
            if (c == '\n' || c == LS || c == PS) {
                currentLine++;
                currentStart = i + 1;
            } else if (c == '\r') {
                if (i + 1 < limit && src.charAt(i + 1) == '\n') {
                    i++;
                }
                currentLine++;
                currentStart = i + 1;
            }
        }
        return new SourcePosition(currentLine, offset - currentStart + 1, offset);
    }

    private void error(int offset, String message, String expected) {
        if (offset != lastErrorOffset) {
            errors.add(new ParseError(positionAt(offset), message, expected));
            lastErrorOffset = offset;
        }
        if (options.failFast() || errors.size() >= options.maxErrors()) {
            throw STOP;
        }
    }

    private void fatal(int offset, String message, String expected) {
        if (offset != lastErrorOffset) {
            errors.add(new ParseError(positionAt(offset), message, expected));
        }
        throw STOP;
    }

    private void newline(int next) {
        line++;
        lineStart = next;
    }

    private void advance() {
        char c = src.charAt(pos++);
        if (c == '\n' || c == LS || c == PS) {
            newline(pos);
        } else if (c == '\r') {
            if (pos < len && src.charAt(pos) == '\n') {
                pos++;
            }
            newline(pos);
        }
    }

    private void skipSpace() {
        while (pos < len) {
            char c = src.charAt(pos);
            switch (c) {
                case ' ', '\t', '\u000B', '\f', '\u00A0', '\uFEFF' -> pos++;
                case '\n', LS, PS -> {
                    pos++;
                    newline(pos);
                }
                case '\r' -> {
                    pos++;
                    if (pos < len && src.charAt(pos) == '\n') {
                        pos++;
                    }
                    newline(pos);
                }
                case '/' -> {
                    if (!comment()) {
                        return;
                    }
                }
                default -> {
                    if (c > 0x7F && Character.getType(c) == Character.SPACE_SEPARATOR) {
                        pos++;
                    } else {
                        return;
                    }
                }
            }
        }
    }

    private boolean comment() {
        if (pos + 1 >= len) {
            return false;
        }
        char next = src.charAt(pos + 1);
        int startLine = line;
        if (next == '/') {
            pos += 2;
            int textStart = pos;
            while (pos < len) {
                char c = src.charAt(pos);
                if (c == '\n' || c == '\r' || c == LS || c == PS) {
                    break;
                }
                pos++;
            }
            if (capture) {
                int from = textStart < pos && src.charAt(textStart) == ' ' ? textStart + 1 : textStart;
                addPending(new Comment(CommentStyle.LINE, src.substring(from, pos)), startLine, line);
            }
            return true;
        }
        if (next == '*') {
            int start = pos;
            pos += 2;
            int textStart = pos;
            while (true) {
                if (pos >= len) {
                    fatal(start, "Unterminated block comment", "'*/' to close the comment");
                }
                char c = src.charAt(pos);
                if (c == '*' && pos + 1 < len && src.charAt(pos + 1) == '/') {
                    break;
                }
                advance();
            }
            int textEnd = pos;
            pos += 2;
            if (capture) {
                int from = textStart < textEnd && src.charAt(textStart) == ' ' ? textStart + 1 : textStart;
                int to = textEnd > from && src.charAt(textEnd - 1) == ' ' ? textEnd - 1 : textEnd;
                addPending(new Comment(CommentStyle.BLOCK, src.substring(from, to)), startLine, line);
            }
            return true;
        }
        return false;
    }

    private void addPending(Comment comment, int startLine, int endLine) {
        if (pending == null) {
            pending = new ArrayList<>(2);
        }
        pending.add(new Pending(comment, startLine, endLine));
    }

    private List<Comment> takeAllPending() {
        if (pending == null || pending.isEmpty()) {
            return Json5Value.NO_COMMENTS;
        }
        List<Comment> taken = new ArrayList<>(pending.size());
        for (Pending item : pending) {
            taken.add(item.comment());
        }
        pending.clear();
        return taken;
    }

    private List<Comment> takeTrailing(int commaLine) {
        if (pending == null || pending.isEmpty()) {
            return Json5Value.NO_COMMENTS;
        }
        int count = 0;
        while (count < pending.size()) {
            Pending item = pending.get(count);
            if (item.startLine() != commaLine || (pos < len && item.endLine() >= line)) {
                break;
            }
            count++;
        }
        if (count == 0) {
            return Json5Value.NO_COMMENTS;
        }
        List<Comment> taken = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            taken.add(pending.get(i).comment());
        }
        pending.subList(0, count).clear();
        return taken;
    }

    private static List<Comment> merge(List<Comment> first, List<Comment> second) {
        if (second.isEmpty()) {
            return first;
        }
        if (first.isEmpty()) {
            return second;
        }
        List<Comment> merged = new ArrayList<>(first.size() + second.size());
        merged.addAll(first);
        merged.addAll(second);
        return merged;
    }

    private String describe(int offset) {
        if (offset >= len) {
            return "end of input";
        }
        int cp = src.codePointAt(offset);
        if (Identifiers.isStart(cp)) {
            int end = offset;
            while (end < len && end - offset < 32) {
                int part = src.codePointAt(end);
                if (!Identifiers.isPart(part)) {
                    break;
                }
                end += Character.charCount(part);
            }
            return "'" + src.substring(offset, end) + "'";
        }
        if (cp < 0x20 || cp == 0x7F || Character.isWhitespace(cp) || Character.isSpaceChar(cp)
                || Character.getType(cp) == Character.FORMAT || Character.getType(cp) == Character.SURROGATE) {
            return String.format("character U+%04X", cp);
        }
        return "'" + new String(Character.toChars(cp)) + "'";
    }

    private void enter(int open) {
        if (++depth > options.maxDepth()) {
            fatal(open, "Nesting is deeper than the limit of " + options.maxDepth() + " levels", "");
        }
    }

    private V parseValue() {
        if (pos >= len) {
            error(pos, "Unexpected end of input", "a value");
            throw STOP;
        }
        char c = src.charAt(pos);
        switch (c) {
            case '{':
                return parseObject();
            case '[':
                return parseArray();
            case '"':
            case '\'': {
                SourcePosition at = position();
                return sink.string(readString(c), at);
            }
            case 't':
                return literal("true");
            case 'f':
                return literal("false");
            case 'n':
                return literal("null");
            case 'I':
            case 'N':
            case '+':
            case '-':
            case '.':
            case '0':
            case '1':
            case '2':
            case '3':
            case '4':
            case '5':
            case '6':
            case '7':
            case '8':
            case '9':
                return parseNumber();
            default:
                error(pos, "Unexpected " + describe(pos), "a value");
                throw RECOVER;
        }
    }

    private boolean identifierPartAt(int offset) {
        return offset < len && (Identifiers.isPart(src.codePointAt(offset)) || src.charAt(offset) == '\\');
    }

    private V literal(String word) {
        if (src.startsWith(word, pos) && !identifierPartAt(pos + word.length())) {
            SourcePosition at = position();
            pos += word.length();
            return word.equals("null") ? sink.nullValue(at) : sink.bool(word.equals("true"), at);
        }
        error(pos, "Unexpected " + describe(pos), "a value such as true, false, null, a number or a string");
        throw RECOVER;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static int hexDigit(char c) {
        if (c >= '0' && c <= '9') {
            return c - '0';
        }
        int lower = c | 0x20;
        if (lower >= 'a' && lower <= 'f') {
            return lower - 'a' + 10;
        }
        return -1;
    }

    private int readHex(int offset, int digits) {
        if (offset + digits > len) {
            return -1;
        }
        int value = 0;
        for (int i = 0; i < digits; i++) {
            int d = hexDigit(src.charAt(offset + i));
            if (d < 0) {
                return -1;
            }
            value = value << 4 | d;
        }
        return value;
    }

    private V parseNumber() {
        int start = pos;
        SourcePosition at = position();
        char c = src.charAt(pos);
        if (c == '+' || c == '-') {
            pos++;
            if (pos >= len) {
                error(pos, "Unexpected end of input after the sign", "a number");
                throw STOP;
            }
            c = src.charAt(pos);
        }
        int bodyStart = pos;
        byte kind;
        if (c == 'I') {
            if (!src.startsWith("Infinity", pos)) {
                error(pos, "Unexpected " + describe(pos), "a number");
                throw RECOVER;
            }
            pos += 8;
            kind = Json5Number.INFINITY;
        } else if (c == 'N') {
            if (!src.startsWith("NaN", pos)) {
                error(pos, "Unexpected " + describe(pos), "a number");
                throw RECOVER;
            }
            pos += 3;
            kind = Json5Number.NAN;
        } else if (c == '0' && pos + 1 < len && (src.charAt(pos + 1) | 0x20) == 'x') {
            pos += 2;
            int digits = pos;
            while (pos < len && hexDigit(src.charAt(pos)) >= 0) {
                pos++;
            }
            if (pos == digits) {
                error(pos, "Missing hexadecimal digits after '0x'", "a hexadecimal digit");
                throw RECOVER;
            }
            kind = Json5Number.HEX;
        } else {
            kind = Json5Number.INTEGER;
            if (c == '0') {
                pos++;
                if (pos < len && isDigit(src.charAt(pos))) {
                    error(bodyStart, "Numbers cannot start with a leading zero (octal is not allowed)",
                            "a single 0, a decimal point or an exponent");
                    throw RECOVER;
                }
            } else if (isDigit(c)) {
                pos++;
                while (pos < len && isDigit(src.charAt(pos))) {
                    pos++;
                }
            } else if (c != '.') {
                error(pos, "Unexpected " + describe(pos), "a digit");
                throw RECOVER;
            }
            if (pos < len && src.charAt(pos) == '.') {
                boolean integerDigits = pos > bodyStart;
                pos++;
                int fraction = pos;
                while (pos < len && isDigit(src.charAt(pos))) {
                    pos++;
                }
                if (!integerDigits && pos == fraction) {
                    error(bodyStart, "A decimal point needs at least one digit next to it", "a digit");
                    throw RECOVER;
                }
                kind = Json5Number.DECIMAL;
            }
            if (pos < len && (src.charAt(pos) | 0x20) == 'e') {
                pos++;
                if (pos < len && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                    pos++;
                }
                int exponent = pos;
                while (pos < len && isDigit(src.charAt(pos))) {
                    pos++;
                }
                if (pos == exponent) {
                    error(pos, "Missing digits in the exponent", "a decimal digit");
                    throw RECOVER;
                }
                kind = Json5Number.DECIMAL;
            }
        }
        if (pos < len) {
            int next = src.codePointAt(pos);
            if (Identifiers.isStart(next) || next == '\\' || next >= '0' && next <= '9') {
                error(pos, "Unexpected " + describe(pos) + " right after a number",
                        "a separator such as ',' or the end of the value");
                throw RECOVER;
            }
        }
        return sink.number(src.substring(start, pos), kind, at);
    }

    private String readString(char quote) {
        int open = pos;
        pos++;
        int start = pos;
        while (pos < len) {
            char c = src.charAt(pos);
            if (c == quote) {
                String text = src.substring(start, pos);
                pos++;
                return text;
            }
            if (c == '\\' || c == '\n' || c == '\r' || c == LS || c == PS) {
                break;
            }
            pos++;
        }
        StringBuilder text = new StringBuilder(pos - start + 16);
        text.append(src, start, pos);
        while (true) {
            if (pos >= len) {
                fatal(open, "Unterminated string", "a closing " + (quote == '"' ? "double" : "single") + " quote");
            }
            char c = src.charAt(pos);
            if (c == quote) {
                pos++;
                return text.toString();
            }
            switch (c) {
                case '\\' -> escape(text, open, quote);
                case '\n', '\r' -> {
                    error(pos, "Line break inside a string",
                            "the closing quote, or a backslash right before the line break to continue the string");
                    throw RECOVER;
                }
                case LS, PS -> {
                    text.append(c);
                    pos++;
                    newline(pos);
                }
                default -> {
                    text.append(c);
                    pos++;
                }
            }
        }
    }

    private void escape(StringBuilder text, int open, char quote) {
        int escapeStart = pos;
        pos++;
        if (pos >= len) {
            fatal(open, "Unterminated string", "a closing " + (quote == '"' ? "double" : "single") + " quote");
        }
        char c = src.charAt(pos);
        switch (c) {
            case 'b' -> append(text, '\b');
            case 'f' -> append(text, '\f');
            case 'n' -> append(text, '\n');
            case 'r' -> append(text, '\r');
            case 't' -> append(text, '\t');
            case 'v' -> append(text, '\u000B');
            case '0' -> {
                if (pos + 1 < len && isDigit(src.charAt(pos + 1))) {
                    error(escapeStart, "Octal escape sequences are not allowed", "a valid escape sequence");
                }
                append(text, (char) 0);
            }
            case '1', '2', '3', '4', '5', '6', '7', '8', '9' -> {
                error(escapeStart, "Invalid escape sequence '\\" + c + "'",
                        "a valid escape sequence (digits cannot be escaped)");
                append(text, c);
            }
            case 'x' -> {
                int value = readHex(pos + 1, 2);
                if (value < 0) {
                    error(escapeStart, "Invalid hexadecimal escape", "'\\x' followed by two hexadecimal digits");
                    pos++;
                } else {
                    text.append((char) value);
                    pos += 3;
                }
            }
            case 'u' -> {
                int value = readHex(pos + 1, 4);
                if (value < 0) {
                    error(escapeStart, "Invalid Unicode escape", "'\\u' followed by four hexadecimal digits");
                    pos++;
                } else {
                    text.append((char) value);
                    pos += 5;
                }
            }
            case '\n', LS, PS -> {
                pos++;
                newline(pos);
            }
            case '\r' -> {
                pos++;
                if (pos < len && src.charAt(pos) == '\n') {
                    pos++;
                }
                newline(pos);
            }
            default -> append(text, c);
        }
    }

    private void append(StringBuilder text, char c) {
        text.append(c);
        pos++;
    }

    private String readKey() {
        char c = src.charAt(pos);
        if (c == '"' || c == '\'') {
            return readString(c);
        }
        if (c == '\\' || Identifiers.isStart(src.codePointAt(pos))) {
            return readIdentifier();
        }
        if (isDigit(c)) {
            error(pos, "Invalid unquoted key: keys that start with a digit must be quoted",
                    "a quoted string or an identifier");
        } else {
            error(pos, "Unexpected " + describe(pos), "a key (a quoted string or an identifier) or '}'");
        }
        throw RECOVER;
    }

    private String readIdentifier() {
        int start = pos;
        StringBuilder escaped = null;
        boolean first = true;
        while (pos < len) {
            char c = src.charAt(pos);
            if (c == '\\') {
                int escapeStart = pos;
                int value = pos + 1 < len && src.charAt(pos + 1) == 'u' ? readHex(pos + 2, 4) : -1;
                if (value < 0) {
                    error(escapeStart, "Invalid escape in an unquoted key", "'\\u' followed by four hexadecimal digits");
                    throw RECOVER;
                }
                if (first ? !Identifiers.isStart(value) : !Identifiers.isPart(value)) {
                    error(escapeStart, String.format("Escaped character U+%04X is not allowed in an unquoted key", value),
                            "an escaped letter, digit, '$' or '_'");
                    throw RECOVER;
                }
                if (escaped == null) {
                    escaped = new StringBuilder(src.length() - start < 32 ? 16 : 32);
                    escaped.append(src, start, pos);
                }
                escaped.append((char) value);
                pos += 6;
            } else {
                int cp = src.codePointAt(pos);
                if (first ? !Identifiers.isStart(cp) : !Identifiers.isPart(cp)) {
                    break;
                }
                if (escaped != null) {
                    escaped.appendCodePoint(cp);
                }
                pos += Character.charCount(cp);
            }
            first = false;
        }
        return escaped == null ? src.substring(start, pos) : escaped.toString();
    }

    private void putMember(O object, String key, int keyOffset, SourcePosition keyPosition, V value) {
        ParseOptions.DuplicateKeys policy = options.duplicateKeys();
        if (policy == ParseOptions.DuplicateKeys.LAST_WINS || !sink.contains(object, key)) {
            sink.put(object, key, keyPosition, value);
            return;
        }
        if (policy == ParseOptions.DuplicateKeys.ERROR) {
            SourcePosition first = sink.keyPosition(object, key);
            String where = first.isKnown() ? " (first defined at " + first + ")" : "";
            error(keyOffset, "Duplicate key \"" + key + "\"" + where, "a unique key");
        }
    }

    private String openedAt(String what, int open) {
        return "the " + what + " opened at " + positionAt(open) + " is not closed";
    }

    private V parseObject() {
        SourcePosition at = position();
        int open = pos;
        pos++;
        enter(open);
        O members = sink.newObject();
        List<Comment> inner = Json5Value.NO_COMMENTS;
        skipSpace();
        while (true) {
            if (pos >= len) {
                fatal(pos, "Unexpected end of input: " + openedAt("object", open), "'}'");
            }
            if (src.charAt(pos) == '}') {
                pos++;
                inner = takeAllPending();
                break;
            }
            List<Comment> comments = takeAllPending();
            try {
                SourcePosition keyPosition = position();
                int keyOffset = pos;
                String key = readKey();
                skipSpace();
                if (pos >= len || src.charAt(pos) != ':') {
                    error(pos, "Unexpected " + describe(pos) + " after the key \"" + key + "\"", "':'");
                    throw RECOVER;
                }
                pos++;
                skipSpace();
                comments = merge(comments, takeAllPending());
                V value = parseValue();
                int valueEndLine = line;
                skipSpace();
                boolean separated = false;
                if (pos < len && src.charAt(pos) == ',') {
                    comments = merge(comments, takeAllPending());
                    int commaLine = line;
                    pos++;
                    skipSpace();
                    comments = merge(comments, takeTrailing(commaLine));
                    separated = true;
                } else {
                    comments = merge(comments, takeTrailing(valueEndLine));
                }
                if (!comments.isEmpty()) {
                    value = sink.withComments(value, comments);
                }
                putMember(members, key, keyOffset, keyPosition, value);
                if (!separated && pos < len && src.charAt(pos) != '}') {
                    error(pos, "Unexpected " + describe(pos) + " after a member", "',' or '}'");
                    if (!synchronize('}', open, "object")) {
                        break;
                    }
                }
            } catch (Recover recover) {
                if (!synchronize('}', open, "object")) {
                    break;
                }
            }
        }
        depth--;
        return sink.finishObject(members, inner, at);
    }

    private V parseArray() {
        SourcePosition at = position();
        int open = pos;
        pos++;
        enter(open);
        A elements = sink.newArray();
        List<Comment> inner = Json5Value.NO_COMMENTS;
        skipSpace();
        while (true) {
            if (pos >= len) {
                fatal(pos, "Unexpected end of input: " + openedAt("array", open), "']'");
            }
            if (src.charAt(pos) == ']') {
                pos++;
                inner = takeAllPending();
                break;
            }
            List<Comment> comments = takeAllPending();
            try {
                V value = parseValue();
                int valueEndLine = line;
                skipSpace();
                boolean separated = false;
                if (pos < len && src.charAt(pos) == ',') {
                    comments = merge(comments, takeAllPending());
                    int commaLine = line;
                    pos++;
                    skipSpace();
                    comments = merge(comments, takeTrailing(commaLine));
                    separated = true;
                } else {
                    comments = merge(comments, takeTrailing(valueEndLine));
                }
                if (!comments.isEmpty()) {
                    value = sink.withComments(value, comments);
                }
                sink.add(elements, value);
                if (!separated && pos < len && src.charAt(pos) != ']') {
                    error(pos, "Unexpected " + describe(pos) + " after an element", "',' or ']'");
                    if (!synchronize(']', open, "array")) {
                        break;
                    }
                }
            } catch (Recover recover) {
                if (!synchronize(']', open, "array")) {
                    break;
                }
            }
        }
        depth--;
        return sink.finishArray(elements, inner, at);
    }

    private boolean synchronize(char closer, int open, String what) {
        int nesting = 0;
        while (pos < len) {
            char c = src.charAt(pos);
            switch (c) {
                case '"', '\'' -> skipStringLoosely(c);
                case '/' -> {
                    if (!comment()) {
                        pos++;
                    }
                }
                case '{', '[' -> {
                    nesting++;
                    pos++;
                }
                case '}', ']' -> {
                    if (nesting == 0) {
                        if (pending != null) {
                            pending.clear();
                        }
                        if (c == closer) {
                            return true;
                        }
                        error(pos, "Unexpected '" + c + "': " + openedAt(what, open), "'" + closer + "'");
                        return false;
                    }
                    nesting--;
                    pos++;
                }
                case ',' -> {
                    pos++;
                    if (nesting == 0) {
                        if (pending != null) {
                            pending.clear();
                        }
                        skipSpace();
                        return true;
                    }
                }
                default -> advance();
            }
        }
        fatal(pos, "Unexpected end of input: " + openedAt(what, open), "'" + closer + "'");
        return false;
    }

    private void skipStringLoosely(char quote) {
        pos++;
        while (pos < len) {
            char c = src.charAt(pos);
            if (c == quote) {
                pos++;
                return;
            }
            if (c == '\n' || c == '\r') {
                return;
            }
            if (c == '\\' && pos + 1 < len) {
                pos++;
            }
            advance();
        }
    }

    interface Sink<V, O, A> {

        boolean keepsComments();

        boolean keepsPositions();

        O newObject();

        boolean contains(O object, String key);

        SourcePosition keyPosition(O object, String key);

        void put(O object, String key, SourcePosition keyPosition, V value);

        V finishObject(O object, List<Comment> innerComments, SourcePosition position);

        A newArray();

        void add(A array, V value);

        V finishArray(A array, List<Comment> innerComments, SourcePosition position);

        V string(String value, SourcePosition position);

        V number(String raw, byte kind, SourcePosition position);

        V bool(boolean value, SourcePosition position);

        V nullValue(SourcePosition position);

        V withComments(V value, List<Comment> comments);
    }

    private static final class TreeSink
            implements Sink<Json5Value, LinkedHashMap<String, Json5Object.Member>, ArrayList<Json5Value>> {

        static final TreeSink INSTANCE = new TreeSink();

        @Override
        public boolean keepsComments() {
            return true;
        }

        @Override
        public boolean keepsPositions() {
            return true;
        }

        @Override
        public LinkedHashMap<String, Json5Object.Member> newObject() {
            return new LinkedHashMap<>();
        }

        @Override
        public boolean contains(LinkedHashMap<String, Json5Object.Member> object, String key) {
            return object.containsKey(key);
        }

        @Override
        public SourcePosition keyPosition(LinkedHashMap<String, Json5Object.Member> object, String key) {
            Json5Object.Member member = object.get(key);
            return member == null ? SourcePosition.UNKNOWN : member.keyPosition();
        }

        @Override
        public void put(LinkedHashMap<String, Json5Object.Member> object, String key, SourcePosition keyPosition,
                Json5Value value) {
            Json5Object.Member old = object.put(key, new Json5Object.Member(key, value, keyPosition));
            if (old != null) {
                object.put(key, new Json5Object.Member(key, value, old.keyPosition()));
            }
        }

        @Override
        public Json5Value finishObject(LinkedHashMap<String, Json5Object.Member> object, List<Comment> innerComments,
                SourcePosition position) {
            return new Json5Object(object, Json5Value.NO_COMMENTS, innerComments, position);
        }

        @Override
        public ArrayList<Json5Value> newArray() {
            return new ArrayList<>();
        }

        @Override
        public void add(ArrayList<Json5Value> array, Json5Value value) {
            array.add(value);
        }

        @Override
        public Json5Value finishArray(ArrayList<Json5Value> array, List<Comment> innerComments,
                SourcePosition position) {
            return new Json5Array(array, Json5Value.NO_COMMENTS, innerComments, position);
        }

        @Override
        public Json5Value string(String value, SourcePosition position) {
            return position.isKnown() ? new Json5String(value, Json5Value.NO_COMMENTS, position) : Json5String.of(value);
        }

        @Override
        public Json5Value number(String raw, byte kind, SourcePosition position) {
            return new Json5Number(raw, kind, Json5Value.NO_COMMENTS, position);
        }

        @Override
        public Json5Value bool(boolean value, SourcePosition position) {
            return position.isKnown() ? new Json5Boolean(value, Json5Value.NO_COMMENTS, position)
                    : Json5Boolean.of(value);
        }

        @Override
        public Json5Value nullValue(SourcePosition position) {
            return position.isKnown() ? new Json5Null(Json5Value.NO_COMMENTS, position) : Json5Null.INSTANCE;
        }

        @Override
        public Json5Value withComments(Json5Value value, List<Comment> comments) {
            return value.withComments(comments);
        }
    }

    private static final class FactorySink<V, O, A> implements Sink<V, O, A> {

        private final TreeFactory<V, O, A> factory;

        FactorySink(TreeFactory<V, O, A> factory) {
            this.factory = factory;
        }

        @Override
        public boolean keepsComments() {
            return false;
        }

        @Override
        public boolean keepsPositions() {
            return false;
        }

        @Override
        public O newObject() {
            return factory.newObject();
        }

        @Override
        public boolean contains(O object, String key) {
            return factory.contains(object, key);
        }

        @Override
        public SourcePosition keyPosition(O object, String key) {
            return SourcePosition.UNKNOWN;
        }

        @Override
        public void put(O object, String key, SourcePosition keyPosition, V value) {
            factory.put(object, key, value);
        }

        @Override
        public V finishObject(O object, List<Comment> innerComments, SourcePosition position) {
            return factory.finishObject(object);
        }

        @Override
        public A newArray() {
            return factory.newArray();
        }

        @Override
        public void add(A array, V value) {
            factory.add(array, value);
        }

        @Override
        public V finishArray(A array, List<Comment> innerComments, SourcePosition position) {
            return factory.finishArray(array);
        }

        @Override
        public V string(String value, SourcePosition position) {
            return factory.string(value);
        }

        @Override
        public V number(String raw, byte kind, SourcePosition position) {
            return factory.number(new Json5Number(raw, kind, Json5Value.NO_COMMENTS, SourcePosition.UNKNOWN));
        }

        @Override
        public V bool(boolean value, SourcePosition position) {
            return factory.bool(value);
        }

        @Override
        public V nullValue(SourcePosition position) {
            return factory.nullValue();
        }

        @Override
        public V withComments(V value, List<Comment> comments) {
            return value;
        }
    }
}
