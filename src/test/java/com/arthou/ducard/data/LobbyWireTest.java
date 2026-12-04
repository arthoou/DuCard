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

    @Test void draftAndFinishReuseValidationAndPublishOnlyOnFinish() throws Exception {
        var profile = new Profile();
        profile.stage = Profile.REVIEW_STAGE;
        var required = Map.of("name","Test","age","19","nationality","NL","photo",portrait());
        var body = JsonData.JSON.toJsonTree(Map.of("stage",profile.stage,"fields",required)).getAsJsonObject();
        var draft = SetupFlow.update(profile,"draft",body);
        assertFalse(draft.complete);
        assertTrue(draft.published.isEmpty());
        assertTrue(profile.fields.isEmpty());
        var finished = SetupFlow.update(draft,"finish",body);
        assertTrue(finished.complete);
        assertEquals(Profile.COMPLETE_STAGE,finished.stage);
        assertEquals(required,finished.published);
        assertThrows(IllegalArgumentException.class,() -> SetupFlow.update(finished,"finish",body));
    }

    private static String portrait() throws IOException {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB),"png",bytes);
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
}
