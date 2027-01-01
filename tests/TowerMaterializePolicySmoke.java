package uk.bendiebuildstudios.partygames;
public final class TowerMaterializePolicySmoke {
    static void ck(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    public static void main(String[] args){
        var region=new TowerMaterializePolicy.Region(1,2,3,4,5,6);ck(region.size()==64,"cuboid count");
        ck(region.index(0,10,12)==(1*12+3)*10+2,"initial index");ck(region.index(63,10,12)==(4*12+6)*10+5,"last index");
        var huge=new TowerMaterializePolicy.Region(0,0,0,255,191,255);ck(huge.size()==12_582_912,"full supported survey");
        try{new TowerMaterializePolicy.Region(0,0,0,255,255,255);throw new AssertionError("unbounded region");}catch(IllegalArgumentException expected){}
        for(String id:new String[]{"minecraft:stone","minecraft:red_sandstone","minecraft:glass","minecraft:oak_stairs"})ck(TowerMaterializePolicy.safeId(id),"structural "+id);
        for(String id:new String[]{"minecraft:tnt","minecraft:command_block","minecraft:water","minecraft:lava","minecraft:nether_portal","minecraft:spawner","minecraft:observer","minecraft:redstone_wire","other:stone"})ck(!TowerMaterializePolicy.safeId(id),"unsafe "+id);
        ck(TowerMaterializePolicy.MAX_WRITES==250_000&&TowerMaterializePolicy.MAX_WRITES_PER_BATCH<=128,"bounded writes");
        var low=TowerMaterializePolicy.captureRange(192,y->y-96>=-64&&y-96<320);ck(low.low()==32&&low.high()==191,"below-world padding must not mark the whole loaded column unknown");
        var top=TowerMaterializePolicy.captureRange(192,y->y+250>=-64&&y+250<320);ck(top.low()==0&&top.high()==69,"above-world padding is clipped");
        ck(TowerMaterializePolicy.captureRange(192,y->false)==null,"entirely out of world refused");
        System.out.println("Tower materialize region/default state/capture range policy smoke passed");
    }
}
