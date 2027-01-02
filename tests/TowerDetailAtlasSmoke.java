package uk.bendiebuildstudios.partygames;
public final class TowerDetailAtlasSmoke {
    public static void main(String[] args){
        if(TowerDetailAtlas.CAPACITY<36000)throw new AssertionError("old surface budget must fit");
        var occupied=new java.util.BitSet(TowerDetailAtlas.WIDTH*TowerDetailAtlas.HEIGHT);
        for(int i=0;i<TowerDetailAtlas.CAPACITY;i++){int x=TowerDetailAtlas.tileX(i),y=TowerDetailAtlas.tileY(i);
            if(x<0||y<0||x+TowerDetailAtlas.CELL-1>=TowerDetailAtlas.WIDTH||y+TowerDetailAtlas.CELL-1>=TowerDetailAtlas.HEIGHT)throw new AssertionError("tile outside atlas");
            for(int yy=0;yy<TowerDetailAtlas.CELL;yy++)for(int xx=0;xx<TowerDetailAtlas.CELL;xx++){int pixel=(y+yy)*TowerDetailAtlas.WIDTH+x+xx;if(occupied.get(pixel))throw new AssertionError("overlap");occupied.set(pixel);}
            if(!(TowerDetailAtlas.u0(i)<TowerDetailAtlas.u1(i)&&TowerDetailAtlas.v0(i)<TowerDetailAtlas.v1(i)))throw new AssertionError("UV");
        }
        if(TowerDetailAtlas.CAPACITY!=49152||occupied.cardinality()!=TowerDetailAtlas.WIDTH*TowerDetailAtlas.HEIGHT)throw new AssertionError("same complete coverage");
        for(int n:new int[]{2,4}){
            int[] owners=new int[TowerDetailAtlas.CELL];java.util.Arrays.fill(owners,-1);
            for(int i=0;i<n;i++){
                if(TowerDetailAtlas.offset(i,n)<=-1||TowerDetailAtlas.offset(i,n)>=1)throw new AssertionError("sample inside tile");
                for(int x=TowerDetailAtlas.start(i,n);x<TowerDetailAtlas.end(i,n);x++){if(owners[x]!=-1)throw new AssertionError("overlap");owners[x]=i;}
            }
            for(int i=0;i<owners.length;i++){int expected=Math.max(0,Math.min(n-1,(i-TowerDetailAtlas.GUTTER)*n/TowerDetailAtlas.INNER));if(owners[i]!=expected)throw new AssertionError("gutters or interior coverage");}
        }
        if(TowerDetailAtlas.offset(3,4)-TowerDetailAtlas.offset(2,4)!=.5||TowerDetailAtlas.offset(1,2)-TowerDetailAtlas.offset(0,2)!=1)throw new AssertionError("half-sized color texels");
        // A coarse tile spanning 8 source pixels now samples four distinct locations, not two.
        var samples=new java.util.HashSet<Integer>();
        for(int i=0;i<4;i++)samples.add(TowerDetailAtlas.clampPixel(50.5+TowerDetailAtlas.offset(i,4)*4,50,144,108));
        if(samples.size()!=4)throw new AssertionError("four unique true source samples");
        int base=25*144+40,center=24*144+39;
        if(TowerDetailAtlas.reanchor(base,center,center,144,108)!=base)throw new AssertionError("center preserved");
        if(TowerDetailAtlas.reanchor(base,center,center+145,144,108)!=base+145)throw new AssertionError("diagonal detail");
        if(TowerDetailAtlas.reanchor(base,center,-1,144,108)!=base)throw new AssertionError("safe edge");
        if(TowerDetailAtlas.clampPixel(-4,999,144,108)!=107*144)throw new AssertionError("bounds");
        System.out.println("Tower 4x4 atlas: existing face count, padded tiles and calibrated source coordinates passed.");
    }
}