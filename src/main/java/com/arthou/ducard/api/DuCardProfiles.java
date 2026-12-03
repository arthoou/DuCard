package com.arthou.ducard.api;

import com.arthou.ducard.server.SetupServer;
import com.arthou.ducard.data.Profile;
import net.minecraft.server.level.ServerPlayer;
import java.util.Optional;
import java.util.UUID;

/** Server-thread integration. Full documents are available only for the requesting player. */
public final class DuCardProfiles {
    private DuCardProfiles() {}
    public static Optional<String> nationality(UUID playerId) {return SetupServer.nationality(playerId);}
    public static Optional<Profile> ownDocument(ServerPlayer player) {return SetupServer.ownDocument(player);}
}
