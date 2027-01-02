package uk.bendiebuildstudios.partygames;

import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.imageio.ImageIO;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.fabricmc.loader.api.FabricLoader;

/** User-supplied map art only. Bounded local thumbnails, no web image retrieval. */
final class RideCoverArt {
    private static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride");
    private static final Map<String,Identifier> READY=new HashMap<>();
    private static final Map<String,Long> RETRY=new HashMap<>();
    private RideCoverArt(){}
    static Identifier get(String id){
        if(id==null||!id.matches("[a-z0-9_-]{1,40}"))return null;
        var ready=READY.get(id);if(ready!=null)return ready;
        long now=System.currentTimeMillis();if(READY.size()>=100||RETRY.getOrDefault(id,0L)>now)return null;
        RETRY.put(id,now+10000);
        try{
            Path file=DIR.resolve(id+".cover.png");if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))file=DIR.resolve(id+".cover");
            if(Files.isSymbolicLink(DIR))return null;
            byte[] source;
            if(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)){
                if(Files.size(file)>2_000_000)return null;
                try(InputStream in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){source=in.readNBytes(2_000_001);}
            }else source=RideBundledAssets.cover(id);
            if(source==null||source.length==0||source.length>2_000_000)return null;
            BufferedImage art;
            try(var stream=ImageIO.createImageInputStream(new ByteArrayInputStream(source))){
                if(stream==null)return null;var readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())return null;
                var reader=readers.next();try{reader.setInput(stream,true,true);int w=reader.getWidth(0),h=reader.getHeight(0);if(w<1||h<1||w>4096||h>4096||(long)w*h>8_000_000)return null;art=reader.read(0);}finally{reader.dispose();}
            }
            if(art==null)return null;
            BufferedImage thumb=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);Graphics2D g=thumb.createGraphics();
            try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);int side=Math.min(art.getWidth(),art.getHeight()),sx=(art.getWidth()-side)/2,sy=(art.getHeight()-side)/2;g.drawImage(art,0,0,256,256,sx,sy,sx+side,sy+side,null);}finally{g.dispose();}
            var bytes=new ByteArrayOutputStream();ImageIO.write(thumb,"png",bytes);var texture=Identifier.fromNamespaceAndPath("partygames","ride/cover_"+id);
            Minecraft.getInstance().getTextureManager().register(texture,new DynamicTexture(()->"Local ride cover "+id,NativeImage.read(new ByteArrayInputStream(bytes.toByteArray()))));READY.put(id,texture);RETRY.remove(id);return texture;
        }catch(Exception|LinkageError e){return null;}
    }
}
