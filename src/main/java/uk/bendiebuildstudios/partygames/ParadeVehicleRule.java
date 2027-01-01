package uk.bendiebuildstudios.partygames;
import java.util.UUID;
/** Pure local model eligibility and explicit selection matching. */
final class ParadeVehicleRule {
    static boolean modelType(String id){return id!=null&&(id.equals("armor_stand")||id.equals("item_display")||id.equals("block_display")||id.equals("text_display"));}
    static boolean carrierType(String id){return id!=null&&(id.equals("boat")||id.equals("chest_boat")||id.endsWith("_boat")||id.endsWith("_raft")||id.equals("raft")||id.equals("minecart")||id.endsWith("_minecart")||id.equals("pig")||id.equals("horse")||id.equals("donkey")||id.equals("mule")||id.equals("camel")||id.equals("strider"));}
    static boolean eligibleType(String id){return modelType(id)||carrierType(id);}
    static boolean matches(UUID target,String kind,double x,double y,double z,int radius,UUID uuid,String type,double ex,double ey,double ez){
        if(!eligibleType(type))return false;
        if(target.equals(uuid)&&kind.equals(type))return true;
        double dx=ex-x,dy=ey-y,dz=ez-z;
        return radius>0&&(modelType(type)||kind.equals(type))&&dx*dx+dy*dy+dz*dz<=radius*radius;
    }
    static boolean replacement(String kind,String fingerprint,int range,boolean explicitTypeOnly,String type,String candidate,double distanceSq){
        if(!eligibleType(kind)||!kind.equals(type)||!Double.isFinite(distanceSq))return false;
        int r=Math.max(1,Math.min(32,range));
        if(!fingerprint.isEmpty())return fingerprint.equals(candidate)&&distanceSq<=r*(double)r;
        // A missing model fingerprint never selects a broad generic display by
        // type unless explicitly requested. Carrier type is already narrow.
        if(!carrierType(kind)&&!explicitTypeOnly)r=Math.min(r,3);
        return distanceSq<=r*(double)r;
    }
}
