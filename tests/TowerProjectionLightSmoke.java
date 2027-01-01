package uk.bendiebuildstudios.partygames;
public final class TowerProjectionLightSmoke {
    static void require(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        for(double gain:new double[]{.25,1,TowerProjectionLight.DEFAULT_OPACITY,2.5}){
            require(TowerProjectionLight.color(0,gain)==0);
            require(TowerProjectionLight.color(0x222222,gain)==0);
            require(TowerProjectionLight.color(0x514f50,gain)==0);
        }
        int rgb=0x904030;
        int original=TowerProjectionLight.color(rgb,1);
        int stronger=TowerProjectionLight.color(rgb,TowerProjectionLight.DEFAULT_OPACITY);
        require((original&0xffffff)==(stronger&0xffffff));
        require((original>>>24)<(stronger>>>24));
        require((TowerProjectionLight.color(0xff1000,2.5)>>>24)==255);
        require((TowerProjectionLight.color(rgb,.25)>>>24)<(original>>>24));
        System.out.println("Tower projection light smoke passed");
    }
}
