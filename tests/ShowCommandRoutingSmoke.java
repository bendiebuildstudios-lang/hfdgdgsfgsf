package uk.bendiebuildstudios.partygames;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import uk.bendiebuildstudios.partygames.ShowCommandRouting.Type;
import uk.bendiebuildstudios.partygames.ShowCommandRouting.Ref;

/** Common show syntax and collision policy without Minecraft or server commands. */
public final class ShowCommandRoutingSmoke {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        var tower=new Ref(Type.TOWER,"TowerCalibratedV6");var parade=new Ref(Type.PARADE,"Castle");var theatre=new Ref(Type.THEATRE,"Castle");
        var all=List.of(tower,parade,theatre);var types=EnumSet.allOf(Type.class);
        check(ShowCommandRouting.matches(all,"towercalibratedv6",types).equals(List.of(tower)),"case-insensitive saved show");
        check(ShowCommandRouting.matches(all,"Castle",types).size()==2,"never choose a type on ambiguity");
        check(ShowCommandRouting.matches(all,"theatre.Castle",types).equals(List.of(theatre)),"qualified type");
        check(ShowCommandRouting.matches(all,"Castle",Set.of(Type.PARADE)).equals(List.of(parade)),"type-specific action restricts suggestions");
        check(ShowCommandRouting.matches(all,"tower.Castle",types).isEmpty(),"wrong type refused");
        check(ShowCommandRouting.suggestions(all,types).equals(List.of("parade.Castle","theatre.Castle","TowerCalibratedV6")),"suggest distinct qualified aliases");
        check(ShowCommandRouting.namedPath(tower,"projection frame 130").equals("amap show projection frame 130 TowerCalibratedV6"),"frame seconds before Tower name");
        check(ShowCommandRouting.namedPath(parade,"test").equals("amap parade test Castle"),"parade test route");
        check(ShowCommandRouting.namedPath(theatre,"start").equals("amap stageshow start Castle"),"theatre start route");
        check(ShowCommandRouting.warpPath(parade,"mainstreet").equals("amap parade setwarp Castle mainstreet"),"normalized warp order");
        check(ShowCommandRouting.warpPath(tower,"none").equals("amap show warp TowerCalibratedV6 none"),"tower clear warp");
        var lower=new Ref(Type.PARADE,"castle");check(ShowCommandRouting.matches(List.of(parade,lower),"Castle",types).equals(List.of(parade)),"historical case-sensitive parade spelling");
        check(ShowCommandRouting.matches(List.of(parade,lower),"CASTLE",types).size()==2,"case-only duplicate ambiguity");
        try{new Ref(Type.TOWER,"foo /op player");throw new AssertionError("invalid name accepted");}catch(IllegalArgumentException expected){}
        try{ShowCommandRouting.warpPath(tower,"/op player");throw new AssertionError("invalid warp accepted");}catch(IllegalArgumentException expected){}
        System.out.println("Show command routing, name collisions and local action paths passed.");
    }
}
