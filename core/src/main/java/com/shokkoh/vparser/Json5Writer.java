package com.shokkoh.vparser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * A configured JSON5 (or strict JSON) writer. Instances are immutable and thread-safe; create them
 * with {@link VParser#writer(WriteOptions)}.
 */
public final class Json5Writer {

    private final WriteOptions options;

    Json5Writer(WriteOptions options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    /**
     * Returns the settings of this writer.
     *
     * @return the settings
     */
    public WriteOptions options() {
        return options;
    }

    /**
     * Writes a tree to a string.
     *
     * @param value the root value
     * @return the text
     * @throws IllegalArgumentException in strict JSON mode, for {@code NaN} or an infinity when
     *     {@link WriteOptions.NonFinite#FAIL} is chosen
     */
    public String write(Json5Value value) {
        Objects.requireNonNull(value, "value");
        StringBuilder out = new StringBuilder(256);
        new Emitter(options, out).writeDocument(value);
        return out.toString();
    }

    /**
     * Writes a tree to an {@link Appendable} such as a {@link java.io.Writer}. It is not closed.
     *
     * @param value  the root value
     * @param target where the text goes
     * @throws IOException if appending fails
     */
    public void write(Json5Value value, Appendable target) throws IOException {
        target.append(write(value));
    }

    /**
     * Writes a tree to a UTF-8 file, replacing its contents.
     *
     * @param value the root value
     * @param path  the file
     * @throws IOException if writing fails
     */
    public void write(Json5Value value, Path path) throws IOException {
        Files.writeString(path, write(value), StandardCharsets.UTF_8);
    }
}
