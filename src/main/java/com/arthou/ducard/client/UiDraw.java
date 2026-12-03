package com.arthou.ducard.client;

import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;
import net.minecraft.resources.ResourceLocation;

final class UiDraw {
    static final int INK = 0xFFE8EBF0, MUTED = 0xFF8E96A6, MINT = 0xFF6F9BE8;
    private UiDraw() {}
    static void round(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
        int r = Math.min(Math.min(radius, 2), Math.min(w, h) / 2); // nearly square: clipped pixel corners only
        g.fill(x + r, y, x + w - r, y + h, color);
        for (int row = 0; row < h; row++) {
            int dy = row < r ? r - row : row >= h - r ? row - (h - r - 1) : 0;
            int inset = dy == 0 ? 0 : r - (int) Math.sqrt(Math.max(0, r * r - dy * dy));
            g.fill(x + inset, y + row, x + r, y + row + 1, color);
            g.fill(x + w - r, y + row, x + w - inset, y + row + 1, color);
        }
    }
    /** 1.21.1 scissors ignore the pose stack, so map the rectangle through it by hand. */
    static void scissor(GuiGraphics g, int x1, int y1, int x2, int y2) {
        var m = g.pose().last().pose();
        var a = m.transformPosition(new Vector3f(x1, y1, 0));
        var b = m.transformPosition(new Vector3f(x2, y2, 0));
        g.enableScissor(Math.round(a.x), Math.round(a.y), Math.round(b.x), Math.round(b.y));
    }
    static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + 1, color);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }
    static void field(GuiGraphics g, int x, int y, int w, int h) {
        round(g, x, y, w, h, 2, 0xCC07090D);
        outline(g, x, y, w, h, 0xFF2C3342);
    }
    static void texture(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, int color) {
        RenderSystem.enableBlend();
        g.setColor(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F, ((color >>> 24) & 255) / 255F);
        g.blit(texture, x, y, w, h, 0, 0, 1, 1, 1, 1);
        g.setColor(1F, 1F, 1F, 1F);
    }
}
