package uk.bendiebuildstudios.partygames;

/** Immutable inclusive local rendering cuboid. No Minecraft state is changed. */
public record NightShowHideBounds(int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
    public NightShowHideBounds {
        long dx=(long)maxX-minX+1,dy=(long)maxY-minY+1,dz=(long)maxZ-minZ+1;
        if(Math.abs((long)minX)>29_999_900||Math.abs((long)maxX)>29_999_900||
           Math.abs((long)minZ)>29_999_900||Math.abs((long)maxZ)>29_999_900||
           minY< -2048||maxY>2048||dx<1||dy<1||dz<1||dx>160||dy>160||dz>160||dx*dy*dz>262_144)
            throw new IllegalArgumentException("Hide area must fit within 160 blocks per side and 262144 blocks total.");
    }
    public static NightShowHideBounds between(int x,int y,int z,int X,int Y,int Z) {
        return new NightShowHideBounds(Math.min(x,X),Math.min(y,Y),Math.min(z,Z),Math.max(x,X),Math.max(y,Y),Math.max(z,Z));
    }
    public boolean contains(int x,int y,int z){return x>=minX&&x<=maxX&&y>=minY&&y<=maxY&&z>=minZ&&z<=maxZ;}
    public int[] sectionsWithNeighbors(){
        return new int[]{Math.floorDiv(minX-1,16),Math.floorDiv(minY-1,16),Math.floorDiv(minZ-1,16),
                         Math.floorDiv(maxX+1,16),Math.floorDiv(maxY+1,16),Math.floorDiv(maxZ+1,16)};
    }
    public String size(){return (maxX-minX+1)+"×"+(maxY-minY+1)+"×"+(maxZ-minZ+1);}
}
