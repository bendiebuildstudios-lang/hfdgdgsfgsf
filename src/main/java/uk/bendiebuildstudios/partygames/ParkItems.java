package uk.bendiebuildstudios.partygames;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
final class ParkItems {
    static final Properties data=new Properties();
    static final Path file=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("party-imaginefun.properties");
    static final Map<Integer,ItemStack> cache=new HashMap<>();
    static {if(Files.exists(file))try(var in=Files.newInputStream(file)){data.load(in);}catch(Exception ignored){}}
    static int count(){int n=0;for(int i=1;i<=40;i++)if(!data.getProperty("model."+i,"").isBlank())n++;return n;}
    static boolean ready(){return count()==40;}
    static String name(int i){return data.getProperty("name."+i,"Item "+i);}
    static String caption(int i){return data.getProperty("caption."+i,name(i));}
    static boolean put(int i,String spec){
        var player=Minecraft.getInstance().player;if(player==null||player.getMainHandItem().isEmpty())return false;
        String model=HeldModel.encode(player.getMainHandItem());String[] parts=spec.split("[|]",2);
        if(model.isBlank()||parts[0].isBlank())return false;
        Properties next=new Properties();next.putAll(data);
        next.setProperty("model."+i,model);next.setProperty("name."+i,parts[0].trim());next.setProperty("caption."+i,parts[parts.length-1].trim());
        try{Path tmp=file.resolveSibling(file.getFileName()+".tmp");try(var out=Files.newOutputStream(tmp)){next.store(out,"ImagineFun");}
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);data.putAll(next);cache.remove(i);return true;
        }catch(Exception e){return false;}
    }
    static void draw(GuiGraphicsExtractor g,int i,int x,int y,int right,int bottom,float a,float b,float c,float d){
        var theme=PartyGamesGameState.imageTheme;
        if(theme!=PartyGamesImageTheme.Theme.IMAGINEFUN){g.blit(theme.textureFor(i),x,y,right,bottom,a,b,c,d);return;}
        int size=Math.max(1,Math.min(right-x,bottom-y));
        var stack=cache.computeIfAbsent(i,k->HeldModel.decode(data.getProperty("model."+k,""),"minecraft:barrier"));
        g.pose().pushMatrix();try{g.pose().translate(x+(right-x-size)/2,y+(bottom-y-size)/2);g.pose().scale(size/16f,size/16f);g.item(stack,0,0);}finally{g.pose().popMatrix();}
    }
}
