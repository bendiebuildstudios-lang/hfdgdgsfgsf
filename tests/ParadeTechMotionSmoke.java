package uk.bendiebuildstudios.partygames;
public final class ParadeTechMotionSmoke {
    private static void require(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    public static void main(String[] args){
        int n=PartyParadeSkyText.pixels().size();
        require(n>100,"artwork preserved");
        for(double duration:new double[]{12,24,48,95,360}){
            int cycles=ParadeTechMotion.cycles(duration,1);
            require(cycles>=1&&cycles<=12,"bounded cycles");
            int peaks=0;boolean prev=false;
            for(int i=0;i<=36000;i++){
                double p=ParadeTechMotion.phase(i/36000d,duration,1);
                boolean now=ParadeTechMotion.press(p)>.95;
                if(now&&!prev)peaks++;prev=now;
                require(p>=0&&p<1,"phase bounds");
            }
            require(peaks==cycles,"one press per cycle");
        }
        require(ParadeTechMotion.press(0)==0&&ParadeTechMotion.press(.999)==0,"rest boundaries");
        require(ParadeTechMotion.approach(0)==0&&ParadeTechMotion.approach(.999)==0,"rest approach");
        for(int i=0;i<n;i++){
            require(ParadeTechMotion.light(i,n,0)==null&&ParadeTechMotion.light(i,n,.999)==null,"back in rack");
            var hold=ParadeTechMotion.light(i,n,.62);
            require(hold!=null&&hold.progress()==1&&hold.opacity()==1,"complete artwork holds");
            double previous=0;boolean returning=false;
            for(int f=0;f<=1000;f++){
                var point=ParadeTechMotion.light(i,n,f/1000d);
                double value=point==null?0:point.progress();
                require(Math.abs(value-previous)<.016,"continuous flight");
                if(point!=null&&point.returning())returning=true;
                if(returning)require(value<=previous+1e-9,"return never jumps outward");
                previous=value;
            }
        }
    }
}