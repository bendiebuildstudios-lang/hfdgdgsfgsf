package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A miniature-sized ride through full room sets rather than a rotating row of props.
 * Both presentations use the same absolute progress, six distinctive worlds and
 * unique subroom compositions. Scenery has no access to audio, chart or game state. */
final class ToyStoryRideRoute {
    private ToyStoryRideRoute(){}
    private static final double SPEED=.0064;
    private static final float FLOOR=-1.64f,NEAR=-20f,FAR=47f,LANE=1.85f;
    private static final int WHITE=0xfff6eee0,INK=0xff263140,WOOD=0xffac7549,RED=0xffd9574f,BLUE=0xff4d85bd,YELLOW=0xffefc34c,GREEN=0xff82b953,PURPLE=0xff946fbd;
    private record Palette(int sky,int floor,int wall,int trim,int accent,int ceiling){}
    private static final Palette[] PALETTES={
        new Palette(0xff80bde3,0xffc49b65,0xff8cc6e9,0xffead8b7,0xff4277bb,0xfff4e5cc),
        new Palette(0xffdca66e,0xffbf8851,0xffdca36e,0xff7d4833,0xffb94e36,0xfff5c285),
        new Palette(0xff253053,0xff44305c,0xff2f2854,0xffa865b0,0xff5ee5e6,0xff222139),
        new Palette(0xff101d3e,0xff55627c,0xff152442,0xffb6d2df,0xff71dce8,0xff121d38),
        new Palette(0xff9ad7ed,0xff88ba82,0xff8fcbe0,0xffffd969,0xffe15a68,0xffc4e8f4),
        new Palette(0xff5976ad,0xffb78e70,0xff8798c7,0xffffd899,0xff7ab8cf,0xffc5bdd7)
    };
    private record Box(float x,float y,float z,float w,float h,float d,int c){}
    private record Prop(float at,List<Box> boxes,String unique,List<Box> alternate){}
    private record Set(List<Prop> props){}
    private static final Set[][] CACHE=new Set[6][4];
    @FunctionalInterface private interface Sink{void add(float x,float y,float z,float w,float h,float d,int c);default void floor(float x,float y,float z,float w,float h,float d,int c){add(x,y,z,w,h,d,c);}}
    static int rooms(long duration){double length=Math.max(108,Math.max(1,duration)*SPEED);return Math.max(6,Math.min(24,(int)(length/42)));}
    static double span(long duration){return Math.max(108,Math.max(1,duration)*SPEED)/rooms(duration);}
    static int room(long t,long duration){return Math.min(rooms(duration)-1,Math.max(0,(int)(Math.max(0,t)*SPEED/span(duration))));}
    static int chapter(int room,int count){return Math.max(0,Math.min(5,room*6/Math.max(1,count)));}
    private static int variant(int index,int count){int family=chapter(index,count),start=(int)Math.ceil(family*count/6.0);return Math.floorMod(index-start,4);}
    private static int shade(int c,double f){return 0xff000000|((int)(((c>>16)&255)*f)<<16)|((int)(((c>>8)&255)*f)<<8)|(int)((c&255)*f);}
    private static int mix(int a,int b,double f){f=Math.max(0,Math.min(1,f));return 0xff000000|((int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f)<<16)|((int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    private static void b(Sink p,float x,float y,float z,float w,float h,float d,int c){if(w>0&&h>0&&d>0)p.add(x,y,z,w,h,d,c);}
    private static void obj(Sink p,float x,float y,float z,float w,float h,float d,int c){b(p,x-w/2,y,z-d/2,w,h,d,c);}
    private static void ball(Sink p,float x,float y,float z,float radius,int c){
        for(int i=-2;i<=2;i++){float r=(float)Math.sqrt(1-i*i*.16)*radius;obj(p,x,y+i*radius*.37f,z,r*2,radius*.38f,r*2,shade(c,.78+.055*(i+2)));}
    }
    @FunctionalInterface private interface Model{void build(Sink p);}
    private static void prop(List<Prop> set,float at,float x,float size,Model model){
        var boxes=new ArrayList<Box>();model.build((a,y,z,w,h,d,c)->boxes.add(new Box(x+a*size,FLOOR+y*size,z*size,w*size,h*size,d*size,c)));set.add(new Prop(at,List.copyOf(boxes),null,List.of()));
    }
    private static void characterProp(List<Prop> set,float at,float x,float size,String unique,Model model,Model alternate){
        var primary=new ArrayList<Prop>();var fallback=new ArrayList<Prop>();prop(primary,at,x,size,model);prop(fallback,at,x,size,alternate);
        set.add(new Prop(at,primary.get(0).boxes,unique,fallback.get(0).boxes));
    }
    private static void cube(Sink p,float x,float y,float z,float size,int c,int glyph){
        obj(p,x,y,z,size,size,size,c);
        float face=z-size*.51f;
        obj(p,x,y+size*.08f,face,size*.84f,size*.84f,.045f,shade(c,.75));
        obj(p,x,y+size*.16f,face-.032f,size*.68f,size*.68f,.035f,WHITE);
        float u=size/7f;String[] rows=LETTERS[Math.floorMod(glyph,LETTERS.length)];
        // Front face is viewed looking +Z, camera-right is -X.
        for(int j=0;j<5;j++){
            String row=rows[j];int k=0;while(k<5){
                if(row.charAt(k)=='0'){k++;continue;}int end=k+1;while(end<5&&row.charAt(end)=='1')end++;
                float local=((k+end-1)*.5f-2)*u;
                obj(p,x-local,y+size*.16f+(4-j)*u,face-.070f,(end-k)*u*.94f,u*.88f,.038f,c);k=end;
            }
        }
        for(int side:new int[]{-1,1})cubeSide(p,x,y,z,size,c,glyph,side);
    }
    private static final String[][] LETTERS={
        {"01110","10001","11111","10001","10001"},
        {"11110","10001","11110","10001","11110"},
        {"01111","10000","10000","10000","01111"},
        {"11111","00100","00100","00100","00100"},
        {"00000","01010","00000","01010","00000"}
    };
    private static void cubeSide(Sink p,float x,float y,float z,float size,int c,int glyph,int side){
        float face=x+side*size*.51f,u=size/7f;
        obj(p,face,y+size*.08f,z,.045f,size*.84f,size*.84f,shade(c,.75));
        obj(p,face+side*.032f,y+size*.16f,z,.035f,size*.68f,size*.68f,WHITE);
        String[] rows=LETTERS[Math.floorMod(glyph,LETTERS.length)];
        // Looking in from +X, the screen's horizontal axis is -Z; 
        // viewed from -X it is +Z. Reverse world-Z accordingly, not the letter.
        for(int j=0;j<5;j++){
            String row=rows[j];int k=0;while(k<5){
                if(row.charAt(k)=='0'){k++;continue;}int end=k+1;while(end<5&&row.charAt(end)=='1')end++;
                float local=((k+end-1)*.5f-2)*u;
                obj(p,face+side*.070f,y+size*.16f+(4-j)*u,z-side*local,.038f,u*.88f,(end-k)*u*.94f,c);k=end;
            }
        }
    }
    private static void bed(Sink p,int n){
        // Oversized mattress and quilt form a long continuous familiar room silhouette.
        for(int s:new int[]{-1,1})for(float z:new float[]{-2.8f,2.8f})obj(p,s*1.8f,0,z,.36f,.85f,.36f,WOOD);
        obj(p,0,.74f,0,4.1f,.42f,6.2f,WOOD);obj(p,0,1.16f,0,3.92f,.51f,5.95f,WHITE);
        obj(p,0,1.68f,1.08f,3.95f,.21f,3.68f,n%2==0?BLUE:RED);
        for(int i=0;i<5;i++)obj(p,0,1.90f,-.48f+i*.72f,3.86f,.033f,.10f,WHITE);
        obj(p,0,1.68f,-2.04f,3.1f,.36f,1.05f,0xfff4e4a4);
        obj(p,0,.75f,-3.04f,4.15f,2.76f,.39f,shade(WOOD,.82));
        for(int s:new int[]{-1,1}){obj(p,s*1.91f,.74f,-3.07f,.38f,3.04f,.46f,WOOD);ball(p,s*1.91f,3.82f,-3.07f,.22f,YELLOW);}
    }
    private static void dresser(Sink p,int n){
        obj(p,0,0,0,4.5f,3.4f,2.3f,WOOD);obj(p,0,3.4f,0,4.76f,.23f,2.55f,shade(WOOD,1.12));
        for(int j=0;j<3;j++){obj(p,0,.20f+j*1.02f,-1.19f,4.12f,.88f,.1f,shade(WOOD,.82));for(int s:new int[]{-1,1})obj(p,s*1.05f,.56f+j*1.02f,-1.30f,.27f,.19f,.15f,YELLOW);}
        for(int i=0;i<3;i++){float h=1.05f+i*.18f;obj(p,-1.19f+i*.48f,3.63f,-.32f,.36f,h,.65f,new int[]{BLUE,RED,GREEN}[i]);}
        obj(p,1.28f,3.63f,.22f,.46f,.22f,.46f,INK);obj(p,1.28f,3.85f,.22f,.15f,1.18f,.15f,YELLOW);obj(p,1.28f,4.78f,.22f,1.18f,.55f,1.18f,WHITE);
    }
    private static final int LUXO_YELLOW=0xfff4cc3f,LUXO_BLUE=0xff376cb5,LUXO_RED=0xffcc2b35;
    private static final String[] STAR={"000010000","000111000","000111000","111111111","011111110","001111100","001101100","011000110","010000010"};
    private static void ballToy(Sink p,int n){
        // Volumetric yellow toy ball; two bright blue equatorial slices wrap all
        // the way around it. Red five-pointed stars are embossed on the near
        // and inward side surfaces so the emblem remains visible from the ride.
        float cy=1.25f,r=1.23f,dy=r*2/11f;
        for(int j=-5;j<=5;j++){
            float rr=(float)Math.sqrt(Math.max(.03,1-j*j/36.0))*r;
            int c=Math.abs(j)<=1?LUXO_BLUE:LUXO_YELLOW;
            obj(p,0,cy+j*dy-dy/2,0,rr*2,dy+.015f,rr*2,j==0?LUXO_BLUE:shade(c,.84+(.16*(j+5)/10)));
        }
        for(int plane:new int[]{-1,0,1})for(int j=0;j<9;j++){
            float yy=cy+(4-j)*.145f,offset=(float)Math.sqrt(Math.max(.2,r*r-(yy-cy)*(yy-cy)))+.032f;
            float panelW=(float)Math.sqrt(Math.max(.15,1-(j-4)*(j-4)/23.0))*1.40f;
            if(plane==0)obj(p,0,yy-.077f,-offset,panelW,.155f,.045f,LUXO_YELLOW);
            else obj(p,plane*offset,yy-.077f,0,.045f,.155f,panelW,LUXO_YELLOW);
            String row=STAR[j];int k=0;while(k<9){
                if(row.charAt(k)=='0'){k++;continue;}int end=k+1;while(end<9&&row.charAt(end)=='1')end++;
                float u=((k+end-1)*.5f-4)*.125f,ww=(end-k)*.128f;
                if(plane==0)obj(p,u,yy-.069f,-offset-.04f,ww,.142f,.045f,LUXO_RED);
                else obj(p,plane*(offset+.04f),yy-.069f,u,.045f,.142f,ww,LUXO_RED);
                k=end;
            }
        }
    }
    /** Actual moving under-bed tunnel: four legs, mattress, quilt and open
     * front/rear. All central surfaces remain above the gameplay sightline. */
    private static void underBed(Sink p,float z,int v){
        int quilt=v%2==0?BLUE:RED;
        for(int side:new int[]{-1,1})for(float dz:new float[]{-4.05f,4.05f}){
            float x=side*3.37f;
            obj(p,x,FLOOR,z+dz,.48f,5.35f,.48f,WOOD);
            obj(p,x,FLOOR+.13f,z+dz,.60f,.15f,.60f,shade(WOOD,.82));
            obj(p,x,3.48f,z+dz,.63f,.28f,.61f,shade(WOOD,1.16));
        }
        obj(p,0,3.62f,z,7.36f,.40f,9.12f,WOOD);
        obj(p,0,4.02f,z,7.16f,.56f,8.92f,WHITE);
        obj(p,0,4.59f,z+.50f,7.20f,.26f,7.68f,quilt);
        for(int j=0;j<7;j++)obj(p,0,4.85f,z-2.65f+j*.92f,7.04f,.04f,.15f,WHITE);
        obj(p,0,4.59f,z-3.22f,5.50f,.47f,1.15f,0xfff4e4a4);
        // Headboard and footboard are high above the moving ride, not barriers.
        obj(p,0,4.15f,z-4.57f,7.45f,1.25f,.42f,shade(WOOD,.82));
        obj(p,0,3.85f,z+4.57f,7.45f,.54f,.42f,WOOD);
        for(int side:new int[]{-1,1}){
            obj(p,side*3.56f,3.63f,z,.25f,.36f,8.98f,shade(WOOD,.87));
            obj(p,side*3.35f,5.38f,z-4.58f,.55f,.35f,.55f,WOOD);
        }
    }
    private static void train(Sink p,int n){
        for(int s:new int[]{-1,1})obj(p,s*.8f,.07f,0,.12f,.09f,5.4f,INK);
        for(int j=-2;j<=2;j++)obj(p,0,0,j,2.1f,.10f,.22f,WOOD);
        obj(p,0,.20f,0,1.76f,.58f,4.6f,RED);obj(p,0,.78f,-.75f,1.5f,.9f,2.3f,BLUE);obj(p,0,.78f,1.2f,1.5f,1.68f,1.36f,RED);
        obj(p,0,2.46f,1.2f,1.84f,.21f,1.60f,YELLOW);obj(p,0,1.68f,-1.45f,.43f,.65f,.43f,INK);obj(p,0,2.33f,-1.45f,.72f,.16f,.72f,INK);
        for(int s:new int[]{-1,1}){obj(p,s*.79f,1.40f,1.17f,.1f,.68f,.61f,0xffa1d7e5);for(int j=-1;j<=1;j++){obj(p,s*.95f,.20f,j*1.43f,.3f,.65f,.65f,INK);obj(p,s*1.12f,.39f,j*1.43f,.075f,.28f,.28f,YELLOW);}}
        obj(p,0,.19f,-2.39f,1.90f,.34f,.3f,YELLOW);
    }
    private static void western(Sink p,int n){
        int wall=n%2==0?0xffb27849:0xffc7965d;obj(p,0,0,0,4.8f,3.2f,2.4f,wall);
        for(int j=-2;j<=2;j++)obj(p,j*.92f,.02f,-1.22f,.075f,3.12f,.075f,shade(wall,.66));
        obj(p,0,3.20f,-.12f,5.0f,.20f,2.84f,WOOD);obj(p,0,3.40f,-1.05f,3.82f,.48f,.21f,shade(WOOD,.72));
        obj(p,0,3.49f,-1.18f,2.90f,.20f,.06f,YELLOW);
        for(int s:new int[]{-1,1}){obj(p,s*1.36f,1.16f,-1.25f,1.00f,.90f,.10f,0xff6f9bad);obj(p,s*1.36f,1.13f,-1.34f,.08f,.97f,.07f,WOOD);obj(p,s*2.1f,0,-2.02f,.21f,2.36f,.21f,WOOD);}
        obj(p,0,0,-1.25f,1.02f,1.59f,.10f,INK);obj(p,0,2.31f,-1.80f,4.76f,.17f,1.72f,shade(RED,.8));
        obj(p,0,.06f,-1.93f,5.06f,.18f,1.67f,shade(WOOD,.9));
    }
    private static void mesa(Sink p,int n){
        for(int i=0;i<4;i++)obj(p,0,i*.93f,0,5.5f-i*.82f,.93f,4.0f-i*.46f,shade(0xffb96a45,.70+i*.075));
        for(int s:new int[]{-1,1}){obj(p,s*2.35f,0,-1.8f,.38f,1.88f,.38f,GREEN);obj(p,s*2.13f,.83f,-1.8f,.80f,.25f,.37f,GREEN);obj(p,s*2.00f,.83f,-1.8f,.25f,.71f,.37f,GREEN);}
    }
    private static void claw(Sink p,int n){
        obj(p,0,0,0,3.65f,.93f,2.45f,0xff773c98);obj(p,0,4.0f,0,3.65f,.26f,2.45f,0xff773c98);
        for(int s:new int[]{-1,1})for(int z:new int[]{-1,1})obj(p,s*1.66f,.93f,z*1.06f,.24f,3.07f,.24f,0xff70e0ee);
        // Open front and side windows show the physical prizes rather than a flat solid box.
        obj(p,0,.93f,1.15f,3.20f,3.07f,.10f,0xff303551);
        obj(p,0,3.79f,0,3.12f,.10f,2.0f,0xffbf83ca);obj(p,0,3.23f,0,.19f,.58f,.19f,WHITE);
        for(int s:new int[]{-1,1})obj(p,s*.25f,3.02f,0,.16f,.32f,.18f,WHITE);
        for(int i=0;i<3;i++){float x=(i-1)*.83f;ball(p,x,1.48f,.08f,.48f,i%2==0?GREEN:PURPLE);obj(p,x,1.47f,-.41f,.55f,.16f,.10f,WHITE);for(int j=-1;j<=1;j++)obj(p,x+j*.16f,1.49f,-.49f,.06f,.09f,.08f,INK);}
        obj(p,0,.40f,-1.26f,1.05f,.28f,.12f,YELLOW);
    }
    private static void alien(Sink p,int n){
        obj(p,0,0,0,2.7f,.22f,2.3f,BLUE);obj(p,0,.22f,0,1.6f,1.05f,1.28f,BLUE);
        for(int s:new int[]{-1,1}){obj(p,s*1.02f,.73f,0,.54f,.55f,.55f,GREEN);obj(p,s*.57f,.22f,-.24f,.66f,.28f,.76f,BLUE);}
        ball(p,0,1.82f,0,1.02f,GREEN);for(int s:new int[]{-1,1})obj(p,s*1.02f,1.74f,0,.45f,.42f,.45f,GREEN);
        for(int j=-1;j<=1;j++){obj(p,j*.48f,2.08f,-.86f,.44f,.32f,.10f,WHITE);obj(p,j*.48f,2.13f,-.94f,.13f,.20f,.08f,INK);}
        obj(p,0,1.66f,-.99f,.63f,.11f,.08f,INK);obj(p,0,2.71f,0,.15f,.51f,.15f,GREEN);ball(p,0,3.22f,0,.23f,GREEN);
    }
    private static void cabinet(Sink p,int n){
        obj(p,0,0,0,2.22f,3.52f,1.65f,n%2==0?PURPLE:BLUE);obj(p,0,1.36f,-.86f,1.82f,1.32f,.13f,INK);
        for(int i=0;i<3;i++){obj(p,(i-1)*.46f,1.64f+(i%2)*.38f,-.94f,.26f,.29f,.04f,new int[]{GREEN,YELLOW,RED}[i]);}
        obj(p,0,1.26f,-1.03f,2.05f,.15f,.61f,0xff536d95);obj(p,-.55f,1.40f,-1.15f,.09f,.28f,.09f,INK);ball(p,-.55f,1.7f,-1.15f,.12f,RED);
        for(int j=0;j<3;j++)obj(p,.10f+j*.27f,1.42f,-1.18f,.17f,.08f,.15f,new int[]{YELLOW,GREEN,RED}[j]);
        obj(p,0,3.06f,-.86f,1.92f,.34f,.10f,0xff84e9ec);
    }
    private static void rocket(Sink p,int n){
        obj(p,0,.25f,0,1.82f,3.64f,1.82f,WHITE);for(int i=0;i<4;i++)obj(p,0,3.89f+i*.38f,0,1.72f-i*.38f,.39f,1.72f-i*.38f,RED);
        obj(p,0,2.28f,-.94f,.93f,.79f,.11f,0xff455999);obj(p,0,2.37f,-1.02f,.70f,.60f,.06f,0xff95d9e8);
        for(int s:new int[]{-1,1}){obj(p,s*1.1f,.22f,0,.45f,1.48f,1.40f,RED);obj(p,s*.98f,1.70f,0,.30f,.58f,1.08f,RED);}
        obj(p,0,0,0,1.06f,.27f,1.06f,INK);obj(p,0,-.12f,0,.64f,.35f,.64f,0xfff1b66d);
    }
    private static void spaceRanger(Sink p,int n){
        // Original stylized space-suit toy silhouette: white, green and violet.
        for(int s:new int[]{-1,1}){obj(p,s*.47f,.12f,-.14f,.64f,.42f,.84f,WHITE);obj(p,s*.47f,.54f,0,.55f,1.03f,.57f,PURPLE);obj(p,s*.99f,1.51f,0,.44f,.98f,.49f,WHITE);obj(p,s*.99f,1.51f,-.05f,.48f,.23f,.57f,GREEN);obj(p,s*1.22f,1.87f,.37f,.78f,.25f,.18f,PURPLE);}
        obj(p,0,1.47f,0,1.16f,1.08f,.86f,WHITE);obj(p,0,2.1f,-.46f,1.12f,.22f,.12f,GREEN);obj(p,0,1.77f,-.46f,.36f,.26f,.09f,BLUE);
        ball(p,0,2.73f,0,.62f,0xffe8b68b);obj(p,0,3.0f,.21f,1.26f,.32f,.75f,PURPLE);
        for(int s:new int[]{-1,1})obj(p,s*.19f,2.96f,-.56f,.12f,.09f,.06f,INK);obj(p,0,2.72f,-.59f,.33f,.09f,.06f,INK);
    }
    private static void planet(Sink p,int n){
        ball(p,0,3.7f,0,2.05f,n%2==0?0xff7196d9:0xffdf8b59);
        obj(p,0,3.62f,0,5.8f,.12f,1.15f,0xffceb59a);obj(p,0,3.62f,0,1.05f,.12f,4.9f,0xffc7c1ac);ball(p,-2.5f,5.2f,.4f,.47f,WHITE);
        for(int j=0;j<3;j++)obj(p,-1.2f+j*.9f,0,.8f,.65f,.28f,.72f,0xff8290aa);
    }
    private static void launchpad(Sink p,int n){
        obj(p,0,0,0,4.4f,.37f,3.5f,0xff65778b);
        for(int s:new int[]{-1,1}){obj(p,s*1.9f,.37f,.65f,.31f,4.3f,.31f,BLUE);obj(p,s*1.9f,4.67f,.65f,.53f,.18f,.53f,WHITE);obj(p,s*1.9f,.55f,-.4f,.12f,.12f,2f,0xff72e7e9);}
        for(int j=0;j<3;j++)obj(p,0,.39f,-1.36f+j*1.05f,3.42f,.045f,.10f,YELLOW);
        obj(p,0,4.62f,.65f,4.1f,.18f,.35f,WHITE);obj(p,0,3.2f,.65f,4.1f,.16f,.35f,BLUE);
    }
    private static void carnivalWheel(Sink p,int n){
        obj(p,0,0,0,3.3f,.25f,2.3f,WOOD);for(int s:new int[]{-1,1})obj(p,s*.93f,.25f,0,.32f,3.35f,.32f,RED);
        obj(p,0,3.60f,0,2.4f,.21f,.35f,RED);obj(p,0,3.62f,0,.34f,.34f,.70f,YELLOW);
        for(int j=0;j<8;j++){double a=j*Math.PI/4;float x=(float)Math.cos(a)*2.05f,y=3.72f+(float)Math.sin(a)*2.05f;obj(p,x,y-.26f,0,.43f,.52f,.32f,YELLOW);obj(p,x,y-.70f,-.10f,.77f,.53f,.76f,new int[]{BLUE,RED,GREEN,PURPLE}[j%4]);int k=4;for(int i=1;i<=k;i++)obj(p,x*i/k,3.72f+(y-3.72f)*i/k,0,.13f,.13f,.13f,WHITE);}
    }
    private static void slide(Sink p,int n){
        for(int s:new int[]{-1,1})obj(p,s*.85f,0,1.2f,.24f,3.32f,.24f,BLUE);
        obj(p,0,3.32f,1.2f,1.94f,.24f,1.72f,YELLOW);for(int j=0;j<6;j++)obj(p,0,3.33f-j*.50f,.35f-j*.62f,1.39f,.25f,.78f,RED);
        for(int j=0;j<6;j++)obj(p,0,.45f+j*.50f,2.12f,1.20f,.12f,.23f,WHITE);
        obj(p,0,0,-3.5f,2.35f,.18f,1.43f,GREEN);
    }
    private static void toyChest(Sink p,int n){
        obj(p,0,0,0,4.3f,1.7f,2.8f,WOOD);obj(p,0,1.70f,0,4.48f,.21f,2.95f,BLUE);
        obj(p,0,1.02f,-1.42f,3.80f,.22f,.11f,YELLOW);obj(p,0,.68f,-1.51f,.37f,.31f,.11f,INK);
        cube(p,-1.12f,1.91f,.18f,1.05f,RED,n);cube(p,.08f,1.91f,-.29f,1.0f,GREEN,n+1);ball(p,1.16f,2.48f,.25f,.64f,YELLOW);
    }
    private static void shelf(Sink p,int n){
        obj(p,0,0,.88f,4.5f,4.8f,.34f,WOOD);for(int s:new int[]{-1,1})obj(p,s*2.1f,0,0,.31f,4.8f,2.05f,WOOD);
        for(int j=0;j<3;j++){float y=j*1.52f+.16f;obj(p,0,y,0,4.35f,.19f,2.0f,WOOD);for(int i=0;i<5;i++){float h=.65f+(i*7+j+n)%5*.12f;obj(p,(i-2)*.70f,y+.19f,.1f,.55f,h,1.16f,new int[]{RED,BLUE,GREEN,PURPLE,YELLOW}[(i+j+n)%5]);}}
        obj(p,0,4.80f,0,4.5f,.23f,2.16f,WOOD);
    }
    private static void teddy(Sink p,int n){
        int fur=0xffaa7852;ball(p,0,1.23f,0,1.08f,fur);ball(p,0,2.72f,0,.85f,fur);for(int s:new int[]{-1,1}){ball(p,s*.88f,3.37f,0,.36f,fur);ball(p,s*1.0f,1.43f,0,.46f,fur);ball(p,s*.62f,.50f,-.52f,.49f,fur);obj(p,s*.27f,2.82f,-.82f,.16f,.19f,.11f,INK);}
        ball(p,0,2.53f,-.67f,.38f,0xffd6a779);obj(p,0,2.65f,-1.02f,.18f,.15f,.09f,INK);obj(p,0,1.98f,-.91f,.54f,.19f,.12f,RED);
    }
    private static Set build(int family,int variant){
        var set=new ArrayList<Prop>();int v=variant;float a=.16f+v*.025f,b=.47f-v*.018f,c=.78f+v*.012f;
        // Each family gets four deliberately different arrangements. Large landmarks
        // sit alone, with smaller objects opposite and long architecture behind them.
        switch(family){
            case 0->{
                switch(v){
                    case 0->{prop(set,a,-6.9f,1.32f,p->bed(p,0));prop(set,b,7.8f,1.25f,p->dresser(p,0));prop(set,c,-5.0f,1.08f,p->ballToy(p,0));}
                    case 1->{prop(set,a,6.6f,1.30f,p->bed(p,1));prop(set,b,-7.0f,1.3f,p->shelf(p,1));prop(set,c,5.0f,1.2f,p->{cube(p,-.84f,0,0,1.55f,RED,0);cube(p,.82f,0,0,1.55f,BLUE,1);cube(p,0,1.55f,.04f,1.38f,YELLOW,2);});}
                    case 2->{prop(set,a,-6.7f,1.25f,p->toyChest(p,2));characterProp(set,b,6.8f,1.3f,"teddy",p->teddy(p,2),p->toyChest(p,2));prop(set,c,-7.3f,1.2f,p->dresser(p,2));}
                    default->{prop(set,a,7.2f,1.30f,p->shelf(p,3));prop(set,b,-6.8f,1.35f,p->bed(p,1));prop(set,c,5.8f,1.12f,p->train(p,3));}
                }
            }
            case 1->{
                switch(v){
                    case 0->{prop(set,a,-7.7f,1.44f,p->mesa(p,0));prop(set,b,6.8f,1.42f,p->western(p,0));prop(set,c,-6.3f,1.4f,p->train(p,0));}
                    case 1->{prop(set,a,7.4f,1.55f,p->western(p,1));prop(set,b,-6.4f,1.55f,p->train(p,1));prop(set,c,8.0f,1.42f,p->mesa(p,1));}
                    case 2->{prop(set,a,-7.3f,1.48f,p->western(p,0));prop(set,b,8.0f,1.5f,p->mesa(p,2));prop(set,c,-6.6f,1.30f,p->{obj(p,0,0,0,3.4f,.18f,2.3f,WOOD);for(int j=-2;j<=2;j++)obj(p,j*.7f,.18f,0,.24f,1.75f,.24f,WOOD);obj(p,0,1.15f,0,3.15f,.18f,.23f,WOOD);for(int j=-1;j<=1;j++)ball(p,j*.9f,.52f,.7f,.47f,YELLOW);});}
                    default->{prop(set,a,7.0f,1.38f,p->train(p,3));prop(set,b,-7.7f,1.45f,p->mesa(p,3));prop(set,c,6.8f,1.42f,p->western(p,1));}
                }
            }
            case 2->{
                switch(v){
                    case 0->{prop(set,a,-6.2f,1.48f,p->claw(p,0));characterProp(set,b,7.1f,1.42f,"alien",p->alien(p,0),p->cabinet(p,0));prop(set,c,-6.0f,1.18f,p->cabinet(p,0));}
                    case 1->{prop(set,a,6.5f,1.45f,p->claw(p,1));prop(set,b,-6.7f,1.34f,p->cabinet(p,1));prop(set,c,7.5f,1.25f,p->{obj(p,0,0,0,3.6f,.85f,2.1f,PURPLE);obj(p,0,.85f,0,3.82f,.14f,2.25f,BLUE);for(int j=-1;j<=1;j++)ball(p,j*.94f,1.40f,.1f,.42f,new int[]{RED,GREEN,YELLOW}[j+1]);});}
                    case 2->{characterProp(set,a,-7.1f,1.55f,"alien",p->alien(p,2),p->cabinet(p,2));prop(set,b,6.7f,1.38f,p->claw(p,2));prop(set,c,-6.2f,1.2f,p->cabinet(p,2));}
                    default->{prop(set,a,6.2f,1.4f,p->cabinet(p,3));prop(set,b,-7.0f,1.5f,p->claw(p,3));characterProp(set,c,7.2f,1.48f,"alien",p->alien(p,3),p->cabinet(p,3));}
                }
            }
            case 3->{
                switch(v){
                    case 0->{prop(set,a,-6.7f,1.4f,p->rocket(p,0));prop(set,b,8.6f,1.25f,p->planet(p,0));characterProp(set,c,-6.8f,1.45f,"spaceRanger",p->spaceRanger(p,0),p->rocket(p,0));}
                    case 1->{characterProp(set,a,6.8f,1.45f,"spaceRanger",p->spaceRanger(p,1),p->rocket(p,1));prop(set,b,-7.6f,1.44f,p->launchpad(p,1));prop(set,c,8.1f,1.25f,p->planet(p,1));}
                    case 2->{prop(set,a,-8.0f,1.36f,p->planet(p,1));prop(set,b,6.4f,1.56f,p->rocket(p,2));prop(set,c,-7.1f,1.4f,p->launchpad(p,2));}
                    default->{prop(set,a,7.0f,1.45f,p->launchpad(p,3));characterProp(set,b,-6.6f,1.50f,"spaceRanger",p->spaceRanger(p,3),p->rocket(p,3));prop(set,c,6.9f,1.47f,p->rocket(p,3));}
                }
            }
            case 4->{
                switch(v){
                    case 0->{prop(set,a,-7.4f,1.30f,p->carnivalWheel(p,0));prop(set,b,6.6f,1.42f,p->slide(p,0));prop(set,c,-6.7f,1.30f,p->train(p,0));}
                    case 1->{prop(set,a,7.6f,1.32f,p->carnivalWheel(p,1));prop(set,b,-6.4f,1.38f,p->slide(p,1));prop(set,c,6.4f,1.24f,p->ballToy(p,1));}
                    case 2->{prop(set,a,-6.9f,1.45f,p->train(p,2));prop(set,b,7.4f,1.27f,p->carnivalWheel(p,2));prop(set,c,-6.2f,1.34f,p->{cube(p,-.9f,0,0,1.72f,GREEN,0);cube(p,.9f,0,0,1.72f,YELLOW,3);cube(p,0,1.72f,0,1.5f,RED,4);});}
                    default->{prop(set,a,6.4f,1.45f,p->slide(p,3));prop(set,b,-7.7f,1.35f,p->carnivalWheel(p,3));prop(set,c,6.7f,1.32f,p->toyChest(p,3));}
                }
            }
            default->{
                switch(v){
                    case 0->{prop(set,a,-7.0f,1.42f,p->toyChest(p,0));characterProp(set,b,6.8f,1.42f,"teddy",p->teddy(p,0),p->toyChest(p,0));prop(set,c,-7.3f,1.26f,p->shelf(p,0));}
                    case 1->{prop(set,a,7.2f,1.27f,p->shelf(p,1));prop(set,b,-6.8f,1.45f,p->toyChest(p,1));characterProp(set,c,6.8f,1.45f,"spaceRanger",p->spaceRanger(p,1),p->rocket(p,1));}
                    case 2->{characterProp(set,a,-6.7f,1.42f,"teddy",p->teddy(p,2),p->toyChest(p,2));prop(set,b,7.1f,1.32f,p->dresser(p,2));characterProp(set,c,-6.7f,1.45f,"alien",p->alien(p,2),p->cabinet(p,2));}
                    default->{prop(set,a,6.7f,1.35f,p->toyChest(p,3));characterProp(set,b,-6.8f,1.36f,"teddy",p->teddy(p,3),p->toyChest(p,3));prop(set,c,6.7f,1.30f,p->{cube(p,-.83f,0,0,1.56f,BLUE,3);cube(p,.83f,0,0,1.56f,YELLOW,4);cube(p,0,1.56f,0,1.38f,RED,0);});}
                }
            }
        }
        return new Set(List.copyOf(set));
    }
    private static Set set(int family,int variant){Set s=CACHE[family][variant];if(s==null)CACHE[family][variant]=s=build(family,variant);return s;}
    private static void clip(Sink p,float x,float y,float z,float w,float h,float d,int color){
        float lo=Math.max(NEAR,z),hi=Math.min(FAR,z+d);if(hi<=lo||w<=0||h<=0)return;
        // Keep the actual rail/hit corridor entirely clear. Floors and overhead doorways
        // do not collide with notes; all objects that overlap the lane are cut at its edge.
        if(y<FLOOR+.15f&&y+h<=FLOOR+.15f||y>=3.25f||x+w<=-LANE||x>=LANE){p.add(x,y,lo,w,h,hi-lo,color);return;}
        if(x< -LANE)p.add(x,y,lo,-LANE-x,h,hi-lo,color);
        if(x+w>LANE)p.add(LANE,y,lo,x+w-LANE,h,hi-lo,color);
    }
    private static void clipFloor(Sink p,float x,float y,float z,float w,float h,float d,int c){float lo=Math.max(NEAR,z),hi=Math.min(FAR,z+d);if(hi>lo&&w>0&&h>0)p.floor(x,y,lo,w,h,hi-lo,c);}
    private static float roomHeight(int family,boolean extreme){return family==0||family==5?8.1f:family==2?7.4f:extreme?14f:11.3f;}
    private static float roomWidth(int family,float width){return family==0||family==5?9.6f:width;}
    /** The annular transition wall fills the difference between adjacent
     * ceiling heights and wall widths, not the doorway or the note corridor. */
    private static void seam(Sink p,int from,int to,float z,float width,boolean extreme){
        float a=roomWidth(from,width),b=roomWidth(to,width),wa=Math.min(a,b),wb=Math.max(a,b);
        float ha=roomHeight(from,extreme),hb=roomHeight(to,extreme),lo=Math.min(ha,hb),hi=Math.max(ha,hb);
        int c=PALETTES[to].wall;
        if(wb-wa>.01f){
            clip(p,-wb-.08f,FLOOR-.19f,z-.075f,wb-wa+.08f,hi+.29f,.15f,c);
            clip(p,wa,FLOOR-.19f,z-.075f,wb-wa+.08f,hi+.29f,.15f,c);
        }
        if(hi-lo>.01f)clip(p,-wa-.08f,FLOOR+lo,z-.075f,2*wa+.16f,hi-lo+.10f,.15f,c);
    }
    /** Plain end extensions fill the entire rear/front view before and after
     * the finite route, independently of props and moving chapter decoration. */
    private static void extension(Sink p,int family,float start,float length,float width,boolean extreme){
        if(length<=0)return;Palette a=PALETTES[family];float h=roomHeight(family,extreme),w=roomWidth(family,width);
        clipFloor(p,-w-.08f,FLOOR-.19f,start,w*2+.16f,.14f,length,a.floor);
        clip(p,-w-.08f,FLOOR-.19f,start,.09f,h+.29f,length,a.wall);
        clip(p,w-.01f,FLOOR-.19f,start,.09f,h+.29f,length,a.wall);
        clip(p,-w-.08f,FLOOR+h,start,w*2+.16f,.10f,length,a.ceiling);
    }
    private static void shell(Sink p,int family,int v,float start,float length,float width,boolean extreme){
        Palette a=PALETTES[family];float h=roomHeight(family,extreme);
        float end=start+length;clipFloor(p,-width-.08f,FLOOR-.19f,start,width*2+.16f,.14f,length,a.floor);
        clip(p,-width-.08f,FLOOR-.19f,start,.09f,h+.29f,length,a.wall);clip(p,width-.01f,FLOOR-.19f,start,.09f,h+.29f,length,a.wall);
        clip(p,-width-.08f,h+FLOOR,start,width*2+.16f,.10f,length,a.ceiling);
        for(int side:new int[]{-1,1}){
            float left=side<0?-width:LANE;clipFloor(p,left,FLOOR-.045f,start,width-LANE,.04f,length,shade(a.floor,.86));
            float edge=side*width;float wx=side<0?edge:edge-.10f;
            // Architecture changes the room's silhouette, not just sky tint.
            switch(family){
                case 0,5->{
                    clip(p,wx,FLOOR,start,.10f,.38f,length,a.trim);
                    // Giant skirting and wallpaper panels, with alternating high windows/frames.
                    clip(p,wx,FLOOR+3.35f,start,.12f,.10f,length,shade(a.trim,.75));
                    for(int j=0;j<3;j++){float z=start+(j+.35f)*length/3;clip(p,wx,FLOOR+4.0f,z,.14f,2.0f,Math.min(3.6f,length*.17f),family==0?0xffeff7fa:0xfff4d7a0);clip(p,wx,FLOOR+4.84f,z,.19f,.10f,Math.min(3.6f,length*.17f),a.accent);}
                }
                case 1->{
                    // Long veranda, low plank siding and roofline; giant mesas remain visible behind.
                    clip(p,side<0?-width:width-2.1f,FLOOR+2.9f,start,2.1f,.18f,length,a.trim);
                    for(int j=0;j<4;j++){float z=start+(j+.2f)*length/4;clip(p,side<0?-width+.9f:width-1.12f,FLOOR,z,.22f,2.9f,.22f,a.trim);}
                    clip(p,wx,FLOOR+.37f,start,.11f,.13f,length,a.trim);
                }
                case 2->{
                    // Neon room with a checkered floor border and long dark ceiling soffits.
                    for(int j=0;j<9;j++){float z=start+j*length/9;clipFloor(p,side<0?-width:width-1.25f,FLOOR-.04f,z,1.25f,.035f,length/9,(j+v)%2==0?WHITE:INK);}
                    clip(p,wx,FLOOR+4.2f,start,.13f,.12f,length,a.accent);clip(p,wx,FLOOR+1.6f,start,.13f,.10f,length,a.trim);
                    clip(p,side<0?-width:width-2f,FLOOR+6.3f,start,2f,.15f,length,0xff17182b);
                }
                case 3->{
                    for(int j=0;j<12;j++){float z=start+(j+.35f)*length/12;float y=FLOOR+4+(float)((j*7+v*3)%8)*.61f;clip(p,wx,y,z,.14f,.10f,.10f,0xffd9f5ef);}
                    clip(p,wx,FLOOR+.8f,start,.11f,.15f,length,a.trim);
                    clip(p,side<0?-width:width-1.7f,FLOOR+2.9f,start,1.7f,.11f,length,0xff849bb8);
                }
                case 4->{
                    // Bunting and striped raised pavilion decks outside the lane.
                    for(int j=0;j<7;j++){float z=start+j*length/7;clip(p,wx,FLOOR+3.5f,z,.14f,.84f,length/7*.72f,(j+v)%2==0?a.accent:a.trim);}
                    clipFloor(p,side<0?-width:width-2f,FLOOR-.04f,start,2f,.04f,length,0xffe4ca98);
                }
            }
        }
        // Doorway reveals next architectural set; the high lintel never crosses note space.
        if(end>NEAR&&end<FAR+1){
            float pillar=family==2||family==3?1.0f:1.38f;
            for(int side:new int[]{-1,1}){float x=side<0?-3.15f-pillar:3.15f;clip(p,x,FLOOR,end-.25f,pillar,5.0f,.50f,a.trim);clip(p,x-.08f,2.8f,end-.31f,pillar+.16f,.29f,.62f,a.accent);}
            clip(p,-4.53f,3.40f,end-.28f,9.06f,.48f,.58f,a.trim);
            clip(p,-4.53f,3.88f,end-.24f,9.06f,.16f,.50f,a.accent);
        }
    }
    /** Fixed absolute schedule: same named model must be more than one complete
     * sightline apart. The alternative keeps the room dressed when a character
     * slot is already used nearby. No camera-dependent swapping or flicker. */
    static java.util.Set<Integer> unique2D(long duration){
        int count=rooms(duration);double length=span(duration);var result=new java.util.HashSet<Integer>();var last=new java.util.HashMap<String,Double>();
        for(int i=0;i<count;i++){int j=0;for(var prop:set(chapter(i,count),variant(i,count)).props()){
            if(prop.unique!=null){double at=(i+prop.at)*length,old=last.getOrDefault(prop.unique,-1000d);
                if(at-old>58){result.add(i*4+j);last.put(prop.unique,at);}}
            j++;
        }}return result;
    }
    private static void scenery(long time,long duration,boolean extreme,boolean shells,Sink sink){
        double length=span(duration);int count=rooms(duration);double t=Math.min(Math.max(0,time)*SPEED,count*length-.1);
        int first=Math.max(0,(int)Math.floor((t-4)/length)),last=Math.min(count-1,(int)Math.floor((t+FAR)/length));
        Sink p=(x,y,z,w,h,d,c)->clip(sink,x,y,z,w,h,d,c);
        float width=extreme?15f:12f;var unique=shells?java.util.Set.<Integer>of():unique2D(duration);
        for(int index=first;index<=last;index++){
            float start=(float)(index*length-t),span=(float)length;int family=chapter(index,count),v=variant(index,count);
            float roomWidth=shells&&(family==0||family==5)?9.6f:width;
            if(shells){shell(sink,family,v,start,span,roomWidth,extreme);if(index+1<count)seam(sink,family,chapter(index+1,count),start+span,width,extreme);}
            else{
                // 2D has moving dimensional doorway frames and side architecture but no full opaque shell.
                if(start+span>NEAR&&start+span<FAR){var a=PALETTES[family];p.add(-4.25f,FLOOR,start+span-.15f,1.1f,5.0f,.30f,a.trim);p.add(3.15f,FLOOR,start+span-.15f,1.1f,5.0f,.30f,a.trim);p.add(-4.25f,3.5f,start+span-.15f,8.5f,.50f,.30f,a.accent);}
                // 2D side walls are continuous screen-space shoulders, not huge
                // projected rectangles extending from a single depth.
            }
            boolean bedroom3D=shells&&(family==0||family==5);
            int propIndex=0;
            for(var prop:set(family,v).props()){
                float at=start+prop.at*span;
                // One full-scale bed spans the cart path in three bedroom arrangements.
                boolean tunnel=shells&&family==0&&((v==0||v==1)&&propIndex==0||v==3&&propIndex==1);
                if(tunnel)underBed(p,at,v);
                else for(Box o:(!shells&&prop.unique!=null&&!unique.contains(index*4+propIndex)?prop.alternate:prop.boxes)){float factor=bedroom3D?1f:extreme?1.08f:1f;float x=o.x*factor*(bedroom3D?.86f:1f),y=FLOOR+(o.y-FLOOR)*factor;
                    p.add(x,y,at+o.z,o.w*factor*(bedroom3D?.86f:1f),o.h*factor,o.d,o.c);}
                propIndex++;
            }
            if(extreme&&!bedroom3D){
                // Far silhouettes: full-size furniture/landscape extensions distinguish Extreme from ordinary 3D.
                float q=start+span*.38f,zz=start+span*.68f;var a=PALETTES[family];
                for(int side:new int[]{-1,1}){float x=side<0?-13.6f:11.7f;
                    if(family==0||family==5){p.add(x,FLOOR,q,1.9f,5.3f,3.2f,a.trim);for(int j=0;j<3;j++)p.add(x,FLOOR+.9f+j*1.38f,q,2.0f,.14f,3.2f,a.accent);}
                    else if(family==1){p.add(x,FLOOR,zz,2f,3.7f,3.7f,a.trim);p.add(x+.25f,FLOOR+3.7f,zz+.4f,1.5f,.77f,2.9f,a.wall);}
                    else if(family==2){p.add(x,FLOOR,q,1.9f,4.3f,2.4f,a.trim);p.add(x,FLOOR+3.72f,q,2.0f,.14f,2.4f,a.accent);}
                    else if(family==3){p.add(x,FLOOR,zz,1.9f,4.8f,.47f,a.trim);p.add(x,FLOOR+4.8f,zz,2.1f,.12f,.48f,a.accent);}
                    else {p.add(x,FLOOR,q,2f,2.5f,3.2f,a.trim);p.add(x,FLOOR+2.5f,q,2f,.35f,3.2f,a.accent);}
                }
            }
        }
        // End cap only beyond the sightline. Never a board in front of gameplay.
        if(shells){
            int firstFamily=chapter(Math.min(count-1,first),count),lastFamily=chapter(Math.max(0,last),count);
            float a=roomWidth(firstFamily,width),b=roomWidth(lastFamily,width);
            float start=(float)(first*length-t),endZ=(float)((last+1)*length-t);
            if(start>NEAR)extension(sink,firstFamily,NEAR,start-NEAR,width,extreme);
            if(endZ<FAR)extension(sink,lastFamily,endZ,FAR-endZ,width,extreme);
            sink.add(-a-.08f,FLOOR-.19f,NEAR,a*2+.16f,roomHeight(firstFamily,extreme)+.29f,.06f,PALETTES[firstFamily].wall);
            sink.add(-b-.08f,FLOOR-.19f,FAR-.06f,b*2+.16f,roomHeight(lastFamily,extreme)+.29f,.06f,PALETTES[lastFamily].wall);
        }
    }
    static void draw3D(RideScenery3D.Boxes target,long time,long duration,boolean extreme,double pulse){
        scenery(time,duration,extreme,true,new Sink(){public void add(float x,float y,float z,float w,float h,float d,int c){target.add(x,y,z,w,h,d,c);}public void floor(float x,float y,float z,float w,float h,float d,int c){target.floor(x,y,z,w,h,d,c);}});
    }
    private static int screenColor(long t,long duration,int channel){
        double length=span(duration),position=Math.max(0,t)*SPEED/length;int index=room(t,duration),count=rooms(duration);
        Palette a=PALETTES[chapter(index,count)],b=PALETTES[chapter(Math.min(count-1,index+1),count)];
        double fraction=Math.max(0,Math.min(1,(position-index-.84)/.16));fraction=fraction*fraction*(3-2*fraction);
        return mix(channel==0?a.sky:a.floor,channel==0?b.sky:b.floor,fraction);
    }
    static double perspective2D(float z){return 6.5/(6.5+Math.max(0,z));}
    static double ground2D(int horizon,int near,float z){return horizon+(near-horizon)*perspective2D(z);}
    static double edge2D(double max,double f){return max*(.075+.89*f);}
    static int toyX2D(float x,int cx,double max,double k){
        double edge=edge2D(max,k),a=Math.abs(x);
        double d=a<LANE?edge*a/LANE:edge+(a-LANE)*max*.135*k;
        return cx+(int)Math.round(Math.copySign(d,x));
    }
    static int toyY2D(float y,int horizon,int near,float z){
        double k=perspective2D(z),scale=(near-horizon)/2.65*k;
        return (int)Math.round(ground2D(horizon,near,z)-(y-FLOOR)*scale);
    }
    static void draw2D(RideScenery.Paint target,int w,int h,long t,long duration,double pulse){
        if(w<12||h<12)return;
        int[] budget={0};RideScenery.Paint p=(x,y,bw,bh,color)->{int l=Math.max(0,x),top=Math.max(0,y),r=Math.min(w,x+bw),bottom=Math.min(h,y+bh);if(r>l&&bottom>top&&budget[0]<1850){target.rect(l,top,r-l,bottom-top,color);budget[0]++;}};
        int horizon=h*35/100,cx=w/2,near=h*87/100;double max=Math.min(w*.32,h*.71);
        int sky=screenColor(t,duration,0),floor=screenColor(t,duration,1);
        for(int i=0;i<14;i++){int y=horizon*i/14,y2=horizon*(i+1)/14;p.rect(0,y,w,y2-y,mix(sky,shade(sky,.73),i/13.0));}
        p.rect(0,horizon,w,h-horizon,floor);
        // Continuous floor, darker inner planks and trim following the exact
        // shoulder curve. No far-side walls projected as enormous floating slabs.
        int step=Math.max(3,(h-horizon+83)/84),sideColor=shade(floor,.88),trim=shade(floor,.73);
        for(int y=horizon;y<h;y+=step){
            double f=(y-horizon)/(double)Math.max(1,near-horizon);
            int edge=(int)Math.round(edge2D(max,f)),left=Math.max(0,cx-edge),right=Math.min(w,cx+edge),height=Math.min(step,h-y);
            if(left>0){p.rect(0,y,left,height,sideColor);p.rect(left-Math.max(1,w/220),y,Math.max(1,w/220),height,trim);}
            if(right<w){p.rect(right,y,w-right,height,sideColor);p.rect(right,y,Math.max(1,w/220),height,trim);}
        }
        var boxes=new ArrayList<Box>();scenery(t,duration,false,false,(x,y,z,bw,bh,d,c)->boxes.add(new Box(x,y,z,bw,bh,d,c)));
        boxes.sort(Comparator.comparingDouble((Box q)->-(q.z+q.d*.5)));
        for(Box q:boxes){
            if(q.z+q.d<-.4f)continue;
            float z=Math.max(0,q.z);double k=perspective2D(z),k2=perspective2D(z+q.d);
            int l=toyX2D(q.x,cx,max,k),r=toyX2D(q.x+q.w,cx,max,k);
            int top=toyY2D(q.y+q.h,horizon,near,z),bottom=toyY2D(q.y,horizon,near,z);
            int fl=toyX2D(q.x,cx,max,k2),fr=toyX2D(q.x+q.w,cx,max,k2),ft=toyY2D(q.y+q.h,horizon,near,z+q.d),fb=toyY2D(q.y,horizon,near,z+q.d);
            if(q.x>=LANE&&fl<l)p.rect(fl,Math.min(top,ft),l-fl,Math.max(bottom,fb)-Math.min(top,ft),shade(q.c,.74));
            else if(q.x+q.w<=-LANE&&fr>r)p.rect(r,Math.min(top,ft),fr-r,Math.max(bottom,fb)-Math.min(top,ft),shade(q.c,.74));
            if(top>ft)p.rect(Math.min(l,fl),ft,Math.max(r,fr)-Math.min(l,fl),top-ft,shade(q.c,1.07));
            p.rect(l,top,Math.max(1,r-l),Math.max(1,bottom-top),q.c);
        }
    }
}
