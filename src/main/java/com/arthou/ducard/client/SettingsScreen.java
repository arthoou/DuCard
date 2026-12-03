package com.arthou.ducard.client;

import com.arthou.ducard.data.Profile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.*;

final class SettingsScreen extends CanvasScreen {
    private final Profile p;
    SettingsScreen(Profile p) {super(p.spoken);this.p=p;}
    @Override protected void init() {
        var names=LanguageLabels.labels(minecraft.getLanguageManager().getLanguages());
        button(112,165,264,tr("spoken")+" · "+names.getOrDefault(p.spoken,p.spoken),()->minecraft.setScreen(new LanguagePicker(this,p.spoken,locale->p.spoken=locale)));
        button(390,165,264,tr("subtitles")+" · "+names.getOrDefault(p.subtitles,p.subtitles),()->minecraft.setScreen(new LanguagePicker(this,p.subtitles,locale->p.subtitles=locale)));
        int i=0;
        for(String key:List.of("name","age","gender","pronouns","sexuality","nationality","photo","nickname","personality","biography","history")) {
            if(!p.fields.containsKey(key))continue;
            final String k=key;
            var b=button(112+(i%2)*278,217+(i/2)*28,264,tr(key),()->{if(!p.visible.add(k))p.visible.remove(k);clearWidgets();init();});b.setHeight(24);b.selected=p.visible.contains(key);i++;
        }
        button(498,405,156,tr("close"),()->{
            var result=NexelBridge.apply(p.spoken,p.subtitles);
            DuCardClient.send("privacy",Map.of("stage",p.stage,"spoken",p.spoken,"subtitles",p.subtitles,"visible",p.visible));
            minecraft.setScreen(null);
        }).primary=true;
    }
    @Override void paint(GuiGraphics g,int mx,int my,float partial) {paintPanel(g,tr("settings"),tr("visible_help"));g.drawString(font,tr("privacy"),112,202,UiDraw.MUTED,false);}
}
