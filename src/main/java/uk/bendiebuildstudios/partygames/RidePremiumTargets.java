package uk.bendiebuildstudios.partygames;
/** Original, deterministic fruit target models contained by the existing hitbox.
 * Each chart timestamp chooses a stable fruit; lane colors remain separate rims. */
final class RidePremiumTargets {
    private RidePremiumTargets(){}
    static int fruit(long ms,int lane){long h=ms*0x9e3779b97f4a7c15L+(lane+1)*0x632be59bd9b4e019L;h^=h>>>31;return (int)Math.floorMod(h,6L);}
    private static int rgb(int kind){return switch(kind){case 0->0xffd63f45;case 1->0xffef8a32;case 2->0xff55a75c;case 3->0xffe9c453;case 4->0xff90b850;default->0xff915fae;};}
    private static void disk(RideScenery.Paint p,int x,int y,int rx,int ry,int color){
        rx=Math.max(1,rx);ry=Math.max(1,ry);int rows=2*ry+1,bands=Math.min(rows,7);
        for(int i=0;i<bands;i++){int lo=i*rows/bands-ry,hi=(i+1)*rows/bands-ry,mid=(lo+hi-1)/2;int dx=(int)Math.round(rx*Math.sqrt(Math.max(0,1-mid*mid/(double)(ry*ry))));p.rect(x-dx,y+lo,2*dx+1,Math.max(1,hi-lo),color);}
    }
    static void draw2D(RideScenery.Paint p,int x,int y,int size,int kind,int laneColor){
        int h=Math.max(1,size/2),r=Math.max(1,(int)(size*.38)),q=Math.max(1,size/7);
        // Readable lane boundary uses the original red/blue ownership color,
        // not the fruit's skin. It also describes the unchanged hit region.
        p.rect(x-h-2,y-h-2,size+4,2,laneColor);p.rect(x-h-2,y+h,size+4,2,laneColor);
        p.rect(x-h-2,y-h,2,size,laneColor);p.rect(x+h,y-h,2,size,laneColor);
        int c=rgb(kind);
        switch(kind){
            case 0->{disk(p,x-q/2,y,r-q/2,r,c);disk(p,x+q/2,y,r-q/2,r,c);p.rect(x,y-r-1,q,q,0xff744a39);p.rect(x+q/2,y-r,q*2,q,0xff79b847);}
            case 1->{disk(p,x,y,r,r,c);p.rect(x-q,y-r-1,q*2,q,0xff609b4f);p.rect(x-r+q,y-q,q,q,0xffffc370);}
            case 2->{disk(p,x,y,r,r,0xff438b52);disk(p,x,y,r-q,r-q,0xffec6571);p.rect(x-q,y-q,Math.max(1,q/2),q,0xff382f36);p.rect(x+q,y,Math.max(1,q/2),q,0xff382f36);}
            case 3->{p.rect(x-r,y-q,q*2,q*2,c);p.rect(x-r+q,y,Math.max(1,r+q),q*2,c);p.rect(x+q,y-q,r,q*2,0xffe8c45c);p.rect(x+r-q,y-q*2,q,q,0xff816343);}
            case 4->{disk(p,x,y+q,r,Math.max(1,r-q),c);disk(p,x,y-q,Math.max(1,r-q),r,c);p.rect(x,y-r-q,q,q,0xff865a37);}
            default->{disk(p,x-q,y-q,Math.max(1,r-q),Math.max(1,r-q),c);disk(p,x+q,y-q,Math.max(1,r-q),Math.max(1,r-q),0xffa574c1);disk(p,x,y+q,Math.max(1,r-q),Math.max(1,r-q),0xff78509b);p.rect(x,y-r,q,q,0xff6d9648);}
        }
    }
    static void draw3D(RideScenery3D.Boxes p,float x,float y,float z,float w,float h,float d,int kind){
        int c=rgb(kind);
        // All geometry lies within the cube's original x/y/z extents.
        switch(kind){
            case 0->{p.add(x+w*.17f,y+h*.13f,z+d*.15f,w*.66f,h*.65f,d*.70f,c);p.add(x+w*.04f,y+h*.30f,z+d*.24f,w*.92f,h*.30f,d*.52f,c);p.add(x+w*.34f,y+h*.76f,z+d*.42f,w*.12f,h*.20f,d*.14f,0xff76533a);p.add(x+w*.43f,y+h*.82f,z+d*.38f,w*.34f,h*.10f,d*.24f,0xff6eaa51);}
            case 1->{p.add(x+w*.15f,y+h*.15f,z+d*.16f,w*.70f,h*.70f,d*.68f,c);p.add(x+w*.05f,y+h*.30f,z+d*.25f,w*.90f,h*.40f,d*.50f,c);p.add(x+w*.38f,y+h*.82f,z+d*.37f,w*.24f,h*.12f,d*.26f,0xff609b4f);}
            case 2->{p.add(x+w*.10f,y+h*.10f,z+d*.13f,w*.80f,h*.80f,d*.74f,0xff428e52);p.add(x+w*.18f,y+h*.18f,z+d*.08f,w*.64f,h*.64f,d*.08f,0xffec6571);p.add(x+w*.34f,y+h*.34f,z+d*.05f,w*.07f,h*.12f,d*.04f,0xff39323a);p.add(x+w*.57f,y+h*.48f,z+d*.05f,w*.07f,h*.12f,d*.04f,0xff39323a);}
            case 3->{p.add(x+w*.08f,y+h*.42f,z+d*.24f,w*.25f,h*.32f,d*.52f,c);p.add(x+w*.28f,y+h*.20f,z+d*.20f,w*.48f,h*.30f,d*.60f,c);p.add(x+w*.70f,y+h*.39f,z+d*.24f,w*.23f,h*.32f,d*.52f,c);p.add(x+w*.85f,y+h*.66f,z+d*.42f,w*.09f,h*.16f,d*.14f,0xff816343);}
            case 4->{p.add(x+w*.11f,y+h*.12f,z+d*.15f,w*.78f,h*.47f,d*.70f,c);p.add(x+w*.27f,y+h*.53f,z+d*.30f,w*.46f,h*.31f,d*.40f,c);p.add(x+w*.45f,y+h*.82f,z+d*.42f,w*.11f,h*.14f,d*.15f,0xff865a37);}
            default->{p.add(x+w*.10f,y+h*.43f,z+d*.20f,w*.42f,h*.39f,d*.60f,c);p.add(x+w*.49f,y+h*.40f,z+d*.22f,w*.41f,h*.39f,d*.56f,0xffa573c1);p.add(x+w*.28f,y+h*.11f,z+d*.18f,w*.44f,h*.39f,d*.64f,0xff78509b);p.add(x+w*.42f,y+h*.80f,z+d*.36f,w*.14f,h*.14f,d*.28f,0xff6d9648);}
        }
    }
}
