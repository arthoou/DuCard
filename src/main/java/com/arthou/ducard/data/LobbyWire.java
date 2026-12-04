package com.arthou.ducard.data;

import com.google.gson.JsonElement;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** One Paper plugin message. Send the PNG as bytes and compress only the profile metadata. */
public final class LobbyWire {
    public static final String CHANNEL = "ducard:lobby_v1";
    public static final int MAX_FRAME = 30_000;
    public static final int MAX_PHOTO = 16_384;
    private static final int MAX_METADATA = 24_576;

    public record Frame(String action, JsonElement body) {}

    public static byte[] encode(String action, JsonElement body) throws IOException {
        if (action.length() > 16) throw new IOException("Invalid DuCard action");
        JsonElement metadata = body.deepCopy();
        var fields = metadata.isJsonObject() ? metadata.getAsJsonObject().getAsJsonObject("fields") : null;
        var photo = fields == null ? null : fields.remove("photo");
        byte[] png = photo == null ? new byte[0] : Base64.getDecoder().decode(photo.getAsString());
        byte[] json = metadata.toString().getBytes(StandardCharsets.UTF_8);
        if (png.length > MAX_PHOTO || json.length > MAX_METADATA) throw new IOException("DuCard profile too large");

        var bytes = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(bytes)) {
            output.writeUTF(action);
            output.writeShort(png.length);
            output.write(png);
            try (var compressed = new GZIPOutputStream(output)) {
                compressed.write(json);
            }
        }
        if (bytes.size() > MAX_FRAME) throw new IOException("DuCard frame too large");
        return bytes.toByteArray();
    }

    public static Frame decode(byte[] bytes) throws IOException {
        if (bytes.length > MAX_FRAME) throw new IOException("DuCard frame too large");
        try (var input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            String action = input.readUTF();
            int photoLength = input.readUnsignedShort();
            if (action.length() > 16 || photoLength > MAX_PHOTO) throw new IOException("Invalid DuCard frame");
            byte[] photo = input.readNBytes(photoLength);
            if (photo.length != photoLength) throw new EOFException("Incomplete portrait");
            try (var compressed = new GZIPInputStream(input)) {
                byte[] json = compressed.readNBytes(MAX_METADATA + 1);
                if (json.length > MAX_METADATA) throw new IOException("DuCard metadata too large");
                var body = JsonData.JSON.fromJson(new String(json, StandardCharsets.UTF_8), JsonElement.class);
                if (body == null) throw new IOException("Missing DuCard body");
                if (photoLength != 0)
                    body.getAsJsonObject().getAsJsonObject("fields").addProperty("photo", Base64.getEncoder().encodeToString(photo));
                return new Frame(action, body);
            }
        }
    }
}
