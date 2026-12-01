package com.shokkoh.vparser.gson;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSyntaxException;
import com.shokkoh.vparser.Comment;
import com.shokkoh.vparser.Json5Number;
import com.shokkoh.vparser.Json5ParseException;
import com.shokkoh.vparser.Json5Value;
import com.shokkoh.vparser.VParser;
import com.shokkoh.vparser.WriteOptions;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Json5GsonTest {

    static final class Settings {
        int speed;
        double ratio;
        String name;
        List<Integer> tiers;
        boolean enabled;
    }

    @Test
    void parsesJson5IntoGsonTrees() {
        JsonElement element = Json5Gson.parse("""
                // comment
                {
                  speed: 0x10,
                  ratio: .5,
                  name: 'Goku',
                  tiers: [1, 2, 3,],
                  enabled: true,
                }""");
        Settings settings = new Gson().fromJson(element, Settings.class);
        assertEquals(16, settings.speed);
        assertEquals(0.5, settings.ratio);
        assertEquals("Goku", settings.name);
        assertEquals(List.of(1, 2, 3), settings.tiers);
        assertTrue(settings.enabled);
        assertEquals("{\"speed\":16,\"ratio\":0.5,\"name\":\"Goku\",\"tiers\":[1,2,3],\"enabled\":true}",
                new Gson().toJson(element));
    }

    @Test
    void matchesGsonOnPlainJson() throws IOException {
        Path suite = Path.of(System.getProperty("vparser.root", ".."), "testdata", "json5-tests");
        List<Path> jsonFiles;
        try (Stream<Path> files = Files.walk(suite)) {
            jsonFiles = files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
        int compared = 0;
        for (Path file : jsonFiles) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement gson;
            try {
                gson = JsonParser.parseString(text);
            } catch (JsonSyntaxException gsonRejectsComments) {
                continue;
            }
            compared++;
            JsonElement ours = Json5Gson.parse(text);
            assertEquals(gson, ours, file.toString());
            assertEquals(new Gson().toJson(gson), new Gson().toJson(ours), file.toString());
        }
        assertTrue(compared >= 20, "compared " + compared + " files");
    }

    @Test
    void convertsEveryKindBothWays() {
        JsonObject object = new JsonObject();
        object.addProperty("int", 7);
        object.addProperty("long", 1L << 40);
        object.addProperty("double", 2.5);
        object.addProperty("nan", Double.NaN);
        object.addProperty("big", new BigInteger("123456789012345678901234567890"));
        object.addProperty("decimal", new BigDecimal("1.50"));
        object.addProperty("string", "text");
        object.addProperty("char", 'c');
        object.addProperty("bool", false);
        object.add("null", JsonNull.INSTANCE);
        JsonArray array = new JsonArray();
        array.add(1);
        array.add(new JsonObject());
        object.add("array", array);
        Json5Value tree = Json5Gson.fromGson(object);
        assertEquals("{int:7,long:1099511627776,double:2.5,nan:NaN,big:123456789012345678901234567890,"
                + "decimal:1.50,string:\"text\",char:\"c\",bool:false,null:null,array:[1,{}]}",
                VParser.write(tree, WriteOptions.compact()));
        JsonElement back = Json5Gson.toGson(tree);
        assertEquals(object, back);
        assertEquals(List.copyOf(object.keySet()), List.copyOf(back.getAsJsonObject().keySet()));
    }

    @Test
    void keepsJson5NumberSpellingThroughGson() {
        Json5Value tree = VParser.parse("[0x1F, .5, +1, 5., 1e3, -Infinity, NaN]");
        JsonElement element = Json5Gson.toGson(tree);
        JsonPrimitive hex = element.getAsJsonArray().get(0).getAsJsonPrimitive();
        assertEquals(31, hex.getAsInt());
        assertEquals("31", hex.getAsString());
        assertEquals(new BigDecimal("0.5"), element.getAsJsonArray().get(1).getAsBigDecimal());
        assertEquals("0x1F", ((PreservedNumber) hex.getAsNumber()).json5Text());
        assertEquals(Double.NEGATIVE_INFINITY, element.getAsJsonArray().get(5).getAsDouble());
        assertEquals("[0x1F,.5,+1,5.,1e3,-Infinity,NaN]", VParser.write(Json5Gson.fromGson(element),
                WriteOptions.compact()));
        assertEquals("[31,0.5,1,5,1e3,-Infinity,NaN]", new GsonBuilder().serializeSpecialFloatingPointValues()
                .create().toJson(element));
        assertEquals(new JsonPrimitive(31), hex);
        assertEquals(Json5Number.of(31), Json5Gson.fromGson(new JsonPrimitive(31)));
    }

    @Test
    void writesDocumentedFilesFromGson(@TempDir Path dir) throws IOException {
        Settings settings = new Settings();
        settings.speed = 2;
        settings.ratio = 0.25;
        settings.name = "Vegeta";
        settings.tiers = List.of(1);
        settings.enabled = true;
        JsonElement element = new Gson().toJsonTree(settings);
        Json5Value documented = Json5Gson.fromGson(element, Map.of(
                "speed", "Movement speed multiplier",
                "tiers.0", "First tier"));
        Path file = dir.resolve("settings.json5");
        VParser.write(documented, WriteOptions.defaults(), file);
        assertEquals("""
                {
                  // Movement speed multiplier
                  speed: 2,
                  ratio: 0.25,
                  name: "Vegeta",
                  tiers: [
                    // First tier
                    1
                  ],
                  enabled: true
                }""", Files.readString(file));
        assertEquals(element, Json5Gson.parse(file));
        assertEquals(List.of(Comment.line("Movement speed multiplier")),
                VParser.parse(file).asObject().get("speed").comments());
        Json5Gson.write(element, WriteOptions.json(), file);
        assertEquals(element, JsonParser.parseString(Files.readString(file)));
    }

    @Test
    void reportsErrorsAndReadsReaders() throws IOException {
        Json5ParseException error = assertThrows(Json5ParseException.class, () -> Json5Gson.parse("{a: }"));
        assertEquals(5, error.firstError().position().column());
        assertEquals(new JsonPrimitive(3), Json5Gson.parse(new StringReader("// x\n3")));
    }

    @Test
    void leavesGsonBehaviourUntouched() {
        String json5 = "{a: 1, // comment\n b: 'x',}";
        Gson before = new Gson();
        boolean strictBefore = rejects(before, "{a: 1} trailing");
        Json5Gson.parse(json5);
        Json5Gson.toGson(VParser.parse(json5));
        Json5Gson.write(new JsonObject(), WriteOptions.defaults());
        Gson after = new Gson();
        assertEquals(strictBefore, rejects(after, "{a: 1} trailing"));
        assertEquals(new Gson().toJson(JsonParser.parseString("[1.0, 2]")), after.toJson(JsonParser.parseString(
                "[1.0, 2]")));
        assertEquals("{}", after.toJson(new JsonObject()));
    }

    private static boolean rejects(Gson gson, String text) {
        try {
            gson.fromJson(text, JsonElement.class);
            return false;
        } catch (JsonSyntaxException expected) {
            return true;
        }
    }
}
