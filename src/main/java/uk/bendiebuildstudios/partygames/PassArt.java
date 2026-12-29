package uk.bendiebuildstudios.partygames;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import java.awt.Color;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
final class PassArt {
    static final int[] palette={0xff9866ee,0xffeb5367,0xff5985ff,0xff55bdff,0xff35ca86,0xff26cacf,0xfff062ad,0xffff9535};
    static final Identifier base=Identifier.fromNamespaceAndPath("partygames","textures/gui/battlepass/purple.png");
    static final java.util.Map<String,Identifier> ready=new java.util.HashMap<>();
    static Identifier get(String colour){
        if(colour.equals("purple"))return base;
        return ready.computeIfAbsent(colour,key->{
            var mc=Minecraft.getInstance();
            try(var in=mc.getResourceManager().open(base)){
                var img=ImageIO.read(in);int rgb=palette[CosmeticProfile.PASS_COLOURS.indexOf(key)];
                float target=Color.RGBtoHSB(rgb>>16&255,rgb>>8&255,rgb&255,null)[0];
                float[] hsv=new float[3];
                for(int y=0;y<img.getHeight();y++)for(int x=0;x<img.getWidth();x++){
                    int v=img.getRGB(x,y);Color.RGBtoHSB(v>>16&255,v>>8&255,v&255,hsv);
                    if(hsv[1]>.12&&hsv[0]>.57&&hsv[0]<.92)img.setRGB(x,y,(v&0xff000000)|(Color.HSBtoRGB(target+(hsv[0]-.75f)*.45f,hsv[1],hsv[2])&0xffffff));
                }
                var bytes=new ByteArrayOutputStream();ImageIO.write(img,"png",bytes);
                var id=Identifier.fromNamespaceAndPath("partygames","pass/"+key);
                mc.getTextureManager().register(id,new DynamicTexture(()->"Pass "+key,NativeImage.read(new java.io.ByteArrayInputStream(bytes.toByteArray()))));return id;
            }catch(Exception e){System.err.println(e);return base;}
        });
    }
}
