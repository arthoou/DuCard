package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class UiText {
    private static final Map<String, JsonObject> CACHE = new HashMap<>();
    private UiText() {}
    public static String get(String language, String key) {
        var values = CACHE.computeIfAbsent(language, UiText::load);
        if (values.has(key)) return values.get(key).getAsString();
        var english = CACHE.computeIfAbsent("en_us", UiText::load);
        return english.has(key) ? english.get(key).getAsString() : key;
    }
    private static JsonObject load(String language) {
        var resource = Minecraft.getInstance().getResourceManager().getResource(DuCard.id("ui/" + language + ".json"));
        if (resource.isEmpty()) return new JsonObject();
        try (var reader = resource.get().openAsReader()) { return DuCard.JSON.fromJson(reader, JsonObject.class); }
        catch (Exception e) { DuCard.LOG.warn("Could not load DuCard UI {}", language); return new JsonObject(); }
    }
    public static void clear() { CACHE.clear(); }
}
