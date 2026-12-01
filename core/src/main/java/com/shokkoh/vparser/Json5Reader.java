package com.shokkoh.vparser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * A configured JSON5 parser. Instances are immutable and thread-safe; create them with
 * {@link VParser#reader(ParseOptions)}.
 *
 * <p>Methods named {@code parse} return the tree or throw {@link Json5ParseException} with every
 * collected error. Methods named {@code tryParse} never throw for invalid text and return a
 * {@link ParseResult} with the errors and the partial tree.
 *
 * <p>Byte input is decoded as UTF-8 unless a charset is given. A leading byte order mark is treated
 * as whitespace, as the JSON5 specification allows.
 */
public final class Json5Reader {

    private static final int CHUNK = 8192;

    private final ParseOptions options;

    Json5Reader(ParseOptions options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    /**
     * Returns the settings of this reader.
     *
     * @return the settings
     */
    public ParseOptions options() {
        return options;
    }

    /**
     * Parses JSON5 text.
     *
     * @param text the text
     * @return the tree
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public Json5Value parse(String text) {
        return tryParse(text, null).orElseThrow();
    }

    /**
     * Parses JSON5 text, naming it in error messages.
     *
     * @param text       the text
     * @param sourceName a name such as a file name, or {@code null}
     * @return the tree
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public Json5Value parse(String text, String sourceName) {
        return tryParse(text, sourceName).orElseThrow();
    }

    /**
     * Parses JSON5 text without throwing for invalid input.
     *
     * @param text the text
     * @return the tree and the errors
     */
    public ParseResult tryParse(String text) {
        return tryParse(text, null);
    }

    /**
     * Parses JSON5 text without throwing for invalid input, naming it in error messages.
     *
     * @param text       the text
     * @param sourceName a name such as a file name, or {@code null}
     * @return the tree and the errors
     */
    public ParseResult tryParse(String text, String sourceName) {
        Objects.requireNonNull(text, "text");
        return Parser.parseTree(text, options, sourceName);
    }

    /**
     * Reads and parses all characters of a reader. The reader is not closed.
     *
     * @param reader the source
     * @return the tree
     * @throws IOException         if reading fails
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public Json5Value parse(Reader reader) throws IOException {
        return tryParse(reader, null).orElseThrow();
    }

    /**
     * Reads and parses all characters of a reader without throwing for invalid input. The reader is
     * not closed. Reading stops as soon as the input passes {@link ParseOptions#maxInputLength()}.
     *
     * @param reader     the source
     * @param sourceName a name such as a file name, or {@code null}
     * @return the tree and the errors
     * @throws IOException if reading fails
     */
    public ParseResult tryParse(Reader reader, String sourceName) throws IOException {
        String text = readLimited(reader);
        return text == null ? tooLong(sourceName) : tryParse(text, sourceName);
    }

    private String readLimited(Reader reader) throws IOException {
        Objects.requireNonNull(reader, "reader");
        long limit = options.maxInputLength();
        StringBuilder text = new StringBuilder(CHUNK);
        char[] buffer = new char[CHUNK];
        int read;
        while ((read = reader.read(buffer)) != -1) {
            text.append(buffer, 0, read);
            if (text.length() > limit) {
                return null;
            }
        }
        return text.toString();
    }

    /**
     * Parses JSON5 text straight into another tree model, such as Gson's. Comments and positions are
     * not reported to the factory.
     *
     * @param text    the text
     * @param factory builds the target model
     * @param <V>     the value type of the target model
     * @param <O>     the object type used while filling
     * @param <A>     the array type used while filling
     * @return the root value built by the factory
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public <V, O, A> V parse(String text, TreeFactory<V, O, A> factory) {
        return parse(text, null, factory);
    }

    /**
     * Parses JSON5 text straight into another tree model, naming the text in error messages.
     *
     * @param text       the text
     * @param sourceName a name such as a file name, or {@code null}
     * @param factory    builds the target model
     * @param <V>        the value type of the target model
     * @param <O>        the object type used while filling
     * @param <A>        the array type used while filling
     * @return the root value built by the factory
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public <V, O, A> V parse(String text, String sourceName, TreeFactory<V, O, A> factory) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(factory, "factory");
        return Parser.parseWith(text, options, factory, sourceName);
    }

    /**
     * Reads all characters of a reader and parses them straight into another tree model. The reader
     * is not closed.
     *
     * @param reader     the source
     * @param sourceName a name such as a file name, or {@code null}
     * @param factory    builds the target model
     * @param <V>        the value type of the target model
     * @param <O>        the object type used while filling
     * @param <A>        the array type used while filling
     * @return the root value built by the factory
     * @throws IOException         if reading fails
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public <V, O, A> V parse(Reader reader, String sourceName, TreeFactory<V, O, A> factory) throws IOException {
        String text = readLimited(reader);
        if (text == null) {
            tooLong(sourceName).orElseThrow();
        }
        return parse(text, sourceName, factory);
    }

    /**
     * Reads a UTF-8 file and parses it straight into another tree model.
     *
     * @param path    the file
     * @param factory builds the target model
     * @param <V>     the value type of the target model
     * @param <O>     the object type used while filling
     * @param <A>     the array type used while filling
     * @return the root value built by the factory
     * @throws IOException         if reading fails
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public <V, O, A> V parse(Path path, TreeFactory<V, O, A> factory) throws IOException {
        Objects.requireNonNull(path, "path");
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return parse(reader, sourceNameOf(path), factory);
        }
    }

    private static String sourceNameOf(Path path) {
        return path.getFileName() == null ? path.toString() : path.getFileName().toString();
    }

    /**
     * Reads and parses a UTF-8 stream. The stream is not closed.
     *
     * @param input the source
     * @return the tree
     * @throws IOException         if reading fails
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public Json5Value parse(InputStream input) throws IOException {
        return parse(input, StandardCharsets.UTF_8);
    }

    /**
     * Reads and parses a stream in the given charset. The stream is not closed.
     *
     * @param input   the source
     * @param charset the text encoding
     * @return the tree
     * @throws IOException         if reading fails
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public Json5Value parse(InputStream input, Charset charset) throws IOException {
        return tryParse(new InputStreamReader(input, charset), null).orElseThrow();
    }

    /**
     * Reads and parses a UTF-8 file. The file name appears in error messages.
     *
     * @param path the file
     * @return the tree
     * @throws IOException         if reading fails
     * @throws Json5ParseException if the text is not valid JSON5
     */
    public Json5Value parse(Path path) throws IOException {
        return tryParse(path).orElseThrow();
    }

    /**
     * Reads and parses a UTF-8 file without throwing for invalid input.
     *
     * @param path the file
     * @return the tree and the errors
     * @throws IOException if reading fails
     */
    public ParseResult tryParse(Path path) throws IOException {
        return tryParse(path, StandardCharsets.UTF_8);
    }

    /**
     * Reads and parses a file in the given charset without throwing for invalid input.
     *
     * @param path    the file
     * @param charset the text encoding
     * @return the tree and the errors
     * @throws IOException if reading fails
     */
    public ParseResult tryParse(Path path, Charset charset) throws IOException {
        Objects.requireNonNull(path, "path");
        try (Reader reader = Files.newBufferedReader(path, charset)) {
            return tryParse(reader, sourceNameOf(path));
        }
    }

    private ParseResult tooLong(String sourceName) {
        ParseError error = new ParseError(new SourcePosition(1, 1, 0),
                "Input is longer than the limit of " + options.maxInputLength() + " characters", "");
        return new ParseResult(null, List.of(error), sourceName);
    }
}
