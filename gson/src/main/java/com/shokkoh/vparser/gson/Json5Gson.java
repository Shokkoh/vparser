package com.shokkoh.vparser.gson;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.shokkoh.vparser.Json5Array;
import com.shokkoh.vparser.Json5Boolean;
import com.shokkoh.vparser.Json5Comments;
import com.shokkoh.vparser.Json5Null;
import com.shokkoh.vparser.Json5Number;
import com.shokkoh.vparser.Json5Object;
import com.shokkoh.vparser.Json5String;
import com.shokkoh.vparser.Json5Value;
import com.shokkoh.vparser.ParseOptions;
import com.shokkoh.vparser.VParser;
import com.shokkoh.vparser.WriteOptions;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Converts between V-Parser trees and Gson {@link JsonElement} trees.
 *
 * <p>This class only copies trees. It never touches Gson's own state: it registers no type adapters,
 * changes no reader or writer settings and uses no reflection, so other code that uses Gson keeps
 * behaving exactly as before.
 *
 * <p>Conversion to Gson drops comments and positions. Finite numbers become {@link PreservedNumber},
 * which Gson writes in strict JSON form; {@code NaN} and the infinities become {@link Double} values.
 * Strings, booleans and {@code null} map one to one, and object member order is kept.
 *
 * <pre>{@code
 * JsonElement config = Json5Gson.parse(Path.of("config.json5"));
 * MyConfig value = new Gson().fromJson(config, MyConfig.class);
 *
 * JsonElement out = new Gson().toJsonTree(value);
 * Json5Gson.write(out, WriteOptions.defaults(), Path.of("config.json5"));
 * }</pre>
 */
public final class Json5Gson {


    private Json5Gson() {
    }

    /**
     * Converts a V-Parser tree to a Gson tree.
     *
     * @param value the V-Parser tree
     * @return a new Gson tree
     */
    public static JsonElement toGson(Json5Value value) {
        Objects.requireNonNull(value, "value");
        return switch (value) {
            case Json5Object object -> {
                JsonObject result = new JsonObject();
                for (Json5Object.Member member : object.members()) {
                    result.add(member.key(), toGson(member.value()));
                }
                yield result;
            }
            case Json5Array array -> {
                JsonArray result = new JsonArray(array.size());
                for (Json5Value element : array) {
                    result.add(toGson(element));
                }
                yield result;
            }
            case Json5String string -> new JsonPrimitive(string.value());
            case Json5Number number -> toGsonNumber(number);
            case Json5Boolean bool -> new JsonPrimitive(bool.value());
            case Json5Null ignored -> JsonNull.INSTANCE;
        };
    }

    static JsonPrimitive toGsonNumber(Json5Number number) {
        return number.isFinite() ? new JsonPrimitive(new PreservedNumber(number))
                : new JsonPrimitive(number.doubleValue());
    }

