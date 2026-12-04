package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModList;

/** Opens Arthou's wardrobe with DuCard as its return screen. */
final class SkinManagerBridge {
    private SkinManagerBridge() {}

    static boolean installed() {
        return ModList.get().isLoaded("arthous_skins_ui");
    }

    static boolean open(Screen parent) {
        try {
            var wardrobe = Class.forName("dev.arthou.skins.client.WardrobeScreen").asSubclass(Screen.class);
            Minecraft.getInstance().setScreen(wardrobe.getConstructor(Screen.class).newInstance(parent));
            return true;
        } catch (ReflectiveOperationException | LinkageError failure) {
            DuCard.LOG.warn("DuCard could not open Arthou's Skin Manager", failure);
            return false;
        }
    }
}
