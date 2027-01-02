package uk.bendiebuildstudios.partygames;

/** Deterministic local decorative routes; no world writes, no timing or lane changes.
 * Actual Minecraft models are emitted separately from the low-poly scenery. */
final class RideAdventureRoutes {
    @FunctionalInterface interface Blocks { void block(String id,float x,float y,float z); }
    private static final float G=-1.72f;
    private static final int[] SIDES={-1,1};
    private static final int[] ROOM_WALL={0xffcf9a55,0xff6ab9e6,0xffcc755c,0xff7051a0,0xff659958,0xffd0a7bd};
    private static final int[] ROOM_FLOOR={0xff6c4733,0xff526d99,0xff80503e,0xff423251,0xff5d7a45,0xff876b93};
    private RideAdventureRoutes(){}
    static boolean supports(String theme){return switch(theme){case "ROOMS","HILLS","CORNERS","MINESHAFT","NETHER"->true;default->false;};}
    private static void b(RideScenery3D.Boxes p,float x,float y,float z,float w,float h,float d,int color){p.add(x,y,z,w,h,d,color);}
    private static void v(Blocks p,String id,float x,float y,float z){p.block("minecraft:"+id,x,y,z);}
    private static float travel(long t){return Math.max(0,t)*.0065f;}
    private static int index(float distance,float step){return (int)Math.floor(distance/step);}
    static void draw3D(String theme,RideScenery3D.Boxes p,Blocks blocks,long time,long duration){
        float d=travel(time);
        switch(theme){
            case "ROOMS"->rooms(p,d);
            case "HILLS"->hills(p,d);
            case "CORNERS"->corners(p,d);
            case "MINESHAFT"->mine(p,blocks,d,time);
            case "NETHER"->nether(p,blocks,d,time);
            default->{}
        }
    }
    private static void floor(RideScenery3D.Boxes p,int c){p.floor(-2,G-0.15f,-3,4,.15f,48,c);}
    private static void sky(RideScenery3D.Boxes p,int c){b(p,-19,G,-3,.1f,17,49,c);b(p,19,G,-3,.1f,17,49,c);b(p,-19,G,46,38,17,.1f,c);b(p,-19,15,-3,38,.1f,49,c);}
    private static void portal(RideScenery3D.Boxes p,float z,int c){
        b(p,-5,G,z,.9f,5.7f,.45f,c);
        b(p,4.1f,G,z,.9f,5.7f,.45f,c);
        b(p,-4.1f,3.85f,z,8.2f,1.2f,.45f,c);
        b(p,-4.1f,3.65f,z,8.2f,.18f,.55f,0xffe2d7bd);
    }
    private static void rooms(RideScenery3D.Boxes p,float d){
        roomRushSpace(p,d);
        final float length=10;
        int i0=index(d-4,length);
        for(int i=i0;i<=i0+5;i++){
            float z=i*length-d;int r=Math.floorMod(i,6),c=ROOM_WALL[r],f=ROOM_FLOOR[r];
            // No solid floor in Room Rush: the room scenery and portal trim hover around the rails.
            b(p,-5,5.0f,z,10,.15f,length,c);
            for(int s:SIDES){
                float x=s<0?-5:4.65f;
                b(p,x,G,z,.35f,6.7f,length,c);
                b(p,s<0?-4.65f:4.45f,G+.12f,z,.20f,.35f,length,f);
                switch(r){
                    case 0->{ // Library: tall shelves, varied books and frames
                        for(int n=0;n<3;n++){
                            float a=z+1.1f+n*2.8f;
                            b(p,s<0?-4.55f:3.70f,G,a,.85f,3.8f,2.25f,0xff714629);
                            for(int y=0;y<3;y++){b(p,s<0?-3.73f:3.60f,G+.45f+y*1.05f,a,.12f,.09f,2.25f,0xffd19c57);
                                for(int k=0;k<5;k++)b(p,s<0?-3.82f:3.65f,G+.55f+y*1.05f,a+.10f+k*.42f,.15f,.65f+(k%2)*.15f,.30f,ROOM_WALL[(k+y)%6]);}
                        }
                    }
                    case 1->{ // Aquarium gallery: clear cyan panel, coral/rocks
                        b(p,s<0?-4.6f:3.60f,G+.30f,z+1.2f,1,3.5f,7.5f,0xff227fa6);
                        for(int n=0;n<7;n++){float a=z+1.6f+n;
                            b(p,s<0?-3.61f:3.58f,G+.5f,a,.12f,.42f+(n%3)*.25f,.40f,n%2==0?0xffe9a366:0xffc66194);
                            b(p,s<0?-3.58f:3.52f,G+2.1f+(n%2)*.42f,a,.13f,.20f,.62f,n%2==0?0xfffee3a5:0xff92e5da);}
                    }
                    case 2->{ // Workshop: benches, tool racks, crate stack
                        for(int n=0;n<3;n++){float a=z+1+n*2.8f;float xx=s<0?-4.4f:3.35f;
                            b(p,xx,G+.8f,a,1.05f,.16f,2,0xffbb823f);
                            b(p,xx,G,a,.16f,.8f,2,0xff654a3d);
                            for(int k=0;k<3;k++)b(p,xx+.3f,G+1.02f+(k%2)*.17f,a+.25f+k*.55f,.36f,.27f,.42f,0xffafb6bc);
                            b(p,xx,G+2.05f,a,.85f,.54f,1.5f,0xff4e5556);}
                    }
                    case 3->{ // Observatory: circular silhouettes, dark indigo and gold
                        for(int n=0;n<3;n++){float a=z+1.5f+n*2.8f,xx=s<0?-3.9f:3.35f;
                            b(p,xx,G,a,.46f,1.1f,.45f,0xff776ba5);
                            for(int k=-2;k<=2;k++){float h=1.05f-Math.abs(k)*.18f;b(p,xx-.20f,G+1.2f+k*.24f,a+.5f-h*.5f,.86f,.24f,h,0xffdeb96c);}}
                    }
                    case 4->{ // Conservatory: trellises, trunks and layered leaves
                        for(int n=0;n<4;n++){float a=z+.8f+n*2.2f,xx=s<0?-3.85f:3.35f;
                            b(p,xx,G,a,.8f,.46f,.8f,0xffb28455);
                            b(p,xx+.31f,G+.46f,a+.31f,.16f,2.1f,.16f,0xff6c5b35);
                            b(p,xx-.15f,G+1.45f,a-.2f,1.12f,.65f,1.15f,0xff4b8b4f);
                            b(p,xx+.05f,G+2.1f,a, .73f,.6f,.73f,0xff82bc5b);}
                    }
                    default->{ // Festival ballroom: pillars, pennants, warm lamps
                        for(int n=0;n<4;n++){float a=z+.7f+n*2.4f,xx=s<0?-4.2f:3.8f;
                            b(p,xx,G,a,.45f,4.8f,.45f,0xffe2c8bf);
                            b(p,xx-.13f,G+3.6f,a-.12f,.72f,.34f,.72f,0xffffdc9d);}
                    }
                }
            }
            portal(p,z,0xffe6cfa8);
        }
    }
    /** Deep-color visual sky beneath the ride, not a walkable floor. The
     * background is rendered within the existing terrain-mask lower limit;
     * layered stars sit below the rails and cannot intersect targets. */
    private static void roomRushSpace(RideScenery3D.Boxes p,float distance){
        final int navy=0xff080d23,purple=0xff141b38;
        final float near=-19f,far=46f;
        b(p,-5.25f,-4.97f,near,10.5f,.025f,far-near,navy);
        b(p,-5.28f,-4.95f,near,.035f,3.23f,far-near,purple);
        b(p,5.25f,-4.95f,near,.035f,3.23f,far-near,purple);
        b(p,-5.25f,-4.95f,near-.035f,10.5f,3.23f,.035f,navy);
        b(p,-5.25f,-4.95f,far,10.5f,3.23f,.035f,navy);
        final float step=2.7f;
        long first=(long)Math.floor((distance+near)/step);
        for(long n=first;n<=first+26;n++){
            float z=n*step-distance;if(z<near||z>far-.2f)continue;
            for(int j=0;j<4;j++){
                int k=Math.floorMod(n*31+j*47L,101);
                float x=-4.9f+Math.floorMod(n*67+j*19L,97)*.102f;
                float y=-4.65f+Math.floorMod(n*13+j*29L,23)*.095f;
                float size=.035f+(k%4)*.018f;
                int c=k%4==0?0xffb9c5ff:k%4==1?0xffe5d7b2:0xffd5e6f7;
                b(p,x,y,z+j*.35f,size,size,size,c);
            }
        }
    }
    private static void hills(RideScenery3D.Boxes p,float d){
        // A narrow meadow, not an enormous stadium. The renderer applies the
        // exact same shared rolling profile to these verges and the rails.
        float width=8.2f,rear=-19,front=46,depth=front-rear;
        int sky=0xff80c6ef;
        b(p,-width-.1f,G-1.25f,rear,.1f,17,depth,sky);
        b(p,width,G-1.25f,rear,.1f,17,depth,sky);
        b(p,-width,G-1.25f,front,width*2,17,.1f,sky);
        b(p,-width,G-1.25f,rear-.1f,width*2,17,.1f,sky);
        b(p,-width,15,rear,width*2,.1f,depth,sky);
        p.floor(-width,G-1.25f,rear,width*2,.15f,depth,0xff477c44);
        p.floor(-2,G-.15f,rear,4,.15f,depth,0xff9c8c6b);
        for(int i=index(d+rear,3);i<=index(d+45,3);i++){
            float z=i*3-d;
            float start=Math.max(rear,z),finish=Math.min(front,z+3.05f);
            if(finish<=start)continue;
            for(int s:SIDES){
                for(int lane=0;lane<2;lane++){
                    float x=s<0?-5-lane*2.8f:2.0f+lane*2.8f;
                    float h=.09f+(.5f+.5f*(float)Math.sin(i*.48+lane*.7+s))*(lane==0?.12f:.34f);
                    p.floor(x,G-1,start,3.05f,h+1,finish-start,0xff477c44);
                    p.floor(x,G+h,start,3.05f,.13f,finish-start,0xff77b65b);
                }
                if(z<rear+.5f||z+3.1f>front)continue;
                if(Math.floorMod(i+s,3)==0){
                    float x=s*(4.1f+Math.floorMod(i,4)*.57f),a=z+.6f,y=G+.32f;
                    b(p,x-.16f,y,a,.32f,1.95f,.32f,0xff87704c);
                    b(p,x-.97f,y+1.65f,a-.73f,1.94f,.62f,1.8f,0xff4d8e43);
                    b(p,x-.68f,y+2.26f,a-.44f,1.36f,.48f,1.25f,0xff6fae4c);
                }
                if(Math.floorMod(i+s,5)==0)b(p,s*2.6f-.15f,G+.34f,z+.35f,.35f,.26f,.35f,0xfff5d982);
            }
        }
    }
    private static void corners(RideScenery3D.Boxes p,float d){
        sky(p,0xff7294a4);p.floor(-19,G-.20f,-3,38,.12f,49,0xff777779);floor(p,0xff817777);
        // Sliding side corridors alternate through 90-degree alcoves and recessed side passages.
        // The central sightline is continuous, so score timing remains unchanged.
        int j0=index(d-5,8);
        for(int j=j0;j<=j0+7;j++){
            float z=j*8-d;int side=(Math.floorMod(j,2)==0)?-1:1;
            int c=Math.floorMod(j,4)==0?0xffb3a18a:Math.floorMod(j,4)==1?0xff8e9899:Math.floorMod(j,4)==2?0xffb1a2ac:0xff9bab97;
            for(int s:SIDES){
                float near=s<0?-3.45f:3.15f,far=s<0?-7.8f:7.5f;
                b(p,near,G,z,.30f,5.4f,s==side?2.15f:8,c);
                if(s==side){
                    b(p,far,G,z+2.1f,.30f,5.4f,3.9f,c);
                    b(p,s<0?-7.5f:3.45f,G,z+2.1f,4.35f,5.4f,.25f,c);
                    b(p,s<0?-7.5f:3.45f,G,z+5.85f,4.35f,5.4f,.25f,c);
                    b(p,near,G,z+6,.30f,5.4f,2,c);
                    p.floor(s<0?-7.5f:3.45f,G-.13f,z+2.1f,4.35f,.13f,3.9f,0xff737976);
                    for(int q=0;q<3;q++)b(p,s<0?-7.4f:4.0f,G+.32f,z+2.55f+q,.42f,.16f,.42f,0xffffd39b);
                }
                b(p,near-.1f,3.75f,z+.1f,.5f,.25f,7.8f,0xffeac389);
            }
            // Broad overhead corner gateway, no cubes in the note lane.
            if(Math.floorMod(j,2)==0)b(p,-3.15f,3.85f,z,6.3f,.30f,.55f,0xffc2b2a3);
        }
    }
    private static void mine(RideScenery3D.Boxes p,Blocks blocks,float d,long t){
        sky(p,0xff262a2f);p.floor(-19,G-1.2f,-3,38,.10f,49,0xff535355);floor(p,0xff5c4d39);
        p.floor(-8,G-1,-4,16,.83f,50,0xff535355);
        b(p,-8,4.35f,-4,16,1,50,0xff524e4b);
        b(p,-8,G,-4,.45f,6,50,0xff56524b);b(p,7.55f,G,-4,.45f,6,50,0xff61594f);
        for(int i=index(d-4,7);i<=index(d+42,7);i++){
            float z=i*7-d;
            for(int s:SIDES){
                float x=s<0?-3.4f:2.4f;
                for(int y=0;y<4;y++)v(blocks,"oak_log",x,G+y,z);
                v(blocks,"oak_fence[north=true,south=true]",s<0?-4.5f:3.5f,G,z+1);
                v(blocks,"oak_fence[north=true,south=true]",s<0?-4.5f:3.5f,G,z+2);
                v(blocks,"oak_planks",s<0?-4.5f:3.5f,G-.95f,z+1);
                for(int k=0;k<3;k++){
                    float xx=s<0?-6.5f:5.5f;
                    v(blocks,Math.floorMod(i+k+s,5)==0?"coal_ore":Math.floorMod(i+k,7)==0?"iron_ore":"stone",xx,G+k,z+2);
                }
                if(Math.floorMod(i+s,3)==0){
                    v(blocks,"cobweb",s<0?-4.5f:3.5f,G+2,z+2.5f);
                    v(blocks,"cobweb",s<0?-4.5f:3.5f,G+3,z+3.5f);
                    v(blocks,"spawner",s<0?-4.5f:3.5f,G,z+3);
                    spider(p,s*3.6f,G+.90f,z+4.75f,(float)(t*.005+i));
                }else if(Math.floorMod(i+s,3)==1){
                    v(blocks,"barrel",s<0?-4.5f:3.5f,G,z+3.5f);
                    v(blocks,"rail",s<0?-4.5f:3.5f,G-.02f,z+4.5f);
                    // An abandoned little cart tucked safely beyond the active track.
                    float a=s<0?-4.8f:3.5f;
                    b(p,a,G+.1f,z+5,1.2f,.45f,1.35f,0xff787f82);
                    b(p,a,G+.55f,z+5,1.2f,.12f,1.35f,0xffabb3b7);
                }else{
                    v(blocks,"cobweb",s<0?-3.55f:2.55f,G+3,z+3.5f);
                    v(blocks,"barrel",s<0?-4.5f:3.5f,G,z+2.8f);
                }
                v(blocks,"lantern[hanging=true]",s<0?-3.4f:2.4f,G+3.8f,z+.75f);
            }
            for(int x=-3;x<=2;x++)v(blocks,"oak_planks",x,G+5.35f,z);
        }
    }
    private static void spider(RideScenery3D.Boxes p,float x,float y,float z,float phase){
        b(p,x-.39f,y,z-.45f,.78f,.40f,.90f,0xff252025);
        b(p,x-.28f,y-.03f,z-.80f,.56f,.29f,.45f,0xff362e35);
        b(p,x-.20f,y+.08f,z-.83f,.10f,.07f,.07f,0xffe52d36);
        b(p,x+.10f,y+.08f,z-.83f,.10f,.07f,.07f,0xffe52d36);
        // Four pairs; legs stay in side scenery and move slightly as cart passes.
        for(int side:SIDES)for(int j=0;j<4;j++){
            float a=z-.55f+j*.31f,h=(float)Math.sin(phase+j*1.2)*.045f;
            float left=side<0?x-.90f:x+.29f;
            b(p,left,y+.12f+h,a,.61f,.08f,.09f,0xff252025);
            b(p,side<0?x-.96f:x+.84f,y-.12f+h,a,.12f,.30f,.10f,0xff332d32);
        }
    }
    private static void nether(RideScenery3D.Boxes p,Blocks blocks,float d,long t){
        RideNetherScenery.draw(p,blocks,d,t);
    }
    /** Companion 2D art: preserves lane centre; different scene silhouettes in each theme. */
    static void draw2D(String theme,RideScenery.Paint p,int w,int h,long t,long duration){
        if(theme.equals("ROOMS")){RideRoomRush2D.draw(p,w,h,t);return;}
        if(theme.equals("HILLS")||theme.equals("CORNERS")){RideAdventure2D.draw(theme,p,w,h,t);return;}
        if(RideDepthScenes2D.supports(theme)){RideDepthScenes2D.draw(theme,p,w,h,t);return;}
        int horizon=h*35/100;
        int sky=switch(theme){case "HILLS"->0xff82c8f3;case "MINESHAFT"->0xff292832;case "NETHER"->0xff692e36;case "CORNERS"->0xff728a91;default->0xff10182f;};
        int ground=switch(theme){case "HILLS"->0xff659957;case "MINESHAFT"->0xff665346;case "NETHER"->0xffe06b24;case "CORNERS"->0xff696d70;default->0xff080d23;};
        p.rect(0,0,w,horizon,sky);p.rect(0,horizon,w,h-horizon,ground);

        float d=travel(t);int base=index(d-2,6);
        for(int i=base;i<base+8;i++){
            float z=i*6-d;double q=1-Math.max(0,Math.min(1,z/44.0)),s=.12+q*.88;
            int y=horizon+(int)((h-horizon)*q*.94),a=Math.max(2,(int)(w*.13*s)),hh=Math.max(2,(int)(h*.36*s));
            for(int side:SIDES){
                int x=(int)(w*.5+side*(w*.18+w*.25*q))-a/2;
                int col=switch(theme){case "HILLS"->0xff4f8241;case "MINESHAFT"->0xff875f37;case "NETHER"->0xff51313a;case "CORNERS"->0xffa0afad;default->ROOM_WALL[Math.floorMod(i,6)];};
                rect(p,w,h,x,y-hh,a,hh,col);
                if(theme.equals("HILLS"))rect(p,w,h,x-a/2,y-hh/2,a*2,hh/2,0xff79b65b);
                else rect(p,w,h,x-a/5,y-hh,a/5+1,hh,0xffd8b177);
                if(theme.equals("MINESHAFT")||theme.equals("NETHER"))rect(p,w,h,x+a/3,y-hh+hh/4,a/4+1,hh/8+1,0xffffb64c);
            }
        }
    }
    private static void rect(RideScenery.Paint p,int w,int h,int x,int y,int a,int b,int c){
        int xx=Math.max(0,x),yy=Math.max(0,y),r=Math.min(w,x+a),bottom=Math.min(h,y+b);if(r>xx&&bottom>yy)p.rect(xx,yy,r-xx,bottom-yy,c);
    }
}
