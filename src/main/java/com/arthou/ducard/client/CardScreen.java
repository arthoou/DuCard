package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import com.arthou.ducard.data.Profile;
import com.arthou.ducard.data.IdentitySelections;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.*;

final class CardScreen extends CanvasScreen {
    private static final List<String> ORDER=List.of("name","age","gender","pronouns","sexuality","nationality","nickname","personality","biography","history");
    final Profile profile;
    private final boolean publicOnly;
    private final PhotoTexture photo=new PhotoTexture();
    private int scroll,total;
    CardScreen(Profile p,boolean publicOnly) {super(publicOnly?net.minecraft.client.Minecraft.getInstance().getLanguageManager().getSelected():p.spoken);profile=p;this.publicOnly=publicOnly;}
    @Override protected void init() {
        if(!publicOnly) {
            button(112,405,176,tr("edit"),()->DuCardClient.send("edit",Map.of()));
            button(298,405,176,tr("settings"),()->DuCardClient.send("settings",Map.of()));
        }
        button(500,405,152,tr("close"),this::onClose);
    }
    @Override void paint(GuiGraphics g,int mx,int my,float partial) {
        paintPanel(g,tr("review"),tr("character_card"));
        scroll=Math.max(0,Math.min(scroll,Math.max(0,total-202)));
        total=drawCard(g,font,profile,photo,108,158,552,226,publicOnly,scroll);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {scroll+=(int)(-dy*25);return true;}
    @Override public void removed() {photo.close();super.removed();}
    static int drawCard(GuiGraphics g,Font font,Profile p,PhotoTexture photo,int x,int y,int width,int height,boolean publicOnly,int scroll) {
        String language=publicOnly?net.minecraft.client.Minecraft.getInstance().getLanguageManager().getSelected():p.spoken;
        UiDraw.round(g,x,y,width,height,12,0xDE090B10);
        var texture=photo.get(p.fields.get("photo"));
        int textX=x+16,textW=width-32;
        if(texture!=null) {
            UiDraw.round(g,x+12,y+12,118,148,8,0xFF1E2430);
            UiDraw.texture(g,texture,x+15,y+15,112,140,0xFFFFFFFF);textX=x+146;textW=width-162;
        }
        UiDraw.scissor(g,textX,y+10,x+width-8,y+height-10);
        int cursor=y+14-scroll;
        int started=cursor;
        for(String key:ORDER) {
            String value=p.fields.get(key);
            if(value==null||value.isBlank())continue;
            g.drawString(font,UiText.get(language,key),textX,cursor,UiDraw.MUTED,false);cursor+=12;
            var entries=key.equals("sexuality")?IdentitySelections.values(value):List.of(value);
            for(String entry:entries) {
                int rowStart=cursor;
                value=displayValue(key,entry,language);
                int offset=0;
                net.minecraft.resources.ResourceLocation flag=null;
                if(key.equals("nationality"))flag=DuCard.id("textures/flags/countries/"+p.fields.get(key).toLowerCase(Locale.ROOT)+".png");
                if(key.equals("sexuality")&&entry.matches("[a-z_]+")) {
                    var candidate=DuCard.id("textures/flags/pride/"+entry+".png");
                    if(net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(candidate).isPresent())flag=candidate;
                }
                if(flag!=null){UiDraw.texture(g,flag,textX,cursor,20,13,0xFFFFFFFF);offset=26;}
                var lines=font.split(Component.literal(value),textW-offset);
                for(var line:lines){g.drawString(font,line,textX+offset,cursor,UiDraw.INK,false);cursor+=11;}
                if(flag!=null)cursor=Math.max(cursor,rowStart+15);
            }
            cursor+=10;
        }
        if(cursor==started)g.drawString(font,UiText.get(language,"empty_public"),textX,cursor,UiDraw.MUTED,false);
        g.disableScissor();
        int total=cursor-started,viewport=height-20;
        if(total>viewport) {
            int thumb=Math.max(12,viewport*viewport/total);
            int top=(int)((viewport-thumb)*(Math.max(0,Math.min(scroll,total-viewport))/(double)(total-viewport)));
            UiDraw.round(g,x+width-6,y+10,3,viewport,1,0xFF222936);
            UiDraw.round(g,x+width-6,y+10+top,3,thumb,1,UiDraw.MINT);
        }
        return total;
    }
    static String displayValue(String key,String value,String language) {
        if(key.equals("nationality"))return new Locale.Builder().setRegion(value).build().getDisplayCountry(Locale.forLanguageTag(language.replace('_','-')));
        if(key.equals("pronouns"))return String.join("; ",IdentitySelections.values(value).stream().map(v->v.equals("any")?UiText.get(language,"any"):v).toList());
        if(key.equals("gender")&&Set.of("male","female","non_binary","private").contains(value))return UiText.get(language,value);
        if(key.equals("sexuality")) {
            if(value.equals("straight"))return UiText.get(language,value);
            if(value.matches("[a-z_]+")&&net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(DuCard.id("textures/flags/pride/"+value+".png")).isPresent())return UiText.get(language,value);
        }
        return value;
    }
}
