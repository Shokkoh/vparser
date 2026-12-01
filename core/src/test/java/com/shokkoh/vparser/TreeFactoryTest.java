package com.shokkoh.vparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TreeFactoryTest {

    private static final class JavaFactory implements TreeFactory<Object, Map<String, Object>, List<Object>> {

        @Override
        public Map<String, Object> newObject() {
            return new LinkedHashMap<>();
        }

        @Override
        public boolean contains(Map<String, Object> object, String key) {
            return object.containsKey(key);
        }

        @Override
        public void put(Map<String, Object> object, String key, Object value) {
            object.put(key, value);
        }

        @Override
        public Object finishObject(Map<String, Object> object) {
            return object;
        }

        @Override
        public List<Object> newArray() {
            return new ArrayList<>();
        }

        @Override
        public void add(List<Object> array, Object value) {
            array.add(value);
        }

        @Override
        public Object finishArray(List<Object> array) {
            return array;
        }

        @Override
        public Object string(String value) {
            return value;
        }

        @Override
        public Object number(Json5Number value) {
            return value.toNumber();
        }

        @Override
        public Object bool(boolean value) {
            return value;
        }

        @Override
        public Object nullValue() {
            return "null";
        }
    }

    @Test
    void buildsForeignTreesDirectly() throws IOException {
        JavaFactory factory = new JavaFactory();
        Object value = VParser.reader().parse("// c\n{a: [0x10, .5, true, null], b: {c: 'd'}, a: 'again',}", factory);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("a", "again");
        expected.put("b", Map.of("c", "d"));
        assertEquals(expected, value);
        assertEquals(Arrays.asList(16, 0.5, true, "null"), VParser.reader().parse(new StringReader(
                "[16, .5, true, null]"), "list", factory));
        Object first = VParser.reader(ParseOptions.builder().duplicateKeys(ParseOptions.DuplicateKeys.FIRST_WINS)
                .build()).parse("{a: 1, a: 2}", factory);
        assertEquals(Map.of("a", 1), first);
        Json5ParseException error = assertThrows(Json5ParseException.class, () -> VParser.reader().parse("[1, 2",
                "broken.json5", factory));
        assertEquals("broken.json5", error.sourceName());
        assertThrows(Json5ParseException.class, () -> VParser.reader(ParseOptions.builder()
                .duplicateKeys(ParseOptions.DuplicateKeys.ERROR).build()).parse("{a: 1, a: 2}", factory));
    }
}
