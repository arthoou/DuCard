package com.arthou.ducard.client;

import com.arthou.ducard.DuCard;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import java.nio.ByteBuffer;
import java.util.Base64;

final class PhotoTexture implements AutoCloseable {
    private static int serial;
    private ResourceLocation id;
    private String encoded="";
    ResourceLocation get(String value) {
        if(value==null||value.isBlank()) {close();return null;}
        if(value.equals(encoded))return id;
        close();encoded=value;
        try {
            byte[] bytes=Base64.getDecoder().decode(value);
            if(bytes.length>16384||bytes.length<24)return null;
            var header=ByteBuffer.wrap(bytes);
            int w=header.getInt(16),h=header.getInt(20);
            if(w<=0||h<=0||w>192||h>192)return null;
            NativeImage image=NativeImage.read(bytes);
            id=DuCard.id("profile-photo-"+(serial++));
            Minecraft.getInstance().getTextureManager().register(id,new DynamicTexture(image));
        }catch(Exception ex) {DuCard.LOG.warn("Could not load DuCard portrait");}
        return id;
    }
    @Override public void close() {if(id!=null)Minecraft.getInstance().getTextureManager().release(id);id=null;}
}
