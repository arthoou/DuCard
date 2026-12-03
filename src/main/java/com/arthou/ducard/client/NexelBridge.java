package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import net.neoforged.fml.ModList;
import java.lang.reflect.Method;
import java.util.Locale;

/** Uses the same Kotlin properties and callbacks as NEXEL's LanguageSelectScreen. */
public final class NexelBridge {
    public enum Result { APPLIED, MISSING, UNSUPPORTED, FAILED }
    private NexelBridge() {}
    public static boolean installed() { return ModList.get().isLoaded("ntranslator"); }
    private static Object companion(String name) throws ReflectiveOperationException {
        return Class.forName(name).getField("Companion").get(null);
    }
    public static Result apply(String spoken, String subtitles) {
        if (!installed()) return Result.MISSING;
        try {
            Class<?> language = Class.forName("com.arthou.ntranslator.Language");
            Object speech = find(language, spoken), captions = find(language, subtitles);
            if (speech == null || captions == null) return Result.UNSUPPORTED;
            Object api = companion("com.arthou.ntranslator.NTranslator");
            Object config = api.getClass().getMethod("getConfig").invoke(api);
            Object client = config.getClass().getMethod("getClient").invoke(config);
            client.getClass().getMethod("setSpokenLanguage", language).invoke(client, speech);
            client.getClass().getMethod("setLanguage", language).invoke(client, speech);
            client.getClass().getMethod("setSubtitleLanguage", language).invoke(client, captions);
            api.getClass().getMethod("saveConfig").invoke(api);
            Object clientApi = companion("com.arthou.ntranslator.client.NTranslatorClient");
            Object transcriber = clientApi.getClass().getMethod("getTranscriber").invoke(clientApi);
            transcriber.getClass().getMethod("changeLanguage", language).invoke(transcriber, speech);
            Class<?> bubbles = Class.forName("com.arthou.ntranslator.client.bubbles.SpeechBubbleManager");
            Object manager = bubbles.getField("INSTANCE").get(null);
            bubbles.getMethod("clear").invoke(manager);
            Class<?> networking = Class.forName("com.arthou.ntranslator.network.UTClientNetworking");
            Object network = networking.getField("INSTANCE").get(null);
            networking.getMethod("syncCurrentLanguage").invoke(network);
            networking.getMethod("syncRequestedLanguages").invoke(network);
            return Result.APPLIED;
        } catch (ReflectiveOperationException | LinkageError ex) {
            DuCard.LOG.warn("DuCard could not apply NEXEL language settings", ex);
            return Result.FAILED;
        }
    }
    private static Object find(Class<?> language, String locale) throws ReflectiveOperationException {
        String code = locale.startsWith("zh_tw") || locale.startsWith("zh_hk") ? "zt" : locale.split("_")[0];
        Method getter = language.getMethod("getCode");
        for (Object entry : language.getEnumConstants()) if (getter.invoke(entry).equals(code)) return entry;
        return null;
    }
}
