package com.arthou.ducard.client;

import com.arthou.ducard.*;
import com.arthou.ducard.data.Profile;
import com.arthou.ducard.data.LobbyWire;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.payload.MinecraftRegisterPayload;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.client.multiplayer.ClientPacketListener;
import java.io.IOException;
import java.util.Set;

@Mod(value="ducard",dist=Dist.CLIENT)
public final class DuCardClient {
    static Profile current;
    static long cornerSince;
    private static ClientPacketListener lobby;
    public DuCardClient(IEventBus bus) {
        Network.client=DuCardClient::receive;
        Network.lobbyClient=DuCardClient::receiveLobby;
        NeoForge.EVENT_BUS.addListener(DuCardClient::tick);
        NeoForge.EVENT_BUS.addListener(DuCardClient::login);
        NeoForge.EVENT_BUS.addListener(DuCardClient::logout);
        if(Boolean.getBoolean("ducard.preview"))NeoForge.EVENT_BUS.addListener(PreviewCapture::tick);
        if(Boolean.getBoolean("ducard.integrationClient"))NeoForge.EVENT_BUS.addListener(IntegrationCheck::tick);
    }
    private static long lastResume;
    private static void tick(ClientTickEvent.Post event) {
        if(Boolean.getBoolean("ducard.preview"))return;
        var mc=Minecraft.getInstance();
        if(mc.player==null) {current=null;return;}
        if (lobby != null && lobby != mc.getConnection()) clearLobby();
        if(current!=null&&current.setupLocked&&mc.screen==null&&System.nanoTime()-lastResume>1_000_000_000L) {
            lastResume=System.nanoTime();send("resume",java.util.Map.of());
        }
    }
    public static void send(String action,Object body) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection == lobby) {
            if (connection.hasChannel(Network.LobbyPayload.TYPE)) {
                try {
                    PacketDistributor.sendToServer(new Network.LobbyPayload(LobbyWire.encode(action,DuCard.JSON.toJsonTree(body))));
                } catch (IOException failure) {
                    receive(new Network.Reply("error",DuCard.JSON.toJson(failure.getMessage())));
                }
            }
            return;
        }
        if (connection != null && connection.hasChannel(Network.Request.TYPE))
            PacketDistributor.sendToServer(new Network.Request(action,DuCard.JSON.toJson(body)));
    }
    private static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        clearLobby();
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && !connection.getConnectionType().isNeoForge()) {
            connection.send(new ServerboundCustomPayloadPacket(
                new MinecraftRegisterPayload(Set.of(Network.LobbyPayload.TYPE.id()))));
        }
    }
    private static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clearLobby(); }
    private static void clearLobby() {
        if (lobby == null) return;
        lobby = null;
        current = null;
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof CanvasScreen) mc.setScreen(null);
    }
    private static void receiveLobby(Network.LobbyPayload payload) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || connection.getConnectionType().isNeoForge()) return;
        try {
            var frame = LobbyWire.decode(payload.data());
            lobby = connection;
            receive(new Network.Reply(frame.action(),frame.body().toString()));
        } catch (IOException | RuntimeException failure) {
            DuCard.LOG.warn("Invalid DuCard lobby message");
        }
    }
    private static void receive(Network.Reply reply) {
        var mc=Minecraft.getInstance();
        switch(reply.action()) {
            case "setup" -> {
                Profile p=DuCard.JSON.fromJson(reply.body(),Profile.class);
                if(current!=null&&current.stage==0&&p.stage==1)cornerSince=System.nanoTime();
                current=p;mc.setScreen(new SetupScreen(p));
            }
            case "card","public" -> {current=DuCard.JSON.fromJson(reply.body(),Profile.class);mc.setScreen(new CardScreen(current,reply.action().equals("public")));}
            case "settings" -> {current=DuCard.JSON.fromJson(reply.body(),Profile.class);mc.setScreen(new SettingsScreen(current));}
            case "error" -> {if(mc.screen instanceof CanvasScreen screen) {screen.status=DuCard.JSON.fromJson(reply.body(),String.class);if(screen instanceof SetupScreen setup)setup.pending=false;}}
            case "saved" -> {if(mc.screen instanceof CanvasScreen screen)screen.status=screen.tr("saved");}
            case "released" -> {if(current!=null)current.setupLocked=false;mc.setScreen(null);}
        }
    }
}
