package uk.bendiebuildstudios.partygames;
import java.util.UUID;
/** Pure local model eligibility and explicit selection matching. */
final class ParadeVehicleRule {
    static boolean eligibleType(String id){
        return id!=null&&(id.equals("armor_stand")||id.equals("item_display")||id.equals("block_display")||id.equals("text_display")||
            id.equals("boat")||id.equals("chest_boat")||id.endsWith("_boat")||id.endsWith("_raft")||id.equals("minecart")||id.endsWith("_minecart"));
    }
    static boolean matches(UUID target,String kind,double x,double y,double z,int radius,UUID uuid,String type,double ex,double ey,double ez){
            if(!eligibleType(type))return false;
            if(target.equals(uuid)&&kind.equals(type))return true;
            double dx=ex-x,dy=ey-y,dz=ez-z;
            return radius>0&&dx*dx+dy*dy+dz*dz<=radius*radius;
    }
}
