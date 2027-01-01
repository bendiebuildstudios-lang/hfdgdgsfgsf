package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class ParadeVehicleZonesSmoke{
    static void ck(boolean v,String why){if(!v)throw new AssertionError(why);}
    static ParadeTimeline.Point p(double x,double y,double z){return new ParadeTimeline.Point(x,y,z);}
    public static void main(String[] args){
        var road=List.of(p(0,64,0),p(0,64,10));var left=List.of(p(-3,64,0),p(-3,64,10));
        var right=List.of(p(3,64,10),p(3,64,0));
        ck(ParadeBoundaryGeometry.signed(left,road,p(-1,64,5))>0,"toward road red");
        ck(ParadeBoundaryGeometry.signed(left,road,p(-4,64,5))<0,"outside green");
        ck(ParadeBoundaryGeometry.zoneColor(left,List.of(),road,p(-1,64,5))==0xff354878,"red matches live");
        ck(ParadeBoundaryGeometry.zoneColor(left,List.of(),road,p(-4,64,5))==0x4adb7566,"green safe strip");
        ck(ParadeBoundaryGeometry.zoneColor(left,List.of(),road,p(-8,64,5))==0,"far outside no paint");
        ck(ParadeBoundaryGeometry.zoneColor(left,List.of(),road,p(-1,64,13))==0,"finite end no extrapolation");
        ck(ParadeBoundaryGeometry.zoneColor(left,List.of(),road,p(-1,70,5))==0,"different floor no paint");
        ck(ParadeBoundaryGeometry.zoneColor(left,List.of(),road,p(11,64,5))==0,"unrelated street excluded");
        ck(ParadeBoundaryGeometry.zoneColor(List.of(),right,road,p(1,64,5))==0xff354878,"reverse line direction works");
        var loop=List.of(p(-3,64,0),p(-3,64,10),p(0,64,13),p(3,64,10),p(3,64,0));
        ck(ParadeBoundaryGeometry.zoneColor(loop,List.of(),road,p(-2,64,6))==0xff354878,"roundabout first side red");
        ck(ParadeBoundaryGeometry.zoneColor(loop,List.of(),road,p(2,64,6))==0xff354878,"roundabout return side red");
        ck(ParadeBoundaryGeometry.zoneColor(loop,List.of(),road,p(4,64,6))==0x4adb7566,"roundabout outside green");
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        ck(ParadeVehicleRule.matches(a,"item_display",0,0,0,0,a,"item_display",100,0,0),"specific model follows UUID");
        ck(!ParadeVehicleRule.matches(a,"item_display",0,0,0,0,b,"item_display",0,0,0),"exact model not broad radius");
        ck(ParadeVehicleRule.matches(a,"item_display",0,0,0,3,b,"armor_stand",2,0,0),"explicit group model");
        ck(!ParadeVehicleRule.matches(a,"item_display",0,0,0,3,b,"armor_stand",4,0,0),"no unrelated model beyond radius");
        ck(!ParadeVehicleRule.matches(a,"item_display",0,0,0,3,b,"player",0,0,0),"never hide players");
        ck(!ParadeVehicleRule.matches(a,"item_display",0,0,0,3,b,"villager",0,0,0),"never unrelated mobs");
        ck(ParadeVehicleRule.eligibleType("oak_boat")&&ParadeVehicleRule.eligibleType("chest_minecart")&&ParadeVehicleRule.eligibleType("block_display"),"real vehicle/render models supported");
        ck(ParadeVehicleRule.replacement("item_display","abc",16,false,"item_display","abc",9),"same model replacement");
        ck(!ParadeVehicleRule.replacement("item_display","abc",16,false,"item_display","other",9),"wrong model never replaced");
        ck(!ParadeVehicleRule.replacement("item_display","abc",16,false,"armor_stand","abc",9),"wrong underlying type not selected");
        ck(!ParadeVehicleRule.replacement("item_display","abc",16,false,"item_display","abc",300),"same model outside bounded range");
        ck(!ParadeVehicleRule.replacement("item_display","",16,false,"item_display","",16),"legacy unknown model conservative three-block radius");
        ck(ParadeVehicleRule.replacement("item_display","",16,true,"item_display","",16),"explicit type tracking range allowed");
        ck(!ParadeVehicleRule.replacement("item_display","",16,true,"player","",0),"players never mask");
        ck(ParadeVehicleRule.replacement("minecart","",12,false,"minecart","",100),"selected carrier can reappear locally");
        ck(!ParadeVehicleRule.matches(a,"item_display",0,0,0,10,b,"pig",1,0,0),"explicit display group does not hide unrelated carrier");
        System.out.println("Parade tracked vehicle mask and exact boundary zones smoke passed");
    }
}
