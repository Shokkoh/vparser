package com.shokkoh.vparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GrammarTest {

    private static Json5Value parse(String text) {
        return VParser.parse(text);
    }

    private static boolean valid(String text) {
        return VParser.tryParse(text).isSuccess();
    }

    @Test
    void readsEveryJson5Feature() {
        String text = "\uFEFF// header\n{\n"
                + "  unquoted: 'and you can quote me on that',\n"
                + "  singleQuotes: 'I can use \"double quotes\" here',\n"
                + "  lineBreaks: \"Look, Mom! \\\nNo \\\\n's!\",\n"
                + "  hexadecimal: 0xdecaf,\n"
                + "  leadingDecimalPoint: .8675309, andTrailing: 8675309.,\n"
                + "  positiveSign: +1,\n"
                + "  trailingComma: 'in objects', andIn: ['arrays',],\n"
                + "  \"backwardsCompatible\": \"with JSON\",\n"
                + "  /* block */ infinities: [Infinity, -Infinity, +Infinity, NaN, -NaN],\n"
                + "}\n";
        Json5Object object = parse(text).asObject();
        assertEquals("and you can quote me on that", object.getString("unquoted", null));
        assertEquals("I can use \"double quotes\" here", object.getString("singleQuotes", null));
        assertEquals("Look, Mom! No \\n's!", object.getString("lineBreaks", null));
        assertEquals(0xdecaf, object.getInt("hexadecimal", 0));
        assertEquals(0.8675309, object.getDouble("leadingDecimalPoint", 0), 0);
        assertEquals(8675309.0, object.getDouble("andTrailing", 0), 0);
        assertEquals(1, object.getInt("positiveSign", 0));
        assertEquals(1, object.get("andIn").asArray().size());
        Json5Array infinities = object.get("infinities").asArray();
        assertEquals(Double.POSITIVE_INFINITY, infinities.get(0).asNumber().doubleValue());
        assertEquals(Double.NEGATIVE_INFINITY, infinities.get(1).asNumber().doubleValue());
        assertEquals(Double.POSITIVE_INFINITY, infinities.get(2).asNumber().doubleValue());
        assertTrue(infinities.get(3).asNumber().isNaN());
        assertTrue(infinities.get(4).asNumber().isNaN());
        assertEquals(List.of(Comment.line("header")), object.comments());
        assertEquals(List.of(Comment.block("block")), object.get("infinities").comments());
    }

    @Test
    void acceptsEveryJson5Whitespace() {
        String spaces = "\t\u000B\f \u00A0\uFEFF\n\r\u2028\u2029\u1680\u2000\u2001\u2002\u2003\u2004\u2005\u2006"
                + "\u2007\u2008\u2009\u200A\u202F\u205F\u3000";
        assertEquals(Json5Number.of(1), parse(spaces + "1" + spaces));
        assertEquals(Json5Array.of(Json5Number.of(1), Json5Number.of(2)), parse("[" + spaces + "1" + spaces + ","
                + spaces + "2" + spaces + "]"));
    }

    @Test
    void rejectsNonJson5Whitespace() {
        assertFalse(valid("\u200B1"));
        assertFalse(valid("1\u0085"));
        assertFalse(valid("\u180E1"));
    }

    @Test
    void decodesAllEscapes() {
        String text = "'\\'\\\"\\\\\\b\\f\\n\\r\\t\\v\\0\\x41\\u00e9\\uD83D\\uDE00\\a\\/\\q'";
        assertEquals("'\"\\\b\f\n\r\t\u000B\u0000A\u00E9\uD83D\uDE00a/q", parse(text).asString().value());
    }

    @Test
    void joinsEscapedLineBreaks() {
        assertEquals("ab", parse("'a\\\nb'").asString().value());
        assertEquals("ab", parse("'a\\\r\nb'").asString().value());
        assertEquals("ab", parse("'a\\\rb'").asString().value());
        assertEquals("ab", parse("'a\\\u2028b'").asString().value());
        assertEquals("ab", parse("'a\\\u2029b'").asString().value());
        assertEquals("a\u2028b", parse("'a\u2028b'").asString().value());
    }

    @ParameterizedTest
    @ValueSource(strings = {"'\\1'", "'\\01'", "'\\x4'", "'\\u12'", "'\\uXYZW'", "'a\nb'", "'a\rb'", "'abc",
            "\"abc'"})
    void rejectsBadStrings(String text) {
        assertFalse(valid(text), text);
    }

    @Test
    void readsNumbersInEveryForm() {
        assertEquals(255, parse("0xFF").asNumber().intValue());
        assertEquals(-255, parse("-0xff").asNumber().intValue());
        assertEquals(255, parse("+0XfF").asNumber().intValue());
        assertEquals(0.5, parse(".5").asNumber().doubleValue());
        assertEquals(-0.5, parse("-.5").asNumber().doubleValue());
        assertEquals(5.0, parse("5.").asNumber().doubleValue());
        assertEquals(500.0, parse("5.e2").asNumber().doubleValue());
        assertEquals(1e-7, parse("1E-7").asNumber().doubleValue());
        assertEquals("+.5e+3", parse("+.5e+3").asNumber().raw());
        assertEquals(Double.NEGATIVE_INFINITY, parse("-Infinity").asNumber().doubleValue());
        assertTrue(parse("+NaN").asNumber().isNaN());
        assertEquals(new java.math.BigInteger("123456789012345678901234567890"),
                parse("123456789012345678901234567890").asNumber().bigIntegerValue());
    }

    @ParameterizedTest
    @ValueSource(strings = {"01", "-01", "00", "0x", "0xg", "1e", "1e+", ".", "-.", "+", "1.2.3", "1a", "0x1g",
            "Infinit", "NaNa", "InfinityX", "- 1", "++1", "1e1.5", "-Inf", "0b101", "0o17", "1_000"})
    void rejectsBadNumbers(String text) {
        assertFalse(valid(text), text);
    }

    @Test
    void readsIdentifierKeys() {
        Json5Object object = parse("{$a: 1, _b: 2, c3: 3, \u00FCml\u00E5\u00FBt: 4, sig\\u03A3ma: 5, \\u0061b: 6, null: 7, "
                + "true: 8, if: 9, a\u200Cb: 10, a\u0301: 11, \u01C5x: 12, \u2177: 13}").asObject();
        assertEquals(List.of("$a", "_b", "c3", "\u00FCml\u00E5\u00FBt", "sig\u03A3ma", "ab", "null", "true", "if", "a\u200Cb",
                "a\u0301", "\u01C5x", "\u2177"), List.copyOf(object.keys()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{1a: 1}", "{a-b: 1}", "{a b: 1}", "{\\u0031: 1}", "{a\\u002D: 1}", "{\\x61: 1}",
            "{'a' 1}", "{a: 1 b: 2}", "{,}", "{a: 1,,}", "{:1}", "{\u0301a: 1}", "{\u200Ca: 1}"})
    void rejectsBadObjects(String text) {
        assertFalse(valid(text), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[,]", "[1,,]", "[,1]", "[1 2]", "[", "[1", "[1,", "]", "[}"})
    void rejectsBadArrays(String text) {
        assertFalse(valid(text), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "// only a comment", "/* only */", "1 2", "{} {}", "tru", "nul", "undefined",
            "/* open", "/ 1", "1 /", "{} //x\n x"})
    void rejectsBadDocuments(String text) {
        assertFalse(valid(text), text);
    }

    @Test
    void readsCommentsEverywhere() {
        Json5Value value = parse("/*a*/[/*b*/1/*c*/,/*d*/{/*e*/k/*f*/:/*g*/2/*h*/}/*i*/]/*j*/");
        assertEquals(Json5Array.of(Json5Number.of(1), Json5Object.builder().put("k", 2).build()), value);
    }

    @Test
    void supportsDuplicateKeyPolicies() {
        String text = "{a: 1, b: 2, a: 3}";
        Json5Object last = parse(text).asObject();
        assertEquals(3, last.getInt("a", 0));
        assertEquals(List.of("a", "b"), List.copyOf(last.keys()));
        Json5Object first = VParser.parse(text, ParseOptions.builder()
                .duplicateKeys(ParseOptions.DuplicateKeys.FIRST_WINS).build()).asObject();
        assertEquals(1, first.getInt("a", 0));
        ParseResult error = VParser.tryParse(text, ParseOptions.builder()
                .duplicateKeys(ParseOptions.DuplicateKeys.ERROR).build());
        assertFalse(error.isSuccess());
        assertTrue(error.errors().get(0).message().contains("Duplicate key \"a\""));
        assertEquals(14, error.errors().get(0).position().column());
    }
}
