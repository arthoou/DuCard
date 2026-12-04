package com.arthou.ducard.data;

import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import javax.imageio.ImageIO;

/** Validates the same setup actions on the lobby and on standalone DuCard servers. */
public final class SetupFlow {
    public static Profile update(Profile profile, String action, JsonObject body) throws Exception {
        if (body == null || !body.has("stage") || body.get("stage").getAsInt() != profile.stage)
            throw new IllegalArgumentException("Stale setup step");
        Profile next = profile.copy(false);
        next.published = new LinkedHashMap<>(profile.published);
        next.publishedVisible = new LinkedHashSet<>(profile.publishedVisible);
        if (body.has("fields")) {
            var fields = body.getAsJsonObject("fields");
            if (fields.size() > Profile.LIMITS.size()) throw new IllegalArgumentException("Too many fields");
            for (var entry : fields.entrySet()) {
                String key = entry.getKey();
                String value = Profile.clean(key, entry.getValue().getAsString());
                if (key.equals("photo") && !value.isEmpty() && !value.equals(profile.fields.get(key))) validatePhoto(value);
                if (value.isEmpty()) next.fields.remove(key);
                else next.fields.put(key, value);
            }
        }
        if (body.has("spoken")) next.spoken = Profile.locale(body.get("spoken").getAsString());
        if (body.has("subtitles")) next.subtitles = Profile.locale(body.get("subtitles").getAsString());
        if (body.has("visible")) {
            next.visible.clear();
            for (var field : body.getAsJsonArray("visible")) {
                String key = field.getAsString();
                if (!Profile.LIMITS.containsKey(key)) throw new IllegalArgumentException("Invalid visibility");
                next.visible.add(key);
            }
        }
        switch (action) {
            case "draft" -> {}
            case "privacy" -> {
                if (profile.complete) next.publishedVisible = new LinkedHashSet<>(next.visible);
            }
            case "next" -> {
                if (profile.stage >= Profile.REVIEW_STAGE) throw new IllegalArgumentException("Confirm the character");
                next.requireStage(profile.stage);
                next.stage++;
            }
            case "back" -> next.stage = Math.max(1, profile.stage - 1);
            case "photo" -> {
                if (profile.stage != Profile.REVIEW_STAGE) throw new IllegalArgumentException("Review first");
                next.stage = 9;
            }
            case "finish" -> {
                if (profile.stage != Profile.REVIEW_STAGE) throw new IllegalArgumentException("Review first");
                next.requireComplete();
                next.complete = true;
                next.stage = Profile.COMPLETE_STAGE;
                next.publish();
            }
            default -> throw new IllegalArgumentException("Unknown action");
        }
        return next;
    }

    private static void validatePhoto(String value) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(value);
        if (bytes.length > LobbyWire.MAX_PHOTO || bytes.length < 24 ||
                bytes[0] != (byte) 0x89 || bytes[1] != 'P' || bytes[2] != 'N' || bytes[3] != 'G')
            throw new IllegalArgumentException("Invalid photo");
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReadersByFormatName("png");
            var reader = readers.next();
            try {
                reader.setInput(input);
                if (reader.getWidth(0) > 192 || reader.getHeight(0) > 192)
                    throw new IllegalArgumentException("Photo too large");
                if (reader.read(0) == null) throw new IllegalArgumentException("Invalid PNG");
            } finally {
                reader.dispose();
            }
        }
    }
}