    /**
     * Converts a Gson tree to a V-Parser tree. A Java {@code null} is treated like
     * {@link JsonNull}.
     *
     * @param element the Gson tree
     * @return a new V-Parser tree without comments
     */
    public static Json5Value fromGson(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return Json5Null.of();
        }
        if (element.isJsonObject()) {
            Json5Object.Builder builder = Json5Object.builder();
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                builder.put(entry.getKey(), fromGson(entry.getValue()));
            }
            return builder.build();
        }
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            List<Json5Value> values = new ArrayList<>(array.size());
            for (JsonElement item : array) {
                values.add(fromGson(item));
            }
            return Json5Array.of(values);
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (primitive.isBoolean()) {
            return Json5Boolean.of(primitive.getAsBoolean());
        }
        if (primitive.isString()) {
            return Json5String.of(primitive.getAsString());
        }
        return fromNumber(primitive.getAsNumber());
    }

    /**
     * Converts a Gson tree to a V-Parser tree and attaches line comments by dotted path, ready to be
     * written as a documented JSON5 file.
     *
     * @param element          the Gson tree
     * @param commentsByPath   comment text per dotted path, as in
     *     {@link com.shokkoh.vparser.Json5Comments#attachLines}
     * @return a new V-Parser tree with the comments attached
     * @throws IllegalArgumentException if a path does not exist in the tree
     */
    public static Json5Value fromGson(JsonElement element, Map<String, String> commentsByPath) {
        return Json5Comments.attachLines(fromGson(element), commentsByPath);
    }

    private static Json5Value fromNumber(Number number) {
        if (number instanceof PreservedNumber preserved) {
            return preserved.number();
        }
        if (number instanceof Double || number instanceof Float) {
            double value = number.doubleValue();
            return Json5Number.of(value);
        }
        if (number instanceof Integer || number instanceof Long || number instanceof Short
                || number instanceof Byte) {
            return Json5Number.of(number.longValue());
        }
        if (number instanceof BigInteger big) {
            return Json5Number.of(big);
        }
        if (number instanceof BigDecimal decimal) {
            return Json5Number.of(decimal);
        }
        String text = number.toString();
        try {
            return Json5Number.ofRaw(text);
        } catch (IllegalArgumentException notJson5) {
            return Json5Number.of(number.doubleValue());
        }
    }

    /**
     * Parses JSON5 text into a Gson tree with the default settings.
     *
     * @param text the text
     * @return the Gson tree
     * @throws com.shokkoh.vparser.Json5ParseException if the text is not valid JSON5
     */
    public static JsonElement parse(String text) {
        return VParser.reader().parse(text, GsonTreeFactory.INSTANCE);
    }

    /**
     * Parses JSON5 text into a Gson tree.
     *
     * @param text    the text
     * @param options the parser settings; comments and positions are never collected on this path
     * @return the Gson tree
     * @throws com.shokkoh.vparser.Json5ParseException if the text is not valid JSON5
     */
    public static JsonElement parse(String text, ParseOptions options) {
        return VParser.reader(options).parse(text, GsonTreeFactory.INSTANCE);
    }

    /**
     * Reads and parses all characters of a reader into a Gson tree. The reader is not closed.
     *
     * @param reader the source
     * @return the Gson tree
     * @throws IOException                             if reading fails
     * @throws com.shokkoh.vparser.Json5ParseException if the text is not valid JSON5
     */
    public static JsonElement parse(Reader reader) throws IOException {
        return VParser.reader().parse(reader, null, GsonTreeFactory.INSTANCE);
    }

    /**
     * Reads and parses a UTF-8 file into a Gson tree.
     *
     * @param path the file
     * @return the Gson tree
     * @throws IOException                             if reading fails
     * @throws com.shokkoh.vparser.Json5ParseException if the text is not valid JSON5
     */
    public static JsonElement parse(Path path) throws IOException {
        return VParser.reader().parse(path, GsonTreeFactory.INSTANCE);
    }

    /**
     * Reads and parses a file into a Gson tree.
     *
     * @param path    the file
     * @param options the parser settings
     * @return the Gson tree
     * @throws IOException                             if reading fails
     * @throws com.shokkoh.vparser.Json5ParseException if the text is not valid JSON5
     */
    public static JsonElement parse(Path path, ParseOptions options) throws IOException {
        return VParser.reader(options).parse(path, GsonTreeFactory.INSTANCE);
    }

    /**
     * Writes a Gson tree as JSON5 or JSON text.
     *
     * @param element the Gson tree
     * @param options the writer settings
     * @return the text
     */
    public static String write(JsonElement element, WriteOptions options) {
        return VParser.write(fromGson(element), options);
    }

    /**
     * Writes a Gson tree to a UTF-8 file, replacing its contents.
     *
     * @param element the Gson tree
     * @param options the writer settings
     * @param path    the file
     * @throws IOException if writing fails
     */
    public static void write(JsonElement element, WriteOptions options, Path path) throws IOException {
        VParser.write(fromGson(element), options, path);
    }
}
