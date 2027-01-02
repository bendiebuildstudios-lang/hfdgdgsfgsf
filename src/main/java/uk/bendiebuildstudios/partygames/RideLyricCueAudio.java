package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.io.IOException;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.sound.sampled.*;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryUtil;

/** Seeks only a supplied local resource-pack Ogg. Decodes a short PCM excerpt in memory
 * via Minecraft's existing LWJGL Vorbis library; never alters or writes the song. */
final class RideLyricCueAudio {
    static final long MAX_EXCERPT_MS=12000,MAX_PREVIEW_MS=20000;
    private static final int MAX_OGG_BYTES=40*1024*1024;
    private static Clip playing;
    private static Object world;
    private static boolean loading;
    private static long generation,playingFrom;
    /** Local clip playhead for the editor's raw timed preview, not the game clock. */
    static synchronized long positionMs(){return playing==null?-1:playingFrom+playing.getMicrosecondPosition()/1000;}
    static synchronized boolean busy(){return loading||playing!=null;}
    private RideLyricCueAudio(){}
    static synchronized void stop(){
        generation++;world=null;playingFrom=0;Clip old=playing;playing=null;
        if(old!=null)try{old.stop();old.close();}catch(RuntimeException ignored){}
    }
    static synchronized void tick(Minecraft mc){
        if(world!=null&&(mc.level!=world||mc.player==null||PartyGameLeave.anyGame()))stop();
    }
    static synchronized boolean listen(String event,long start,long end,Consumer<String> report){return listen(event,start,end,-3f,false,report);}
    static synchronized boolean listenPreview(String event,long start,long end,Consumer<String> report){return listen(event,start,end,-20f,true,report);}
    private static synchronized boolean listen(String event,long start,long end,float gainDb,boolean previewLoop,Consumer<String> report){
        if(loading){report.accept("Wait for the current cue to finish loading.");return false;}
        if(event==null||event.isBlank()||start<0||end<=start||end-start>(previewLoop?MAX_PREVIEW_MS:MAX_EXCERPT_MS)){report.accept("Invalid cue excerpt.");return false;}
        stop();var mc=Minecraft.getInstance();world=mc.level;loading=true;long token=++generation;
        CompletableFuture.supplyAsync(()->{
            try{return decode(event,start,end,gainDb,previewLoop);}catch(Exception|LinkageError e){throw new java.util.concurrent.CompletionException(e);}
        }).whenComplete((clip,error)->mc.execute(()->{
            synchronized(RideLyricCueAudio.class){
                loading=false;if(token!=generation||mc.level!=world||mc.player==null){if(clip!=null)clip.close();return;}
                if(error!=null){world=null;Throwable problem=error.getCause()!=null?error.getCause():error;report.accept("Cue playback unavailable: "+problem.getMessage()+". Use /ride lyrics preview for the full song.");return;}
                playing=clip;playingFrom=start;
                clip.addLineListener(e->{if(e.getType()==LineEvent.Type.STOP)synchronized(RideLyricCueAudio.class){if(playing==clip){playing=null;world=null;playingFrom=0;clip.close();}}});
                try{if(previewLoop)clip.loop(Clip.LOOP_CONTINUOUSLY);else clip.start();report.accept("Listening: "+RideLyricDraft.time(start)+" – "+RideLyricDraft.time(end)+".");}
                catch(RuntimeException ex){stop();report.accept("Your audio device could not play the excerpt. Use /ride lyrics preview.");}
            }
        }));
        report.accept("Preparing exact local cue audio…");return true;
    }
    private static byte[] suppliedOgg(String event)throws IOException{
        if(RideLocalAudio.local(event))return RideLocalAudio.read(event);
        var manager=Minecraft.getInstance().getResourceManager();
        var definition=manager.getResource(Identifier.fromNamespaceAndPath("partygames","sounds.json")).orElseThrow(()->new IOException("No local sound definitions"));
        JsonObject sounds;
        try(var in=definition.open()){
            byte[] bytes=in.readNBytes(4*1024*1024+1);if(bytes.length>4*1024*1024)throw new IOException("Sound definitions too large");
            sounds=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
        }
        if(!sounds.has(event))throw new IOException("Selected sound event has no local Ogg mapping");
        var entries=sounds.getAsJsonObject(event).getAsJsonArray("sounds");
        if(entries==null||entries.size()!=1)throw new IOException("Sound event does not have one unambiguous source");
        var entry=entries.get(0);String name;
        if(entry.isJsonPrimitive())name=entry.getAsString();
        else{var obj=entry.getAsJsonObject();if(obj.has("type")&&obj.get("type").getAsString().equals("event"))throw new IOException("Sound event points to another event");name=obj.get("name").getAsString();}
        String namespace="partygames",path=name;int colon=name.indexOf(':');if(colon>=0){namespace=name.substring(0,colon);path=name.substring(colon+1);}
        if(!namespace.matches("[a-z0-9_.-]+")||!path.matches("[a-z0-9_./-]+")||path.contains(".."))throw new IOException("Invalid local audio path");
        var resource=manager.getResource(Identifier.fromNamespaceAndPath(namespace,"sounds/"+path+(path.endsWith(".ogg")?"":".ogg"))).orElseThrow(()->new IOException("Local audio resource not found"));
        try(var in=resource.open()){byte[] bytes=in.readNBytes(MAX_OGG_BYTES+1);if(bytes.length==0||bytes.length>MAX_OGG_BYTES)throw new IOException("Local Ogg is empty or too large for cue seeking");return bytes;}
    }
    private static Clip decode(String event,long from,long to,float gainDb,boolean previewLoop)throws Exception{
        byte[] packed=suppliedOgg(event);ByteBuffer compressed=MemoryUtil.memAlloc(packed.length);IntBuffer error=MemoryUtil.memAllocInt(1);
        STBVorbisInfo info=STBVorbisInfo.malloc();long decoder=0;ShortBuffer pcm=null;
        try{
            compressed.put(packed).flip();
            decoder=STBVorbis.stb_vorbis_open_memory(compressed,error,null);
            if(decoder==0)throw new IOException("Cannot decode the supplied Ogg (Vorbis error "+error.get(0)+")");
            STBVorbis.stb_vorbis_get_info(decoder,info);int channels=info.channels(),rate=info.sample_rate();
            if(channels<1||channels>2||rate<8000||rate>192000)throw new IOException("Unsupported local audio format");
            int total=STBVorbis.stb_vorbis_stream_length_in_samples(decoder);
            int first=(int)Math.min(Integer.MAX_VALUE,from*rate/1000),last=(int)Math.min((long)total,(to*rate+999)/1000);
            if(first>=last||!STBVorbis.stb_vorbis_seek(decoder,first))throw new IOException("Cue is outside the supplied audio duration");
            pcm=MemoryUtil.memAllocShort((last-first)*channels);
            int frames=STBVorbis.stb_vorbis_get_samples_short_interleaved(decoder,channels,pcm);
            if(frames<=0)throw new IOException("No audio at this cue");
            byte[] bytes=new byte[frames*channels*2];double previewGain=previewLoop?Math.pow(10.0,gainDb/20.0):1.0;int fadeFrames=Math.max(1,rate/80);
            for(int i=0;i<frames*channels;i++){short sample=pcm.get(i);if(previewLoop){int frame=i/channels;double fade=Math.min(1,Math.min(frame,frames-1-frame)/(double)fadeFrames);sample=(short)Math.round(sample*previewGain*fade);}bytes[2*i]=(byte)sample;bytes[2*i+1]=(byte)(sample>>>8);}
            AudioFormat format=new AudioFormat(rate,16,channels,true,false);Clip clip=AudioSystem.getClip();
            try{clip.open(format,bytes,0,bytes.length);if(!previewLoop&&clip.isControlSupported(FloatControl.Type.MASTER_GAIN)){var gain=(FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);gain.setValue(Math.max(gain.getMinimum(),Math.min(gainDb,gain.getMaximum())));}return clip;}
            catch(Exception ex){clip.close();throw ex;}
        }finally{
            if(pcm!=null)MemoryUtil.memFree(pcm);if(decoder!=0)STBVorbis.stb_vorbis_close(decoder);
            info.free();MemoryUtil.memFree(error);MemoryUtil.memFree(compressed);
        }
    }
}
