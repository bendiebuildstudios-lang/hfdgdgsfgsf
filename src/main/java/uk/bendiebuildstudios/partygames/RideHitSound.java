package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.sound.sampled.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryUtil;

/** Small, explicitly selected local hit effects; preloads PCM outside the gameplay thread.
 * No music/audio is fetched, packaged, or transmitted. Missing/unsupported files fall back to vanilla. */
final class RideHitSound {
    static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride").resolve("hit-sounds");
    private static final int MAX_FILE=2*1024*1024,MAX_PCM=768000,MAX_MS=2000;
    private static long generation;
    private static List<Clip> clips=List.of();
    private static int next,readyPercent;
    private static boolean loading,usingFallback;
    private static String ready="";
    private RideHitSound(){}
    private record Pcm(AudioFormat format,byte[] data){}
    private record Prepared(List<Clip> clips,boolean fallback){}
    private static Pcm builtIn()throws IOException{return new Pcm(pcmFormat(RideSweepPcm.RATE,1),RideSweepPcm.make());}
    static boolean validName(String name){
        if(name==null||name.isBlank()||name.length()>100||name.equals(".")||name.equals("..")||name.chars().anyMatch(c->c<32||c==127)||name.contains("/")||name.contains("\\")||name.contains(":"))return false;
        String lower=name.toLowerCase(Locale.ROOT);return lower.endsWith(".ogg")||lower.endsWith(".wav");
    }
    private static Path checked(String name)throws IOException{
        if(!validName(name))throw new IOException("Use a single .ogg or .wav filename");
        Path p=DIR.resolve(name);if(Files.isSymbolicLink(DIR)||Files.isSymbolicLink(DIR.getParent())||!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>MAX_FILE)throw new IOException("Effect missing or larger than 2 MB");
        return p;
    }
    static List<String> choices(){
        if(Files.isSymbolicLink(DIR)||Files.isSymbolicLink(DIR.getParent()))return List.of();
        try(var files=Files.list(DIR)){return files.filter(p->validName(p.getFileName().toString())&&Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).map(p->p.getFileName().toString()).sorted().limit(60).toList();}
        catch(IOException ignored){return List.of();}
    }
    static synchronized String status(String name){
        if(name==null||name.isBlank())return "original crash-sweep"+(loading?" (loading)":!clips.isEmpty()?" (ready)":" (vanilla fallback)");
        return name+(loading?" (loading; built-in fallback until ready)":name.equals(ready)&&!clips.isEmpty()?(usingFallback?" (original crash-sweep fallback)":" (ready)"):" (unavailable; built-in fallback)");
    }
    static synchronized void stopPlaying(){for(Clip c:clips)try{c.stop();c.setFramePosition(0);}catch(RuntimeException ignored){}}
    static synchronized void clear(){
        generation++;ready="";loading=false;usingFallback=false;next=0;for(Clip c:clips)try{c.stop();c.close();}catch(RuntimeException ignored){}clips=List.of();
    }
    static void prepare(String name,int percent,Consumer<String> notice){
        final long token;synchronized(RideHitSound.class){clear();token=++generation;loading=true;}
        Minecraft mc=Minecraft.getInstance();
        CompletableFuture.supplyAsync(()->{
            try{
                Pcm pcm;boolean fallback=false;
                if(name==null||name.isBlank())pcm=builtIn();else try{Path p=checked(name);byte[] bytes;try(InputStream in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){bytes=in.readNBytes(MAX_FILE+1);}if(bytes.length==0||bytes.length>MAX_FILE)throw new IOException("Effect missing or larger than 2 MB");pcm=name.toLowerCase(Locale.ROOT).endsWith(".ogg")?ogg(bytes):wav(bytes);}catch(Exception|LinkageError ex){pcm=builtIn();fallback=true;}
                RideHitGain.apply(pcm.data(),percent);
                ArrayList<Clip> opened=new ArrayList<>();
                try{for(int i=0;i<4;i++){Clip clip=null;try{clip=AudioSystem.getClip();clip.open(pcm.format(),pcm.data(),0,pcm.data().length);opened.add(clip);}catch(Exception ex){if(clip!=null)clip.close();if(opened.isEmpty())throw ex;break;}}return new Prepared(List.copyOf(opened),fallback);}
                catch(Exception ex){for(Clip clip:opened)clip.close();throw ex;}
            }catch(Exception|LinkageError ex){throw new java.util.concurrent.CompletionException(ex);}
        }).whenComplete((result,error)->mc.execute(()->{
            synchronized(RideHitSound.class){
                if(token!=generation){if(result!=null)for(Clip clip:result.clips())clip.close();return;}
                loading=false;if(error!=null){notice.accept("Custom hit sound unavailable; using built-in effect.");return;}
                clips=result.clips();usingFallback=result.fallback();ready=name==null?"":name;readyPercent=percent;next=0;if(usingFallback)notice.accept("Custom hit sound unavailable; using original crash-sweep.");else if(name!=null&&!name.isBlank())notice.accept("Custom hit sound ready: "+name);
            }
        }));
    }
    /** Does not perform file I/O, allocate PCM, or decode on the hit path. */
    static synchronized boolean play(String name,int percent){
        if(!name.equals(ready)||clips.isEmpty()||percent<=0||percent!=readyPercent)return false;
        Clip picked=null;for(int i=0;i<clips.size();i++){Clip candidate=clips.get((next+i)%clips.size());if(!candidate.isRunning()){picked=candidate;next=(next+i+1)%clips.size();break;}}
        if(picked==null){picked=clips.get(next);next=(next+1)%clips.size();}
        try{
            picked.stop();picked.setFramePosition(0);picked.start();return true;
        }catch(RuntimeException ex){return false;}
    }
    private static AudioFormat pcmFormat(float rate,int channels)throws IOException{
        if(!Float.isFinite(rate)||rate<8000||rate>96000||channels<1||channels>2)throw new IOException("Use mono/stereo audio at 8–96kHz");
        return new AudioFormat(rate,16,channels,true,false);
    }
    private static Pcm wav(byte[] bytes)throws Exception{
        // Reject non-WAV containers and unknown/compressed encodings; user can supply standard PCM WAV.
        if(bytes.length<12||bytes[0]!='R'||bytes[1]!='I'||bytes[2]!='F'||bytes[3]!='F'||bytes[8]!='W'||bytes[9]!='A'||bytes[10]!='V'||bytes[11]!='E')throw new IOException("Not a RIFF WAV");
        try(AudioInputStream input=AudioSystem.getAudioInputStream(new ByteArrayInputStream(bytes))){
            AudioFormat original=input.getFormat(),target=pcmFormat(original.getSampleRate(),original.getChannels());
            if(!AudioFormat.Encoding.PCM_SIGNED.equals(original.getEncoding())&&!AudioFormat.Encoding.PCM_UNSIGNED.equals(original.getEncoding()))throw new IOException("WAV must contain PCM audio");
            try(AudioInputStream stream=AudioSystem.getAudioInputStream(target,input)){
                int cap=Math.min(MAX_PCM,(int)(target.getFrameRate()*target.getFrameSize()*MAX_MS/1000));
                byte[] data=stream.readNBytes(cap+target.getFrameSize());if(data.length<target.getFrameSize()||data.length>cap)throw new IOException("Effect must be at most two seconds");
                return new Pcm(target,data);
            }
        }
    }
    private static Pcm ogg(byte[] bytes)throws Exception{
        ByteBuffer packed=MemoryUtil.memAlloc(bytes.length);IntBuffer err=MemoryUtil.memAllocInt(1);STBVorbisInfo info=STBVorbisInfo.malloc();long handle=0;ShortBuffer pcm=null;
        try{packed.put(bytes).flip();handle=STBVorbis.stb_vorbis_open_memory(packed,err,null);if(handle==0)throw new IOException("Ogg must be Vorbis");
            STBVorbis.stb_vorbis_get_info(handle,info);int channels=info.channels(),rate=info.sample_rate(),frames=STBVorbis.stb_vorbis_stream_length_in_samples(handle);
            AudioFormat format=pcmFormat(rate,channels);if(frames<=0||(long)frames*1000>rate*(long)MAX_MS||(long)frames*channels*2>MAX_PCM)throw new IOException("Effect must be at most two seconds");
            pcm=MemoryUtil.memAllocShort(frames*channels);int decoded=STBVorbis.stb_vorbis_get_samples_short_interleaved(handle,channels,pcm);if(decoded<=0)throw new IOException("Empty audio");
            byte[] data=new byte[decoded*channels*2];for(int i=0;i<decoded*channels;i++){short value=pcm.get(i);data[i*2]=(byte)value;data[i*2+1]=(byte)(value>>>8);}return new Pcm(format,data);
        }finally{if(pcm!=null)MemoryUtil.memFree(pcm);if(handle!=0)STBVorbis.stb_vorbis_close(handle);info.free();MemoryUtil.memFree(err);MemoryUtil.memFree(packed);}
    }
}
