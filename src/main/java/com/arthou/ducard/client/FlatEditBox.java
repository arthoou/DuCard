package com.arthou.ducard.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Borderless EditBox whose text is vertically centred (1.21.1 pins it to the top when unbordered). */
final class FlatEditBox extends EditBox {
    FlatEditBox(Font font, int x, int y, int width, int height, Component message) { super(font, x, y, width, height, message); }
    @Override public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.pose().pushPose();
        g.pose().translate(0, (height - 8) / 2.0, 0);
        super.renderWidget(g, mouseX, mouseY, partial);
        g.pose().popPose();
    }
}
