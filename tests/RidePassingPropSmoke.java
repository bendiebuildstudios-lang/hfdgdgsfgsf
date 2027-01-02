package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.List;

public final class RidePassingPropSmoke {
    private static void need(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        String model="nbt64:exact_component_bytes",name="Lightning McQueen",song="bs_119ed",group="exact-abc";
        var old=RidePassingPropData.add(Map.of(),song,group,"Life is a Highway",name,model);
        var prop=old.values().iterator().next();
        need(prop.model().equals(model)&&prop.scale()==1.4&&prop.side()==RidePassingPropData.Side.BOTH,"Exact snapshot and defaults");
        need(RidePassingPropData.matching(old,"another_variant",group).size()==1,"Song group follows chart variants");
        need(RidePassingPropData.matching(old,"unrelated","other").isEmpty(),"No leak to unrelated song");
        try{RidePassingPropData.add(old,song,group,"Life is a Highway",name.toLowerCase(),model);throw new AssertionError("Duplicate accepted");}catch(IllegalArgumentException expected){}
        var at0=RidePassingPropData.placements(List.of(prop),0).get(0);
        var at20=RidePassingPropData.placements(List.of(prop),20).get(0);
        var at64=RidePassingPropData.placements(List.of(prop),64).get(0);
        need(at0.z()==18&&at20.z()==-2&&at64.z()==18&&at64.side()!=at0.side(),"Smooth passing and alternating sides");
        need(Math.abs(at0.x())>3&&at0.y()>=-1.68,"Outside hit lanes and floor");
        var fit=RidePassingPropData.update(old,prop.fit(RidePassingPropData.Side.LEFT,2.2,180));
        need(fit.get(prop.id()).model().equals(model)&&old.get(prop.id()).side()==RidePassingPropData.Side.BOTH,"Fit preserves exact source model");
        need(RidePassingPropData.placements(List.of(fit.get(prop.id())),64).get(0).side()==-1,"Explicit left side");
        Path tmp=Files.createTempDirectory("ride-prop-smoke");try{
            Path file=tmp.resolve("data.properties");RidePassingPropData.save(file,fit);
            need(RidePassingPropData.load(file).equals(fit),"Atomic save round trip");
        }finally{try(var list=Files.list(tmp)){for(var file:list.toList())Files.deleteIfExists(file);}Files.deleteIfExists(tmp);}
        need(RidePassingPropData.remove(fit,prop.id()).isEmpty()&&!old.isEmpty(),"Remove only selected registry entry");
        var many=old;for(int i=1;i<12;i++)many=RidePassingPropData.add(many,song,group,"Life is a Highway","prop "+i,model);
        for(int t=0;t<1000;t++)need(RidePassingPropData.placements(RidePassingPropData.matching(many,song,group),t*.64).size()<=8,"Bounded rendering");
        try{RidePassingPropData.add(many,song,group,"Life is a Highway","extra",model);throw new AssertionError("Limit ignored");}catch(IllegalArgumentException expected){}
        String helper=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/RidePassingProps.java"));
        String editor=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyCosmeticTransferScreen.java"));
        String core=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRide.java"));
        String cosmetics=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyRhythmRideCosmetics.java"));
        need(helper.contains("RideCosmeticSnapshot.capture")&&helper.contains("ItemDisplayContext.FIXED")&&helper.contains("state.submit"),"Exact native model");
        need(core.contains("RidePassingProps.render3D")&&core.contains("RidePassingProps.render2D")&&cosmetics.contains("RidePassingProps.commands"),"Both ride paths and command");
        need(editor.contains("RidePassingProps.catalog()")&&editor.contains("RidePassingProps.transferSelected(name,model)"),"Directional copy integration");
        System.out.println("Passing props: exact model persistence, scoped motion and editor hooks passed.");
    }
}
