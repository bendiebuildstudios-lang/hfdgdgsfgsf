package uk.bendiebuildstudios.partygames;

/**
 * Three natural/fictional worlds with layered colored backdrops and a narrow
 * foreground prop corridor. Only virtual scenery moves; gameplay notes and
 * server blocks are never touched.
 */
final class RideNaturalWorlds {
    private RideNaturalWorlds(){}
    static final float GROUND=-1.70f,NEAR_CENTER=3.05f,NEAR_MIN=2.70f,NEAR_MAX=3.40f,SPACE=8.4f,SPEED=.0064f;
    static final float UNDERWATER_HALF_WIDTH=7.2f,UNDERWATER_REAR=-19f;
    private static float narrowOceanX(float x){return Math.copySign(Math.abs(x)<=1.75f?Math.abs(x):1.75f+(Math.abs(x)-1.75f)*.48f,x);}
    /** Compress only the far reef, leaving the gameplay corridor and every y/z
     * coordinate intact. Close sea life retains readable normal proportions. */
    private static Shape narrowOcean(Shape p){return (x,y,z,w,h,d,c)->{
        float a=narrowOceanX(x),b=narrowOceanX(x+w);p.box(a,y,z,b-a,h,d,c);
    };}
    private static final int TEAL=0xff63c9bf,PALE=0xffb2eadb,INK=0xff3a5266,
        CORAL=0xffe48c92,PURPLE=0xffad94d5,KELP=0xff4b9e83,BLUE=0xff5eb1d1,
        ROCK=0xff53404a,BASALT=0xff51414b,HOT=0xffff8f36,LAVA=0xffd94b28;
    private interface Shape {void box(float x,float y,float z,float w,float h,float d,int c);default void floor(float x,float y,float z,float w,float h,float d,int c){box(x,y,z,w,h,d,c);}}
    record Station(long index,int side,int motif,float z){}
    static boolean supports(RideScenery theme){return theme==RideScenery.UFO||theme==RideScenery.UNDERWATER||theme==RideScenery.VOLCANO;}
    static Station station(long index,int side,long time){
        return new Station(index,side,Math.floorMod((int)(index*5)+(side<0?3:0),6),(float)(index*SPACE-Math.max(0,time)*SPEED));
    }
    private static int mix(int a,int b,double f){
        f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);
    }
    private static void b(Shape p,float x,float y,float z,float w,float h,float d,int color){p.box(x-w/2,y,z-d/2,w,h,d,color);}
    private static void floor(Shape p,float x,float y,float z,float w,float h,float d,int c){p.floor(x-w/2,y,z-d/2,w,h,d,c);}
    private static void orb(Shape p,float x,float y,float z,float r,int c){
        for(int i=-2;i<=2;i++){float k=(float)Math.sqrt(1-(i/2.65)*(i/2.65));float size=2*r*k;
            b(p,x,y+i*r*.36f,z,size,r*.38f,size,mix(c,0xff000000,Math.max(0,(2-i)*.035)));}
    }
    /** Preserve the original, gently drifting distant saucer silhouette and motion. */
    static float saucerX(long t){return (float)Math.sin(t/2500.0)*6.3f;}
    private static void driftingSaucer(Shape p,long t){
        float x=saucerX(t),y=7.6f,z=38.8f;
        b(p,x,y,z,3.90f,.20f,1.84f,0xff435f79);
        b(p,x,y+.2f,z,3.30f,.24f,1.56f,0xff7c8ba3);
        b(p,x,y+.44f,z,2.44f,.20f,1.14f,0xff9da6b7);
        orb(p,x,y+.78f,z,.52f,0xff63d2bf);
        for(int k=-2;k<=2;k++)b(p,x+k*.66f,y+.12f,z-.96f,.18f,.10f,.12f,0xffdbfa91);
    }
    private static void alienPlant(Shape p,int variant){
        for(int j=-1;j<=1;j++){
            float x=j*.38f,h=.82f+(j+1)*.28f;
            b(p,x,0,0,.14f,h,.18f,0xff587d77);
            orb(p,x,h,0,.22f,(j+variant)%2==0?PALE:0xff93b9aa);
        }
        b(p,0,0,0,1.27f,.12f,.90f,0xff3e5a65);
    }
    private static void pod(Shape p,int type){
        b(p,0,0,0,1.25f,.19f,1.13f,INK);
        b(p,0,.19f,0,.91f,1.37f,.87f,0xff668d94);
        b(p,0,.35f,-.47f,.67f,.91f,.08f,TEAL);
        b(p,0,.53f,-.52f,.26f,.48f,.05f,0xff386878);
        b(p,0,1.56f,0,1.02f,.14f,.94f,PALE);
        if(type==0)b(p,0,1.70f,0,.15f,.40f,.15f,TEAL);
    }
    private static void alien(Shape p){
        for(int s:new int[]{-1,1})b(p,s*.16f,0,0,.23f,.44f,.23f,0xff597c83);
        b(p,0,.42f,0,.65f,.61f,.36f,0xff648e89);
        b(p,0,1.03f,0,.79f,.64f,.56f,0xff93d6b4);
        for(int s:new int[]{-1,1}){b(p,s*.19f,1.25f,-.29f,.19f,.18f,.055f,0xff26384b);b(p,s*.43f,.49f,0,.17f,.47f,.20f,0xff93d6b4);}
        b(p,0,1.66f,0,.10f,.28f,.10f,TEAL);
        b(p,0,1.94f,0,.20f,.17f,.20f,PALE);
    }
    private static void dish(Shape p){
        b(p,0,0,0,1.30f,.14f,1.09f,INK);
        b(p,0,.14f,0,.20f,1.48f,.20f,0xff8ca5b3);
        b(p,0,1.62f,0,1.34f,.19f,.82f,0xff607989);
        b(p,0,1.81f,0,1.04f,.16f,.58f,PALE);
        b(p,0,1.96f,0,.17f,.48f,.17f,TEAL);
    }
    private static void ufoNear(Shape p,int v,long t){
        switch(v){
            case 0->alienPlant(p,v);
            case 1->pod(p,1);
            case 2->alien(p);
            case 3->dish(p);
            case 4->{b(p,0,0,0,1.23f,.13f,1.03f,INK);b(p,0,.13f,0,.74f,1.35f,.64f,0xff5c7082);b(p,0,.35f,-.35f,.20f,.81f,.08f,TEAL);b(p,0,1.48f,0,.58f,.17f,.51f,PALE);}
            default->{b(p,0,.16f,0,1.36f,.24f,.96f,0xff6b8a98);b(p,0,.40f,0,1.02f,.18f,.76f,0xffa1b6c2);orb(p,0,.68f,0,.28f,TEAL);for(int s:new int[]{-1,1})b(p,s*.49f,.02f,0,.13f,.15f,.17f,INK);}
        }
    }
    private static void coral(Shape p,int v){
        for(int j=-1;j<=1;j++){
            float x=j*.37f,h=.59f+(j+1)*.24f;int c=(j+v)%2==0?CORAL:PURPLE;
            b(p,x,0,j*.13f,.16f,h,.21f,c);b(p,x,h*.63f-.04f,j*.13f,.40f,.13f,.19f,c);orb(p,x,h,0,.15f,c);
        }
        b(p,0,0,0,1.28f,.12f,.93f,0xff537d83);
    }
    private static void kelp(Shape p,long t){
        for(int j=-1;j<=1;j++){
            float x=j*.39f;
            for(int i=0;i<5;i++){
                float bend=.08f*(float)Math.sin(t/700.0+j+i*.4);b(p,x+bend,i*.30f,0,.15f,.31f,.22f,KELP);
                if(i%2==0)b(p,x+bend+(j==0?.10f:-j*.10f),i*.30f+.12f,0,.30f,.12f,.26f,0xff7ac5a0);
            }
        }
    }
    private static void fish(Shape p,float x,float y,float z,int color,float scale,int side){
        b(p,x,y,z,.77f*scale,.32f*scale,.32f*scale,color);
        b(p,x+side*.45f*scale,y+.035f*scale,z,.22f*scale,.24f*scale,.24f*scale,color);
        b(p,x-side*.47f*scale,y-.03f*scale,z,.20f*scale,.38f*scale,.16f*scale,mix(color,PALE,.36));
        b(p,x+side*.37f*scale,y+.18f*scale,z-.17f*scale,.075f*scale,.075f*scale,.026f*scale,INK);
        b(p,x,y+.29f*scale,z,.25f*scale,.10f*scale,.21f*scale,mix(color,PALE,.38));
    }
    private static void jelly(Shape p,float x,float y,float z,int color,long t){
        orb(p,x,y,z,.42f,color);
        for(int i=0;i<4;i++)for(int j=0;j<3;j++){float a=x+(i-1.5f)*.20f+(.035f+j*.036f)*(float)Math.sin(t/440.0+i*.8-j*.8);float zz=z+.035f*j*(float)Math.cos(t/560.0+i-j);b(p,a,y-.22f-j*.22f,zz,.075f,.23f,.075f,mix(color,PALE,.30+j*.12));}
    }
    private static void underwaterNear(Shape p,int v,long t){
        switch(v){
            case 0->coral(p,v);
            case 1->kelp(p,t);
            case 2->{b(p,0,0,0,1.32f,.25f,1.12f,0xff73858b);b(p,0,.25f,0,1.05f,.51f,.82f,0xff8d9ca0);orb(p,0,.78f,0,.24f,PALE);}
            case 3->{b(p,0,0,0,1.35f,.19f,.94f,0xff7b9c9d);b(p,-.47f,.19f,0,.18f,1.31f,.35f,0xff91afb1);b(p,.47f,.19f,0,.18f,1.31f,.35f,0xff91afb1);b(p,0,1.50f,0,1.25f,.17f,.38f,0xffadc4bc);}
            case 4->{fish(p,.06f,.84f+(float)Math.sin(t/620.0)*.09f,0,CORAL,.86f,1);fish(p,-.18f,.46f,.53f,BLUE,.59f,-1);}
            default->jelly(p,0,1.38f+(float)Math.sin(t/880.0)*.12f,0,PURPLE,t);
        }
    }
    private static void basalt(Shape p,int v){
        for(int j=-1;j<=1;j++){float h=.66f+(j+1)*.36f+(v&1)*.11f;b(p,j*.41f,0,j*.13f,.38f,h,.46f,j%2==0?ROCK:BASALT);b(p,j*.41f,h,j*.13f,.39f,.10f,.47f,0xff756067);}
    }
    private static void volcanoNear(Shape p,int v,long t){
        switch(v){
            case 0->basalt(p,v);
            case 1->{b(p,0,0,0,1.31f,.11f,1.38f,BASALT);b(p,0,.11f,0,1.08f,.07f,1.11f,LAVA);b(p,0,.185f,0,.72f,.027f,.71f,HOT);b(p,.49f,.10f,.40f,.30f,.19f,.38f,ROCK);}
            case 2->{b(p,-.48f,0,0,.24f,1.90f,.59f,ROCK);b(p,.48f,0,0,.24f,1.75f,.59f,BASALT);b(p,0,1.74f,0,1.25f,.39f,.61f,ROCK);}
            case 3->{for(int i=0;i<3;i++)b(p,0,i*.25f,0,1.32f-i*.28f,.26f,1.00f-i*.20f,ROCK);b(p,0,.76f,0,.45f,.10f,.39f,HOT);}
            case 4->{b(p,0,0,0,1.32f,1.82f,.85f,ROCK);b(p,0,.04f,-.44f,.35f,1.82f,.10f,LAVA);b(p,0,.06f,-.50f,.15f,1.64f,.07f,HOT);b(p,0,0,-.77f,.84f,.09f,.62f,LAVA);}
            default->{for(int j=-1;j<=1;j++){float h=.61f+(j+1)*.28f;b(p,j*.37f,0,0,.29f,h,.28f,0xff675766);b(p,j*.37f,h,0,.20f,.19f,.19f,0xffbc7c7d);}}
        }
    }
    // Independently detailed 3D shapes; the existing 2D volcanic foreground is untouched.
    private static void volcano3D(Shape p,int v,long t){
        int dark=0xff393238,ash=0xff655052,scoria=0xff864533,glow=0xffffbd51;
        switch(v){
            case 0->{ // jagged cooled lava boulders
                for(int i=0;i<4;i++){float x=(i%2-.5f)*.70f,z=(i/2-.5f)*.95f,h=.32f+i*.21f;
                    b(p,x,0,z,.72f,h,.79f,i%2==0?dark:ash);b(p,x+.06f,h,z-.08f,.49f,.19f,.54f,scoria);}
            }
            case 1->{ // broad broken crust, glowing cracks
                b(p,0,0,0,2.0f,.16f,2.75f,dark);
                for(int i=0;i<4;i++){float z=-1.03f+i*.67f;
                    b(p,(i%2==0?.12f:-.13f),.16f,z,1.65f,.07f,.59f,LAVA);
                    b(p,(i%2==0?.24f:-.02f),.23f,z,.59f,.022f,.57f,glow);
                    b(p,i%2==0?-.79f:.78f,.16f,z,.36f,.4f,.62f,ash);}
            }
            case 2->{ // cooled obsidian ridge with glowing fracture
                for(int j=0;j<4;j++){float x=(j-1.5f)*.43f,h=.65f+(j%3)*.48f;
                    b(p,x,0,(j%2)*.24f,.41f,h,.88f,dark);
                    b(p,x+.12f,.22f,(j%2)*.24f-.47f,.09f,h*.52f,.07f,scoria);}
                b(p,-.05f,.045f,-.88f,1.43f,.037f,.54f,LAVA);}
            case 3->{ // mini smoking vent with molten crater
                for(int j=0;j<4;j++)b(p,0,j*.21f,0,2.12f-j*.38f,.22f,1.92f-j*.34f,j%2==0?ash:scoria);
                b(p,0,.86f,0,.88f,.08f,.77f,LAVA);b(p,0,.94f,0,.47f,.06f,.40f,glow);
                for(int j=0;j<4;j++){float a=Math.floorMod(t+j*640L,2560L)/2560f;
                    b(p,a*.36f,.99f+a*1.7f,0,.23f+a*.45f,.23f+a*.24f,.24f+a*.45f,mix(ash,0xffaa7773,a));}
            }
            case 4->{ // multi-tier lava cascade, not a flat stone pillar
                for(int j=0;j<4;j++){float z=j*.51f-.84f,y=(3-j)*.53f;
                    b(p,0,0,z,1.75f,y+.28f,.62f,dark);
                    b(p,0,y+.29f,z,.88f,.07f,.64f,LAVA);
                    b(p,0,y+.05f,z-.35f,.76f,.31f,.08f,LAVA);
                    b(p,.04f,y+.36f,z,.37f,.025f,.59f,HOT);}
            }
            default->{ // sulfur-colored deposits and ember debris
                for(int j=0;j<4;j++){float x=(j%2-.5f)*.82f,z=(j/2-.5f)*.68f,h=.30f+(j%3)*.25f;
                    b(p,x,0,z,.69f,h,.58f,scoria);b(p,x+.03f,h,z,.37f,.15f,.32f,j%2==0?0xffd28b44:0xffa54b2e);}
            }
        }
    }
    private static void near(Shape p,RideScenery theme,Station s,long t){
        // Scale the entire object laterally into the near-side corridor. Its
        // base elevation and forward depth do not change during approach.
        float cx=s.side*(theme==RideScenery.UNDERWATER?2.85f:NEAR_CENTER);
        // Keep close underwater life larger and readable, clear of the lanes.
        float scale=theme==RideScenery.UFO?(s.motif==2?.84f:.68f):theme==RideScenery.UNDERWATER?.65f:.45f;
        Shape q=(x,y,z,w,h,d,c)->p.box(cx+x*scale,GROUND+y,s.z+z,w*scale,h,d,c);
        switch(theme){case UFO->ufoNear(q,s.motif,t);case UNDERWATER->underwaterNear(q,s.motif,t+s.index*131);case VOLCANO->volcano3D(q,s.motif,t);default->{}}
    }
    private static void mountain(Shape p,float x,float z,float width,float height,int color,boolean lava){
        for(int k=0;k<5;k++){
            float w=width*(1-k*.16f);
            b(p,x,GROUND+k*height/5,z,w,height/5,w*.67f,mix(color,0xff755454,k*.05));
        }
        if(lava){
            b(p,x,GROUND+height,z,width*.21f,.12f,width*.15f,HOT);
            for(int k=0;k<4;k++){
                float w=width*(1-k*.16f);
                b(p,x+(k%2==0?.14f:-.10f),GROUND+k*height/5,z-w*.335f-.09f,width*.085f,height/5+.05f,.14f,LAVA);
                b(p,x,GROUND+k*height/5+.04f,z-w*.335f-.18f,width*.035f,height/5-.06f,.06f,HOT);
            }
        }
    }
    private static void farUfoWorld(Shape p,long t){
        for(int j=0;j<34;j++){float x=(j*47%270)*.10f-13.5f,y=3.2f+(j*31%97)*.10f;b(p,x,y,50.7f,.065f,.065f,.04f,j%5==0?PALE:0xffa4c0c9);}
        orb(p,-8.1f,7.1f,46.0f,1.46f,0xffaabec9);
        for(int s:new int[]{-1,1})for(int i=0;i<3;i++){
            float x=s*(5.4f+i*2.7f),z=37.5f+i*3.6f;
            mountain(p,x,z,4.8f,2.6f+i*.7f,0xff466066,false);
            if(i>0){b(p,x,GROUND,z-4.1f,.67f,3.15f,.67f,0xff516d79);b(p,x,GROUND+2.1f,z-4.47f,.19f,.81f,.075f,TEAL);}
        }
        driftingSaucer(p,t);
        // Two side saucers, wide segmented hulls and bright undersides. Distinct
        // from the original drifting saucer; stay above and away from the notes.
        for(int side:new int[]{-1,1}){
            float x=side*(6.6f+.9f*(float)Math.sin(t/2700.0+side)),y=5.7f+.29f*(float)Math.sin(t/1600.0+side),z=22f+side*3.8f;
            b(p,x,y,z,3.7f,.15f,1.12f,0xff596e89);b(p,x,y+.15f,z,3.25f,.25f,2.01f,0xff8796ad);
            b(p,x,y+.40f,z,2.35f,.19f,1.47f,0xffafbbcd);
            orb(p,x,y+.79f,z,.56f,0xff81d8bb);
            b(p,x,y-.22f,z,1.15f,.22f,.93f,0xff87d9c8);
            for(int i=-2;i<=2;i++)b(p,x+i*.49f,y+.17f,z-1.03f,.18f,.10f,.10f,0xffefeea1);
        }
    }
    private static void farUnderwater(Shape p,long t,boolean extreme){
        // Layered reefs and the view of a half-buried wreck. No moving world entities.
        for(int side:new int[]{-1,1})for(int j=0;j<3;j++){
            float x=side*(5.6f+j*2.4f),z=32f+j*5.1f;
            b(p,x,GROUND,z,3.0f,.38f,2.1f,0xff537b88);
            b(p,x,GROUND+.38f,z,2.42f,.66f,1.7f,0xff648b93);
            Shape q=(a,y,d,w,h,dep,c)->p.box(x+a,GROUND+1.02f+y,z+d,w,h,dep,c);coral(q,j+side+2);
            if(j==2){b(p,x,GROUND+1.02f,z,.20f,3.1f,.20f,KELP);b(p,x,GROUND+4.02f,z,.86f,.17f,.38f,PALE);}
        }
        float wx=8.6f,wz=38.7f;
        b(p,wx,GROUND+.10f,wz,3.40f,.69f,5.72f,0xff6d635b);
        b(p,wx,GROUND+.79f,wz,2.80f,.33f,4.92f,0xff8a8070);
        b(p,wx-.3f,GROUND+1.12f,wz,.20f,3.2f,.20f,0xff86776b);
        b(p,wx-.3f,GROUND+3.6f,wz,1.9f,.15f,.20f,0xff8a8070);
        for(int j=-1;j<=1;j++)b(p,wx-1.46f,GROUND+.5f,wz+j*1.26f,.05f,.23f,.34f,0xff324f60);
        for(int side:new int[]{-1,1}){
            for(int j=0;j<(extreme?5:3);j++){
                float x=side*(5.5f+j*.76f)+.60f*(float)Math.sin(t/1600.0+j*.4),
                      y=.78f+j*.42f+.16f*(float)Math.sin(t/800.0+j),z=29.6f+j*2.2f;
                fish(p,x,y,z,j%2==0?BLUE:0xffe6b56d,.75f,side);
            }
            jelly(p,side*10.1f,4.25f+.40f*(float)Math.sin(t/1200.0+side),34.0f,PURPLE,t);
        }
        // Gentle, fixed ocean-surface daylight shafts, decorative only.
        for(int j=0;j<4;j++){
            float x=(j-1.5f)*5.0f,z=45f+j*.38f;
            b(p,x,4.8f,z,1.02f,7.3f,.09f,0x286eaed0);
        }
        for(int side:new int[]{-1,1})for(int i=0;i<7;i++){
            float age=Math.floorMod(t+i*393L+side*527,4600L)/4600f;
            float x=side*(7.8f+i*.21f)+.18f*(float)Math.sin(age*6.28+i),y=GROUND+.7f+7.8f*age,z=33+i*.57f;
            float r=.10f+.04f*(i%3);b(p,x,y,z,r,r,r,0xffb0e0e5);
        }
    }
    private static void farVolcano(Shape p,long t,boolean extreme){
        // The central volcano remains the landmark, behind the note horizon.
        mountain(p,0,47.5f,10.8f,8.15f,0xff60424a,true);
        for(int s:new int[]{-1,1})for(int j=0;j<3;j++){
            float x=s*(5.8f+j*2.5f),z=35f+j*3.3f;
            mountain(p,x,z,4.5f+j*.45f,2.7f+j*.88f,0xff68464b,j==1);
            // Warm lava channels well to the sides of the track.
            floor(p,x,GROUND+.035f,z-3.1f,1.35f,.06f,3.0f,LAVA);
            floor(p,x,GROUND+.105f,z-3.1f,.54f,.03f,2.75f,HOT);
        }
        for(int i=0;i<6;i++){
            float age=Math.floorMod(t+i*775L,4800L)/4800f;
            float x=.60f*(float)Math.sin(t/2000.0+i)+age*1.1f,
                  y=GROUND+8.25f+3.9f*age,z=47.0f+i*.21f;
            float w=.62f+age*1.48f;b(p,x,y,z,w,.43f+age*.18f,w*.65f,mix(0xff624f59,0xff9c7c77,age*.48));
        }
    }
    private static void background(Shape p,RideScenery theme,long t,boolean extreme){
        int top,horizon,floor;
        switch(theme){
            case UFO->{top=0xff243c5e;horizon=0xff50766e;floor=0xff4c6768;}
            case UNDERWATER->{top=extreme?0xff267fc5:0xff499fc0;horizon=extreme?0xff3cafd9:0xff337691;floor=extreme?0xffc7b47b:0xff6d9d9c;}
            case VOLCANO->{top=0xff874d50;horizon=0xffcb7951;floor=0xff785451;}
            default->{return;}
        }
        float width=theme==RideScenery.UNDERWATER?UNDERWATER_HALF_WIDTH:extreme?16f:14f,height=15.5f,far=51;
        float rear=theme==RideScenery.UNDERWATER||theme==RideScenery.VOLCANO?-19f:-6f,depth=far-rear;
        p.floor(-width,GROUND-.14f,rear,width*2,.14f,depth,floor);
        for(int j=0;j<10;j++){
            float y=GROUND+height*j/10,h=height/10;int c=mix(horizon,top,j/9.0);
            p.box(-width-.08f,y,rear,.08f,h,depth,c);p.box(width,y,rear,.08f,h,depth,c);
            p.box(-width,y,far,width*2,h,.08f,c);p.box(-width,y,rear-.08f,width*2,h,.08f,c);
        }
        p.box(-width,GROUND+height,rear,width*2,.08f,depth,top);
        int terrain=theme==RideScenery.UNDERWATER&&extreme?0xffe0c78b:theme==RideScenery.VOLCANO?0xff41262b:mix(floor,horizon,.20);
        for(int side:new int[]{-1,1}){
            float x=side<0?-width:1.75f;p.floor(x,GROUND-.055f,rear,width-1.75f,.055f,depth,terrain);
        }
        switch(theme){case UFO->farUfoWorld(p,t);case UNDERWATER->farUnderwater(narrowOcean(p),t,extreme);case VOLCANO->farVolcano(p,t,extreme);default->{}}
    }
    private static void lavaRivers(Shape p,long t,boolean extreme){
        // Nether-brick style track-adjacent verge: staggered rectangular tile courses,
        // not a uniform stone floor. Keep it entirely outside the rail lane.
        for(int side:new int[]{-1,1}){
            float rearX=side<0?-3.92f:1.80f;
            p.floor(rearX+.08f,GROUND+.002f,-19f,1.96f,.009f,14.0f,0xff572d35);
            for(int row=0;row<13;row++){float z=-5+row*3.92f;
                float xx=side<0?-3.92f:1.80f;
                p.floor(xx,GROUND+.003f,z,2.12f,.014f,.045f,0xff24191d);
                for(int j=0;j<2;j++){float x=xx+.66f+j*.76f+(row%2==0?0:.24f);
                    p.floor(x,GROUND+.004f,z,.043f,.014f,3.92f,0xff24191d);}
                p.floor(xx+.08f,GROUND+.002f,z+.08f,1.96f,.009f,3.78f,row%2==0?0xff572d35:0xff4e2930);
            }
        }
        // Continuous stepped, winding channels on both sides of the rails;
        // overlap each seam so the molten banks read as a real river.
        for(int side:new int[]{-1,1}){
            for(int i=-4;i<15;i++){
                float z=-5+i*3.15f,x=side*(5.0f+.70f*(float)Math.sin(i*.64f+side)),w=1.75f+.24f*(float)Math.cos(i*.71f);
                floor(p,x,GROUND+.001f,z,w+1.05f,.13f,3.30f,0xff3e3033);
                floor(p,x,GROUND+.135f,z,w,.045f,3.31f,LAVA);
                if(i<0)continue; // rear banks remain continuous without duplicating ornate foreground detail
                floor(p,x+.12f*(float)Math.sin(i),GROUND+.18f,z,w*.52f,.018f,3.20f,HOT);
                float f=Math.floorMod(t+i*413L,2600L)/2600f;
                floor(p,x,GROUND+.202f,z+1.30f-2.6f*f,w*.33f,.018f,.63f,0xffffc159);
                if(i%2==0){int kind=Math.floorMod(i,3);float rx=side*(7.4f+kind*.28f);b(p,rx,GROUND,z,1.15f,.44f+kind*.42f,1.31f,0xff594044);b(p,rx+.08f,GROUND+.44f+kind*.42f,z,.83f,.22f,.95f,0xff74494b);}
            }
        }
    }
    static final float VERGE_SPACING=22.5f;
    static float underwaterVergeZ(long station,long t){return (float)(station*VERGE_SPACING-Math.max(0,t)*SPEED);}
    private static void underwaterVerge(Shape p,long t){
        // Stable station identity, same -Z movement as the main coral/kelp.
        // A passing reef never becomes a reef moving away from the rider.
        long first=(long)Math.floor((Math.max(0,t)*SPEED-4f)/VERGE_SPACING);
        for(int side:new int[]{-1,1})for(long station=first;station<=first+3;station++){
            float z=underwaterVergeZ(station,t);
            if(z< -4||z>41)continue;
            int i=Math.floorMod(station,2);
            float x=side*(3.76f+i*.78f);
            floor(p,x,GROUND+.005f,z,1.29f,.035f,1.12f,0xffbaa66d);
            Shape q=(a,y,d,w,h,dep,c)->p.box(x+a*.75f,GROUND+y,z+d,w*.75f,h,dep,c);
            if(i==0)coral(q,i);else kelp(q,t+station*123);
            for(int j=0;j<3;j++){float a=Math.floorMod(t+station*547L+j*1060L,3200L)/3200f;
                float y=GROUND+.65f+a*4.55f,xx=x+.13f*(float)Math.sin(a*6.28+j),r=.08f+.04f*j;
                b(p,xx,y,z+.26f,r,r,r,0xffc5edf1);}
        }
    }
    static void draw3D(RideScenery theme,RideScenery3D.Boxes sink,long t,long duration,boolean extreme,double pulse){
        if(!supports(theme))return;
        Shape p=new Shape(){public void box(float x,float y,float z,float w,float h,float d,int c){sink.add(x,y,z,w,h,d,c);}public void floor(float x,float y,float z,float w,float h,float d,int c){sink.floor(x,y,z,w,h,d,c);}};background(p,theme,t,extreme);if(theme==RideScenery.VOLCANO)lavaRivers(p,t,extreme);
        if(theme==RideScenery.UNDERWATER&&extreme)underwaterVerge(p,t);
        long first=(long)Math.floor((Math.max(0,t)*SPEED-5)/SPACE);
        for(long n=first;n<=first+7;n++)for(int side:new int[]{-1,1}){
            Station st=station(n,side,t);
            if(st.z>=-5&&st.z<=46)near(p,theme,st,t);
        }
    }
    private record ForegroundBox(float x,float y,float z,float w,float h,float d,int color){}
    static double foregroundDepthFactor(float z){return 9.0/(9.0+Math.max(0,z));}
    static double foregroundGroundY(int hy,int near,float z){return hy+(near-hy)*foregroundDepthFactor(z);}
    static double foregroundRoadEdge(double max,double f){return max*(.055+1.02*f);}
    private static int foregroundX(float x,int cx,double max,double f){
        double offset=foregroundRoadEdge(max,f)+(Math.abs(x)-1.75)*max*.22*f;
        return cx+(int)Math.round(Math.copySign(offset,x));
    }
    private static int foregroundY(float y,float z,int hy,int near){
        double f=foregroundDepthFactor(z),unit=(near-hy)/(-GROUND)*f;
        return (int)Math.round(foregroundGroundY(hy,near,z)-(y-GROUND)*unit);
    }
    private static int alpha(int color,double f){return ((int)(255*Math.max(0,Math.min(1,f)))<<24)|(color&0xffffff);}
    /** Front face and a projected ground-facing top, so pools, lava flows
     * and vents have depth rather than looking like floating tiny symbols. */
    private static void foregroundProject(RideScenery.Paint p,ForegroundBox b,int cx,int hy,int near,double max,double opacity){
        if(b.z<-.1f)return;
        float z=b.z,z2=b.z+b.d;
        double f=foregroundDepthFactor(z),g=foregroundDepthFactor(z2);
        int x=foregroundX(b.x,cx,max,f),x2=foregroundX(b.x+b.w,cx,max,f);
        int y=foregroundY(b.y+b.h,z,hy,near),y2=foregroundY(b.y,z,hy,near);
        // Perspective side of each solid: draw far-to-near slices between
        // the inner front and back edges, giving basalt and vents real depth.
        int innerFront=b.x<0?x2:x;
        int innerBack=foregroundX(b.x<0?b.x+b.w:b.x,cx,max,g);
        int farTop=foregroundY(b.y+b.h,z2,hy,near),farBottom=foregroundY(b.y,z2,hy,near);
        int slices=Math.min(8,Math.max(1,Math.abs(innerBack-innerFront)));
        for(int j=0;j<slices;j++){
            double k=j/(double)slices,l=(j+1.0)/slices;
            int sx=(int)Math.round(innerBack+(innerFront-innerBack)*k),ex=(int)Math.round(innerBack+(innerFront-innerBack)*l);
            int yy=(int)Math.round(farTop+(y-farTop)*(k+l)*.5),yb=(int)Math.round(farBottom+(y2-farBottom)*(k+l)*.5);
            if(ex!=sx&&yb>yy)p.rect(Math.min(sx,ex),yy,Math.abs(ex-sx),yb-yy,alpha(mix(b.color,0xff322634,.30),opacity));
        }
        if(b.y+b.h<.9f){
            int a=foregroundX(b.x,cx,max,g),a2=foregroundX(b.x+b.w,cx,max,g),by=foregroundY(b.y+b.h,z2,hy,near);
            int n=Math.max(1,Math.min(10,y-by));
            int color=alpha(mix(b.color,0xffffc3a1,.12),opacity);
            for(int j=0;j<n;j++){
                double k=j/(double)n,l=(j+1)/(double)n;
                int l0=(int)Math.round(a+(x-a)*k),r0=(int)Math.round(a2+(x2-a2)*k),
                    yy=(int)Math.round(by+(y-by)*k),yy2=(int)Math.round(by+(y-by)*l);
                p.rect(Math.min(l0,r0),yy,Math.max(1,Math.abs(r0-l0)),Math.max(1,yy2-yy),color);
            }
        }
        p.rect(Math.min(x,x2),y,Math.max(1,Math.abs(x2-x)),Math.max(1,y2-y),alpha(b.color,opacity));
    }
    private static void volcanoForegroundDetail(Shape p,int variant,long time){
        switch(variant){
            case 0->{
                b(p,-.61f,0,.38f,.31f,.23f,.39f,0xff66535a);b(p,.60f,0,-.57f,.26f,.34f,.29f,0xff59454c);
                b(p,0,.38f,-.255f,.18f,.35f,.055f,0xff75636a);
            }
            case 1->{
                b(p,0,.20f,0,.11f,.015f,1.19f,0xffffc15c);b(p,-.36f,.20f,.15f,.48f,.015f,.09f,LAVA);
                b(p,.56f,.04f,-.57f,.35f,.16f,.30f,ROCK);
            }
            case 2->{
                b(p,-.50f,1.47f,-.34f,.25f,.30f,.07f,0xff745d62);b(p,.49f,.18f,-.34f,.25f,.43f,.07f,BASALT);
                b(p,0,2.14f,0,.57f,.15f,.47f,0xff69565e);
            }
            case 3->{
                b(p,0,.03f,-.65f,.15f,.055f,.73f,LAVA);
                for(int j=0;j<3;j++){float f=Math.floorMod(time+j*460L,1600L)/1600f;
                    b(p,.10f+(float)Math.sin(f*4+j)*.12f,.88f+f*1.15f,.06f,.19f+f*.20f,.19f,.21f+f*.12f,mix(0xffa88c86,0xff785d63,f));}
            }
            case 4->{
                b(p,0,1.85f,-.37f,.43f,.14f,.30f,HOT);b(p,0,.10f,-.86f,.53f,.035f,.56f,HOT);
                b(p,-.47f,.0f,-.53f,.32f,.27f,.28f,0xff5f4a50);
            }
            default->{
                b(p,0,1.15f,0,.21f,.26f,.18f,0xffdb9a85);b(p,.52f,0,-.40f,.32f,.28f,.39f,BASALT);
                b(p,-.54f,0,.41f,.26f,.19f,.27f,ROCK);
            }
        }
    }
    /** Volcano 2D foreground only. The caller retains its existing distant
     * volcano silhouettes, sky, terrain and background effects unchanged. */
    static void drawVolcanoForeground2D(RideScenery.Paint out,int w,int h,long time){
        if(w<12||h<12)return;
        RideScenery.Paint p=(x,y,bw,bh,c)->{
            int x0=Math.max(0,x),top=Math.max(0,y),x1=Math.min(w,x+bw),bottom=Math.min(h,y+bh);
            if(x1>x0&&bottom>top)out.rect(x0,top,x1-x0,bottom-top,c);
        };
        int cx=w/2,hy=h*35/100,near=h*78/100;double max=Math.min(w*.45,h*.69);
        var boxes=new java.util.ArrayList<ForegroundBox>(200);
        long first=(long)Math.floor((Math.max(0,time)*SPEED)/SPACE)-1;
        for(long n=first;n<=first+6;n++)for(int side:new int[]{-1,1}){
            Station st=station(n,side,time);
            if(st.z< -1.5f||st.z>48)continue;
            Shape gather=(x,y,z,bw,bh,d,c)->boxes.add(new ForegroundBox(side*NEAR_CENTER+x,GROUND+y,st.z+z,bw,bh,d,c));
            int variant=RideScenery.scenicVariant(st.index,side,6,RideScenery.VOLCANO.ordinal());
            volcanoNear(gather,variant,time);
            volcanoForegroundDetail(gather,variant,time+st.index*131);
        }
        boxes.sort(java.util.Comparator.comparingDouble(ForegroundBox::z).reversed());
        for(var b:boxes){
            double fade=Math.max(0,Math.min(1,(48-b.z)/11.0));
            double opacity=fade*fade*(3-2*fade);
            if(opacity>=1.0/255.0)foregroundProject(p,b,cx,hy,near,max,opacity);
        }
    }

}
