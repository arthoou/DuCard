package com.arthou.ducard.server;

import com.arthou.ducard.DuCard;
import net.neoforged.fml.loading.FMLPaths;
import java.nio.file.*;

public final class ServerConfig {
    public boolean onboarding = true;
    public boolean profileReader;
    public double stagingOffsetY = 80;
    public Double stagingX, stagingY, stagingZ;
    public Double spawnX, spawnY, spawnZ;
    public String dimension = "minecraft:overworld";
    public static ServerConfig load() {
        Path path = FMLPaths.CONFIGDIR.get().resolve("ducard-server.json");
        try {
            if (Files.exists(path)) {
                var c = DuCard.JSON.fromJson(Files.readString(path),ServerConfig.class);
                if (c == null || !Double.isFinite(c.stagingOffsetY) || Math.abs(c.stagingOffsetY)>512)
                    throw new IllegalArgumentException("Invalid staging altitude");
                for (Double n : new Double[]{c.stagingX,c.stagingY,c.stagingZ,c.spawnX,c.spawnY,c.spawnZ})
                    if (n != null && (!Double.isFinite(n) || Math.abs(n)>29000000)) throw new IllegalArgumentException("Invalid spawn coordinate");
                return c;
            }
            var c = new ServerConfig(); Files.writeString(path,DuCard.JSON.toJson(c)); return c;
        } catch(Exception ex) { throw new IllegalStateException("Cannot load DuCard server configuration",ex); }
    }
}
