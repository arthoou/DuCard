package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import com.arthou.ducard.data.Profile;
import com.arthou.ducard.data.SpeechClock;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import java.util.*;

/** Offline only. Holds one timeline and one streamed vanilla OGG sound at a time. */
public final class Narration implements AutoCloseable {
    private static Map<String, JsonObject> dialogue;
    public final SpeechClock clock = new SpeechClock();
    private VoiceSound sound;
    private String id = "", spoken = "en_us", subtitles = "en_us", text = "";
    private JsonObject timeline;
    private boolean audible;
    public void speak(String id, String spoken, String subtitles, boolean englishOnly) {
        close();
        this.id = id; this.spoken = englishOnly ? "en_us" : Profile.audioLocale(spoken);
        this.subtitles = englishOnly ? "en_us" : subtitles;
        if (dialogue == null) loadDialogue();
        var line = dialogue.get(id);
        if (line == null) { clock.start(0); return; }
        var texts = line.getAsJsonObject("text");
        text = texts.has(this.subtitles) ? texts.get(this.subtitles).getAsString() : texts.get("en_us").getAsString();
        var mc = Minecraft.getInstance();
        var meta = mc.getResourceManager().getResource(DuCard.id("subtitles/" + this.spoken + "/" + id + ".json"));
        timeline = null;
        if (meta.isPresent()) try (var reader = meta.get().openAsReader()) { timeline = DuCard.JSON.fromJson(reader, JsonObject.class); }
        catch (Exception ex) { DuCard.LOG.warn("Invalid DuCard timeline: {}", id); }
        double duration = timeline != null ? timeline.get("durationSeconds").getAsDouble() : Math.max(2.0, text.split("\\s+").length / 2.7);
        clock.start(duration);
        var event = DuCard.id("dutts." + this.spoken + "." + id);
        audible = mc.getResourceManager().getResource(DuCard.id("sounds/dutts/" + this.spoken + "/" + id + ".ogg")).isPresent()
            && mc.getSoundManager().getSoundEvent(event) != null;
        if (audible) { sound = new VoiceSound(SoundEvent.createVariableRangeEvent(event), clock); mc.getSoundManager().play(sound); }
    }
    private static void loadDialogue() {
        dialogue = new LinkedHashMap<>();
        try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(DuCard.id("dialogue.json"))) {
            var root = DuCard.JSON.fromJson(reader, JsonObject.class);
            for (var entry : root.getAsJsonArray("lines")) {
                var line = entry.getAsJsonObject(); dialogue.put(line.get("id").getAsString(), line);
            }
        } catch (Exception ex) { DuCard.LOG.error("DuCard dialogue is unavailable", ex); }
    }
    public void update(double delta, boolean held, boolean typing, boolean focused) {
        clock.advance(delta, held, typing, focused);
        if (clock.finished() && sound != null) { Minecraft.getInstance().getSoundManager().stop(sound); sound = null; }
    }
    public void repeat() { speak(id, spoken, subtitles, false); }
    public void skip() { clock.skip(); if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound); sound = null; }
    public boolean audible() { return audible; }
    public boolean mouthOpen() {
        if (!audible || clock.finished() || timeline == null || !timeline.has("mouth")) return false;
        for (var cue : timeline.getAsJsonArray("mouth")) {
            var c = cue.getAsJsonObject();
            if (clock.seconds() >= c.get("start").getAsDouble() && clock.seconds() < c.get("end").getAsDouble()) return c.get("open").getAsBoolean();
        }
        return false;
    }
    public String caption() {
        if (text.isBlank()) return "";
        if (timeline != null && timeline.has("captions")) {
            var captions = timeline.getAsJsonObject("captions");
            var cues = captions.has(subtitles) ? captions.getAsJsonArray(subtitles) : captions.getAsJsonArray("en_us");
            if (cues != null) for (var cue : cues) {
                var c = cue.getAsJsonObject();
                if (clock.seconds() >= c.get("start").getAsDouble() && clock.seconds() < c.get("end").getAsDouble()) return c.get("text").getAsString();
            }
        }
        if (clock.finished()) return text;
        String[] words = text.split("\\s+");
        int count = Math.min(words.length, Math.max(1, (int) Math.ceil(words.length * clock.fraction())));
        return String.join(" ", Arrays.copyOfRange(words, Math.max(0, count - 16), count));
    }
    @Override public void close() {
        if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound);
        sound = null; audible = false; clock.skip();
    }
    private static final class VoiceSound extends AbstractTickableSoundInstance {
        private final SpeechClock clock;
        VoiceSound(SoundEvent event, SpeechClock clock) {
            super(event, SoundSource.VOICE, RandomSource.create()); this.clock = clock;
            relative = true; attenuation = SoundInstance.Attenuation.NONE; volume = 1;
        }
        @Override public void tick() { pitch = (float) clock.speed(); if (clock.finished()) stop(); }
    }
}
