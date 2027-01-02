package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class RideWorldOffersSmoke {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        var permanent=new HashSet<String>();var temporary=new HashSet<String>();
        java.util.function.Predicate<String> owned=id->permanent.contains(id)||temporary.contains(id);
        for(String free:List.of("WORLD","IMMERSIVE","MEGAPARTY","UNDERWATER","VOLCANO","JUNGLE","SUNSET","RETRO","ROOMS","HILLS","CORNERS","MINESHAFT"))
            check(!RideWorldOffers.paid(free)&&RideWorldOffers.allowed(free,false,owned));
        check(!RideWorldOffers.allowed("DISNEY_CARS",true,owned)&&!RideWorldOffers.allowed(null,false,owned));
        check(RideWorldOffers.offers().size()==7&&new HashSet<>(RideWorldOffers.offers().values()).size()==7);
        for(var e:RideWorldOffers.offers().entrySet()){
            check(RideWorldOffers.paid(e.getKey())&&!RideWorldOffers.allowed(e.getKey(),false,owned));
            temporary.add(e.getValue());check(RideWorldOffers.allowed(e.getKey(),false,owned));
            temporary.remove(e.getValue());check(!RideWorldOffers.allowed(e.getKey(),false,owned));
            permanent.add(e.getValue());check(RideWorldOffers.allowed(e.getKey(),false,owned));
            permanent.remove(e.getValue());
        }
        permanent.add("ride_environment_nebula");permanent.add("ride_environment_aurora");
        check(RideWorldOffers.allowed("UFO",false,owned)&&RideWorldOffers.allowed("WINTER",false,owned));
        check(!RideWorldOffers.allowed("FRUITNINJA",false,owned));
        System.out.println("Ride world ownership: free defaults, paid gating, temporary expiry, prior purchase IDs, film isolation passed");
    }
}
