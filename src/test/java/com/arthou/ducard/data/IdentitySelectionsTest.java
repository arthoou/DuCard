package com.arthou.ducard.data;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class IdentitySelectionsTest {
    @Test void multiplePronounsCanBeAddedAndRemovedWithoutLosingCustomText() {
        String original="xe/xem (preferred)";
        String selected=IdentitySelections.toggle("pronouns",original,"He/Him");
        selected=IdentitySelections.toggle("pronouns",selected,"They/Them");
        assertEquals(List.of(original,"He/Him","They/Them"),IdentitySelections.values(selected));
        selected=IdentitySelections.toggle("pronouns",selected,"He/Him");
        assertEquals(List.of(original,"They/Them"),IdentitySelections.values(selected));
        assertEquals("",IdentitySelections.toggle("pronouns",selected,""));
    }
    @Test void multipleSexualitiesSurviveSerializationAndPublishingWithPrivacy() throws Exception {
        var gson=new Gson();
        var old=gson.fromJson("{\"uuid\":\"legacy\",\"stage\":7,\"fields\":{\"pronouns\":\"He/Him\",\"sexuality\":\"bisexual\"}}",Profile.class);
        String selections=IdentitySelections.toggle("sexuality",old.fields.get("sexuality"),"demisexual");
        var fields=new LinkedHashMap<>(old.fields);fields.put("sexuality",selections);
        var next=SetupFlow.update(old,"draft",gson.toJsonTree(Map.of("stage",7,"fields",fields)).getAsJsonObject());
        assertEquals("bisexual",old.fields.get("sexuality"));
        var saved=gson.fromJson(gson.toJson(next),Profile.class);
        assertEquals(List.of("bisexual","demisexual"),IdentitySelections.values(saved.fields.get("sexuality")));
        saved.publish();assertFalse(saved.copy(true).fields.containsKey("sexuality"));
        saved.visible.add("sexuality");saved.publish();
        assertEquals(selections,saved.copy(true).fields.get("sexuality"));
    }
    @Test void legacyCustomPronounsArePreservedWithoutForcedMigration() {
        String custom="ela/dela, ele/dele (any order)";
        var gson=new Gson();var p=new Profile();p.fields.put("pronouns",custom);
        var loaded=gson.fromJson(gson.toJson(p),Profile.class);
        assertEquals(custom,loaded.fields.get("pronouns"));
        assertEquals(List.of(custom),IdentitySelections.values(loaded.fields.get("pronouns")));
        assertEquals(custom,Profile.clean("pronouns",custom));
    }
    @Test void clearingOptionalSelectionsDoesNotLeaveOldServerValues() throws Exception {
        var p=new Profile();p.stage=7;p.fields.put("gender","non_binary");p.fields.put("pronouns","He/Him; They/Them");p.fields.put("sexuality","bisexual; demisexual");
        var body=new Gson().toJsonTree(Map.of("stage",7,"fields",Map.of("gender","","pronouns","","sexuality",""))).getAsJsonObject();
        var next=SetupFlow.update(p,"draft",body);
        assertTrue(next.fields.isEmpty());assertEquals(3,p.fields.size());
    }
    @Test void nonBinaryGenderIsAcceptedWithoutChangingExistingGenderValues() {
        for(String gender:List.of("male","female","non_binary","private",""))assertEquals(gender,Profile.clean("gender",gender));
        assertThrows(IllegalArgumentException.class,()->Profile.clean("gender","invalid"));
    }
    @Test void selectionLimitRejectsExtraValuesWithoutTruncatingPreviousChoices() {
        String original="x".repeat(Profile.LIMITS.get("pronouns"));
        assertThrows(IllegalArgumentException.class,()->IdentitySelections.toggle("pronouns",original,"They/Them"));
        assertEquals(Profile.LIMITS.get("pronouns").intValue(),original.length());
    }
}
