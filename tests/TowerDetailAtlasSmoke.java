package uk.bendiebuildstudios.partygames;
public final class TowerDetailAtlasSmoke {
    public static void main(String[] args){
        if(TowerDetailAtlas.CAPACITY<36000)throw new AssertionError("old surface budget must fit");
        var occupied=new java.util.BitSet(TowerDetailAtlas.WIDTH*TowerDetailAtlas.HEIGHT);
        for(int i=0;i<TowerDetailAtlas.CAPACITY;i++){int x=TowerDetailAtlas.tileX(i),y=TowerDetailAtlas.tileY(i);
            if(x<0||y<0||x+3>=TowerDetailAtlas.WIDTH||y+3>=TowerDetailAtlas.HEIGHT)throw new AssertionError("tile outside atlas");
            for(int yy=0;yy<4;yy++)for(int xx=0;xx<4;xx++){int pixel=(y+yy)*TowerDetailAtlas.WIDTH+x+xx;if(occupied.get(pixel))throw new AssertionError("overlap");occupied.set(pixel);}
            if(!(TowerDetailAtlas.u0(i)<TowerDetailAtlas.u1(i)&&TowerDetailAtlas.v0(i)<TowerDetailAtlas.v1(i)))throw new AssertionError("UV");
        }
        int base=25*144+40,center=24*144+39;
        if(TowerDetailAtlas.reanchor(base,center,center,144,108)!=base)throw new AssertionError("center preserved");
        if(TowerDetailAtlas.reanchor(base,center,center+145,144,108)!=base+145)throw new AssertionError("diagonal detail");
        if(TowerDetailAtlas.reanchor(base,center,-1,144,108)!=base)throw new AssertionError("safe edge");
        if(TowerDetailAtlas.clampPixel(-4,999,144,108)!=107*144)throw new AssertionError("bounds");
        System.out.println("Tower 2x2 atlas: existing face count, padded tiles and calibrated source coordinates passed.");
    }
}