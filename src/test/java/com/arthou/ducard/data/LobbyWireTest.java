package com.arthou.ducard.data;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Map;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LobbyWireTest {
    @Test void maximumPortraitAndFieldsRoundTripInOneMessage() throws Exception {
        var random = new Random(12);
        var photo = new byte[LobbyWire.MAX_PHOTO];
        random.nextBytes(photo);
        var profile = new Profile();
        for (var field : Profile.LIMITS.entrySet()) {
            if (field.getKey().equals("photo")) continue;
            var value = new StringBuilder();
            for (int i = 0; i < field.getValue(); i++) value.append((char) (0x4e00 + random.nextInt(20_000)));
            profile.fields.put(field.getKey(),value.toString());
        }
        profile.fields.put("photo",Base64.getEncoder().encodeToString(photo));
        var body = JsonData.JSON.toJsonTree(profile.copy(false));
        var encoded = LobbyWire.encode("setup",body);
        assertTrue(encoded.length <= LobbyWire.MAX_FRAME);
        assertEquals(new LobbyWire.Frame("setup",body),LobbyWire.decode(encoded));
        assertThrows(IOException.class,() -> LobbyWire.decode(new byte[LobbyWire.MAX_FRAME + 1]));
    }

    @Test void canContinueWithoutChoosingANationality() throws Exception {
        var profile = new Profile();
        profile.stage = 8;
        var body = JsonData.JSON.toJsonTree(Map.of("stage",profile.stage,"fields",Map.of("gender","non_binary")));
        var request = LobbyWire.decode(LobbyWire.encode("next",body));
        var next = SetupFlow.update(profile,request.action(),request.body().getAsJsonObject());
        assertEquals(9,next.stage);
        assertEquals("non_binary",next.fields.get("gender"));
        assertFalse(next.fields.containsKey("nationality"));
    }

    @Test void draftAndFinishReuseValidationAndPublishOnlyOnFinish() throws Exception {
        var profile = new Profile();
        profile.stage = Profile.REVIEW_STAGE;
        var fields = Map.of("name","Test","age","19","gender","non_binary","photo",portrait());
        var body = JsonData.JSON.toJsonTree(Map.of("stage",profile.stage,"fields",fields)).getAsJsonObject();
        var draft = SetupFlow.update(profile,"draft",body);
        assertFalse(draft.complete);
        assertTrue(draft.published.isEmpty());
        assertTrue(profile.fields.isEmpty());
        var finished = SetupFlow.update(draft,"finish",body);
        assertTrue(finished.complete);
        assertEquals(Profile.COMPLETE_STAGE,finished.stage);
        assertEquals(fields,finished.published);
        assertFalse(finished.copy(true).fields.containsKey("nationality"));
        assertThrows(IllegalArgumentException.class,() -> SetupFlow.update(finished,"finish",body));
    }

    private static String portrait() throws IOException {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB),"png",bytes);
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
}
