package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bounded, immutable visual timing for locally supplied stage-show references. */
final class StageShowFrames {
    static final int MAX_DURATION_MS=1_800_000,MAX_CUES=18_000,MAX_CELLS=1024,MAX_ACTORS=24,MAX_BYTES=48*1024*1024;
    record Panel(int w,int h,byte[] rgb){
        int pixel(int u,int v){int i=(v*w+u)*3;return ((rgb[i]&255)<<16)|((rgb[i+1]&255)<<8)|(rgb[i+2]&255);}
        int sample(int u,int v,int cols,int rows){
            int x=Math.min(w-1,(int)((u+.5)*w/cols)),y=Math.min(h-1,(int)((v+.5)*h/rows));return pixel(x,y);
        }
    }
    record Actor(String id,String role,double x,double y,double z,double yaw,int color,int headColor,boolean armsUp,double height){}
    record Cue(long t,List<Actor> actors,Panel backdrop,Panel upper){}
    record Data(long durationMs,String audio,List<Cue> cues,byte[] speech){
        Data(long durationMs,String audio,List<Cue> cues){this(durationMs,audio,cues,new byte[0]);}
        float speechAt(long elapsed){if(elapsed<0||speech.length==0)return 0;double pos=elapsed/50d;int i=Math.min(speech.length-1,(int)pos),j=Math.min(speech.length-1,i+1);float a=(speech[i]&255)/255f,b=(speech[j]&255)/255f;return (float)(a+(b-a)*(pos-Math.floor(pos)));}
        int index(long elapsed){
            int lo=0,hi=cues.size()-1;while(lo<hi){int m=(lo+hi+1)>>>1;if(cues.get(m).t()<=elapsed)lo=m;else hi=m-1;}return lo;
        }
        Pair pair(long elapsed){
            int i=index(elapsed);Cue a=cues.get(i),b=cues.get(Math.min(i+1,cues.size()-1));double f=a==b?0:clamp((elapsed-a.t())/(double)(b.t()-a.t()));return new Pair(a,b,f);
        }
    }
    record Pair(Cue a,Cue b,double fraction){}
    private StageShowFrames(){}
    static Data read(InputStream in)throws IOException{
        byte[] bytes=in.readNBytes(MAX_BYTES+1);if(bytes.length>MAX_BYTES)throw new IOException("Stage reference exceeds size limit");
        try{return parse(JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject());}
        catch(RuntimeException e){throw new IOException("Invalid stage show reference",e);}
    }
    static Data parse(JsonObject root){
        long duration=integer(root,"durationMs",1,MAX_DURATION_MS);
        String audio=string(root,"audio");if(!audio.matches("events/stage_[a-z0-9_-]{1,48}"))throw new IllegalArgumentException("Invalid local audio identifier");
        JsonArray list=root.getAsJsonArray("cues");if(list==null||list.size()<1||list.size()>MAX_CUES)throw new IllegalArgumentException("Invalid cue count");
        List<Cue> cues=new ArrayList<>(list.size());List<Actor> actors=List.of();Panel back=null,upper=null;long last=-1,pixels=0;
        for(JsonElement element:list){
            JsonObject cue=element.getAsJsonObject();long t=integer(cue,"t",0,duration);
            if(t<=last||(last==-1&&t!=0))throw new IllegalArgumentException("Cues must start at zero and increase strictly");last=t;
            if(cue.has("actors")){
                JsonArray entries=cue.getAsJsonArray("actors");if(entries.size()>MAX_ACTORS)throw new IllegalArgumentException("Too many actors");Set<String> ids=new HashSet<>();var next=new ArrayList<Actor>(entries.size());
                for(var e:entries){JsonObject a=e.getAsJsonObject();String role=string(a,"role"),id=a.has("id")?string(a,"id"):role;if(!id.matches("[A-Za-z0-9_-]{1,40}")||!role.matches("[A-Za-z0-9_-]{1,40}")||!ids.add(id))throw new IllegalArgumentException("Invalid/duplicate actor id");
                    next.add(new Actor(id,role,number(a,"x",0,1,0.5),number(a,"y",0,1,0),number(a,"z",0,1,0.5),number(a,"yaw",-360,360,0),color(a,"color",roleColor(role)),color(a,"headColor",0xd8b18c),a.has("armsUp")&&a.get("armsUp").getAsBoolean(),number(a,"height",.6,4,1.9)));
                }
                actors=List.copyOf(next);
            }
            if(cue.has("backdrop")){back=panel(cue.get("backdrop"));if(back!=null)pixels+=back.rgb().length;}
            if(cue.has("upper")){upper=panel(cue.get("upper"));if(upper!=null)pixels+=upper.rgb().length;}
            if(pixels>32L*1024*1024)throw new IllegalArgumentException("Projection reference too large");
            cues.add(new Cue(t,actors,back,upper));
        }
        byte[] speech=new byte[0];if(root.has("speech50ms")){String encoded=root.get("speech50ms").getAsString();if(encoded.length()>48008)throw new IllegalArgumentException("Speech envelope too large");speech=Base64.getDecoder().decode(encoded);if(speech.length<1||speech.length>36001||Math.abs(speech.length-duration/50d)>2)throw new IllegalArgumentException("Speech envelope duration mismatch");}
        return new Data(duration,audio,List.copyOf(cues),speech);
    }
    private static Panel panel(JsonElement value){
        if(value==null||value.isJsonNull())return null;
        JsonObject j=value.getAsJsonObject();int w=(int)integer(j,"w",1,64),h=(int)integer(j,"h",1,64);if(w*h>MAX_CELLS)throw new IllegalArgumentException("Too many projection cells");
        String encoded=string(j,"rgb");if(encoded.length()>4*((3*w*h+2)/3)+4)throw new IllegalArgumentException("Invalid panel encoding");
        byte[] rgb=Base64.getDecoder().decode(encoded);if(rgb.length!=w*h*3)throw new IllegalArgumentException("Invalid panel cell count");return new Panel(w,h,rgb);
    }
    static int blend(int a,int b,double f){f=clamp(f);int r=(int)Math.round((a>>16&255)*(1-f)+(b>>16&255)*f),g=(int)Math.round((a>>8&255)*(1-f)+(b>>8&255)*f),v=(int)Math.round((a&255)*(1-f)+(b&255)*f);return (r<<16)|(g<<8)|v;}
    static int panelCell(Panel a,Panel b,int u,int v,int cols,int rows,double f){return blend(a==null?0:a.sample(u,v,cols,rows),b==null?0:b.sample(u,v,cols,rows),f);}
    static Actor actorAt(Actor a,List<Actor> next,double f){
        Actor b=null;for(Actor value:next)if(value.id().equals(a.id())){b=value;break;}if(b==null)return a;
        double yaw=(((b.yaw()-a.yaw())%360+540)%360)-180;
        return new Actor(a.id(),a.role(),a.x()+(b.x()-a.x())*f,a.y()+(b.y()-a.y())*f,a.z()+(b.z()-a.z())*f,a.yaw()+yaw*f,blend(a.color(),b.color(),f),blend(a.headColor(),b.headColor(),f),f<.5?a.armsUp():b.armsUp(),a.height()+(b.height()-a.height())*f);
    }
    static String nextVariant(List<String> completeVariants,String last,java.util.function.IntUnaryOperator select){
        if(completeVariants==null||completeVariants.size()<2||new HashSet<>(completeVariants).size()!=completeVariants.size())throw new IllegalArgumentException("Need distinct complete variants");
        List<String> eligible=completeVariants.stream().filter(v->!v.equals(last)).toList();int i=select.applyAsInt(eligible.size());
        if(i<0||i>=eligible.size())throw new IllegalArgumentException("Invalid random selection");return eligible.get(i);
    }
    static long reconcileStart(long localStart,long now,long elapsed,long duration,boolean fresh){
        if(elapsed < -9000 || elapsed>duration+5000)throw new IllegalArgumentException("Invalid show elapsed");long desired=now-elapsed;
        if(fresh)return desired;long delta=desired-localStart;if(Math.abs(delta)>1800)return desired;return localStart+Math.max(-120,Math.min(120,delta));
    }
    private static String string(JsonObject j,String key){return j.get(key).getAsString();}
    private static long integer(JsonObject j,String key,long min,long max){double d=j.get(key).getAsDouble();if(!Double.isFinite(d)||d!=Math.rint(d)||d<min||d>max)throw new IllegalArgumentException("Invalid "+key);return (long)d;}
    private static double number(JsonObject j,String k,double min,double max,double fallback){if(!j.has(k))return fallback;double d=j.get(k).getAsDouble();if(!Double.isFinite(d)||d<min||d>max)throw new IllegalArgumentException("Invalid "+k);return d;}
    private static int color(JsonObject j,String key,int fallback){
        if(!j.has(key))return fallback;JsonPrimitive p=j.getAsJsonPrimitive(key);if(p.isString()){String s=p.getAsString();if(!s.matches("#?[A-Fa-f0-9]{6}"))throw new IllegalArgumentException("Invalid color");return Integer.parseInt(s.replace("#",""),16);}
        return (int)integer(j,key,0,0xffffff);
    }
    private static int roleColor(String role){
        return switch(role.toLowerCase(Locale.ROOT)){
            case "cruella"->0x24202a;case "hook","captain_hook"->0xab1836;case "maleficent"->0x3e225c;case "mirror"->0x31b7b3;case "queen","evil_queen"->0x762b93;case "ursula"->0x69337b;default->{int[] colors={0xa43f76,0x5c2e9b,0x2e796d,0x5b507c,0xb37f29,0x783542};yield colors[Math.floorMod(role.hashCode(),colors.length)];}
        };
    }
    static double clamp(double d){return Math.max(0,Math.min(1,d));}
}
