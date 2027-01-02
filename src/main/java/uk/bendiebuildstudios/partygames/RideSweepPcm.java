package uk.bendiebuildstudios.partygames;
/** Original short strike-and-air sweep. Noise-only, no sampled or musical material. */
final class RideSweepPcm {
    static final int RATE=48000,FRAMES=8640;
    private RideSweepPcm(){}
    static byte[] make(){
        byte[] out=new byte[FRAMES*2];int seed=0x597ed9a3;double lp=0,slow=0,prev=0,phase=0;
        for(int i=0;i<FRAMES;i++){
            double t=i/(double)RATE;seed^=seed<<13;seed^=seed>>>17;seed^=seed<<5;double noise=((seed>>>1)/1073741824.0)-1;
            // Bright transient gives way to a broad descending rush, with no tonal melody.
            double cutoff=0.10+0.48*Math.exp(-t*18);lp+=cutoff*(noise-lp);slow+=0.035*(noise-slow);
            double airy=lp-slow*.85;double snap=(noise-prev)*Math.exp(-t*155)*.16;prev=noise;
            double attack=Math.min(1,t/.0025),tail=Math.exp(-t*25)*Math.max(0,1-t/.18);phase+=2*Math.PI*(170+260*Math.exp(-t*42))/RATE;
            double thump=Math.sin(phase)*Math.exp(-t*65)*.29;double sample=(airy*1.20+snap+thump)*attack*tail;
            int v=(int)Math.round(Math.tanh(sample*1.4)*29500);out[i*2]=(byte)v;out[i*2+1]=(byte)(v>>>8);
        }
        return out;
    }
}
