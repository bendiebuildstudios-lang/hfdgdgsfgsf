package uk.bendiebuildstudios.partygames;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

/** Exports only cached, visible-world block states: no chunk requests, packets, sign text, or entities. */
final class TowerAreaSurvey {
    private TowerAreaSurvey(){}
    private static final long MAX_VOLUME=TowerSurveyModel.MAX_VOLUME;
    private static final int MAX_COLUMNS_PER_TICK=128;
    private static final Path EXPORT=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-exports");
    private static Job job;
    private static final class Job{
        final ClientLevel level;
        final int minX,minY,minZ,maxX,maxY,maxZ,columns,depth;
        final BufferedWriter writer;final Path target,temp;
        int cursor,skipped,runs;long blocks;
        final java.util.Map<net.minecraft.world.level.block.state.BlockState,String> stateKeys=new java.util.IdentityHashMap<>();
        Job(ClientLevel level,int x,int y,int z,int X,int Y,int Z,BufferedWriter writer,Path target,Path temp){
            this.level=level;minX=x;minY=y;minZ=z;maxX=X;maxY=Y;maxZ=Z;depth=Z-z+1;columns=(X-x+1)*depth;this.writer=writer;this.target=target;this.temp=temp;
        }
    }
    private static int say(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§e")+text));return ok?1:0;}
    private static void notice(String text){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§b[Tower survey] §r"+text));}
    static int startArea(int distance,int width,int height,FabricClientCommandSource src){return startArea(distance,width,height,width,src);}
    static int startArea(int distance,int width,int height,int depth,FabricClientCommandSource src){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return say(src,"Join a world first.",false);
        var look=mc.player.getLookAngle();double horizontal=Math.hypot(look.x,look.z);
        if(horizontal<.05)return say(src,"Look toward the Tower, not straight down.",false);
        int cx=(int)Math.floor(mc.player.getX()+distance*look.x/horizontal),cz=(int)Math.floor(mc.player.getZ()+distance*look.z/horizontal);
        int x=cx-width/2,z=cz-depth/2,y=mc.player.blockPosition().getY()-6;
        return start(x,y,z,x+width-1,y+height-1,z+depth-1,src);
    }
    static int startVolume(PartyNightShowSetup.Stage s,FabricClientCommandSource src){
        return start(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ(),src);
    }
    private static int start(int x,int y,int z,int X,int Y,int Z,FabricClientCommandSource src){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return say(src,"Join a world first.",false);
        if(job!=null)return say(src,"A local area survey is already running. /amap show scancancel to stop it.",false);
        long w=(long)X-x+1,h=(long)Y-y+1,d=(long)Z-z+1;
        if(w<1||h<1||d<1||w>TowerSurveyModel.MAX_SIDE||h>TowerSurveyModel.MAX_SIDE||d>TowerSurveyModel.MAX_SIDE||w*h*d>MAX_VOLUME)return say(src,"Survey too big. Maximum 256 blocks per axis and 12,582,912 positions; e.g. 256×192×256.",false);
        Path target=null,temp=null;BufferedWriter writer=null;
        try{
            Files.createDirectories(EXPORT);target=EXPORT.resolve("area-survey-"+System.currentTimeMillis()+".csv.gz");temp=target.resolveSibling(target.getFileName()+".tmp");
            writer=new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(temp,StandardOpenOption.CREATE_NEW)),StandardCharsets.UTF_8));
            writer.write("#TowerBlockSurvey,2\n#bounds,"+x+","+y+","+z+","+X+","+Y+","+Z+"\n");
            String dimension=PartyNightShowSetup.dimension();String hash=TowerSurveyModel.hashScope(PartyNightShowSetup.scope());
            writer.write("#source,"+hash+","+java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(dimension.getBytes(StandardCharsets.UTF_8))+"\n");
            writer.write(String.format(Locale.ROOT,"#observer,%.3f,%.3f,%.3f,%.3f,%.3f%n",mc.player.getX(),mc.player.getY(),mc.player.getZ(),mc.player.getYRot(),mc.player.getXRot()));
            writer.write("kind,x,y,z,length,block\n");
            job=new Job(mc.level,x,y,z,X,Y,Z,writer,target,temp);
            return say(src,"Scanning "+(X-x+1)+"×"+(Y-y+1)+"×"+(Z-z+1)+" already-loaded block positions. No server requests. File path appears when done.",true);
        }catch(IOException e){if(writer!=null)try{writer.close();}catch(IOException ignored){}if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException ignored){}return say(src,"Could not open survey file: "+e.getMessage(),false);}
    }
    private static void writeRun(Job a,int x,int z,int y,int length,String key)throws IOException{
        if(key==null||length<=0)return;
        a.writer.write("B,"+x+","+y+","+z+","+length+","+key+"\n");a.runs++;a.blocks+=length;
    }
    static void tick(){
        Job a=job;if(a==null)return;
        var mc=Minecraft.getInstance();if(mc.level!=a.level){abort(a);notice("Survey cancelled because the world changed.");return;}
        int budget=Math.max(1,Math.min(MAX_COLUMNS_PER_TICK,16384/(a.maxY-a.minY+1)));long deadline=System.nanoTime()+3_000_000L;
        var pos=new BlockPos.MutableBlockPos();
        try{
            while(a.cursor<a.columns&&budget-->0&&System.nanoTime()<deadline){
                int index=a.cursor++,x=a.minX+index/a.depth,z=a.minZ+index%a.depth;
                pos.set(x,a.minY,z);
                if(!a.level.hasChunkAt(pos)){
                    a.skipped++;a.writer.write("U,"+x+","+a.minY+","+z+","+(a.maxY-a.minY+1)+",unloaded\n");continue;
                }
                int start=a.minY;String last=null;
                for(int y=a.minY;y<=a.maxY;y++){
                    pos.set(x,y,z);var state=a.level.getBlockState(pos);
                    String key=state.isAir()?null:a.stateKeys.computeIfAbsent(state,TowerSurveyBlockStates::key);
                    if(!java.util.Objects.equals(last,key)){writeRun(a,x,z,start,y-start,last);last=key;start=y;}
                }
                writeRun(a,x,z,start,a.maxY+1-start,last);
            }
            if(a.cursor>=a.columns){
                a.writer.write("#summary,"+a.blocks+","+a.runs+","+a.skipped+"\n");a.writer.close();
                try{Files.move(a.temp,a.target,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(a.temp,a.target);}
                job=null;var player=Minecraft.getInstance().player;if(player!=null)player.sendSystemMessage(LocalFileChat.saved("§b[Tower survey] §rSaved "+a.blocks+" solid block positions ("+a.skipped+" unloaded columns skipped). Upload this file: ",a.target));
            }
        }catch(IOException|RuntimeException e){abort(a);notice("Survey could not finish: "+e.getMessage());}
    }
    private static void abort(Job a){job=null;try{a.writer.close();}catch(IOException ignored){}try{Files.deleteIfExists(a.temp);}catch(IOException ignored){}}
    static int cancel(FabricClientCommandSource src){if(job==null)return say(src,"No area survey running.",false);abort(job);return say(src,"Area survey cancelled. No partial export retained.",true);}
}
