package com.arthou.ducard.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;

/** MultiLineEditBox without its own frame, clipped correctly inside the scaled canvas. */
final class FlatTextArea extends MultiLineEditBox {
    FlatTextArea(Font font, int x, int y, int width, int height, Component placeholder, Component message) {
        super(font, x, y, width, height, placeholder, message);
    }
    @Override protected void renderBackground(GuiGraphics g) {}
    @Override public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (!visible) return;
        UiDraw.scissor(g, getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1);
        g.pose().pushPose();
        g.pose().translate(0, -scrollAmount(), 0);
        renderContents(g, mouseX, mouseY, partial);
        g.pose().popPose();
        g.disableScissor();
        renderDecorations(g);
    }
}
