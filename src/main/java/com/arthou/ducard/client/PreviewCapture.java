package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import com.arthou.ducard.data.Profile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.*;

/** Opt-in development capture task; never registered during a normal game session. */
final class PreviewCapture {
    private static final int[] STAGES={0,1,5,7};
    private static final String[] NAMES={"01-apresentacao.png","02-idiomas.png","03-genero.png","04-sexualidade.png"};
    private static int index=-1,ticks;
    private static boolean saving,finished;
    private PreviewCapture() {}
    static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(finished||saving||mc.getOverlay()!=null)return;
        if(index<0) {index=0;open(mc);return;}
        if(++ticks<55)return;
        saving=true;
        Path directory=Path.of(System.getProperty("ducard.previewDir"));
        {
            try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Files.createDirectories(directory);image.writeToFile(directory.resolve(NAMES[index]));
                DuCard.LOG.info("Saved DuCard preview {}",NAMES[index]);
            }catch(Exception ex) {DuCard.LOG.error("Preview capture failed",ex);finished=true;}
            mc.execute(()-> {
                saving=false;
                if(++index>=STAGES.length||finished){finished=true;mc.stop();}
                else open(mc);
            });
        }
    }
    private static void open(Minecraft mc) {
        ticks=0;var p=new Profile();p.uuid="00000000-0000-0000-0000-000000000001";
        p.stage=STAGES[index];p.spoken="pt_br";p.subtitles="pt_br";
        p.fields.put("name","Alex Vale");p.fields.put("age","24");p.fields.put("gender","male");p.fields.put("sexuality","bisexual");p.fields.put("nationality","BR");
        mc.setScreen(new SetupScreen(p));
    }
}
