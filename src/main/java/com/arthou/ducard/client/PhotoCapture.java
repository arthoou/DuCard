package com.arthou.ducard.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Screenshot;
import net.minecraft.client.Minecraft;
import java.nio.file.*;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Captures only the preview rectangle from the last fully rendered frame. PNG encoding runs off-thread. */
final class PhotoCapture {
    private PhotoCapture() {}
    static void take(CanvasScreen screen,int x,int y,int width,int height,Consumer<String> success,Consumer<Exception> error) {
        var mc=Minecraft.getInstance();
        double gx=screen.leftOffset()+x*screen.scale(),gy=screen.topOffset()+y*screen.scale();
        double gw=width*screen.scale(),gh=height*screen.scale();
        int guiW=mc.getWindow().getGuiScaledWidth(),guiH=mc.getWindow().getGuiScaledHeight();
        {
            var portrait=new NativeImage(128,160,false);
            NativeImage image=null;
            try {
                image=Screenshot.takeScreenshot(mc.getMainRenderTarget());
                int sx=Math.max(0,(int)(gx/guiW*image.getWidth())),sy=Math.max(0,(int)(gy/guiH*image.getHeight()));
                int sw=Math.min(image.getWidth()-sx,(int)(gw/guiW*image.getWidth()));
                int sh=Math.min(image.getHeight()-sy,(int)(gh/guiH*image.getHeight()));
                image.resizeSubRectTo(sx,sy,sw,sh,portrait);
            }catch(Exception ex) {portrait.close();error.accept(ex);return;}
            finally {if(image!=null)image.close();}
            CompletableFuture.supplyAsync(()->{
                Path file=null;
                try(portrait) {
                    file=Files.createTempFile("ducard-photo-",".png");portrait.writeToFile(file);
                    byte[] bytes=Files.readAllBytes(file);
                    if(bytes.length>16384) {
                        try(var smaller=new NativeImage(96,120,false)) {
                            portrait.resizeSubRectTo(0,0,128,160,smaller);smaller.writeToFile(file);bytes=Files.readAllBytes(file);
                        }
                    }
                    if(bytes.length>16384)throw new IllegalStateException("Photo too large");
                    return Base64.getEncoder().encodeToString(bytes);
                }catch(Exception ex) {throw new java.util.concurrent.CompletionException(ex);}
                finally {if(file!=null)try{Files.deleteIfExists(file);}catch(Exception ignored){}}
            }).whenComplete((value,ex)->mc.execute(()->{if(ex==null)success.accept(value);else error.accept(new Exception(ex));}));
        }
    }
}
