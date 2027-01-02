package uk.bendiebuildstudios.partygames;
/** Original percussive note-cut effect: close sharp click, short dry crash, then air. No recordings or music. */
final class RideSweepPcm {
    static final int RATE=48000,FRAMES=4800;
    private RideSweepPcm(){}
    static byte[] make(){
        byte[] out=new byte[FRAMES*2];int seed=0x597ed9a3;
        double high=0,mid=0,prev=0,phase=0;
        for(int i=0;i<FRAMES;i++){
            double t=i/(double)RATE;
            seed^=seed<<13;seed^=seed>>>17;seed^=seed<<5;double noise=((seed>>>1)/1073741824.0)-1;
            // Fast mechanical click (a short bipolar pulse, not a long pitched sound).
            double click=(Math.exp(-t*1000)-.48*Math.exp(-t*375))*.82;
            high+=.22*(noise-high);mid+=.075*(noise-mid);
            double crack=(noise-high)*Math.exp(-t*235)*.86;
            double body=(high-mid)*Math.exp(-t*75)*1.18;
            double shush=(noise-prev)*Math.exp(-t*65)*.23;prev=noise;
            phase+=2*Math.PI*(185+240*Math.exp(-t*125))/RATE;
            double thud=Math.sin(phase)*Math.exp(-t*130)*.21;
            double fade=Math.min(1,i/12d)*Math.max(0,Math.min(1,(.10-t)/.008));
            double sample=(click+crack+body+shush+thud)*fade;
            int v=(int)Math.round(Math.tanh(sample*1.6)*29500);
            out[i*2]=(byte)v;out[i*2+1]=(byte)(v>>>8);
        }
        return out;
    }
}
