package uk.bendiebuildstudios.partygames;

/** Material-following optical flow for rendered scenery, never world/camera/chart motion. */
final class RideSurfaceFlow {
    private RideSurfaceFlow(){}
    static final double STEP=4.05; // exactly three existing sleeper intervals
    static final int MAX_FLOOR=108,MAX_WALL=48;
    static boolean excluded(RideScenery theme){String n=theme.name();return n.equals("MEGAPARTY")||n.equals("ROOMS")||n.equals("ROOM_RUSH")||n.equals("ROOMRUSH")||n.equals("DISNEY_PIRATES");}
    private static boolean organic(RideScenery theme){return switch(theme.name()){case "WORLD","HILLS","JUNGLE","WINTER","CANDYLAND","VOLCANO","UNDERWATER","UFO","DISNEY_STITCH","DISNEY_UP"->true;default->false;};}
    static boolean fluid(RideScenery theme,int c){
        if((c>>>24)!=255)return true;
        int r=c>>>16&255,g=c>>>8&255,b=c&255;
        String n=theme.name();
        if(n.equals("VOLCANO")||n.equals("NETHER"))return r>110&&r>g*1.25&&b<g+35;
        if(n.equals("DISNEY_STITCH")||n.equals("UNDERWATER"))return g>r*1.25&&b>r*1.25&&b>=g*.80;
        return false;
    }
    private static int tone(int color,double amount,boolean lighter){
        int r=color>>>16&255,g=color>>>8&255,b=color&255;
        int goal=lighter?255:0;
        return 0xff000000|((int)(r+(goal-r)*amount)<<16)|((int)(g+(goal-g)*amount)<<8)|(int)(b+(goal-b)*amount);
    }
    private static int seamColor(int c,boolean light){return (c&0xffffff)==0?0xff0c0d11:tone(c,light?.12:.24,light);}
    static double phase(double distance){return Math.max(0,distance)%STEP;}
    static double first(double z,double distance){double p=phase(distance);return Math.floor((z+p)/STEP)*STEP-p;}
    static boolean floorEligible(float y,float w,float h,float d){
        return y<=-.55f&&w>=1.65f&&h>0&&h<=.42f&&d>=8f;
    }
    static boolean wallEligible(float x,float y,float w,float h,float d){
        float inner=x<0?-(x+w):x;
        return inner>=2.15f&&inner<=12f&&y<1.0f&&w>0&&w<=.42f&&h>=2f&&h<=18f&&d>=9f;
    }
    static RideScenery3D.Boxes decorate3D(RideScenery theme,RideScenery3D.Boxes target,double distance){
        if(excluded(theme))return target;
        return new RideScenery3D.Boxes(){
            private int floorCount,wallCount;
            private void ground(float x,float y,float z,float w,float h,float d,int c){
                if(!floorEligible(y,w,h,d)||fluid(theme,c)||floorCount>=MAX_FLOOR)return;
                boolean natural=organic(theme);
                int idx=0;float surface=y+h+.003f;
                for(double q=first(z,distance);q<z+d&&floorCount<MAX_FLOOR;q+=STEP,idx++){
                    float lo=(float)Math.max(z,q),hi=(float)Math.min(z+d,q+(natural?.20:.085));
                    if(hi<=lo)continue;
                    if(natural){
                        // Stagger two rough, muted surface patches, not paved strips through grass or snow.
                        float span=Math.min(w*.42f,3.10f),left=x+(float)(Math.floorMod(Math.round((q+Math.max(0,distance))/STEP),3)*Math.max(0,w-span)/2);
                        target.add(left,surface,lo,span,.003f,hi-lo,seamColor(c,false));floorCount++;
                        if(floorCount<MAX_FLOOR&&w>5){float span2=Math.min(w*.23f,1.6f),right=x+w-span2-(left-x)*.16f;
                            target.add(right,surface,lo,span2,.003f,hi-lo,seamColor(c,true));floorCount++;}
                    }else{
                        target.add(x,surface,lo,w,.003f,hi-lo,seamColor(c,false));floorCount++;
                        float h0=hi,h1=(float)Math.min(z+d,hi+.04);if(h1>h0&&floorCount<MAX_FLOOR){target.add(x,surface,h0,w,.003f,h1-h0,seamColor(c,true));floorCount++;}
                    }
                }
            }
            private void wall(float x,float y,float z,float w,float h,float d,int c){
                if(!wallEligible(x,y,w,h,d)||fluid(theme,c)||wallCount>=MAX_WALL)return;
                float inner=x<0?x+w+.003f:x-.006f;
                for(double q=first(z,distance);q<z+d&&wallCount<MAX_WALL;q+=STEP){
                    float lo=(float)Math.max(z,q),hi=(float)Math.min(z+d,q+.085);
                    if(hi<=lo)continue;
                    target.add(inner,y+.05f,lo,.003f,Math.min(h-.10f,6.5f),hi-lo,seamColor(c,false));wallCount++;
                    float end=(float)Math.min(z+d,hi+.04);if(end>hi&&wallCount<MAX_WALL){target.add(inner,y+.05f,hi,.003f,Math.min(h-.10f,6.5f),end-hi,seamColor(c,true));wallCount++;}
                }
            }
            public void floor(float x,float y,float z,float w,float h,float d,int c){target.floor(x,y,z,w,h,d,c);ground(x,y,z,w,h,d,c);}
            public void add(float x,float y,float z,float w,float h,float d,int c){target.add(x,y,z,w,h,d,c);wall(x,y,z,w,h,d,c);}
        };
    }
    /** Inject immediately after the actual full ground rectangle, before scene props. */
    static RideScenery.Paint decorate2D(RideScenery theme,RideScenery.Paint target,int w,int h,double distance){
        if(excluded(theme)||w<12||h<12)return target;
        return new RideScenery.Paint(){
            private boolean painted;
            public void rect(int x,int y,int bw,int bh,int c){
                target.rect(x,y,bw,bh,c);
                int horizon=h*35/100;
                if(!painted&&x==0&&y==horizon&&bw==w&&bh==h-horizon){painted=true;if(!fluid(theme,c))ground2D(target,theme,w,h,distance,c);}
            }
        };
    }
    static void ground2D(RideScenery.Paint p,RideScenery theme,int w,int h,double distance,int c){
        int cx=w/2,hy=h*35/100,nearY=h*78/100;double max=Math.min(w*.45,h*.69);
        boolean organic=organic(theme);
        final double travel=18*RideTrackGeometry.SLEEPER_SPACING;
        for(double z=first(-7,distance);z<travel;z+=STEP){
            double a=Math.max(0,1-z/travel),k=a*a;int y=hy+(int)((nearY-hy)*k);
            if(y<hy||y>=h)continue;int rh=Math.max(1,(int)(.9+2*k)),end=Math.min(h,y+rh);
            int edge=Math.max(1,(int)Math.ceil(max*(.055+1.02*k))+3),width=Math.min(w/3,Math.max(1,(int)(max*(organic?.18:.40)*k)));
            for(int side:new int[]{-1,1}){
                int left=side<0?Math.max(0,cx-edge-width):Math.min(w,cx+edge);
                int right=side<0?Math.max(0,cx-edge):Math.min(w,left+width);
                if(right>left&&end>y)p.rect(left,y,right-left,end-y,seamColor(c,false));
                // Asymmetrical little highlights move at precisely the same world phase.
                if(right-left>4&&end<h&&((Math.round((z+Math.max(0,distance))/STEP)+(side>0?1:0))&1)==0)
                    p.rect(left+(right-left)/3,end,Math.max(1,(right-left)/3),1,seamColor(c,true));
                if(theme.name().equals("IMMERSIVE")){int wallX=cx+side*(int)(w*(.18+.42*k));int top=Math.max(0,hy-(int)(h*.42*k));if(wallX>=0&&wallX<w&&hy>top)p.rect(wallX,top,Math.max(1,Math.min(w-wallX,(int)(1+2*k))),hy-top,0xff0c0d11);}
            }
        }
    }
}
