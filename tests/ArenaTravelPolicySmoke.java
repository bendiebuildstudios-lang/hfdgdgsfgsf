package uk.bendiebuildstudios.partygames;
final class ArenaTravelPolicySmoke{
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] args){
        check(ArenaTravelPolicy.configured("ArenaOne").equals("warp ArenaOne"),"short local warp");
        check(ArenaTravelPolicy.configured("/warp ArenaOne").equals("warp ArenaOne"),"leading slash");
        check(ArenaTravelPolicy.configured("visit Player").equals("visit Player"),"hotel room");
        check(ArenaTravelPolicy.safe("spawn").equals("spawn"),"spawn");
        check(ArenaTravelPolicy.safe("kill @a").isBlank()&&ArenaTravelPolicy.safe("warp Mall\nspawn").isBlank(),"remote arbitrary/control blocked");
        check(ArenaTravelPolicy.hunger("warp MyArena","different",true).equals("warp MyArena"),"practice follows explicit warp");
        check(ArenaTravelPolicy.hunger("","unsaved",true).isBlank(),"practice without warp stays in place");
        check(ArenaTravelPolicy.hunger("","default",false).isBlank(),"no invented default warp");
        check(ArenaTravelPolicy.choose("","visit OldHost").equals("visit OldHost"),"legacy shared map destination");
        check(ArenaTravelPolicy.returnWarp("warp MyArena").equals("warp MyArena"),"return uses original round destination");
        System.out.println("PASS saved arena arrival, return, legacy and restricted remote warps");
    }
}
