package uk.bendiebuildstudios.partygames;

/** A continuous closed Nether cavern. Native blocks add actual resource-pack
 * textures; a sealed dark structural shell prevents third-person sky leakage. */
final class RideNetherScenery {
    private static final float G=-1.72f,LEFT=-8.5f,RIGHT=8.5f,REAR=-20f,FRONT=48f,
        BOTTOM=G-3.3f,TOP=7.1f,LAVA_Y=G-2.05f;
    private static final int BLACKSTONE=0xff292329,CRUST=0xff3f282e,ROCK=0xff532f37,
        LAVA_BACK=0xffa84623,TRACK=0xff382d33;
    private static final int[] SIDES={-1,1};
    private RideNetherScenery(){}
    private static void b(RideScenery3D.Boxes p,float x,float y,float z,float w,float h,float d,int c){p.add(x,y,z,w,h,d,c);}
    private static void v(RideAdventureRoutes.Blocks p,String id,float x,float y,float z){p.block("minecraft:"+id,x,y,z);}
    private static int index(float distance,float step){return (int)Math.floor(distance/step);}
    static void draw(RideScenery3D.Boxes p,RideAdventureRoutes.Blocks blocks,float travel,long time){
        float width=RIGHT-LEFT,len=FRONT-REAR,wallHeight=TOP-BOTTOM;
        // The old shell began above the lava, with a one-block horizontal gap
        // and no rear wall. All six planes now directly meet/overlap, including
        // the entire third-person camera range; no neutral/white sky fill.
        b(p,LEFT,BOTTOM,REAR,width,.28f,len,BLACKSTONE);
        b(p,LEFT,BOTTOM,REAR,.26f,wallHeight+.18f,len,BLACKSTONE);
        b(p,RIGHT-.26f,BOTTOM,REAR,.26f,wallHeight+.18f,len,BLACKSTONE);
        b(p,LEFT,BOTTOM,REAR,width,wallHeight+.18f,.26f,BLACKSTONE);
        b(p,LEFT,BOTTOM,FRONT-.26f,width,wallHeight+.18f,.26f,BLACKSTONE);
        b(p,LEFT,TOP,REAR,width,.18f,len,BLACKSTONE);
        // The lava fallback visibly meets the cavern walls and end caps.
        // True animated vanilla fluid is tiled over the complete open channels.
        b(p,LEFT,LAVA_Y-1f,REAR,width,.12f+1f,len,LAVA_BACK);
        b(p,LEFT,LAVA_Y+.10f,REAR,width,.018f,len,0xffcc6528);
        p.floor(-2,G-.15f,REAR,4,.15f,len,TRACK);
        // Continuous rocky banks cover most of the giant orange rectangle,
        // with a narrower real-lava river between ledges and walls.
        for(int s:SIDES){
            float inner=s<0?-3.10f:2f,outer=s<0?LEFT:6.15f;
            b(p,inner,LAVA_Y+.05f,REAR,1.1f,1.22f,len,CRUST);
            b(p,outer,LAVA_Y+.05f,REAR,2.35f,.75f,len,ROCK);
            // Overlapping low dark wainscot joins the outer rocky bank to the wall.
            float edge=s<0?LEFT:RIGHT-.46f;
            b(p,edge,LAVA_Y,REAR,.46f,2.88f,len,CRUST);
            b(p,edge,2.55f,REAR,.46f,4.4f,len,0xff302329);
            // Four continuous 1-block fluid rows; each short run uses the
            // animated native sprite with one texel tile per actual block.
            for(int row=0;row<4;row++){
                float x=s<0?-7.04f+row:3.10f+row;
                for(int z=-20;z<48;z+=16)v(blocks,"lava[run="+Math.min(16,48-z)+"]",x,LAVA_Y-.75f,z);
            }
        }
        int first=index(travel-9,8);
        for(int i=first;i<=first+7;i++){
            float z=i*8-travel;
            for(int side:SIDES){
                float curb=side<0?-3f:2f,outer=side<0?-7.9f:6.9f,mid=side<0?-5.0f:4.0f;
                int n=Math.floorMod(i*5+(side>0?2:0),6);
                // Real textured coping along the moving rocky ledge.
                for(int k=0;k<3;k++)v(blocks,k==1&&n%2==0?"magma_block":"blackstone",curb,G-.95f,z+k*2.55f);
                switch(n){
                    case 0->fortress(p,blocks,side,curb,outer,z);
                    case 1->basalt(p,blocks,side,outer,mid,z);
                    case 2->forest(p,blocks,side,outer,z,false);
                    case 3->falls(p,blocks,side,outer,z);
                    case 4->forest(p,blocks,side,outer,z,true);
                    default->soulValley(p,blocks,side,outer,mid,z);
                }
                // A heavy upper ledge and exposed rough rock strata give depth,
                // rather than a featureless flat side wall.
                float wallX=side<0?LEFT+.22f:RIGHT-.95f;
                float h=1.0f+Math.floorMod(i+side*7,4)*.45f;
                b(p,wallX,TOP-h-.12f,z+.12f,.72f,h,7.75f,CRUST);
                b(p,wallX,TOP-h-.25f,z+.35f,.88f,.16f,7.28f,ROCK);
            }
        }
    }
    private static void fortress(RideScenery3D.Boxes p,RideAdventureRoutes.Blocks b,int side,float curb,float outer,float z){
        // A faceted fort wall with real textured brick pillars, crenellations,
        // arch silhouette and warm supported lantern (no floating black posts).
        float x=side<0?-4.1f:3.1f;
        b(p,x,G-.18f,z+.05f,1.05f,.28f,5.8f,CRUST);
        for(int j=0;j<3;j++){
            v(b,"nether_bricks",x,G,z+.12f+j*2.20f);
            v(b,"nether_bricks",x,G+1,z+.12f+j*2.20f);
        }
        for(int j=0;j<4;j++)v(b,"nether_bricks",x,G+2,z+.12f+j*1.43f);
        v(b,"nether_brick_fence[north=true,south=true]",x,G+3,z+.15f);
        v(b,"nether_brick_fence[north=true,south=true]",x,G+3,z+4.45f);
        v(b,"lantern[hanging=true]",x,G+1.12f,z+1.20f);
        v(b,"lantern[hanging=true]",x,G+1.12f,z+3.45f);
    }
    private static void basalt(RideScenery3D.Boxes p,RideAdventureRoutes.Blocks b,int side,float outer,float mid,float z){
        // Broad rooted basalt columns varying height and blackstone rubble.
        float x=side<0?-6.75f:5.75f;
        b(p,x-.20f,LAVA_Y+.1f,z+.1f,1.40f,1.05f,5.3f,CRUST);
        for(int j=0;j<3;j++)for(int y=0;y<2+(j==1?2:0);y++)
            v(b,j==1?"polished_basalt":"basalt",x,G-.75f+y,z+.25f+j*1.7f);
        v(b,"blackstone",x+(side<0?1:-1),G-.9f,z+1.0f);
        v(b,"blackstone",x+(side<0?1:-1),G-.9f,z+3.8f);
        v(b,"magma_block",mid,G-1.35f,z+5.1f);
    }
    private static void forest(RideScenery3D.Boxes p,RideAdventureRoutes.Blocks b,int side,float outer,float z,boolean warped){
        float x=side<0?-6.8f:5.8f;String stem=warped?"warped_stem":"crimson_stem",wart=warped?"warped_wart_block":"nether_wart_block",nylium=warped?"warped_nylium":"crimson_nylium";
        b(p,x-.18f,LAVA_Y+.02f,z+.05f,1.38f,1.03f,5.70f,warped?0xff25454a:ROCK);
        for(int j=0;j<2;j++){
            float zz=z+.7f+j*2.75f;
            v(b,nylium,x,G-.96f,zz);
            v(b,stem,x,G+.04f,zz);v(b,stem,x,G+1.04f,zz);
            v(b,wart,x,G+2.04f,zz);v(b,wart,x-side,G+2.04f,zz);
            v(b,wart,x,G+2.04f,zz+.95f);
            v(b,j==0?"shroomlight":warped?"warped_fungus":"crimson_fungus",j==0?x:x-side,G+(j==0?1.06f:.04f),zz+(j==0?.93f:.9f));
        }
    }
    private static void falls(RideScenery3D.Boxes p,RideAdventureRoutes.Blocks b,int side,float outer,float z){
        float x=side<0?-7.7f:6.7f,rock=side<0?x-.32f:x+1.0f;
        b(p,rock,LAVA_Y+.03f,z+.1f,.64f,5.74f,5.4f,ROCK);
        for(int j=0;j<4;j++)v(b,"netherrack",x-side,G-.82f+j,z+.25f);
        for(int j=0;j<5;j++)v(b,"lava[flowing=true]",x,LAVA_Y-.73f+j,z+2);
        v(b,"glowstone",x-side,G+3.18f,z+.25f);
        v(b,"magma_block",x-side,G-.9f,z+3.9f);
        v(b,"nether_quartz_ore",x-side,G+.10f,z+4.9f);
    }
    private static void soulValley(RideScenery3D.Boxes p,RideAdventureRoutes.Blocks b,int side,float outer,float mid,float z){
        float x=side<0?-6.75f:5.75f;
        b(p,x-.26f,LAVA_Y+.07f,z+.1f,1.56f,.93f,5.4f,0xff52463a);
        for(int j=0;j<4;j++)v(b,j%2==0?"soul_sand":"soul_soil",x,G-1.05f,z+.25f+j*1.3f);
        // Bone ribs embedded in the shore, not floating logs.
        v(b,"bone_block",x,G-.05f,z+1.25f);v(b,"bone_block",x,G+.95f,z+1.25f);
        v(b,"bone_block[axis=x]",x-side,G+.95f,z+1.25f);
        v(b,"bone_block",x,G-.05f,z+3.85f);v(b,"bone_block",x,G+.95f,z+3.85f);
        v(b,"soul_lantern",x,G-.05f,z+.25f);v(b,"nether_quartz_ore",x,G-.05f,z+4.9f);
    }
}
