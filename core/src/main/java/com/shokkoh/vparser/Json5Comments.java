package com.shokkoh.vparser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Attaches comments to values deep inside a tree by path, so a program can export a documented file
 * from data that was built without comments (for example a tree converted from Gson).
 *
 * <p>A path is a list of segments: object keys, or decimal indexes for arrays. The string form
 * separates segments with dots ({@code "combat.melee.damage"}, {@code "tiers.0.name"}); use the
 * list form when a key itself contains a dot. The empty path names the root.
 *
 * <pre>{@code
 * Json5Value documented = Json5Comments.attachLines(tree, Map.of(
 *         "speed", "Movement speed multiplier",
 *         "combat.damage", "Base damage before modifiers"));
 * }</pre>
 */
public final class Json5Comments {

    private Json5Comments() {
    }

    /**
     * Appends comments to the value at a dotted path.
     *
     * @param root     the tree
     * @param path     the dotted path, or an empty string for the root
     * @param comments the comments to append
     * @return a new tree with the comments attached
     * @throws IllegalArgumentException if the path does not exist in the tree
     */
    public static Json5Value attach(Json5Value root, String path, Comment... comments) {
        return attach(root, split(path), Arrays.asList(comments));
    }

    /**
     * Appends comments to the value at a path given as segments.
     *
     * @param root     the tree
     * @param path     the segments
     * @param comments the comments to append
     * @return a new tree with the comments attached
     * @throws IllegalArgumentException if the path does not exist in the tree
     */
    public static Json5Value attach(Json5Value root, List<String> path, List<Comment> comments) {
        Objects.requireNonNull(root, "root");
        return attachAt(root, path, 0, comments);
    }

    /**
     * Appends line comments to many dotted paths at once. Each text may span several lines.
     *
     * @param root   the tree
     * @param byPath comment text per dotted path
     * @return a new tree with the comments attached
     * @throws IllegalArgumentException if a path does not exist in the tree
     */
    public static Json5Value attachLines(Json5Value root, Map<String, String> byPath) {
        Json5Value result = root;
        for (Map.Entry<String, String> entry : byPath.entrySet()) {
            result = attach(result, split(entry.getKey()), List.of(Comment.line(entry.getValue())));
        }
        return result;
    }

    /**
     * Appends comments to many dotted paths at once.
     *
     * @param root   the tree
     * @param byPath comments per dotted path
     * @return a new tree with the comments attached
     * @throws IllegalArgumentException if a path does not exist in the tree
     */
    public static Json5Value attachAll(Json5Value root, Map<String, List<Comment>> byPath) {
        Json5Value result = root;
        for (Map.Entry<String, List<Comment>> entry : byPath.entrySet()) {
            result = attach(result, split(entry.getKey()), entry.getValue());
        }
        return result;
    }

    private static List<String> split(String path) {
        Objects.requireNonNull(path, "path");
        if (path.isEmpty()) {
            return List.of();
        }
        List<String> segments = new ArrayList<>();
        int start = 0;
        int dot;
        while ((dot = path.indexOf('.', start)) >= 0) {
            segments.add(path.substring(start, dot));
            start = dot + 1;
        }
        segments.add(path.substring(start));
        return segments;
    }

    private static Json5Value attachAt(Json5Value node, List<String> path, int index, List<Comment> comments) {
        if (index == path.size()) {
            return node.withAddedComments(comments);
        }
        String segment = path.get(index);
        if (node instanceof Json5Object object) {
            Json5Value child = object.get(segment);
            if (child == null) {
                throw missing(path, index);
            }
            return object.with(segment, attachAt(child, path, index + 1, comments));
        }
        if (node instanceof Json5Array array) {
            int position;
            try {
                position = Integer.parseInt(segment);
            } catch (NumberFormatException notIndex) {
                throw missing(path, index);
            }
            if (position < 0 || position >= array.size()) {
                throw missing(path, index);
            }
            return array.with(position, attachAt(array.get(position), path, index + 1, comments));
        }
        throw missing(path, index);
    }

    private static IllegalArgumentException missing(List<String> path, int index) {
        return new IllegalArgumentException("No value at path '" + String.join(".", path) + "' (segment '"
                + path.get(index) + "' not found)");
    }
}
