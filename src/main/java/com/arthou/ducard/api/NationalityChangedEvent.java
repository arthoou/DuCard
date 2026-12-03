package com.arthou.ducard.api;

import net.neoforged.bus.api.Event;
import java.util.UUID;

/** Server-side seam for a future phone mod. Contains only UUID and character nationality. */
public final class NationalityChangedEvent extends Event {
    private final UUID player;
    private final String country;
    public NationalityChangedEvent(UUID player, String country) { this.player = player; this.country = country; }
    public UUID playerId() { return player; }
    public String countryCode() { return country; }
}
