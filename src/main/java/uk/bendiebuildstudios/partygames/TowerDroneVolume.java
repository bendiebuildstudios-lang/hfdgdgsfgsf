package uk.bendiebuildstudios.partygames;

/** Six-sided, full-bright drone LED blocks. No camera-facing sprites or world blocks. */
final class TowerDroneVolume {
    private TowerDroneVolume(){}
    private static final int[][] FACES={{4,5,6,7},{1,0,3,2},{5,1,2,6},{0,4,7,3},{7,6,2,3},{0,1,5,4}};
    // Local axes: across the stage, vertical, and towards the audience.
    private static final int[][] CORNERS={{-1,-1,-1},{1,-1,-1},{1,1,-1},{-1,1,-1},{-1,-1,1},{1,-1,1},{1,1,1},{-1,1,1}};
    private static final int[][] NORMALS={{0,0,1},{0,0,-1},{1,0,0},{-1,0,0},{0,1,0},{0,-1,0}};
    private static final float[] SHADE={1f,.92f,.88f,.88f,.97f,.80f};
    @FunctionalInterface interface Sink{void vertex(float x,float y,float z,float u,float v,float nx,float ny,float nz,int argb);}
    static float radius(float scale,float droneSize,int alpha){
        if(alpha<=12)return 0;
        return TowerDroneColor.coreSize(Math.max(.19f,Math.min(.72f,scale*6f))*droneSize*(float)Math.sqrt(alpha/255d));
    }
    static void draw(float x,float y,float z,float radius,float rx,float rz,float nx,float nz,int rgb,int alpha,Sink sink){
        if(radius<=0||!Float.isFinite(radius)||alpha<=12)return;
        for(int f=0;f<6;f++){
            int[] normal=NORMALS[f];float sx=normal[0]*rx+normal[2]*nx,sy=normal[1],sz=normal[0]*rz+normal[2]*nz;
            int color=(alpha<<24)|shade(rgb,SHADE[f]);
            for(int i=0;i<4;i++){
                int[] corner=CORNERS[FACES[f][i]];
                float u=i==0||i==3?0:1,v=i<2?1:0;
                sink.vertex(x+radius*(corner[0]*rx+corner[2]*nx),y+radius*corner[1],z+radius*(corner[0]*rz+corner[2]*nz),u,v,sx,sy,sz,color);
            }
        }
    }
    private static int shade(int rgb,float amount){
        return Math.round((rgb>>>16&255)*amount)<<16|Math.round((rgb>>>8&255)*amount)<<8|Math.round((rgb&255)*amount);
    }
}
