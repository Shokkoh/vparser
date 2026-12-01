package com.shokkoh.vparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WriterTest {

    private static Json5Object documented() {
        return Json5Object.builder()
                .comment(Comment.line("Example settings"))
                .put("speed", Json5Number.of(1.5), "Movement speed multiplier", "Range: 0.5 to 4")
                .put("name", Json5String.of("Goku"), Comment.block("Display name"))
                .put("tiers", Json5Array.builder()
                        .add(Json5Number.of(1), Comment.line("first"))
                        .add(2)
                        .innerComment(Comment.line("more tiers later"))
                        .build())
                .put("enabled", true)
                .put("nested", Json5Object.builder().put("key with space", "v").build(),
                        Comment.line("line one\nline two"))
                .build();
    }

    @Test
    void writesCommentsAboveEachEntry() {
        String expected = """
                // Example settings
                {
                  // Movement speed multiplier
                  // Range: 0.5 to 4
                  speed: 1.5,
                  /* Display name */
                  name: "Goku",
                  tiers: [
                    // first
                    1,
                    2
                    // more tiers later
                  ],
                  enabled: true,
                  // line one
                  // line two
                  nested: {
                    "key with space": "v"
                  }
                }""";
        assertEquals(expected, VParser.write(documented()));
    }

    @Test
    void writesCompactWithInlineComments() {
        assertEquals("/* Example settings */{/* Movement speed multiplier *//* Range: 0.5 to 4 */speed:1.5,"
                + "/* Display name */name:\"Goku\",tiers:[/* first */1,2/* more tiers later */],enabled:true,"
                + "/* line one\nline two */nested:{\"key with space\":\"v\"}}", VParser.write(documented(),
                WriteOptions.compact()));
        assertEquals("{speed:1.5,name:\"Goku\",tiers:[1,2],enabled:true,nested:{\"key with space\":\"v\"}}",
                VParser.write(documented(), WriteOptions.builder().pretty(false).comments(false).build()));
    }

    @Test
    void writesStrictJson() {
        String expected = """
                {
                  "speed": 1.5,
                  "name": "Goku",
                  "tiers": [
                    1,
                    2
                  ],
                  "enabled": true,
                  "nested": {
                    "key with space": "v"
                  }
                }""";
        assertEquals(expected, VParser.write(documented(), WriteOptions.json()));
        assertEquals("{\"a\":[255,-0.5,5,0.25,1e3,-0]}", VParser.write(VParser.parse("{a: [0xFF, -.5, 5., +.25, 1e3,"
                + " -0x0]}"), WriteOptions.json().toBuilder().pretty(false).build()));
    }

    @Test
    void handlesNonFiniteNumbersInStrictJson() {
        Json5Value value = VParser.parse("[NaN, +Infinity, -Infinity]");
        assertThrows(IllegalArgumentException.class, () -> VParser.write(value, WriteOptions.json()));
        WriteOptions nulls = WriteOptions.json().toBuilder().pretty(false).nonFinite(WriteOptions.NonFinite.NULL)
                .build();
        assertEquals("[null,null,null]", VParser.write(value, nulls));
        WriteOptions strings = nulls.toBuilder().nonFinite(WriteOptions.NonFinite.STRING).build();
        assertEquals("[\"NaN\",\"Infinity\",\"-Infinity\"]", VParser.write(value, strings));
        assertEquals("[NaN,+Infinity,-Infinity]", VParser.write(value, WriteOptions.compact()));
    }

    @Test
    void appliesIndentationQuotesAndTrailingCommas() {
        Json5Value value = VParser.parse("{a: 'it\\'s', b: [\"say \\\"hi\\\"\"]}");
        WriteOptions tabs = WriteOptions.builder().indentWithTabs().trailingCommas(true)
                .quoteStyle(WriteOptions.QuoteStyle.SINGLE).unquotedKeys(false).build();
        assertEquals("{\n\t'a': 'it\\'s',\n\t'b': [\n\t\t'say \"hi\"',\n\t],\n}", VParser.write(value, tabs));
        WriteOptions auto = WriteOptions.builder().indent(4).quoteStyle(WriteOptions.QuoteStyle.AUTO)
                .lineSeparator("\r\n").finalNewline(true).build();
        assertEquals("{\r\n    a: \"it's\",\r\n    b: [\r\n        'say \"hi\"'\r\n    ]\r\n}\r\n",
                VParser.write(value, auto));
        WriteOptions flat = WriteOptions.builder().indent(0).build();
        assertEquals("{\na: \"it's\",\nb: [\n'say \"hi\"'\n]\n}".replace("'say \"hi\"'", "\"say \\\"hi\\\"\""),
                VParser.write(value, flat));
    }

    @Test
    void quotesKeysOnlyWhenNeeded() {
        Json5Object object = Json5Object.builder().put("plain", 1).put("$ok_1", 2).put("1st", 3).put("a-b", 4)
                .put("", 5).put("\u00FCml", 6).put("if", 7).build();
        assertEquals("{plain:1,$ok_1:2,\"1st\":3,\"a-b\":4,\"\":5,\u00FCml:6,if:7}",
                VParser.write(object, WriteOptions.compact()));
        assertEquals("{plain:1,$ok_1:2,\"1st\":3,\"a-b\":4,\"\":5,\"\\u00FCml\":6,if:7}",
                VParser.write(object, WriteOptions.compact().toBuilder().escapeNonAscii(true).build()));
    }

    @Test
    void escapesStrings() {
        Json5String text = Json5String.of("tab\t nl\n cr\r bs\\ q\" nul\u0000 bell\u0007 ls\u2028 ps\u2029 \u00E9 "
                + "\uD83D\uDE00 lone\uD800 del\u007F");
        assertEquals("\"tab\\t nl\\n cr\\r bs\\\\ q\\\" nul\\u0000 bell\\u0007 ls\\u2028 ps\\u2029 \u00E9 "
                + "\uD83D\uDE00 lone\\uD800 del\u007F\"", VParser.write(text));
        assertEquals("\"tab\\t nl\\n cr\\r bs\\\\ q\\\" nul\\u0000 bell\\u0007 ls\\u2028 ps\\u2029 \\u00E9 "
                + "\\uD83D\\uDE00 lone\\uD800 del\\u007F\"", VParser.write(text, WriteOptions.builder()
                .escapeNonAscii(true).build()));
        assertEquals(text, VParser.parse(VParser.write(text)));
    }

    @Test
    void sortsKeysWhenAsked() {
        Json5Value value = VParser.parse("{b: 1, a: {d: 1, c: 2}, C: 3}");
        assertEquals("{C:3,a:{c:2,d:1},b:1}", VParser.write(value, WriteOptions.compact().toBuilder()
                .keyOrder(WriteOptions.KeyOrder.SORTED).build()));
        assertEquals("{b:1,a:{d:1,c:2},C:3}", VParser.write(value, WriteOptions.compact()));
    }

    @Test
    void writesEmptyContainersAndScalars() {
        assertEquals("{}", VParser.write(Json5Object.empty()));
        assertEquals("[]", VParser.write(Json5Array.empty()));
        assertEquals("{\n  // nothing yet\n}", VParser.write(Json5Object.empty()
                .withInnerComments(java.util.List.of(Comment.line("nothing yet")))));
        assertEquals("null", VParser.write(Json5Null.of()));
        assertEquals("// note\n0x1F", VParser.write(Json5Number.ofRaw("0x1F").withLineComments("note")));
    }

    @Test
    void fallsBackWhenACommentCannotBeABlock() {
        Json5Value value = Json5Array.builder().add(Json5Number.of(1), Comment.block("a */ b")).build();
        assertEquals("[\n  // a */ b\n  1\n]", VParser.write(value));
        assertEquals("[1]", VParser.write(value, WriteOptions.compact()));
    }

    @Test
    void writesFiles(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("settings.json5");
        VParser.write(documented(), WriteOptions.defaults(), file);
        Json5Value back = VParser.parse(file);
        assertEquals(documented(), back);
        assertEquals(VParser.write(documented()), VParser.write(back));
        assertEquals(VParser.write(documented()), Files.readString(file));
    }
}
