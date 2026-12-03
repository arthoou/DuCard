package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Plain language names and the same flat flags NEXEL shows for each language. */
final class LanguageLabels {
    private static final Map<String, String> NEXEL = Map.ofEntries(
        Map.entry("en","eua"), Map.entry("es","espanha"), Map.entry("pt","brasil"), Map.entry("fr","franca"),
        Map.entry("sv","suecia"), Map.entry("ms","malasia"), Map.entry("ar","arabia_saudita"), Map.entry("de","alemanha"),
        Map.entry("ru","russia"), Map.entry("ja","japao"), Map.entry("zh","china"), Map.entry("it","italia"),
        Map.entry("cs","tchequia"), Map.entry("da","dinamarca"), Map.entry("nl","paises"), Map.entry("fi","finlandia"),
        Map.entry("el","grecia"), Map.entry("hi","india"), Map.entry("id","indonesia"), Map.entry("ko","coreia"),
        Map.entry("nb","noruega"), Map.entry("nn","noruega"), Map.entry("no","noruega"), Map.entry("pl","polonia"),
        Map.entry("tl","filipinas"), Map.entry("fil","filipinas"), Map.entry("th","tailandia"), Map.entry("tr","turquia"),
        Map.entry("uk","ucrania"), Map.entry("bn","bangladesh"), Map.entry("eu","pais_basco"), Map.entry("gl","galicia"),
        Map.entry("ca","catalunha"), Map.entry("ga","irlanda"), Map.entry("lv","letonia"), Map.entry("ro","romenia"),
        Map.entry("vi","vietna"), Map.entry("he","israel"), Map.entry("hu","hungria"), Map.entry("bg","bulgaria"),
        Map.entry("sq","albania"), Map.entry("az","azerbaijao"), Map.entry("eo","esperanto"), Map.entry("et","estonia"),
        Map.entry("ky","quirguistao"), Map.entry("lt","lituania"), Map.entry("fa","ira"), Map.entry("sk","eslovaquia"),
        Map.entry("sl","eslovenia"), Map.entry("ur","paquistao"));
    /** Languages spoken in several countries: only the main variant uses the NEXEL flag, the rest use their country. */
    private static final Set<String> SPLIT = Set.of("en","es","pt","fr","de","nl","ar","zh","sv","nb","nn","no");
    private static final Set<String> MAIN = Set.of("en_us","es_es","pt_br","fr_fr","de_de","nl_nl","ar_sa","zh_cn","sv_se","nb_no");
    private LanguageLabels() {}

    /** Name only, without the region, unless two languages would otherwise look identical. */
    static Map<String, String> labels(Map<String, LanguageInfo> languages) {
        var counts = new HashMap<String, Integer>();
        languages.values().forEach(info -> counts.merge(info.name(), 1, Integer::sum));
        var out = new HashMap<String, String>();
        languages.forEach((code, info) -> out.put(code, switch (code) {
            case "pt_br" -> "Português";
            case "pt_pt" -> "Português (Portugal)";
            default -> counts.get(info.name()) > 1 ? info.name() + " (" + info.region() + ")" : info.name();
        }));
        return out;
    }

    static ResourceLocation flag(String code) {
        String lang = code.contains("_") ? code.substring(0, code.indexOf('_')) : code;
        String country = code.contains("_") ? code.substring(code.indexOf('_') + 1) : "";
        ResourceLocation nexel = null;
        if (code.equals("pt_pt")) nexel = language("portugal");
        else if (code.equals("zh_tw") || code.equals("zh_hk")) nexel = language("taiwan");
        else if (NEXEL.containsKey(lang) && (!SPLIT.contains(lang) || MAIN.contains(code))) nexel = language(NEXEL.get(lang));
        if (nexel != null) return nexel;
        if (!country.isEmpty()) {
            var flag = DuCard.id("textures/flags/countries/" + country + ".png");
            if (Minecraft.getInstance().getResourceManager().getResource(flag).isPresent()) return flag;
        }
        return NEXEL.containsKey(lang) ? language(NEXEL.get(lang)) : null;
    }
    private static ResourceLocation language(String name) { return DuCard.id("textures/flags/languages/" + name + ".png"); }
}
