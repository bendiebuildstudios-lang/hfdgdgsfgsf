package uk.bendiebuildstudios.partygames;

/** Distance-aware float mix. Music never has a second engine-side attenuation;
 * normalize overlapping nearby floats so the foreground cue dominates clearly. */
final class ParadeAudioMix {
    static final double RANGE=56,NEAR=10;
    record Mix(float background,float[] floats){
        float gain(int i){return i>=0&&i<floats.length?floats[i]:0;}
    }
    private ParadeAudioMix(){}
    private static double clamp(double n,double lo,double hi){return Math.max(lo,Math.min(hi,n));}
    static double proximity(double d){
        if(!Double.isFinite(d)||d>=RANGE)return 0;
        double f=clamp((d-NEAR)/(RANGE-NEAR),0,1);
        return 1-f*f*(3-2*f);
    }
    static Mix mix(double[] distances,int pirateIndex,boolean voice){
        float[] result=new float[distances.length];double nearest=Double.POSITIVE_INFINITY;int dominant=-1;
        for(int i=0;i<distances.length;i++)if(Double.isFinite(distances[i])&&distances[i]>=0&&distances[i]<nearest){nearest=distances[i];dominant=i;}
        double presence=proximity(nearest);
        if(presence<=0)return new Mix(voice?.08f:.32f,result);
        // Closest float normally carries the melody. At the midpoint between
        // floats the two seamlessly share its budget; distant ones stay quiet.
        double[] weight=new double[distances.length];double total=0;
        for(int i=0;i<distances.length;i++){
            if(!Double.isFinite(distances[i])||distances[i]<0)continue;
            double p=proximity(distances[i]);if(p<=0)continue;
            double w=p*Math.exp(-(distances[i]-nearest)/6.0);
            if(i==pirateIndex)w*=1.12;
            weight[i]=w;total+=w;
        }
        // Pirates is fractionally stronger, both remain below unity. Backing
        // duck and normalized gains keep the linear music sum <= 1.0.
        double pirates=dominant==pirateIndex?1:0,budget=(.92+.035*pirates)*presence;
        double backing=(.32*(1-presence))+(.075-.035*pirates)*presence;
        if(voice){budget*=.44;backing*=.38;}
        if(total>0)for(int i=0;i<result.length;i++)result[i]=(float)(budget*weight[i]/total);
        return new Mix((float)backing,result);
    }
}
