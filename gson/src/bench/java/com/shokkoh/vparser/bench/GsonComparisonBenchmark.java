package com.shokkoh.vparser.bench;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.shokkoh.vparser.Json5Value;
import com.shokkoh.vparser.ParseOptions;
import com.shokkoh.vparser.VParser;
import com.shokkoh.vparser.WriteOptions;
import com.shokkoh.vparser.gson.Json5Gson;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;

/** Times V-Parser against Gson on a generated plain-JSON document. Run with {@code gradlew :gson:benchmark}. */
public final class GsonComparisonBenchmark {

    private static final int WARMUP = 6;
    private static final int RUNS = 12;

    private GsonComparisonBenchmark() {
    }

    /**
     * Runs the benchmark.
     *
     * @param args ignored
     */
    public static void main(String[] args) {
        String text = generate(120_000);
        double megabytes = text.length() / 1_000_000.0;
        System.out.printf(Locale.ROOT, "Document: %.1f million characters of plain JSON%n", megabytes);
        System.out.printf(Locale.ROOT, "Java %s, %d warm-up runs, median of %d runs%n%n",
                System.getProperty("java.version"), WARMUP, RUNS);

        ParseOptions bare = ParseOptions.builder().captureComments(false).trackPositions(false).build();
        Gson gson = new Gson();
        JsonElement gsonTree = JsonParser.parseString(text);
        Json5Value tree = VParser.parse(text);
        if (!Json5Gson.toGson(tree).equals(gsonTree)) {
            throw new IllegalStateException("V-Parser and Gson disagree on the document");
        }

        double gsonParse = time("Gson JsonParser.parseString", megabytes, () -> JsonParser.parseString(text));
        time("V-Parser parse (positions + comments)", megabytes, () -> VParser.parse(text));
        time("V-Parser parse (positions and comments off)", megabytes, () -> VParser.parse(text, bare));
        double toGson = time("V-Parser Json5Gson.parse (to JsonElement)", megabytes, () -> Json5Gson.parse(text));
        System.out.printf(Locale.ROOT, "%nJson5Gson.parse / Gson parse time ratio: %.2f%n%n", toGson / gsonParse);
        time("Gson toJson (compact)", megabytes, () -> gson.toJson(gsonTree));
        time("V-Parser write (compact strict JSON)", megabytes,
                () -> VParser.write(tree, WriteOptions.json().toBuilder().pretty(false).build()));
        time("V-Parser write (pretty JSON5)", megabytes, () -> VParser.write(tree));
    }

    private static double time(String label, double megabytes, Supplier<Object> work) {
        Object sink = null;
        for (int i = 0; i < WARMUP; i++) {
            sink = work.get();
        }
        long[] samples = new long[RUNS];
        for (int i = 0; i < RUNS; i++) {
            long start = System.nanoTime();
            sink = work.get();
            samples[i] = System.nanoTime() - start;
        }
        Arrays.sort(samples);
        double millis = samples[RUNS / 2] / 1_000_000.0;
        System.out.printf(Locale.ROOT, "%-46s %8.1f ms  %7.1f MB/s%n", label, millis, megabytes / (millis / 1000.0));
        if (sink == null) {
            throw new IllegalStateException();
        }
        return millis;
    }

    private static String generate(int records) {
        Random random = new Random(42);
        StringBuilder out = new StringBuilder(records * 220);
        out.append("{\"generated\":true,\"records\":[");
        for (int i = 0; i < records; i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append("{\"id\":").append(i)
                    .append(",\"name\":\"record-").append(Integer.toHexString(random.nextInt())).append('"')
                    .append(",\"score\":").append(random.nextDouble() * 1000)
                    .append(",\"active\":").append(random.nextBoolean())
                    .append(",\"tags\":[\"alpha\",\"beta\",\"gamma\\n\\u00e9\"]")
                    .append(",\"position\":{\"x\":").append(random.nextInt(10_000) - 5000)
                    .append(",\"y\":").append(random.nextInt(256))
                    .append(",\"z\":").append(random.nextGaussian())
                    .append("},\"parent\":").append(i % 7 == 0 ? "null" : Integer.toString(i / 7))
                    .append(",\"description\":\"A moderately long description used to exercise string scanning "
                            + "with some \\\"quotes\\\" inside\"}");
        }
        out.append("]}");
        return out.toString();
    }
}
