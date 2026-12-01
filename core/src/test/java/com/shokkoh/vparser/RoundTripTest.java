package com.shokkoh.vparser;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RoundTripTest {

    private static final String[] KEYS = {"a", "speed", "$x", "_y1", "with space", "1st", "", "\u00FCml",
        "quote'single", "quote\"double", "tab\tkey", "if", "\u03A3igma", "a-b"};

    private static final String[] RAW_NUMBERS = {"0", "-0", "1", "-12", "+7", "3.25", ".5", "-.5", "5.", "1e10",
        "2E-3", "+1.5e+2", "0x1F", "-0xab", "+0X0", "123456789012345678901234567890", "Infinity", "-Infinity",
        "+Infinity", "NaN", "-NaN"};

    private final Random random = new Random(20261111L);

    private String randomText() {
        int length = random.nextInt(12);
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < length; i++) {
            int pick = random.nextInt(10);
            if (pick < 5) {
                text.append((char) ('a' + random.nextInt(26)));
            } else if (pick < 7) {
                text.append("\"'\\/\n\r\t\b\f\u000B\u0000\u2028\u2029 ".charAt(random.nextInt(14)));
            } else if (pick < 9) {
                text.append((char) (0x80 + random.nextInt(0x2000)));
            } else {
                text.appendCodePoint(0x1F600 + random.nextInt(50));
            }
        }
        return text.toString();
    }

    private List<Comment> randomComments() {
        if (random.nextInt(3) != 0) {
            return List.of();
        }
        String text = randomText().replaceAll("[\r\n\u2028\u2029]", " ").replace("*/", "* /");
        return List.of(random.nextBoolean() ? Comment.line(text) : Comment.block(text));
    }

    private Json5Value randomValue(int depth) {
        int pick = depth > 4 ? 2 + random.nextInt(4) : random.nextInt(6);
        Json5Value value = switch (pick) {
            case 0 -> {
                Json5Object.Builder builder = Json5Object.builder();
                int size = random.nextInt(5);
                for (int i = 0; i < size; i++) {
                    builder.put(KEYS[random.nextInt(KEYS.length)], randomValue(depth + 1));
                }
                if (random.nextInt(4) == 0) {
                    builder.innerComment(Comment.line("inner " + depth));
                }
                yield builder.build();
            }
            case 1 -> {
                Json5Array.Builder builder = Json5Array.builder();
                int size = random.nextInt(5);
                for (int i = 0; i < size; i++) {
                    builder.add(randomValue(depth + 1));
                }
                if (random.nextInt(4) == 0) {
                    builder.innerComment(Comment.block("inner " + depth));
                }
                yield builder.build();
            }
            case 2 -> Json5String.of(randomText());
            case 3 -> random.nextBoolean() ? Json5Number.ofRaw(RAW_NUMBERS[random.nextInt(RAW_NUMBERS.length)])
                    : Json5Number.of(random.nextGaussian() * 1e6);
            case 4 -> Json5Boolean.of(random.nextBoolean());
            default -> Json5Null.of();
        };
        List<Comment> comments = randomComments();
        return comments.isEmpty() ? value : value.withComments(comments);
    }

    @Test
    void randomTreesSurviveEveryWriterStyle() {
        List<WriteOptions> styles = List.of(
                WriteOptions.defaults(),
                WriteOptions.compact(),
                WriteOptions.builder().trailingCommas(true).quoteStyle(WriteOptions.QuoteStyle.SINGLE).build(),
                WriteOptions.builder().pretty(false).trailingCommas(true).unquotedKeys(false)
                        .quoteStyle(WriteOptions.QuoteStyle.AUTO).build(),
                WriteOptions.builder().indentWithTabs().escapeNonAscii(true).lineSeparator("\r").build(),
                WriteOptions.builder().indent(0).lineSeparator("\r\n").finalNewline(true).build());
        for (int i = 0; i < 2000; i++) {
            Json5Value tree = randomValue(0);
            for (WriteOptions style : styles) {
                String text = VParser.write(tree, style);
                Json5Value back = VParser.parse(text);
                assertEquals(tree, back, text);
                TreeAssertions.assertSameComments(tree, back, style.pretty());
                assertEquals(text, VParser.write(back, style));
            }
            if (!TreeAssertions.hasNonFinite(tree)) {
                String json = VParser.write(tree, WriteOptions.json());
                TreeAssertions.assertStrictJson(json);
                assertEquals(tree, VParser.parse(json));
            }
        }
    }

    @Test
    void sameLineCommentsStayWithTheirEntry() {
        String text = "{\n  a: 1, // about a\n  b: 2 /* about b */,\n  // about c\n  c: 3, /* also c */\n"
                + "  d: 4 // about d\n  // inner\n}";
        Json5Object object = VParser.parse(text).asObject();
        assertEquals(List.of(Comment.line("about a")), object.get("a").comments());
        assertEquals(List.of(Comment.block("about b")), object.get("b").comments());
        assertEquals(List.of(Comment.line("about c"), Comment.block("also c")), object.get("c").comments());
        assertEquals(List.of(Comment.line("about d")), object.get("d").comments());
        assertEquals(List.of(Comment.line("inner")), object.innerComments());
        String rewritten = VParser.write(object);
        assertEquals("{\n  // about a\n  a: 1,\n  /* about b */\n  b: 2,\n  // about c\n  /* also c */\n  c: 3,\n"
                + "  // about d\n  d: 4\n  // inner\n}", rewritten);
        TreeAssertions.assertSameComments(object, VParser.parse(rewritten));
    }

    @Test
    void numbersKeepTheirSourceForm() {
        String text = "[0x1F,.5,+1,5.,1E3,-Infinity,NaN,1.50]";
        assertEquals(text, VParser.write(VParser.parse(text), WriteOptions.compact()));
    }
}
