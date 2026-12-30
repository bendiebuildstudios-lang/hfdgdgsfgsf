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
    static int count(){int n=0;for(int i=1;i<=40;i++)if(!data.getProperty("model."+i,"").isBlank() || hasPicture(PartyGamesImageTheme.Theme.IMAGINEFUN,i))n++;return n;}
    static boolean hasPicture(PartyGamesImageTheme.Theme theme,int i){
        return Minecraft.getInstance().getResourceManager().getResource(theme.textureFor(i)).isPresent();
    }
    static boolean ready(){return count()==40;}
    static String name(int i){return data.getProperty("name."+i,"Item "+i);}
    static String caption(int i){return data.getProperty("caption."+i,name(i));}
    static int nextSlot(){
        for(int i=1;i<=40;i++)if(data.getProperty("model."+i,"").isBlank()&&!hasPicture(PartyGamesImageTheme.Theme.IMAGINEFUN,i))return i;
        return 0;
    }
    static boolean put(int i,String spec){
        if(i<1||i>40||spec==null||spec.isBlank())return false;
        var player=Minecraft.getInstance().player;if(player==null||player.getMainHandItem().isEmpty())return false;
        String model;try{model=HeldModel.encode(player.getMainHandItem());}catch(RuntimeException ex){return false;}String[] parts=spec.split("[|]",2);
        if(model.isBlank()||parts[0].isBlank())return false;
        Properties next=new Properties();next.putAll(data);
        next.setProperty("model."+i,model);next.setProperty("name."+i,parts[0].trim());next.setProperty("caption."+i,parts[parts.length-1].trim());
        try{Files.createDirectories(file.getParent());Path tmp=file.resolveSibling(file.getFileName()+".tmp");try(var out=Files.newOutputStream(tmp)){next.store(out,"ImagineFun");}
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);data.putAll(next);cache.remove(i);return true;
        }catch(Exception e){return false;}
    }
    static void draw(GuiGraphicsExtractor g,int i,int x,int y,int right,int bottom,float a,float b,float c,float d){
        if (PartyGamesGameState.isDeadpoolGreen(i)) {
            var texture = net.minecraft.resources.Identifier.fromNamespaceAndPath(
                PartyGamesClient.MOD_ID, "textures/bingo/marvel/dpg.png");
            g.blit(texture,x,y,right,bottom,a,b,c,d);
            return;
        }
        drawTheme(g,PartyGamesGameState.imageTheme,i,x,y,right,bottom,a,b,c,d);
    }
    static void drawTheme(GuiGraphicsExtractor g,PartyGamesImageTheme.Theme theme,int i,int x,int y,int right,int bottom,float a,float b,float c,float d){
        boolean park=theme==PartyGamesImageTheme.Theme.IMAGINEFUN;
        if((park && data.getProperty("model."+i,"").isBlank()) || theme==PartyGamesImageTheme.Theme.POKEMON){
            if(hasPicture(theme,i)){g.blit(theme.textureFor(i),x,y,right,bottom,a,b,c,d);return;}
            var font=Minecraft.getInstance().font;
            String label=theme.imageName(i);
            float scale=Math.min(1f,Math.min((right-x-2f)/Math.max(1,font.width(label)),(bottom-y)/10f));
            if(scale<=0)return;
            g.fill(x,y,right,bottom,0xFF193C71);
            g.pose().pushMatrix();
            try{
                g.pose().translate((x+right)/2f,(y+bottom)/2f);
                g.pose().scale(scale,scale);
                g.centeredText(font,net.minecraft.network.chat.Component.literal(label),0,-4,0xFFFFE271);
            }finally{g.pose().popMatrix();}
            return;
        }
        if(theme!=PartyGamesImageTheme.Theme.IMAGINEFUN){g.blit(theme.textureFor(i),x,y,right,bottom,a,b,c,d);return;}
        int size=Math.max(1,Math.min(right-x,bottom-y));
        var stack=cache.computeIfAbsent(i,k->HeldModel.decode(data.getProperty("model."+k,""),"minecraft:barrier"));
        g.pose().pushMatrix();try{g.pose().translate(x+(right-x-size)/2,y+(bottom-y-size)/2);g.pose().scale(size/16f,size/16f);g.item(stack,0,0);}finally{g.pose().popMatrix();}
    }
}
