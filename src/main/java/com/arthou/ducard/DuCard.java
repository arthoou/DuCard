package com.arthou.ducard;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.arthou.ducard.server.SetupServer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("ducard")
public final class DuCard {
    public static final Gson JSON = com.arthou.ducard.data.JsonData.JSON;
    public static final Logger LOG = LoggerFactory.getLogger("DuCard");
    public DuCard(IEventBus bus) {
        bus.addListener(Network::register);
        NeoForge.EVENT_BUS.register(SetupServer.class);
    }
    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ducard", path); }
}
