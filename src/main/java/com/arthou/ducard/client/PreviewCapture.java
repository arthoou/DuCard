package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import com.arthou.ducard.data.Profile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.*;

/** Opt-in development capture task; never registered during a normal game session. */
final class PreviewCapture {
    private static final int[] STAGES={0,1,5,6,7,12};
    private static final String[] NAMES={"01-apresentacao.png","02-idiomas.png","03-genero.png","04-pronomes.png","05-sexualidade.png","06-ficha.png"};
    private static int index=-1,ticks;
    private static boolean saving,finished;
    private PreviewCapture() {}
    static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(finished||saving||mc.getOverlay()!=null)return;
        if(index<0) {index=0;open(mc);return;}
        ticks++;
        if(STAGES[index]==Profile.REVIEW_STAGE&&ticks==20)mc.screen.mouseScrolled(0,0,0,-4);
        if(ticks<55)return;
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
    private static void require(boolean passed,String message) {
        if(!passed)throw new IllegalStateException(message);
        DuCard.LOG.info("DuCard selection check passed: {}",message);
    }
    private static void click(SetupScreen screen,String label) {
        var b=screen.children().stream().filter(w->w instanceof ActionButton).map(w->(ActionButton)w).filter(w->w.visible&&w.getMessage().getString().equals(label)).findFirst().orElseThrow();
        double x=screen.leftOffset()+(b.getX()+b.getWidth()/2.0)*screen.scale();
        double y=screen.topOffset()+(b.getY()+b.getHeight()/2.0)*screen.scale();
        require(screen.mouseClicked(x,y,0),"Pointer activation: "+label);
    }
    private static void open(Minecraft mc) {
        ticks=0;var p=new Profile();p.uuid="00000000-0000-0000-0000-000000000001";
        p.stage=STAGES[index];p.spoken="pt_br";p.subtitles="pt_br";
        p.fields.put("name","Alex Vale");p.fields.put("age","24");p.fields.put("gender","non_binary");p.fields.put("pronouns","He/Him; They/Them");p.fields.put("sexuality","bisexual; demisexual");p.fields.put("nationality","BR");
        mc.setScreen(new SetupScreen(p));
        var screen=(SetupScreen)mc.screen;
        if(p.stage==5) {
            click(screen,screen.tr("non_binary"));
            require("non_binary".equals(p.fields.get("gender")),"Non-binary gender selection");
        }
        if(p.stage==6) {
            click(screen,"She/Her");
            require(com.arthou.ducard.data.IdentitySelections.values(p.fields.get("pronouns")).size()==3,"Multiple pronouns stay selected");
            click(screen,"She/Her");
            require(!com.arthou.ducard.data.IdentitySelections.contains(p.fields.get("pronouns"),"She/Her"),"Repeated click removes a pronoun");
            var edit=screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.EditBox).map(w->(net.minecraft.client.gui.components.EditBox)w).findFirst().orElseThrow();
            require(edit.visible,"Manual pronoun editor is always available");
            edit.setValue("xe/xem");click(screen,"They/Them");
            require("xe/xem; They/Them".equals(p.fields.get("pronouns")),"Custom and standard pronouns coexist");
            click(screen,screen.tr("private"));
            require(!p.fields.containsKey("pronouns"),"Private choice clears pronouns");
            require("".equals(((java.util.Map<?,?>)screen.body().get("fields")).get("pronouns")),"Cleared selection is sent explicitly to the server");
            edit.setValue("xe/xem; They/Them");
        }
        if(p.stage==7) {
            var search=screen.children().stream().filter(w->w instanceof net.minecraft.client.gui.components.EditBox).map(w->(net.minecraft.client.gui.components.EditBox)w).filter(w->w.visible).findFirst().orElseThrow();
            search.setValue(screen.tr("bisexual"));click(screen,screen.tr("bisexual"));
            require("demisexual".equals(p.fields.get("sexuality")),"A sexuality can be removed without losing another");
            click(screen,screen.tr("bisexual"));
            require(com.arthou.ducard.data.IdentitySelections.values(p.fields.get("sexuality")).size()==2,"Multiple sexualities stay selected");
            search.setValue("");
        }
        if(p.stage==12) {
            require(CardScreen.displayValue("gender","non_binary","pt_br").equals(screen.tr("non_binary")),"Non-binary gender is localized in the card");
        }
    }
}
