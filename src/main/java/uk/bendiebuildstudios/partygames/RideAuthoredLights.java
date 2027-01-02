package uk.bendiebuildstudios.partygames;

/**
 * Local source-timed practical lights at eye height, outside the note lanes.
 * Geometry only. No screen-wide flashes, real blocks, packets or actual lights.
 * Taller, low-mounted practical columns make intro cues readable through the
 * normal forward field of view without obscuring the central hit lanes.
 */
final class RideAuthoredLights{
    private RideAuthoredLights(){}
    static final int MAX_2D_RECTS=160, MAX_3D_BOXES=150;
    private static int color(int rgb,double intensity,int maxAlpha,double white){
        double p=Math.max(0,Math.min(1,intensity));int a=Math.max(0,Math.min(maxAlpha,(int)Math.round(p*maxAlpha)));
        int r=(int)(((rgb>>16)&255)*(1-white)+255*white),g=(int)(((rgb>>8)&255)*(1-white)+255*white),b=(int)((rgb&255)*(1-white)+255*white);
        return a<<24|r<<16|g<<8|b;
    }
    /** An authored timeline always wins. Without it, use the existing chart beat pulses, not invented source events. */
    private static RhythmRideEffects.LightState visibleGroup(RhythmRideEffects.Timeline timeline,int group,long ms){
        if(timeline.authored())return timeline.group(group,ms);
        double pulse=timeline.pulse(ms);if(pulse<.025||group==0||group==4)return new RhythmRideEffects.LightState(0,0x7db8f0);
        int[] colors={0x39cfff,0xff46b0,0xa86aff,0xffcc65,0x51f4bc};
        int color=colors[Math.floorMod((int)(ms/1500)+group,colors.length)];
        return new RhythmRideEffects.LightState(pulse*(group==1?1:.72),color);
    }
    private static boolean sideAllowed(int group,int side){return group!=2&&group!=3||group==2&&side<0||group==3&&side>0;}
    private static void rect(RideScenery.Paint p,int x,int y,int w,int h,int c,int width,int height){
        int ax=Math.max(0,x),ay=Math.max(0,y),bx=Math.min(width,x+w),by=Math.min(height,y+h);
        if(bx>ax&&by>ay&&(c>>>24)>0)p.rect(ax,ay,bx-ax,by-ay,c);
    }
    static void draw2D(RideScenery.Paint paint,int width,int height,long ms,RhythmRideEffects.Timeline timeline){
        if(timeline==null||timeline.size()==0||ms<0||width<20||height<20)return;
        int drawn=0;
        for(int group=0;group<5;group++){
            var state=visibleGroup(timeline,group,ms);double intensity=state.intensity();
            if(intensity<.025)continue;int rgb=state.rgb();
            for(int side:new int[]{-1,1}){
                if(!sideAllowed(group,side))continue;
                // All authored groups are placed on the lower-middle sides, not near the ceiling.
                // The source ring group has the most prominent strips near normal eye level.
                for(int k=0;k<2;k++){
                    int center=width/2+side*(int)(width*(.315+.065*k+.013*(group%2)));
                    int pw=Math.max(3,width/13),ph=Math.max(8,height*30/100);
                    int y=(int)(height*(.565+.10*k+.015*(group%3)))-ph/2;
                    int x=center-pw/2;
                    if(drawn++<MAX_2D_RECTS)rect(paint,x-pw/5,y-ph/5,pw+pw*2/5,ph+ph*2/5,color(rgb,intensity,70,0),width,height);
                    if(drawn++<MAX_2D_RECTS)rect(paint,x,y,pw,ph,color(rgb,intensity,152,.02),width,height);
                    if(drawn++<MAX_2D_RECTS)rect(paint,x+pw/2-Math.max(1,pw/12),y+ph/12,Math.max(2,pw/6),Math.max(2,ph-ph/6),color(rgb,intensity,238,.28),width,height);
                    if(drawn++<MAX_2D_RECTS)rect(paint,x+pw/6,y+ph/8,Math.max(2,pw/5),Math.max(2,ph-ph/4),color(rgb,intensity,135,.14),width,height);
                    // Short, segmented diagonal ray stays within the outer third of the screen.
                    for(int i=0;i<4;i++){
                        double f=(i+1)/5d;
                        int bx=center-side*(int)(width*.055*f),by=y+ph/3+(int)(height*.10*f);
                        int bw=Math.max(2,(int)(width*.014*(1-f*.5))),bh=Math.max(2,height/36);
                        if(drawn++<MAX_2D_RECTS)rect(paint,bx-bw/2,by,bw,bh,color(rgb,intensity*(1-f*.35),175,.10),width,height);
                    }
                }
            }
        }
    }
    static void draw3D(RideScenery3D.Boxes p,long ms,RhythmRideEffects.Timeline timeline){
        if(timeline==null||timeline.size()==0||ms<0)return;
        int drawn=0;
        for(int group=0;group<5;group++){
            var state=visibleGroup(timeline,group,ms);double intensity=state.intensity();
            if(intensity<.025)continue;int rgb=state.rgb();
            for(int side:new int[]{-1,1}){
                if(!sideAllowed(group,side))continue;
                for(int k=0;k<(group==1?3:2);k++){
                    // The local arena origin is riding eye height. Visible practical emitters run
                    // from the lower side up through eye height to y≈+2.1, x=±2.1..3.4, z=4..22.
                    float z=4.5f+k*7.0f+(group==1?0:group*.9f);
                    float x=side*(2.35f+(group%2)*.28f+k*.10f);
                    float y=-.58f+(group%3)*.29f;
                    if(drawn++<MAX_3D_BOXES)p.add(x-.39f,y-.30f,z-.01f,.78f,2.34f,.055f,color(rgb,intensity,76,0));
                    if(drawn++<MAX_3D_BOXES)p.add(x-.29f,y-.20f,z-.07f,.58f,1.98f,.065f,color(rgb,intensity,180,.04));
                    if(drawn++<MAX_3D_BOXES)p.add(x-.07f,y-.14f,z-.10f,.14f,1.72f,.065f,color(rgb,intensity,245,.30));
                    float wallX=x+side*.52f;
                    if(drawn++<MAX_3D_BOXES)p.add(wallX-.10f,y-.42f,z-.65f,.20f,2.50f,1.3f,color(rgb,intensity,104,.02));
                    // Low beam beads aimed down the outer rail, bounded and offset from note x.
                    for(int q=0;q<4;q++){
                        float f=(q+1)/5f,bx=x-side*.30f*f,by=y+.20f+.83f*f,bz=z-.65f*f;
                        if(drawn++<MAX_3D_BOXES)p.add(bx-.07f,by-.13f,bz-.12f,.14f,.26f,.24f,color(rgb,intensity*(1-f*.32),190,.12));
                    }
                }
            }
        }
    }
}