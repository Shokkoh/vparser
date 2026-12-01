package com.shokkoh.vparser;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Path;

/**
 * Entry point of Shokkoh's V-Parser, a JSON5 reader and writer.
 *
 * <p>Everything is opt-in: V-Parser only reads the text you pass to it and never changes how other
 * code parses JSON.
 *
 * <pre>{@code
 * Json5Value tree = VParser.parse(Path.of("config.json5"));
 * int speed = tree.asObject().getInt("speed", 1);
 *
 * Json5Object out = Json5Object.builder()
 *         .put("speed", Json5Number.of(2), "Movement speed multiplier")
 *         .build();
 * String text = VParser.write(out);
 * }</pre>
 */
public final class VParser {

    private static final Json5Reader DEFAULT_READER = new Json5Reader(ParseOptions.defaults());
    private static final Json5Writer DEFAULT_WRITER = new Json5Writer(WriteOptions.defaults());

    private VParser() {
    }

    /**
     * Creates a reader with the given settings.
     *
     * @param options the parser settings
     * @return a thread-safe reader
     */
    public static Json5Reader reader(ParseOptions options) {
        return options == ParseOptions.defaults() ? DEFAULT_READER : new Json5Reader(options);
    }

    /**
     * Returns a reader with the default settings.
     *
     * @return a thread-safe reader
     */
    public static Json5Reader reader() {
        return DEFAULT_READER;
    }

    /**
     * Creates a writer with the given settings.
     *
     * @param options the writer settings
     * @return a thread-safe writer
     */
    public static Json5Writer writer(WriteOptions options) {
        return options == WriteOptions.defaults() ? DEFAULT_WRITER : new Json5Writer(options);
    }

    /**
     * Returns a writer with the default settings (pretty JSON5).
     *
     * @return a thread-safe writer
     */
    public static Json5Writer writer() {
        return DEFAULT_WRITER;
    }

    /**
     * Parses JSON5 text with the default settings.
     *
     * @param text the text
     * @return the tree
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public static Json5Value parse(String text) {
        return DEFAULT_READER.parse(text);
    }

    /**
     * Parses JSON5 text.
     *
     * @param text    the text
     * @param options the parser settings
     * @return the tree
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public static Json5Value parse(String text, ParseOptions options) {
        return reader(options).parse(text);
    }

    /**
     * Parses JSON5 text with the default settings, without throwing for invalid input.
     *
     * @param text the text
     * @return the tree and the errors
     */
    public static ParseResult tryParse(String text) {
        return DEFAULT_READER.tryParse(text);
    }

    /**
     * Parses JSON5 text without throwing for invalid input.
     *
     * @param text    the text
     * @param options the parser settings
     * @return the tree and the errors
     */
    public static ParseResult tryParse(String text, ParseOptions options) {
        return reader(options).tryParse(text);
    }

    /**
     * Reads and parses all characters of a reader with the default settings. The reader is not
     * closed.
     *
     * @param reader the source
     * @return the tree
     * @throws IOException         if reading fails
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public static Json5Value parse(Reader reader) throws IOException {
        return DEFAULT_READER.parse(reader);
    }

    /**
     * Reads and parses a UTF-8 file with the default settings.
     *
     * @param path the file
     * @return the tree
     * @throws IOException         if reading fails
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public static Json5Value parse(Path path) throws IOException {
        return DEFAULT_READER.parse(path);
    }

    /**
     * Writes a tree as pretty JSON5 with the default settings.
     *
     * @param value the root value
     * @return the text
     */
    public static String write(Json5Value value) {
        return DEFAULT_WRITER.write(value);
    }

    /**
     * Writes a tree.
     *
     * @param value   the root value
     * @param options the writer settings
     * @return the text
     */
    public static String write(Json5Value value, WriteOptions options) {
        return writer(options).write(value);
    }

    /**
     * Writes a tree to a UTF-8 file, replacing its contents.
     *
     * @param value   the root value
     * @param options the writer settings
     * @param path    the file
     * @throws IOException if writing fails
     */
    public static void write(Json5Value value, WriteOptions options, Path path) throws IOException {
        writer(options).write(value, path);
    }
}
