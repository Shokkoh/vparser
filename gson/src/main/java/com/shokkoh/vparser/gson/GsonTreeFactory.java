package com.shokkoh.vparser.gson;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.shokkoh.vparser.Json5Number;
import com.shokkoh.vparser.TreeFactory;

final class GsonTreeFactory implements TreeFactory<JsonElement, JsonObject, JsonArray> {

    static final GsonTreeFactory INSTANCE = new GsonTreeFactory();

    private static final JsonPrimitive TRUE = new JsonPrimitive(true);
    private static final JsonPrimitive FALSE = new JsonPrimitive(false);

    private GsonTreeFactory() {
    }

    @Override
    public JsonObject newObject() {
        return new JsonObject();
    }

    @Override
    public boolean contains(JsonObject object, String key) {
        return object.has(key);
    }

    @Override
    public void put(JsonObject object, String key, JsonElement value) {
        object.add(key, value);
    }

    @Override
    public JsonElement finishObject(JsonObject object) {
        return object;
    }

    @Override
    public JsonArray newArray() {
        return new JsonArray();
    }

    @Override
    public void add(JsonArray array, JsonElement value) {
        array.add(value);
    }

    @Override
    public JsonElement finishArray(JsonArray array) {
        return array;
    }

    @Override
    public JsonElement string(String value) {
        return new JsonPrimitive(value);
    }

    @Override
    public JsonElement number(Json5Number value) {
        return Json5Gson.toGsonNumber(value);
    }

    @Override
    public JsonElement bool(boolean value) {
        return value ? TRUE : FALSE;
    }

    @Override
    public JsonElement nullValue() {
        return JsonNull.INSTANCE;
    }
}
