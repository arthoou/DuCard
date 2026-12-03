package com.arthou.ducard.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class ActionButton extends AbstractWidget {
    final Runnable action;
    boolean primary, selected;
    ResourceLocation icon;
    private float hover;
    private long frame=System.nanoTime();
    ActionButton(int x, int y, int width, int height, String label, Runnable action) {
        super(x,y,width,height,Component.literal(label)); this.action = action;
    }
    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        long now=System.nanoTime();double delta=Math.min(.1,(now-frame)/1_000_000_000.0);frame=now;
        hover += ((isHoveredOrFocused() ? 1 : 0) - hover) * (float)(1-Math.exp(-15*delta));
        int color = selected || primary ? 0xFF2A4A86 : (hover > .1F ? 0xFF262D3A : 0xFF1A1F29);
        if (!active) color = 0xFF161A22;
        UiDraw.round(g,getX(),getY(),width,height,2,color);
        UiDraw.outline(g,getX(),getY(),width,height,!active?0xFF20252F:selected||primary?0xFF7DA6F0:hover>.1F?0xFF55607A:0xFF2C3342);
        var font = Minecraft.getInstance().font;
        boolean flag = icon != null && icon.getPath().contains("flags/");
        int iconW = flag ? (height-14)*4/3 : 30;
        int offset = icon == null ? 12 : iconW + 20;
        if (icon != null) {
            UiDraw.texture(g,icon,getX()+10,getY()+7,iconW,height-14,0xFFFFFFFF);
            if (flag) UiDraw.outline(g,getX()+10,getY()+7,iconW,height-14,0x66000000);
        }
        String label = font.plainSubstrByWidth(getMessage().getString(),width-offset-10);
        g.drawString(font,label,getX()+offset,getY()+(height-8)/2,
            !active ? 0xFF5B6272 : selected || primary ? 0xFFFFFFFF : UiDraw.INK,false);
    }
    @Override public void onClick(double mouseX, double mouseY) { action.run(); }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (active && isFocused() && (key==257 || key==335)) { playDownSound(Minecraft.getInstance().getSoundManager()); action.run(); return true; }
        return false;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
