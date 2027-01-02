package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Authoritative round explosion feed. Host creates events; snapshots transfer
 * a bounded remaining lifetime and sequence, never replaying repeated snapshots. */
final class HotPotatoKillFeed {
    private static final HotPotatoFeedTimeline FEED=new HotPotatoFeedTimeline();
    private HotPotatoKillFeed(){}
    static synchronized void reset(){FEED.reset();}
    static synchronized void exploded(String name){FEED.exploded(name,System.currentTimeMillis());}
    static synchronized JsonArray snapshot(){
        var array=new JsonArray();for(var event:FEED.snapshot(System.currentTimeMillis())){
            var value=new JsonObject();value.addProperty("id",event.id());value.addProperty("name",event.name());value.addProperty("left",event.left());array.add(value);}
        return array;
    }
    static synchronized void receive(String session,int round,JsonArray array){
        var events=new ArrayList<HotPotatoFeedTimeline.Event>();
        if(array!=null&&array.size()<=HotPotatoFeedTimeline.MAX)for(var value:array){try{
            var object=value.getAsJsonObject();events.add(new HotPotatoFeedTimeline.Event(object.get("id").getAsLong(),object.get("name").getAsString(),object.get("left").getAsLong()));
        }catch(RuntimeException ignored){}}
        FEED.receive(session+":"+round,events,System.currentTimeMillis());
    }
    static synchronized List<String> current(){return FEED.names(System.currentTimeMillis());}
    static void draw(GuiGraphicsExtractor g,Minecraft mc){
        var names=current();if(names.isEmpty())return;int width=Math.max(35,Math.min(155,g.guiWidth()/2-33)),x=7,y=73;
        // Below countdown and on the opposite side from the player heads.
        // At compact GUI scales, stay clear of the local first-person TNT icon.
        for(String name:names){if(y+15>g.guiHeight()-30)break;
            String line=mc.font.plainSubstrByWidth(name+" blew up!",width-24);
            g.fill(x,y,x+width,y+18,0xd9161624);g.fill(x,y,x+2,y+18,0xffff5353);
            g.item(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TNT),x+4,y+1);
            g.text(mc.font,Component.literal(line),x+22,y+5,0xffffe5d1);y+=21;
        }
    }
}
