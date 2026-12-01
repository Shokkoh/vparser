package com.shokkoh.vparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class Json5SuiteTest {

    static Path suiteRoot() {
        return Path.of(System.getProperty("vparser.root", ".."), "testdata", "json5-tests");
    }

    static List<Path> cases() throws IOException {
        try (Stream<Path> files = Files.walk(suiteRoot())) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> {
                        String name = path.getFileName().toString();
                        return name.endsWith(".json") || name.endsWith(".json5") || name.endsWith(".js")
                                || name.endsWith(".txt");
                    })
                    .sorted((a, b) -> a.toString().compareTo(b.toString()))
                    .toList();
        }
    }

    static boolean expectedValid(Path path) {
        String name = path.getFileName().toString();
        return name.endsWith(".json") || name.endsWith(".json5");
    }

    static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    void suiteIsPresent() throws IOException {
        List<Path> cases = cases();
        assertTrue(cases.size() >= 100, "expected the full json5-tests suite, found " + cases.size() + " cases");
        assertTrue(Files.exists(suiteRoot().resolve("LICENSE.md")));
    }

    @TestFactory
    Stream<DynamicTest> everyCaseMatchesItsExpectation() throws IOException {
        return cases().stream().map(path -> DynamicTest.dynamicTest(suiteRoot().relativize(path).toString(), () -> {
            String text = read(path);
            ParseResult lenient = VParser.tryParse(text);
            ParseResult failFast = VParser.tryParse(text, ParseOptions.builder().failFast(true).build());
            if (expectedValid(path)) {
                if (!lenient.isSuccess()) {
                    fail("valid case rejected: " + lenient.errors());
                }
                assertTrue(failFast.isSuccess());
                assertEquals(lenient.value().orElseThrow(), failFast.value().orElseThrow());
            } else {
                assertFalse(lenient.isSuccess(), "invalid case accepted");
                assertFalse(failFast.isSuccess(), "invalid case accepted in fail-fast mode");
                assertEquals(1, failFast.errors().size());
                ParseError error = lenient.errors().get(0);
                assertTrue(error.position().line() >= 1 && error.position().column() >= 1, error.toString());
            }
        }));
    }

    @TestFactory
    Stream<DynamicTest> validCasesRoundTrip() throws IOException {
        List<WriteOptions> styles = List.of(
                WriteOptions.defaults(),
                WriteOptions.compact(),
                WriteOptions.builder().quoteStyle(WriteOptions.QuoteStyle.SINGLE).trailingCommas(true)
                        .unquotedKeys(false).indentWithTabs().build(),
                WriteOptions.builder().quoteStyle(WriteOptions.QuoteStyle.AUTO).escapeNonAscii(true)
                        .lineSeparator("\r\n").build(),
                WriteOptions.builder().pretty(false).trailingCommas(true).keyOrder(WriteOptions.KeyOrder.SORTED)
                        .build());
        return cases().stream().filter(Json5SuiteTest::expectedValid)
                .map(path -> DynamicTest.dynamicTest(suiteRoot().relativize(path).toString(), () -> {
                    Json5Value first = VParser.parse(read(path));
                    for (WriteOptions style : styles) {
                        String written = VParser.write(first, style);
                        Json5Value second = VParser.parse(written);
                        assertEquals(first, second, () -> "round trip changed the tree:\n" + written);
                        TreeAssertions.assertSameComments(first, second, style.pretty());
                        assertEquals(written, VParser.write(second, style), "writing is not stable");
                    }
                    if (!TreeAssertions.hasNonFinite(first)) {
                        String json = VParser.write(first, WriteOptions.json());
                        assertEquals(first, VParser.parse(json));
                        TreeAssertions.assertStrictJson(json);
                    }
                }));
    }

    @Test
    void errorSpecsPointAtTheSameLine() throws IOException {
        List<String[]> specs = List.of(
                new String[] {"arrays/no-comma-array.txt", "3"},
                new String[] {"comments/top-level-block-comment.txt", "4"},
                new String[] {"comments/top-level-inline-comment.txt", "1"},
                new String[] {"objects/illegal-unquoted-key-number.txt", "2"},
                new String[] {"objects/illegal-unquoted-key-symbol.txt", "2"},
                new String[] {"objects/leading-comma-object.txt", "2"},
                new String[] {"strings/unescaped-multi-line-string.txt", "1"});
        for (String[] spec : specs) {
            ParseResult result = VParser.tryParse(read(suiteRoot().resolve(spec[0])));
            assertFalse(result.isSuccess(), spec[0]);
            assertEquals(Integer.parseInt(spec[1]), result.errors().get(0).position().line(),
                    spec[0] + ": " + result.errors());
        }
    }
}
