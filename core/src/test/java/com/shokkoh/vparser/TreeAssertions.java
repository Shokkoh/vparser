package com.shokkoh.vparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.Iterator;
import java.util.List;

final class TreeAssertions {

    private TreeAssertions() {
    }

    static void assertSameComments(Json5Value expected, Json5Value actual) {
        assertSameComments(expected, actual, true);
    }

    static void assertSameComments(Json5Value expected, Json5Value actual, boolean styleMatters) {
        assertEquals(view(expected.comments(), styleMatters), view(actual.comments(), styleMatters),
                "comments at " + actual.position());
        if (expected instanceof Json5Object a && actual instanceof Json5Object b) {
            assertEquals(view(a.innerComments(), styleMatters), view(b.innerComments(), styleMatters),
                    "inner comments at " + b.position());
            for (Json5Object.Member member : a.members()) {
                assertSameComments(member.value(), b.get(member.key()), styleMatters);
            }
        } else if (expected instanceof Json5Array a && actual instanceof Json5Array b) {
            assertEquals(view(a.innerComments(), styleMatters), view(b.innerComments(), styleMatters),
                    "inner comments at " + b.position());
            Iterator<Json5Value> left = a.iterator();
            Iterator<Json5Value> right = b.iterator();
            while (left.hasNext()) {
                assertSameComments(left.next(), right.next(), styleMatters);
            }
        }
    }

    private static List<?> view(List<Comment> comments, boolean styleMatters) {
        return styleMatters ? comments : comments.stream().map(Comment::text).toList();
    }

    static boolean hasNonFinite(Json5Value value) {
        return switch (value) {
            case Json5Number number -> !number.isFinite();
            case Json5Object object -> object.members().stream().anyMatch(m -> hasNonFinite(m.value()));
            case Json5Array array -> array.stream().anyMatch(TreeAssertions::hasNonFinite);
            default -> false;
        };
    }

    static void assertStrictJson(String text) {
        StrictJson checker = new StrictJson(text);
        checker.space();
        checker.value();
        checker.space();
        assertEquals(text.length(), checker.pos, "trailing text in strict JSON:\n" + text);
    }

    private static final class StrictJson {

        private final String text;
        private int pos;

        StrictJson(String text) {
            this.text = text;
        }

        void space() {
            while (pos < text.length() && " \t\n\r".indexOf(text.charAt(pos)) >= 0) {
                pos++;
            }
        }

        char peek() {
            if (pos >= text.length()) {
                fail("unexpected end of strict JSON");
            }
            return text.charAt(pos);
        }

        void expect(char c) {
            if (peek() != c) {
                fail("strict JSON expected '" + c + "' at " + pos + " in:\n" + text);
            }
            pos++;
        }

        void value() {
            char c = peek();
            switch (c) {
                case '{' -> {
                    pos++;
                    space();
                    if (peek() == '}') {
                        pos++;
                        return;
                    }
                    while (true) {
                        space();
                        string();
                        space();
                        expect(':');
                        space();
                        value();
                        space();
                        if (peek() == ',') {
                            pos++;
                        } else {
                            expect('}');
                            return;
                        }
                    }
                }
                case '[' -> {
                    pos++;
                    space();
                    if (peek() == ']') {
                        pos++;
                        return;
                    }
                    while (true) {
                        space();
                        value();
                        space();
                        if (peek() == ',') {
                            pos++;
                        } else {
                            expect(']');
                            return;
                        }
                    }
                }
                case '"' -> string();
                default -> {
                    for (String word : new String[] {"true", "false", "null"}) {
                        if (text.startsWith(word, pos)) {
                            pos += word.length();
                            return;
                        }
                    }
                    number();
                }
            }
        }

        void string() {
            expect('"');
            while (true) {
                char c = peek();
                pos++;
                if (c == '"') {
                    return;
                }
                assertTrue(c >= 0x20, "raw control character in strict JSON string");
                if (c == '\\') {
                    char e = peek();
                    pos++;
                    if (e == 'u') {
                        for (int i = 0; i < 4; i++) {
                            assertTrue(Character.digit(peek(), 16) >= 0, "bad \\u escape");
                            pos++;
                        }
                    } else {
                        assertTrue("\"\\/bfnrt".indexOf(e) >= 0, "escape not allowed in strict JSON: \\" + e);
                    }
                }
            }
        }

        void number() {
            int start = pos;
            if (peek() == '-') {
                pos++;
            }
            if (peek() == '0') {
                pos++;
            } else {
                digits();
            }
            if (pos < text.length() && text.charAt(pos) == '.') {
                pos++;
                digits();
            }
            if (pos < text.length() && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                pos++;
                if (peek() == '+' || peek() == '-') {
                    pos++;
                }
                digits();
            }
            assertTrue(pos > start, "number expected in strict JSON at " + start);
        }

        void digits() {
            int start = pos;
            while (pos < text.length() && Character.isDigit(text.charAt(pos)) && text.charAt(pos) < 128) {
                pos++;
            }
            assertTrue(pos > start, "digit expected in strict JSON at " + start + " in:\n" + text);
        }
    }
}
