package com.arthou.ducard.client;

import com.arthou.ducard.*;
import com.arthou.ducard.data.Profile;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@Mod(value="ducard",dist=Dist.CLIENT)
public final class DuCardClient {
    static Profile current;
    static long cornerSince;
    public DuCardClient(IEventBus bus) {
        Network.client=DuCardClient::receive;
        NeoForge.EVENT_BUS.addListener(DuCardClient::tick);
        if(Boolean.getBoolean("ducard.preview"))NeoForge.EVENT_BUS.addListener(PreviewCapture::tick);
        if(Boolean.getBoolean("ducard.integrationClient"))NeoForge.EVENT_BUS.addListener(IntegrationCheck::tick);
    }
    private static long lastResume;
    private static void tick(ClientTickEvent.Post event) {
        if(Boolean.getBoolean("ducard.preview"))return;
        var mc=Minecraft.getInstance();
        if(mc.player==null) {current=null;return;}
        if(current!=null&&current.setupLocked&&mc.screen==null&&System.nanoTime()-lastResume>1_000_000_000L) {
            lastResume=System.nanoTime();send("resume",java.util.Map.of());
        }
    }
    public static void send(String action,Object body) {
        PacketDistributor.sendToServer(new Network.Request(action,DuCard.JSON.toJson(body)));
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
