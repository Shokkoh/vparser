package com.shokkoh.vparser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * An immutable JSON5 object that keeps its members in insertion order.
 *
 * <p>Equality ignores member order, comments and positions, like JSON object semantics. The writer
 * prints members in insertion order unless {@link WriteOptions.KeyOrder#SORTED} is chosen.
 */
public final class Json5Object extends Json5Value {

    private static final Json5Object EMPTY = new Json5Object(new LinkedHashMap<>(), NO_COMMENTS, NO_COMMENTS,
            SourcePosition.UNKNOWN);

    private final Map<String, Member> members;
    private final List<Comment> innerComments;
    private int hash;

    Json5Object(LinkedHashMap<String, Member> members, List<Comment> comments, List<Comment> innerComments,
            SourcePosition position) {
        super(comments, position);
        this.members = Collections.unmodifiableMap(members);
        this.innerComments = innerComments;
    }

    /**
     * One key and its value, with the position of the key in the source.
     *
     * @param key         the member name
     * @param value       the member value; its comments are the comments of the member
     * @param keyPosition where the key starts, or {@link SourcePosition#UNKNOWN}
     */
    public record Member(String key, Json5Value value, SourcePosition keyPosition) {

        /**
         * Creates a member.
         *
         * @param key         the member name
         * @param value       the member value
         * @param keyPosition where the key starts
         */
        public Member {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(keyPosition, "keyPosition");
        }
    }

    /**
     * Returns the empty object.
     *
     * @return an object without members or comments
     */
    public static Json5Object empty() {
        return EMPTY;
    }

    /**
     * Creates an object from a map, keeping the map's iteration order.
     *
     * @param values the members
     * @return the object
     */
    public static Json5Object of(Map<String, ? extends Json5Value> values) {
        Builder builder = builder();
        values.forEach(builder::put);
        return builder.build();
    }

    /**
     * Starts building an object.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    @Override
    public Json5Type type() {
        return Json5Type.OBJECT;
    }

    /**
     * Returns the number of members.
     *
     * @return the member count
     */
    public int size() {
        return members.size();
    }

    /**
     * Tells whether the object has no members.
     *
     * @return {@code true} when empty
     */
    public boolean isEmpty() {
        return members.isEmpty();
    }

    /**
     * Tells whether a member exists.
     *
     * @param key the member name
     * @return {@code true} when present
     */
    public boolean has(String key) {
        return members.containsKey(key);
    }

    /**
     * Returns the value of a member.
     *
     * @param key the member name
     * @return the value, or {@code null} when absent
     */
    public Json5Value get(String key) {
        Member member = members.get(key);
        return member == null ? null : member.value();
    }

    /**
     * Returns the value of a member.
     *
     * @param key the member name
     * @return the value, or empty when absent
     */
    public Optional<Json5Value> find(String key) {
        return Optional.ofNullable(get(key));
    }

    /**
     * Returns a member with its key position.
     *
     * @param key the member name
     * @return the member, or {@code null} when absent
     */
    public Member member(String key) {
        return members.get(key);
    }

    /**
     * Returns the member names in insertion order.
     *
     * @return an unmodifiable view
     */
    public Set<String> keys() {
        return members.keySet();
    }

    /**
     * Returns the members in insertion order.
     *
     * @return an unmodifiable view
     */
    public Collection<Member> members() {
        return members.values();
    }

    /**
     * Returns the comments written inside the braces after the last member.
     *
     * @return an unmodifiable list, empty when there are none
     */
    public List<Comment> innerComments() {
        return innerComments;
    }

    /**
     * Returns a string member.
     *
     * @param key      the member name
     * @param fallback returned when the member is missing or not a string
     * @return the string value or the fallback
     */
    public String getString(String key, String fallback) {
        return get(key) instanceof Json5String string ? string.value() : fallback;
    }

    /**
     * Returns a number member as an {@code int}.
     *
     * @param key      the member name
     * @param fallback returned when the member is missing or not a number
     * @return the value or the fallback
     */
    public int getInt(String key, int fallback) {
        return get(key) instanceof Json5Number number ? number.intValue() : fallback;
    }

    /**
     * Returns a number member as a {@code long}.
     *
     * @param key      the member name
     * @param fallback returned when the member is missing or not a number
     * @return the value or the fallback
     */
    public long getLong(String key, long fallback) {
        return get(key) instanceof Json5Number number ? number.longValue() : fallback;
    }

    /**
     * Returns a number member as a {@code double}.
     *
     * @param key      the member name
     * @param fallback returned when the member is missing or not a number
     * @return the value or the fallback
     */
    public double getDouble(String key, double fallback) {
        return get(key) instanceof Json5Number number ? number.doubleValue() : fallback;
    }

    /**
     * Returns a boolean member.
     *
     * @param key      the member name
     * @param fallback returned when the member is missing or not a boolean
     * @return the value or the fallback
     */
    public boolean getBoolean(String key, boolean fallback) {
        return get(key) instanceof Json5Boolean bool ? bool.value() : fallback;
    }

    /**
     * Returns a copy with a member set. An existing member keeps its place; a new one goes last.
     *
     * @param key   the member name
     * @param value the new value
     * @return the new object
     */
    public Json5Object with(String key, Json5Value value) {
        return toBuilder().put(key, value).build();
    }

    /**
     * Returns a copy without a member.
     *
     * @param key the member name
     * @return the new object, or this object when the member is absent
     */
    public Json5Object without(String key) {
        if (!members.containsKey(key)) {
            return this;
        }
        return toBuilder().remove(key).build();
    }

    /**
     * Returns a copy whose inner comments are replaced.
     *
     * @param comments the comments written after the last member
     * @return the new object
     */
    public Json5Object withInnerComments(List<Comment> comments) {
        return new Json5Object(new LinkedHashMap<>(members), comments(), copyComments(comments), position());
    }

    @Override
    public Json5Object withComments(List<Comment> comments) {
        return new Json5Object(new LinkedHashMap<>(members), copyComments(comments), innerComments, position());
    }

    @Override
    public Json5Object withComments(Comment... comments) {
        return withComments(Arrays.asList(comments));
    }

    /**
     * Starts a builder holding this object's members and comments.
     *
     * @return a new builder
     */
    public Builder toBuilder() {
        Builder builder = new Builder();
        builder.members.putAll(members);
        builder.comments.addAll(comments());
        builder.innerComments.addAll(innerComments);
        builder.position = position();
        return builder;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Json5Object that) || that.members.size() != members.size()) {
            return false;
        }
        for (Member member : members.values()) {
            Member match = that.members.get(member.key());
            if (match == null || !match.value().equals(member.value())) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int h = hash;
        if (h == 0) {
            for (Member member : members.values()) {
                h += member.key().hashCode() ^ member.value().hashCode();
            }
            h = h == 0 ? 1 : h;
            hash = h;
        }
        return h;
    }

    /** A mutable builder for {@link Json5Object}. Not thread-safe. */
    public static final class Builder {

        private final LinkedHashMap<String, Member> members = new LinkedHashMap<>();
        private final List<Comment> comments = new ArrayList<>();
        private final List<Comment> innerComments = new ArrayList<>();
        private SourcePosition position = SourcePosition.UNKNOWN;

        private Builder() {
        }

        /**
         * Sets a member. An existing member keeps its place.
         *
         * @param key   the member name
         * @param value the value
         * @return this builder
         */
        public Builder put(String key, Json5Value value) {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(value, "value");
            Member old = members.get(key);
            members.put(key, new Member(key, value, old == null ? SourcePosition.UNKNOWN : old.keyPosition()));
            return this;
        }

        /**
         * Sets a member and attaches comments that the writer prints above it.
         *
         * @param key      the member name
         * @param value    the value
         * @param comments the comments; they replace the value's own comments
         * @return this builder
         */
        public Builder put(String key, Json5Value value, Comment... comments) {
            return put(key, value.withComments(comments));
        }

        /**
         * Sets a member and attaches one line comment per text argument.
         *
         * @param key          the member name
         * @param value        the value
         * @param commentLines the comment texts
         * @return this builder
         */
        public Builder put(String key, Json5Value value, String... commentLines) {
            return put(key, value.withLineComments(commentLines));
        }

        /**
         * Sets a string member.
         *
         * @param key   the member name
         * @param value the string
         * @return this builder
         */
        public Builder put(String key, String value) {
            return put(key, Json5String.of(value));
        }

        /**
         * Sets a number member.
         *
         * @param key   the member name
         * @param value the number
         * @return this builder
         */
        public Builder put(String key, long value) {
            return put(key, Json5Number.of(value));
        }

        /**
         * Sets a number member.
         *
         * @param key   the member name
         * @param value the number
         * @return this builder
         */
        public Builder put(String key, double value) {
            return put(key, Json5Number.of(value));
        }

        /**
         * Sets a boolean member.
         *
         * @param key   the member name
         * @param value the boolean
         * @return this builder
         */
        public Builder put(String key, boolean value) {
            return put(key, Json5Boolean.of(value));
        }

        /**
         * Removes a member.
         *
         * @param key the member name
         * @return this builder
         */
        public Builder remove(String key) {
            members.remove(key);
            return this;
        }

        /**
         * Adds comments printed above the object itself.
         *
         * @param extra the comments
         * @return this builder
         */
        public Builder comment(Comment... extra) {
            comments.addAll(Arrays.asList(extra));
            return this;
        }

        /**
         * Adds comments printed inside the braces after the last member.
         *
         * @param extra the comments
         * @return this builder
         */
        public Builder innerComment(Comment... extra) {
            innerComments.addAll(Arrays.asList(extra));
            return this;
        }

        /**
         * Builds the immutable object.
         *
         * @return the object
         */
        public Json5Object build() {
            return new Json5Object(new LinkedHashMap<>(members), copyComments(comments), copyComments(innerComments),
                    position);
        }
    }
}
