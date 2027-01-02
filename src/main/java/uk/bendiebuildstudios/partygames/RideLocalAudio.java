package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.sound.sampled.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryUtil;

/** Plays explicitly supplied local Vorbis or its exact bundled fallback. No resource-pack reload, network or song reconstruction. */
final class RideLocalAudio {
    static final int MAX_BYTES=40*1024*1024;
    static final String PREFIX="local_ride/";
    private static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("partygames-ride");
    private static volatile long generation;
    private static SourceDataLine playing;
    private static boolean started,paused;
    private RideLocalAudio(){}
    static boolean local(String event){return event!=null&&event.startsWith(PREFIX);}
    static byte[] read(String event)throws IOException{
        if(!local(event))throw new IOException("Not a local ride recording");
        String id=event.substring(PREFIX.length());if(!id.matches("[a-z0-9_-]{1,40}"))throw new IOException("Invalid local recording id");
        Path p=DIR.resolve(id+".ogg");if(Files.isSymbolicLink(DIR))throw new IOException("Local ride folder must not be a symbolic link");
        if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))return RideBundledAssets.audio(id);
        if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>MAX_BYTES)throw new IOException("Local Ogg missing or too large");
        try(InputStream in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){byte[] data=in.readNBytes(MAX_BYTES+1);if(data.length==0||data.length>MAX_BYTES)throw new IOException("Local Ogg missing or too large");return data;}
    }
    private static final class Decoder implements AutoCloseable{
        ByteBuffer data;IntBuffer error;STBVorbisInfo info;long handle;int channels,rate,total;
        Decoder(byte[] bytes)throws IOException{
            if(bytes.length==0||bytes.length>MAX_BYTES)throw new IOException("Invalid Ogg size");
            try{
                data=MemoryUtil.memAlloc(bytes.length);data.put(bytes).flip();error=MemoryUtil.memAllocInt(1);info=STBVorbisInfo.malloc();
                handle=STBVorbis.stb_vorbis_open_memory(data,error,null);if(handle==0)throw new IOException("Audio must be Ogg/Vorbis");
                STBVorbis.stb_vorbis_get_info(handle,info);channels=info.channels();rate=info.sample_rate();total=STBVorbis.stb_vorbis_stream_length_in_samples(handle);
                if(channels<1||channels>2||rate<8000||rate>192000||total<rate||total>(long)rate*600)throw new IOException("Audio must be mono/stereo Vorbis between 1 second and 10 minutes");
            }catch(IOException|RuntimeException|LinkageError ex){close();throw ex;}
        }
        public void close(){if(handle!=0)STBVorbis.stb_vorbis_close(handle);if(info!=null)info.free();if(error!=null)MemoryUtil.memFree(error);if(data!=null)MemoryUtil.memFree(data);}
    }
    static long duration(byte[] bytes)throws IOException{
        try(Decoder d=new Decoder(bytes)){return Math.round(d.total*1000d/d.rate);}
        catch(RuntimeException|LinkageError ex){throw new IOException("Local Vorbis audio decoder unavailable",ex);}
    }
    static synchronized void stop(){generation++;SourceDataLine old=playing;playing=null;started=paused=false;RideLocalAudio.class.notifyAll();if(old!=null)try{old.stop();old.flush();old.close();}catch(RuntimeException ignored){}}
    /** Preserve the live PCM buffer and decoder. If setup is still pending, cancel the
     * generation; resume will seek against the shifted chart clock instead. */
    static synchronized boolean pause(){
        if(playing==null||!started){stop();return false;}
        try{paused=true;playing.stop();return true;}
        catch(RuntimeException ignored){stop();return false;}
    }
    static synchronized boolean resume(){
        if(playing==null||!started||!paused)return false;
        try{playing.start();paused=false;RideLocalAudio.class.notifyAll();return true;}
        catch(RuntimeException ignored){stop();return false;}
    }
    static void start(String event,long gameStartNano,Consumer<String> report){
        final long token; synchronized(RideLocalAudio.class){stop();token=++generation;}
        Minecraft mc=Minecraft.getInstance();
        CompletableFuture.runAsync(()->{
            SourceDataLine out=null;ShortBuffer pcm=null;
            try(Decoder d=new Decoder(RideLyricCueAudio.suppliedOgg(event))){
                AudioFormat format=new AudioFormat(d.rate,16,d.channels,true,false);
                out=AudioSystem.getSourceDataLine(format);out.open(format,Math.max(4096,d.rate*d.channels*2/20));
                if(out.isControlSupported(FloatControl.Type.MASTER_GAIN)){var gain=(FloatControl)out.getControl(FloatControl.Type.MASTER_GAIN);gain.setValue(Math.max(gain.getMinimum(),Math.min(-3f,gain.getMaximum())));}
                synchronized(RideLocalAudio.class){if(token!=generation)return;playing=out;}
                // Account for decoder/device setup in the existing ride clock, rather than shifting the chart.
                int first=(int)Math.min(d.total,Math.max(0,System.nanoTime()-gameStartNano)*d.rate/1_000_000_000L);
                if(first>=d.total||!STBVorbis.stb_vorbis_seek(d.handle,first))return;
                pcm=MemoryUtil.memAllocShort(2048*d.channels);byte[] buffer=new byte[4096*d.channels];
                synchronized(RideLocalAudio.class){if(token!=generation)return;out.start();started=true;}
                while(token==generation){pcm.clear();int frames=STBVorbis.stb_vorbis_get_samples_short_interleaved(d.handle,d.channels,pcm);if(frames<=0)break;
                    int samples=frames*d.channels;for(int i=0;i<samples;i++){short value=pcm.get(i);buffer[i*2]=(byte)value;buffer[i*2+1]=(byte)(value>>>8);}
                    // A stopped SourceDataLine may return a partial write. Preserve every
                    // unwritten sample instead of decoding past it during the pause.
                    int offset=0,length=samples*2;
                    while(offset<length&&token==generation){
                        synchronized(RideLocalAudio.class){while(token==generation&&paused)RideLocalAudio.class.wait();if(token!=generation)break;}
                        int written=out.write(buffer,offset,length-offset);
                        if(written>0)offset+=written;else Thread.sleep(5);
                    }
                }
                if(token==generation)out.drain();
            }catch(Exception|LinkageError ex){if(token==generation)mc.execute(()->{if(token==generation)report.accept("Imported audio could not play on this device. Chart still works silently.");});}
            finally{if(pcm!=null)MemoryUtil.memFree(pcm);synchronized(RideLocalAudio.class){if(playing==out){playing=null;started=paused=false;}}if(out!=null)try{out.close();}catch(RuntimeException ignored){}}
        });
    }
}
