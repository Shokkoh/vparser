package com.shokkoh.vparser;

/**
 * Builds another library's tree model straight from JSON5 text, without creating a V-Parser tree
 * first. Pass an implementation to {@link Json5Reader#parse(String, TreeFactory)}.
 *
 * <p>The parser calls the methods in document order: it creates a container, fills it, then finishes
 * it. Comments and positions are not reported. Duplicate keys follow
 * {@link ParseOptions#duplicateKeys()}: with {@code LAST_WINS} the parser simply calls
 * {@link #put} again, so the factory decides how a repeated key is stored.
 *
 * @param <V> the value type of the target model
 * @param <O> the mutable object type used while an object is being filled
 * @param <A> the mutable array type used while an array is being filled
 */
public interface TreeFactory<V, O, A> {

    /**
     * Creates an empty object to fill.
     *
     * @return the new object
     */
    O newObject();

    /**
     * Tells whether a key was already put into an object. Only used when duplicate keys are not
     * resolved with {@code LAST_WINS}.
     *
     * @param object the object being filled
     * @param key    the key
     * @return {@code true} when the key is present
     */
    boolean contains(O object, String key);

    /**
     * Adds or replaces a member.
     *
     * @param object the object being filled
     * @param key    the key
     * @param value  the value
     */
    void put(O object, String key, V value);

    /**
     * Turns a filled object into a value.
     *
     * @param object the filled object
     * @return the value
     */
    V finishObject(O object);

    /**
     * Creates an empty array to fill.
     *
     * @return the new array
     */
    A newArray();

    /**
     * Appends an element.
     *
     * @param array the array being filled
     * @param value the element
     */
    void add(A array, V value);

    /**
     * Turns a filled array into a value.
     *
     * @param array the filled array
     * @return the value
     */
    V finishArray(A array);

    /**
     * Creates a string value.
     *
     * @param value the text, with escapes resolved
     * @return the value
     */
    V string(String value);

    /**
     * Creates a number value.
     *
     * @param value the number, keeping its source text
     * @return the value
     */
    V number(Json5Number value);

    /**
     * Creates a boolean value.
     *
     * @param value the boolean
     * @return the value
     */
    V bool(boolean value);

    /**
     * Creates the {@code null} value.
     *
     * @return the value
     */
    V nullValue();
}
