package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;

/** Fixed design coordinates with a fitted canvas and matching pointer transforms. */
abstract class CanvasScreen extends Screen {
    static final int VW=840, VH=540;
    final Narration narration = new Narration();
    final String language;
    String status = "";
    private boolean oldHud;
    private long lastFrame=System.nanoTime();
    final long opened=System.nanoTime();
    CanvasScreen(String language) { super(Component.literal("DuCard")); this.language=language; }
    String tr(String key) { return UiText.get(language,key); }
    /** Whole device pixels per design pixel, so the pixel font never gets uneven strokes. */
    float scale() {
        double gui=minecraft.getWindow().getGuiScale();
        float fit=Math.min(width/(float)VW,height/(float)VH);
        double pixels=Math.floor(fit*gui);
        return pixels>=1&&fit*gui-pixels<0.3?(float)(pixels/gui):fit; // snap only when it costs little size
    }
    float leftOffset() { return (width-VW*scale())/2; }
    float topOffset() { return (height-VH*scale())/2; }
    double ux(double x) { return (x-leftOffset())/scale(); }
    double uy(double y) { return (y-topOffset())/scale(); }
    @Override public void added() { var mc=net.minecraft.client.Minecraft.getInstance(); oldHud=mc.options.hideGui; mc.options.hideGui=true; }
    @Override public void removed() { narration.close(); minecraft.options.hideGui=oldHud; }
    @Override public boolean isPauseScreen() { return false; }
    /** The backdrop is drawn explicitly in render(), before the scaled canvas; the stock hook must stay silent. */
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial) {}
    private void backdrop(GuiGraphics g,float partial) {
        if (minecraft.level != null) renderBlurredBackground(partial);
        else {renderPanorama(g,partial);renderBlurredBackground(partial);g.fill(0,0,width,height,0x550A0C12);}
    }
    @Override public final void render(GuiGraphics g,int mx,int my,float partial) {
        long now=System.nanoTime();
        double delta=Math.min(.15,(now-lastFrame)/1_000_000_000.0);lastFrame=now;
        boolean typing=getFocused() instanceof EditBox || getFocused() instanceof MultiLineEditBox;
        boolean held=com.mojang.blaze3d.platform.InputConstants.isKeyDown(minecraft.getWindow().getWindow(),32);
        narration.update(minecraft.isPaused()?0:delta,held,typing,minecraft.isWindowActive());
        backdrop(g,partial);
        g.pose().pushPose();g.pose().translate(leftOffset(),topOffset(),0);g.pose().scale(scale(),scale(),1);
        int x=(int)ux(mx),y=(int)uy(my);
        paint(g,x,y,partial);
        super.render(g,x,y,partial);
        if(!status.isBlank())g.drawString(font,font.plainSubstrByWidth(status,280),112,392,0xFFFFD08A,false);
        paintDucky(g);
        paintCaptions(g);
        g.pose().popPose();
        paintOverlay(g);
    }
    abstract void paint(GuiGraphics g,int mx,int my,float partial);
    void paintOverlay(GuiGraphics g) {}
    void paintPanel(GuiGraphics g,String title,String subtitle) {
        g.fill(80,70,700,442,0x66000000);
        UiDraw.round(g,76,66,620,372,2,0xF0101319);
        UiDraw.outline(g,76,66,620,372,0xFF2C3342);
        g.drawString(font,"DUCARD",108,88,UiDraw.MINT,false);
        g.drawString(font,title,108,115,UiDraw.INK,false);
        g.drawString(font,font.plainSubstrByWidth(subtitle,548),108,136,UiDraw.MUTED,false);
    }
    void paintDucky(GuiGraphics g) {
        UiDraw.texture(g,DuCard.id("textures/ducky/"+(narration.mouthOpen()?"open":"closed")+".png"),714,352,108,108,0xFFFFFFFF);
    }
    void paintCaptions(GuiGraphics g) {
        String caption=narration.caption();
        if(!caption.isBlank()) {
            var lines=font.split(Component.literal(caption),580);
            int n=Math.min(lines.size(),3);
            UiDraw.round(g,100,451,600,Math.max(28,n*11+16),9,0xD2080A0E);
            for(int i=0;i<n;i++)g.drawCenteredString(font,lines.get(lines.size()-n+i),400,459+i*11,UiDraw.INK);
        }
        g.drawCenteredString(font,tr(narration.clock.speed()>1?"fast":"hold"),420,520,UiDraw.MUTED);
    }
    ActionButton button(int x,int y,int w,String text,Runnable callback) {
        return addRenderableWidget(new ActionButton(x,y,w,30,text,callback));
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(key==32 && !(getFocused() instanceof EditBox) && !(getFocused() instanceof MultiLineEditBox))return true;
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean keyReleased(int key,int scan,int mods) {if(key==32)return true;return super.keyReleased(key,scan,mods);}
    @Override public boolean mouseClicked(double x,double y,int button) {return super.mouseClicked(ux(x),uy(y),button);}
    @Override public boolean mouseReleased(double x,double y,int button) {return super.mouseReleased(ux(x),uy(y),button);}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {return super.mouseDragged(ux(x),uy(y),button,dx/scale(),dy/scale());}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {return super.mouseScrolled(ux(x),uy(y),dx,dy);}
    @Override public void mouseMoved(double x,double y) {super.mouseMoved(ux(x),uy(y));}
}
