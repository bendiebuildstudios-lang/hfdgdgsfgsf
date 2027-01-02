package uk.bendiebuildstudios.partygames;
import java.util.ArrayList;
import java.util.List;
/** Narrow source correction verified against the supplied 583-second premiere footage.
 * Marked colors already represent displayed LED chromaticity and must not be saturated twice. */
final class TowerVerifiedCueCorrections {
    private TowerVerifiedCueCorrections(){}
    private static final int DISPLAY_CORRECTED=0x01000000;
    static int color(long ms,int x,int y,int color){
        if(ms<318600||ms>321800||x< -1900||x> -950||y<260||y>1200)return color;
        int r=color>>>16&255,g=color>>>8&255,b=color&255;
        if(b<100||b<Math.max(r,g)-10)return color;
        int top=(int)Math.round(Math.min(222,Math.max(80,b*1.08)));
        int rr=(int)Math.round(top*Math.min(.77,r/(double)b));
        int gg=(int)Math.round(top*Math.min(.72,g/(double)b));
        return DISPLAY_CORRECTED|(rr<<16)|(gg<<8)|top;
    }
    static int displayColor(int color){return (color&DISPLAY_CORRECTED)!=0?color&0xffffff:TowerDroneColor.solid(color);}
    static NightShowFireworks.Loaded apply(NightShowFireworks.Loaded loaded){
        var d=loaded.drones();var frames=new ArrayList<NightShowFrames.Frame>(d.frames());
        for(int frame=0;frame<frames.size();frame++){
            long ms=(long)frame*d.period();if(ms<318600||ms>321800)continue;
            var src=frames.get(frame);int[] rgb=src.color().clone();boolean changed=false;
            for(int i=0;i<rgb.length;i++){int corrected=color(ms,src.x()[i],src.y()[i],rgb[i]);changed|=corrected!=rgb[i];rgb[i]=corrected;}
            if(changed)frames.set(frame,new NightShowFrames.Frame(src.x(),src.y(),rgb,src.projection(),src.effect(),src.confidence()));
        }
        return new NightShowFireworks.Loaded(loaded.raw(),new NightShowFrames.Data(d.period(),d.width(),d.height(),List.copyOf(frames)),loaded.track());
    }
}
