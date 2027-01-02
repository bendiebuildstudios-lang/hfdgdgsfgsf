package uk.bendiebuildstudios.partygames;
/** Normalize a short local PCM16 hit effect, not song audio. Bounded gain and headroom. */
final class RideHitGain {
    static void apply(byte[] pcm,int percent){
        int peak=0;for(int i=0;i+1<pcm.length;i+=2){int s=(short)((pcm[i]&255)|(pcm[i+1]<<8));peak=Math.max(peak,Math.abs(s));}
        if(peak==0)return;
        double gain=Math.min(8.0,29_000.0/peak)*Math.max(0,Math.min(100,percent))/100.0;
        for(int i=0;i+1<pcm.length;i+=2){int s=(short)((pcm[i]&255)|(pcm[i+1]<<8));int out=(int)Math.round(s*gain);out=Math.max(-32768,Math.min(32767,out));pcm[i]=(byte)out;pcm[i+1]=(byte)(out>>8);}
    }
}