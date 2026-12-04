package com.arthou.ducard.data;

import java.util.*;

/** Authoritative profile. Transport copies deliberately omit session and server state. */
public final class Profile {
    public String uuid = "";
    public String spoken = "en_us", subtitles = "en_us";
    public int stage;
    public boolean complete;
    public boolean setupLocked;
    public Boolean originalNoGravity, originalNoPhysics;
    public Map<String, String> fields = new LinkedHashMap<>();
    public Set<String> visible = new LinkedHashSet<>(Set.of("name", "nationality", "photo"));
    public Map<String, String> published = new LinkedHashMap<>();
    public Set<String> publishedVisible = new LinkedHashSet<>();
    public static final Map<String, Integer> LIMITS = Map.ofEntries(
        Map.entry("name", 64), Map.entry("age", 4), Map.entry("gender", 32),
        Map.entry("pronouns", 64), Map.entry("sexuality", 64), Map.entry("nationality", 2),
        Map.entry("nickname", 32), Map.entry("personality", 256),
        Map.entry("biography", 1024), Map.entry("history", 2048), Map.entry("photo", 23000));
    public static final int REVIEW_STAGE = 12, COMPLETE_STAGE = 13;
    public static final List<String> STAGES = List.of("00_welcome", "01_select_language", "02_subtitle_language",
        "03_character_name", "04_character_age", "05_character_gender", "06_character_pronouns",
        "07_character_sexuality", "08_character_nationality", "09_character_photo", "12_character_extras",
        "13_privacy", "10_character_review", "11_setup_complete");

    public Profile copy(boolean publicOnly) {
        var out = new Profile(); out.uuid = uuid; out.complete = complete;
        out.stage = publicOnly ? REVIEW_STAGE : stage;
        if (!publicOnly) { out.spoken = spoken; out.subtitles = subtitles; }
        out.visible = new LinkedHashSet<>(publicOnly ? publishedVisible : visible);
        var source = publicOnly ? published : fields;
        source.forEach((k, v) -> { if (!publicOnly || publishedVisible.contains(k)) out.fields.put(k, v); });
        return out;
    }
    public void publish() {
        published = new LinkedHashMap<>(fields);
        publishedVisible = new LinkedHashSet<>(visible);
    }
    public static String clean(String key, String value) {
        if (!LIMITS.containsKey(key) || value == null || value.length() > LIMITS.get(key))
            throw new IllegalArgumentException("Invalid field: " + key);
        if (value.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n'))
            throw new IllegalArgumentException("Control characters are not allowed");
        String v = value.strip();
        if (key.equals("age") && !v.isEmpty() && (!v.matches("[0-9]{1,4}") || Integer.parseInt(v) > 9999))
            throw new IllegalArgumentException("Age must be between 0 and 9999");
        if (key.equals("nationality") && !v.isEmpty() && !Set.of(Locale.getISOCountries()).contains(v))
            throw new IllegalArgumentException("Invalid ISO country");
        if (key.equals("gender") && !Set.of("", "male", "female", "non_binary", "private").contains(v))
            throw new IllegalArgumentException("Invalid gender");
        return v;
    }
    public void requireStage(int step) {
        String required = switch(step) { case 3 -> "name"; case 4 -> "age"; case 8 -> "nationality"; case 9 -> "photo"; default -> ""; };
        if (!required.isEmpty() && fields.getOrDefault(required, "").isBlank())
            throw new IllegalArgumentException("Please complete " + required);
    }
    public void requireComplete() { for (int s : new int[]{3,4,8,9}) requireStage(s); }
    public static String locale(String input) {
        if (input == null || !input.matches("[a-z]{2,3}(_[a-z]{2})?"))
            throw new IllegalArgumentException("Invalid language");
        return input;
    }
    public static String audioLocale(String input) {
        return "en_us";
    }
}
