package com.arthou.ducard.data;

import java.util.*;

/** A single legacy value remains valid; multiple values share the existing string field. */
public final class IdentitySelections {
    private IdentitySelections() {}
    public static List<String> values(String stored) {
        if (stored == null || stored.isBlank()) return List.of();
        return Arrays.stream(stored.split(";", -1)).map(String::strip).filter(v -> !v.isEmpty()).distinct().toList();
    }
    public static boolean contains(String stored, String value) { return values(stored).contains(value); }
    public static String toggle(String key, String stored, String value) {
        if (value.isEmpty()) return "";
        var selected = new LinkedHashSet<>(values(stored));
        if (!selected.add(value)) selected.remove(value);
        return Profile.clean(key, String.join("; ", selected));
    }
}
