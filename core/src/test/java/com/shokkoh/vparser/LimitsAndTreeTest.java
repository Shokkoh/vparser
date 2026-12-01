package com.shokkoh.vparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LimitsAndTreeTest {

    @Test
    void rejectsInputDeeperThanTheLimit() {
        ParseOptions shallow = ParseOptions.builder().maxDepth(3).build();
        assertTrue(VParser.tryParse("[[[1]]]", shallow).isSuccess());
        ParseResult deep = VParser.tryParse("[[[[1]]]]", shallow);
        assertEquals(1, deep.errors().size());
        assertEquals("Nesting is deeper than the limit of 3 levels", deep.errors().get(0).message());
        assertEquals(4, deep.errors().get(0).position().column());
        String hostile = "[".repeat(100_000);
        ParseResult defaults = VParser.tryParse(hostile);
        assertEquals("Nesting is deeper than the limit of 512 levels", defaults.errors().get(0).message());
        assertTrue(VParser.tryParse("{a:".repeat(512) + "1" + "}".repeat(512)).isSuccess());
    }

    @Test
    void rejectsInputLongerThanTheLimit() throws IOException {
        ParseOptions small = ParseOptions.builder().maxInputLength(10).build();
        assertTrue(VParser.tryParse("[1,2,3,4]", small).isSuccess());
        ParseResult text = VParser.tryParse("[1,2,3,4,5]", small);
        assertEquals("Input is longer than the limit of 10 characters", text.errors().get(0).message());
        ParseResult reader = VParser.reader(small).tryParse(new StringReader("[" + "1,".repeat(100_000) + "1]"),
                "big");
        assertFalse(reader.isSuccess());
        assertEquals("Input is longer than the limit of 10 characters", reader.errors().get(0).message());
    }

    @Test
    void readsStreamsAndFilesWithBom(@TempDir Path dir) throws IOException {
        byte[] bytes = "\uFEFF{a: '\u00E9'}".getBytes(StandardCharsets.UTF_8);
        assertEquals("\u00E9", VParser.reader().parse(new ByteArrayInputStream(bytes)).asObject().getString("a", null));
        Path file = dir.resolve("bom.json5");
        Files.write(file, bytes);
        assertEquals("\u00E9", VParser.parse(file).asObject().getString("a", null));
        Files.writeString(file, "{a: }");
        Json5ParseException error = assertThrows(Json5ParseException.class, () -> VParser.parse(file));
        assertEquals("bom.json5", error.sourceName());
    }

    @Test
    void numbersCompareByValue() {
        assertEquals(Json5Number.ofRaw("0x10"), Json5Number.of(16));
        assertEquals(Json5Number.ofRaw("16.0"), Json5Number.ofRaw("1.6e1"));
        assertEquals(Json5Number.ofRaw("16.0").hashCode(), Json5Number.ofRaw("0x10").hashCode());
        assertEquals(Json5Number.ofRaw("-0"), Json5Number.of(0));
        assertEquals(Json5Number.ofRaw("NaN"), Json5Number.ofRaw("-NaN"));
        assertNotEquals(Json5Number.ofRaw("Infinity"), Json5Number.ofRaw("-Infinity"));
        assertEquals(Json5Number.ofRaw("+Infinity"), Json5Number.of(Double.POSITIVE_INFINITY));
        assertNotEquals(Json5Number.of(1), Json5Number.of(1.0000001));
    }

    @Test
    void numbersConvertSafely() {
        Json5Number huge = Json5Number.ofRaw("1e999999999");
        assertEquals(Long.MAX_VALUE, huge.longValue());
        assertEquals(Integer.MAX_VALUE, huge.intValue());
        assertEquals(Double.POSITIVE_INFINITY, huge.doubleValue());
        assertEquals(0L, Json5Number.ofRaw("1e-999999999").longValue());
        assertEquals(Long.MIN_VALUE, Json5Number.ofRaw("-99999999999999999999999").longValue());
        assertEquals(Long.MAX_VALUE, Json5Number.ofRaw("0xFFFFFFFFFFFFFFFFFF").longValue());
        assertEquals(-3, Json5Number.ofRaw("-3.9").intValue());
        assertEquals(new BigDecimal("0.5"), Json5Number.ofRaw(".5").bigDecimalValue());
        assertEquals(BigInteger.valueOf(-171), Json5Number.ofRaw("-0xab").bigIntegerValue());
        assertEquals(255, Json5Number.ofRaw("0xFF").toNumber());
        assertEquals(Long.class, Json5Number.of(1L << 40).toNumber().getClass());
        assertEquals(BigInteger.class, Json5Number.ofRaw("123456789012345678901234567890").toNumber().getClass());
        assertEquals(0.5, Json5Number.ofRaw("+.5").toNumber());
        assertThrows(ArithmeticException.class, () -> Json5Number.ofRaw("NaN").bigDecimalValue());
        assertThrows(IllegalArgumentException.class, () -> Json5Number.ofRaw(" 1"));
        assertThrows(IllegalArgumentException.class, () -> Json5Number.ofRaw("01"));
        assertThrows(IllegalArgumentException.class, () -> Json5Number.ofRaw("'1'"));
        assertEquals("1.5", Json5Number.ofRaw("1.5").toStrictJsonText());
        assertEquals("-0.5", Json5Number.ofRaw("-.5").toStrictJsonText());
        assertEquals("5e3", Json5Number.ofRaw("+5.e3").toStrictJsonText());
        assertEquals("-171", Json5Number.ofRaw("-0xab").toStrictJsonText());
    }

    @Test
    void treesAreImmutableAndKeepOrder() {
        Json5Object object = VParser.parse("{z: 1, a: 2, m: [1, 2]}").asObject();
        assertEquals(List.of("z", "a", "m"), List.copyOf(object.keys()));
        assertThrows(UnsupportedOperationException.class, () -> object.keys().remove("z"));
        assertThrows(UnsupportedOperationException.class, () -> object.get("m").asArray().elements().clear());
        Json5Object changed = object.with("a", Json5String.of("x")).with("new", Json5Null.of()).without("z");
        assertEquals(List.of("a", "m", "new"), List.copyOf(changed.keys()));
        assertEquals(2, object.getInt("a", 0));
        assertEquals("x", changed.getString("a", null));
        assertEquals(new SourcePosition(1, 2, 1), object.member("z").keyPosition());
        assertEquals(new SourcePosition(1, 17, 16), object.get("m").position());
        assertEquals(new SourcePosition(1, 18, 17), object.get("m").asArray().get(0).position());
        assertSame(object, object.without("missing"));
        assertNull(object.get("missing"));
        assertEquals(7, object.getInt("missing", 7));
        assertEquals(7, object.getInt("m", 7));
        assertEquals(VParser.parse("{a: 2, m: [1, 2], z: 1}"), object);
        assertNotEquals(VParser.parse("{a: 2, m: [2, 1], z: 1}"), object);
    }

    @Test
    void positionsCanBeTurnedOff() {
        Json5Value value = VParser.parse("{a: [1]}", ParseOptions.builder().trackPositions(false).build());
        assertEquals(SourcePosition.UNKNOWN, value.position());
        assertEquals(SourcePosition.UNKNOWN, value.asObject().get("a").asArray().get(0).position());
        Json5Value noComments = VParser.parse("// c\n{a: 1 // d\n}", ParseOptions.builder().captureComments(false)
                .build());
        assertTrue(noComments.comments().isEmpty());
        assertTrue(noComments.asObject().get("a").comments().isEmpty());
    }

    @Test
    void attachesCommentsByPath() {
        Json5Value tree = VParser.parse("{combat: {melee: {damage: 5}}, tiers: [{name: 'a'}], 'dot.key': 1}");
        Json5Value documented = Json5Comments.attachLines(tree, java.util.Map.of(
                "combat.melee.damage", "Base damage",
                "tiers.0.name", "Tier name"));
        documented = Json5Comments.attach(documented, List.of("dot.key"), List.of(Comment.block("Dotted")));
        documented = Json5Comments.attach(documented, "", Comment.line("Root"));
        assertEquals(tree, documented);
        Json5Object root = documented.asObject();
        assertEquals(List.of(Comment.line("Root")), root.comments());
        assertEquals(List.of(Comment.line("Base damage")),
                root.get("combat").asObject().get("melee").asObject().get("damage").comments());
        assertEquals(List.of(Comment.line("Tier name")),
                root.get("tiers").asArray().get(0).asObject().get("name").comments());
        assertEquals(List.of(Comment.block("Dotted")), root.get("dot.key").comments());
        IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
                () -> Json5Comments.attach(tree, "combat.ranged", Comment.line("x")));
        assertTrue(missing.getMessage().contains("'ranged'"));
        assertThrows(IllegalArgumentException.class, () -> Json5Comments.attach(tree, "tiers.5", Comment.line("x")));
    }

    @Test
    void switchesOverTheSealedTree() {
        Json5Value value = VParser.parse("[{}, [], '', 0, true, null]");
        StringBuilder kinds = new StringBuilder();
        for (Json5Value element : value.asArray()) {
            kinds.append(switch (element) {
                case Json5Object o -> 'o';
                case Json5Array a -> 'a';
                case Json5String s -> 's';
                case Json5Number n -> 'n';
                case Json5Boolean b -> 'b';
                case Json5Null n -> 'z';
            });
        }
        assertEquals("oasnbz", kinds.toString());
        assertEquals("[{},[],\"\",0,true,null]", value.toString());
    }
}
