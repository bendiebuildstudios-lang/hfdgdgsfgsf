package uk.bendiebuildstudios.partygames;
public final class TowerUpperProjectionWarpSmoke {
    static void check(boolean p,String m){if(!p)throw new AssertionError(m);}
    public static void main(String[] args){
        var s=TowerUpperProjectionWarp.Settings.defaults();int w=144,h=108;
        check(TowerUpperProjectionWarp.pixel(15*w+68,w,h,s)==15*w+72,"actual upper edge samples closer source edge");
        check(TowerUpperProjectionWarp.pixel(8*w+30,w,h,s)==8*w+30,"left unchanged");
        check(TowerUpperProjectionWarp.pixel(40*w+68,w,h,s)==40*w+68,"lower transition complete");
        check(TowerUpperProjectionWarp.pixel(16*w+64,w,h,null)==16*w+64,"legacy default unchanged");
        for(int y=0;y<h;y++){int previous=-1;for(int x=0;x<w;x++){int mapped=TowerUpperProjectionWarp.pixel(y*w+x,w,h,s);check(mapped/w==y,"same source row");check(mapped>=previous,"continuous monotone horizontal mapping");previous=mapped;}}
        System.out.println("Upper projection warp smoke passed");
    }
}
