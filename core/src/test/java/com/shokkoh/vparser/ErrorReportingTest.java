package com.shokkoh.vparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ErrorReportingTest {

    private static ParseError only(String text) {
        ParseResult result = VParser.tryParse(text);
        assertEquals(1, result.errors().size(), () -> "errors: " + result.errors());
        return result.errors().get(0);
    }

    @Test
    void reportsLineColumnAndExpectation() {
        ParseError error = only("{\n  a: 1,\n  b: }\n");
        assertEquals(new SourcePosition(3, 6, 15), error.position());
        assertEquals("Unexpected '}'", error.message());
        assertEquals("a value", error.expected());
        assertEquals("line 3, column 6: Unexpected '}' (expected a value)", error.toString());
    }

    @Test
    void reportsMissingColon() {
        ParseError error = only("{ multi-word: 1 }");
        assertEquals(8, error.position().column());
        assertEquals("Unexpected '-' after the key \"multi\"", error.message());
        assertEquals("':'", error.expected());
    }

    @Test
    void reportsUnterminatedThings() {
        ParseError string = only("{a: 'abc");
        assertEquals(5, string.position().column());
        assertEquals("Unterminated string", string.message());
        assertEquals("a closing single quote", string.expected());

        ParseError comment = only("[1, /* never closed");
        assertEquals(5, comment.position().column());
        assertEquals("Unterminated block comment", comment.message());

        ParseError object = only("{\n  a: [1, 2]\n");
        assertEquals(3, object.position().line());
        assertEquals("Unexpected end of input: the object opened at line 1, column 1 is not closed",
                object.message());
        assertEquals("'}'", object.expected());
    }

    @Test
    void countsLinesForEveryLineTerminator() {
        assertEquals(new SourcePosition(5, 1, 6), only("1\n\r\n\r\u2028x").position());
        assertEquals(2, only("[1,\u2029 }").position().line());
        assertEquals(3, only("'a\\\nb\\\r\nc' x").position().line());
        assertEquals(2, only("/* a\r\n */ x").position().line());
    }

    @Test
    void namesTheProblemPrecisely() {
        assertEquals("Numbers cannot start with a leading zero (octal is not allowed)", only("[010]").message());
        assertEquals("Invalid escape sequence '\\1'", only("'\\1'").message());
        assertEquals("Invalid unquoted key: keys that start with a digit must be quoted",
                only("{10twenty: 1}").message());
        assertEquals("Unexpected 'undefined'", only("undefined").message());
        assertEquals("The document is empty", only("  // nothing\n").message());
        assertEquals("Unexpected '2' after the top-level value", only("1 2").message());
        assertEquals("Unexpected character U+0007", only("[\u0007]").message());
        assertEquals("Line break inside a string", only("'a\nb'").message());
    }

    @Test
    void collectsSeveralErrorsAndRecovers() {
        String text = "{\n  a: ,\n  b: 2,\n  c: 'x' 'y',\n  d: [1 2, 3],\n  e: tru,\n  f: 6,\n}";
        ParseResult result = VParser.tryParse(text);
        assertFalse(result.isSuccess());
        List<Integer> lines = result.errors().stream().map(e -> e.position().line()).toList();
        assertEquals(List.of(2, 4, 5, 6), lines, result.errors().toString());
        Json5Object partial = result.value().orElseThrow().asObject();
        assertEquals(2, partial.getInt("b", 0));
        assertEquals(6, partial.getInt("f", 0));
        assertEquals(Json5Array.of(Json5Number.of(1), Json5Number.of(3)), partial.get("d"));
        assertEquals("x", partial.getString("c", null));
        Json5ParseException exception = assertThrows(Json5ParseException.class, () -> VParser.parse(text));
        assertEquals(4, exception.errors().size());
        assertTrue(exception.getMessage().startsWith("Invalid JSON5: 4 errors"));
        assertTrue(exception.getMessage().contains("line 6, column 6: Unexpected 'tru'"));
    }

    @Test
    void failFastStopsAtTheFirstError() {
        ParseOptions failFast = ParseOptions.builder().failFast(true).build();
        ParseResult result = VParser.tryParse("[x, y, z]", failFast);
        assertEquals(1, result.errors().size());
        assertEquals(2, result.errors().get(0).position().column());
        assertEquals(3, VParser.tryParse("[x, y, z]").errors().size());
    }

    @Test
    void stopsAtMaxErrors() {
        ParseOptions two = ParseOptions.builder().maxErrors(2).build();
        assertEquals(2, VParser.tryParse("[x, y, z, w]", two).errors().size());
    }

    @Test
    void namesTheSourceInMessages() {
        Json5ParseException exception = assertThrows(Json5ParseException.class,
                () -> VParser.reader().parse("{a: }", "config.json5"));
        assertEquals("config.json5", exception.sourceName());
        assertEquals("Invalid JSON5 in config.json5 at line 1, column 5: Unexpected '}' (expected a value)",
                exception.getMessage());
    }

    @Test
    void reportsTypeMismatchesWithPositions() {
        Json5Object object = VParser.parse("{\n  a: 'text'\n}").asObject();
        IllegalStateException mismatch = assertThrows(IllegalStateException.class, () -> object.get("a").asNumber());
        assertEquals("Expected a number but found a string at line 2, column 6", mismatch.getMessage());
    }
}
