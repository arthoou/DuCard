package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import com.arthou.ducard.data.Profile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.*;
import java.util.*;

/** Real client/server development check, activated only by runIntegrationClient. */
final class IntegrationCheck {
    private static long started=System.nanoTime();
    private static boolean connected,done,capturing,shot;
    private static final boolean lobby=Boolean.getBoolean("ducard.integrationLobby");
    private static boolean rejoining, resumed;
    private static int phase,lastStage=-1,wait,closingTicks;
    private static int authTicks;
    private static long reconnectAt;
    private static double stagingY;
    private IntegrationCheck() {}
    static void tick(ClientTickEvent.Post event) {
        if(done) {if(closingTicks>0&&--closingTicks==0)Minecraft.getInstance().stop();return;}
        var mc=Minecraft.getInstance();
        try {
            if(System.nanoTime()-started>180_000_000_000L)throw new IllegalStateException("Client/server scenario timed out; phase="+phase+", stage="+lastStage);
            if(mc.getOverlay()!=null)return;
            if(!connected) {
                if(System.nanoTime()<reconnectAt)return;
                connected=true;
                if(lobby)mc.options.pauseOnLostFocus=false;
                String address="127.0.0.1:"+System.getProperty("ducard.testPort");
                ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString(address),new ServerData("DuCard local test",address,ServerData.Type.OTHER),false,null);
                return;
            }
            if(mc.player==null||mc.level==null)return;
            if(lobby && lastStage<0 && !(mc.screen instanceof SetupScreen) && ++authTicks==30)
                mc.player.connection.sendCommand(rejoining ? "login DuCard-local-test-124937"
                    : "register DuCard-local-test-124937 DuCard-local-test-124937");
            if(phase==0&&mc.screen instanceof SetupScreen setup) {
                Profile p=setup.profile;
                if(p.stage!=lastStage){lastStage=p.stage;wait=0;DuCard.LOG.info("DuCard integration stage {}",lastStage);}
                if(++wait<15||setup.pending)return;
                if(lobby && p.stage==4 && !rejoining) {
                    rejoining=true;connected=false;lastStage=-1;authTicks=0;
                    reconnectAt=System.nanoTime()+2_000_000_000L;
                    mc.player.connection.getConnection().disconnect(Component.literal("DuCard draft checkpoint"));
                    mc.disconnect();
                    return;
                }
                if(rejoining && !resumed) {
                    if(p.stage!=4)throw new IllegalStateException("Lobby did not resume the saved stage");
                    resumed=true;
                }
                if(p.stage==0)stagingY=mc.player.getY();
                switch(p.stage) {
                    case 1 -> p.spoken="pt_br";
                    case 2 -> p.subtitles="de_de";
                    case 3 -> {p.fields.put("name","Alex Vale");if(!setup.narration.caption().startsWith("Lass"))throw new IllegalStateException("Independent subtitle language was not applied");}
                    case 4 -> p.fields.put("age","24");
                    case 5 -> p.fields.put("gender","male");
                    case 6 -> p.fields.put("pronouns","He/Him");
                    case 7 -> p.fields.put("sexuality","genderfluid");
                    case 8 -> p.fields.put("nationality","BR");
                    case 9 -> {
                        if(!p.fields.containsKey("photo")) {
                            if(!capturing) {capturing=true;PhotoCapture.take(setup,112,167,168,204,value->{
                                try {verifyPortrait(value);p.fields.put("photo",value);capturing=false;}catch(Exception ex){fail(ex);}
                            },ex->fail(ex));}
                            return;
                        }
                    }
                    case 10 -> {p.fields.put("nickname","Orbit");p.fields.put("biography","A fictional traveller mapping the rivers of a new world.");}
                    case 11 -> {p.visible.clear();p.visible.addAll(Set.of("name","photo","nationality"));}
                    case 12 -> {
                        if(!shot) {
                            if(!capturing){capturing=true;try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){Path dir=output();Files.createDirectories(dir);image.writeToFile(dir.resolve("05-ficha-no-mundo.png"));shot=true;}catch(Exception ex){fail(ex);}finally{capturing=false;}}
                            return;
                        }
                    }
                    case 13 -> {phase=1;wait=0;return;}
                }
                setup.pending=true;
                DuCardClient.send(p.stage==12?"finish":"next",Map.of("stage",p.stage,"fields",p.fields,"spoken",p.spoken,"subtitles",p.subtitles,"visible",p.visible));
            }else if(phase==1&&mc.screen==null&&DuCardClient.current!=null&&!DuCardClient.current.setupLocked) {
                if(++wait<30)return;
                if(lobby && Math.abs(mc.player.getY()-stagingY)>8)throw new IllegalStateException("Lobby onboarding moved the player");
                if(!lobby && mc.player.getY()>stagingY-30)throw new IllegalStateException("Final spawn teleport failed");
                if(mc.player.isNoGravity())throw new IllegalStateException("Gravity was not restored");
                phase=2;wait=0;
                DuCard.LOG.info("DuCard integration completion screen closed");
                mc.player.connection.sendCommand("ducard view "+mc.getUser().getName());
            }else if(phase==2&&mc.screen instanceof CardScreen) {
                Profile publicCard=DuCardClient.current;
                if(publicCard.fields.containsKey("gender")||publicCard.fields.containsKey("pronouns")||publicCard.fields.containsKey("sexuality")||publicCard.fields.containsKey("biography"))throw new IllegalStateException("Private profile data leaked");
                if(!publicCard.fields.keySet().equals(Set.of("name","photo","nationality")))throw new IllegalStateException("Wrong public card fields");
                if(!publicCard.fields.get("nationality").equals("BR"))throw new IllegalStateException("Nationality was not saved");
                Files.createDirectories(output());Files.writeString(output().resolve("result.json"),DuCard.JSON.toJson(Map.of("status","passed","stages",14,"photoCaptured",true,"privacyVerified",true,"lobby",lobby,"resumed",resumed,"languages",List.of("pt_br","de_de"))));
                DuCard.LOG.info("DuCard client/server integration check passed");done=true;closingTicks=30;mc.disconnect();
            }
        }catch(Exception ex) {fail(ex);}
    }
    private static Path output(){return Path.of(System.getProperty("ducard.testOutput"));}
    private static void verifyPortrait(String value) throws Exception {
        try(var image=com.mojang.blaze3d.platform.NativeImage.read(Base64.getDecoder().decode(value))) {
            int foreground=0;
            for(int y=image.getHeight()/6;y<image.getHeight()*5/6;y++)for(int x=image.getWidth()/4;x<image.getWidth()*3/4;x++) {
                int color=image.getPixelRGBA(x,y); // ABGR in 1.21.1
                int distance=Math.abs((color&255)-37)+Math.abs(((color>>8)&255)-58)+Math.abs(((color>>16)&255)-65);
                if(distance>70)foreground++;
            }
            if(foreground<image.getWidth()*image.getHeight()/30)throw new IllegalStateException("Portrait did not contain the character model");
        }
    }
    private static void fail(Exception ex) {
        if(done)return;done=true;DuCard.LOG.error("DuCard integration check failed",ex);
        try{Files.createDirectories(output());Files.writeString(output().resolve("result.json"),DuCard.JSON.toJson(Map.of("status","failed","error",ex.toString())));}catch(Exception ignored){}
        Minecraft.getInstance().stop();
    }
}
