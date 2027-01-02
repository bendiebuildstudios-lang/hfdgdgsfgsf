package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;

/** Conservative local hotel visit + mapped-floor guard. Does not change server rooms or entities. */
final class MurderRoomScope {
    private MurderRoomScope(){}
    private static Object connection;
    private static String current="",expected="";
    private static long settleUntil,travelAt;
    private static Set<PartyMapEditor.Point> floor=Set.of();
    private static final MysteryRoomFloors discovered=new MysteryRoomFloors();
    static String key(String command){
        if(command==null)return "";
        String s=command.trim().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);
        if(s.startsWith("/"))s=s.substring(1);
        return s.matches("(warp|visit) [a-z0-9_-]{1,64}")||s.equals("spawn")?s:"";
    }
    static void sync(){
        Object now=Minecraft.getInstance().getConnection();
        if(now!=connection){connection=now;current="";expected="";settleUntil=travelAt=0;floor=Set.of();discovered.reset(floor);}
    }
    static String currentDestination(){sync();return current;}
    static void observe(String command){
        sync();String next=key(command);if(next.isEmpty())return;
        current=next;travelAt=System.currentTimeMillis();settleUntil=travelAt+850;
    }
    static void observeSystem(String text){
        if(text==null||System.currentTimeMillis()-travelAt>5000)return;
        String s=text.toLowerCase(Locale.ROOT);
        if(s.contains("warp not found")||s.contains("unknown warp")||s.contains("cannot visit")||s.contains("can't visit")||s.contains("room not found")||s.contains("hotel room not found")||s.contains("visit failed")){current="";settleUntil=Long.MAX_VALUE;}
    }
    static void begin(String target,List<PartyMapEditor.Point> area){
        sync();expected=key(target);if(expected.isEmpty())expected=current;floor=Set.copyOf(area);discovered.reset(floor);
    }
    static void setArea(List<PartyMapEditor.Point> area){
        Set<PartyMapEditor.Point> updated=Set.copyOf(area);
        if(!floor.equals(updated)){floor=updated;discovered.reset(floor);}
    }
    static void clearRound(){expected="";floor=Set.of();discovered.reset(floor);}
    static boolean destinationMatches(String target,String observed){String a=key(target);return a.isEmpty()||a.equals(key(observed));}
    static boolean atArea(Set<PartyMapEditor.Point> cells,double x,double y,double z,int padding){
        int xx=(int)Math.floor(x),yy=(int)Math.floor(y)-1,zz=(int)Math.floor(z);
        for(int dx=-padding;dx<=padding;dx++)for(int dz=-padding;dz<=padding;dz++)for(int dy=-1;dy<=1;dy++)
            if(cells.contains(new PartyMapEditor.Point(xx+dx,yy+dy,zz+dz)))return true;
        return false;
    }
    static boolean visible(){
        sync();var c=Minecraft.getInstance();
        return c.player!=null&&c.level!=null&&System.currentTimeMillis()>=settleUntil&&destinationMatches(expected,current)&&!floor.isEmpty()
            &&roomContains(c.player.getX(),c.player.getY(),c.player.getZ(),1);
    }
    static boolean roomContains(double x,double y,double z,int padding){
        return !floor.isEmpty()&&(atArea(floor,x,y,z,padding)||discovered.contains(x,y,z,padding));
    }
    static boolean validBot(double x,double y,double z){return roomContains(x,y,z,0);}
    static void tickDiscovery(){
        sync();var c=Minecraft.getInstance();
        if(c.level!=null&&!floor.isEmpty()&&System.currentTimeMillis()>=settleUntil&&destinationMatches(expected,current))
            if(c.player!=null)discovered.tick(c.level,c.player.getX(),c.player.getY(),c.player.getZ(),c.player.onGround()&&!c.player.getAbilities().flying);
    }
    static List<PartyMapEditor.Point> spawnFloors(){return discovered.floors();}
    /** Invalid old spawn coordinates are fit to the selected painted floor instead of another room. */
    static void fixBotSpawns(List<PartyMinigameState.PlayerState> roster,List<PartyMapEditor.Point> area){
        if(area.isEmpty())return;
        Set<PartyMapEditor.Point> cells=Set.copyOf(area),used=new HashSet<>();
        for(var bot:roster){
            if(!bot.id.startsWith("practice-bot"))continue;
            if(bot.botPositionSet&&atArea(cells,bot.botX,bot.botY,bot.botZ,0)){
                used.add(new PartyMapEditor.Point((int)Math.floor(bot.botX),(int)Math.floor(bot.botY)-1,(int)Math.floor(bot.botZ)));continue;
            }
            var local=Minecraft.getInstance().player;
            double x=bot.botPositionSet?bot.botX:local!=null?local.getX():area.get(0).x(),z=bot.botPositionSet?bot.botZ:local!=null?local.getZ():area.get(0).z();
            var best=area.stream().filter(p->!used.contains(p)).min(Comparator.comparingDouble(p->(p.x()+.5-x)*(p.x()+.5-x)+(p.z()+.5-z)*(p.z()+.5-z))).orElse(area.get(0));
            used.add(best);bot.botPositionSet=true;bot.botX=best.x()+.5;bot.botY=best.y()+1;bot.botZ=best.z()+.5;
        }
    }
}
