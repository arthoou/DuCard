package com.arthou.ducard.data;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProfileTest {
    @Test void publicCopyContainsOnlyExplicitlyPublishedFields() {
        var p=new Profile();p.uuid="uuid";p.complete=true;p.fields.put("name","Alex");p.fields.put("nationality","BR");
        p.fields.put("gender","male");p.fields.put("sexuality","bisexual");p.fields.put("pronouns","He/Him");
        p.spoken="pt_br";p.publish();
        var view=p.copy(true);
        assertEquals(2,view.fields.size());assertEquals("Alex",view.fields.get("name"));
        assertFalse(view.fields.containsKey("gender"));assertFalse(view.fields.containsKey("sexuality"));assertFalse(view.fields.containsKey("pronouns"));
        assertEquals("en_us",view.spoken);assertNull(view.originalNoGravity);
    }
    @Test void unfinishedEditsCannotChangeThePublishedCard() {
        var p=new Profile();p.fields.put("name","Alex");p.publish();
        p.fields.put("name","Draft name");p.fields.put("sexuality","gay");p.visible.add("sexuality");
        var before=p.copy(true);assertEquals("Alex",before.fields.get("name"));assertFalse(before.fields.containsKey("sexuality"));
        p.publish();assertEquals("Draft name",p.copy(true).fields.get("name"));assertEquals("gay",p.copy(true).fields.get("sexuality"));
        p.fields.remove("sexuality");p.publish();assertFalse(p.copy(true).fields.containsKey("sexuality"));
    }
    @Test void fieldValidationRejectsMalformedValuesAndOversizedPayloadFields() {
        assertThrows(IllegalArgumentException.class,()->Profile.clean("admin","true"));
        assertThrows(IllegalArgumentException.class,()->Profile.clean("age","-1"));
        assertThrows(IllegalArgumentException.class,()->Profile.clean("age","10000"));
        assertThrows(IllegalArgumentException.class,()->Profile.clean("name","A".repeat(65)));
        assertThrows(IllegalArgumentException.class,()->Profile.clean("name","A\u0000B"));
        assertThrows(IllegalArgumentException.class,()->Profile.clean("nationality","XX"));
        assertEquals("0",Profile.clean("age","0"));assertEquals("BR",Profile.clean("nationality","BR"));
    }
    @Test void nationalityIsNeverDerivedFromLanguageAndFallbackIsIndependent() {
        var p=new Profile();p.spoken="ja_jp";p.subtitles="pt_br";
        assertEquals("en_us",Profile.audioLocale(p.spoken));assertEquals("pt_br",p.subtitles);
        assertFalse(p.fields.containsKey("nationality"));
    }
    @Test void narrationAlwaysUsesEnglishWithoutChangingPlayerOrSubtitleLanguages() {
        var p=new Profile();p.spoken="pt_br";p.subtitles="de_de";
        for(String selected:new String[]{"en_us","pt_br","es_es","fr_fr","de_de","ja_jp"})
            assertEquals("en_us",Profile.audioLocale(selected));
        var copy=p.copy(false);
        assertEquals("pt_br",copy.spoken);
        assertEquals("de_de",copy.subtitles);
    }
}
