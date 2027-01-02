package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Two-player Guess Who. The host sends targeted, private views, never the opposing secret. */
public final class PartyGuessWho {
    private PartyGuessWho(){}
    private static final String ACTION="drawing_action",VIEW="drawing_view";
    private static GuessWhoRules owned;
    private static String id="",room="",host="",theme="",status="",winner="",turn="",opponent="";
    private static List<String> roster=List.of();
    private static List<GuessWhoThemes.Head> heads=List.of();
    private static GuessWhoBoard.Anchor anchor;
    private static Object world;
    private static int secret=-1,mask,epoch,revision,phase,selected=-1;
    private static boolean opponentReady;
    private static long lastReceive,lastPublish,lastAction;
    private static final ArrayDeque<String> chat=new ArrayDeque<>();
    private static final LinkedHashSet<String> retired=new LinkedHashSet<>();
    public static boolean hasMatch(){return !id.isBlank();}
    public static boolean active(){return hasMatch()&&phase<2;}
    static boolean setting(){return active()&&phase==0;}
    static boolean myTurn(){return active()&&phase==1&&turn.equals(me());}
    static int secret(){return secret;}
    static int mask(){return mask;}
    static List<GuessWhoThemes.Head> heads(){return heads;}
    static GuessWhoBoard.Anchor anchor(){return anchor;}
    static String theme(){return theme;}
    static String caption(){return phase==2?(winner.equals(me())?"YOU WIN!":"OPPONENT WINS"):phase==0?(secret<0?"RIGHT-CLICK YOUR SECRET HEAD":opponentReady?"Starting…":"Waiting for opponent's secret"):myTurn()?"YOUR TURN":"OPPONENT'S TURN";}
    private static String me(){return PartyGamesRelayClient.playerId();}
    private static boolean authority(){return owned!=null&&PartyGamesRelayClient.isHost()&&host.equals(me());}
    private static boolean member(String s){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(s));}
    private static boolean blocked(){return WorldGameExclusivity.active()||SharedPartyGame.busy()&&!active();}
    public static void open(){if(!active()&&blocked())return;if(!active())SharedPartyGame.selectForOpen("guesswho");Minecraft.getInstance().gui.setScreen(new Controls());}
    static boolean isScreen(Screen s){return s instanceof Controls;}
    private static void notice(String s){status=s;var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§eGuess Who: "+s));}
    private static int feedback(FabricClientCommandSource s,String msg,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+msg));return ok?1:0;}
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var themeCommands=ClientCommands.literal("theme");
        themeCommands.then(ClientCommands.literal("list").executes(c->feedback(c.getSource(),"Themes: "+String.join(", ",GuessWhoThemes.names()),true)));
        themeCommands.then(ClientCommands.literal("add").then(ClientCommands.argument("theme",StringArgumentType.word()).then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->{String msg=GuessWhoThemes.save(StringArgumentType.getString(c,"theme"),-1,StringArgumentType.getString(c,"name"));return feedback(c.getSource(),msg,msg.startsWith("Saved"));}))));
        themeCommands.then(ClientCommands.literal("set").then(ClientCommands.argument("theme",StringArgumentType.word()).then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,24)).then(ClientCommands.argument("name",StringArgumentType.greedyString()).executes(c->{String msg=GuessWhoThemes.save(StringArgumentType.getString(c,"theme"),IntegerArgumentType.getInteger(c,"slot")-1,StringArgumentType.getString(c,"name"));return feedback(c.getSource(),msg,msg.startsWith("Saved"));})))));
        return ClientCommands.literal("guesswho").executes(c->{open();return 1;})
            .then(ClientCommands.literal("start").then(ClientCommands.argument("theme",StringArgumentType.word()).executes(c->start(StringArgumentType.getString(c,"theme"))?1:0)))
            .then(ClientCommands.literal("choose").then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,24)).executes(c->{act("choose",IntegerArgumentType.getInteger(c,"slot")-1,"");return 1;})))
            .then(ClientCommands.literal("guess").then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,24)).executes(c->{act("guess",IntegerArgumentType.getInteger(c,"slot")-1,"");return 1;})))
            .then(ClientCommands.literal("endturn").executes(c->{act("end",-1,"");return 1;}))
            .then(ClientCommands.literal("chat").executes(c->{open();return 1;}))
            .then(ClientCommands.literal("leave").executes(c->{stop();return 1;}))
            .then(themeCommands);
    }
    static boolean start(String raw){
        if(active()||blocked()){notice("Finish the current game first.");return false;}
        var a=GuessWhoBoard.saved();
        var list=GuessWhoThemes.get(raw);
        var players=PartyGamesRelayClient.players().stream().map(p->p.id()).filter(p->!p.isBlank()).distinct().toList();
        if(!PartyGamesRelayClient.isHost()||players.size()!=2||!players.contains(me())){notice("Create a shared party with exactly two players; host starts the match.");return false;}
        if(a==null){notice("Set your board first: aim at the floor and /amap guesswho set");return false;}
        if(list.size()!=24){notice("Choose a theme with exactly 24 saved heads.");return false;}
        clear();owned=new GuessWhoRules();id=UUID.randomUUID().toString();room=PartyGamesRelayClient.lobbyCode();host=me();
        roster=List.of(host,players.stream().filter(p->!p.equals(host)).findFirst().orElseThrow());opponent=roster.get(1);
        heads=list;theme=GuessWhoThemes.key(raw);anchor=a;world=Minecraft.getInstance().level;revision=1;phase=0;
        publish();Minecraft.getInstance().gui.setScreen(null);return true;
    }
    private static void clear(){
        if(!id.isBlank()){retired.add(id);while(retired.size()>32)retired.remove(retired.iterator().next());}
        owned=null;id=room=host=theme=status=winner=turn=opponent="";roster=List.of();heads=List.of();anchor=null;world=null;
        secret=selected=-1;mask=phase=epoch=revision=0;opponentReady=false;lastReceive=lastPublish=lastAction=0;chat.clear();chatAt.clear();
    }
    public static void stop(){
        if(hasMatch()){
            if(authority())sendClose();
            else if(member(host)){var q=action("leave",-1,"");send(ACTION,q);}
        }clear();
    }
    private static void sendClose(){
        if(roster.size()!=2)return;
        var q=new JsonObject();q.addProperty("guesswho",true);q.addProperty("room",room);q.addProperty("id",id);q.addProperty("to",roster.get(1));q.addProperty("closed",true);send(VIEW,q);
    }
    public static void tick(){
        if(!hasMatch())return;
        long now=System.currentTimeMillis();
        if(Minecraft.getInstance().level!=world||!PartyGamesRelayClient.hasPartyMembership()||!room.equals(PartyGamesRelayClient.lobbyCode())||!member(opponent)||!member(host)||WorldGameExclusivity.active()){
            stop();return;
        }
        if(authority()&&now-lastPublish>=2000)publish();
        else if(!authority()&&now-lastReceive>10000){clear();notice("Host disconnected.");}
    }
    private static JsonObject action(String type,int slot,String msg){
        var q=new JsonObject();q.addProperty("guesswho",true);q.addProperty("room",room);q.addProperty("id",id);q.addProperty("to",host);
        q.addProperty("op",type);q.addProperty("epoch",epoch);q.addProperty("slot",slot);q.addProperty("text",msg);return q;
    }
    private static void send(String event,JsonObject q){PartyGamesRelayClient.sendDrawingEvent(event,q);}
    static void act(String type,int slot,String msg){
        if(!active())return;
        long now=System.currentTimeMillis();if(now-lastAction<180)return;lastAction=now;
        if(type.equals("choose")&&(!setting()||secret>=0)||!type.equals("choose")&&!type.equals("chat")&&!myTurn())return;
        var q=action(type,slot,GuessWhoThemes.clean(msg));
        if(authority())apply(me(),q);else send(ACTION,q);
    }
    private static final Map<String,Long> chatAt=new HashMap<>();
    private static void apply(String actor,JsonObject q){
        if(!authority()||!roster.contains(actor)||!id.equals(q.get("id").getAsString())||!room.equals(q.get("room").getAsString()))return;
        String op=q.get("op").getAsString();if(op.equals("leave")){sendClose();clear();return;}
        int p=roster.indexOf(actor),n=q.get("slot").getAsInt(),e=q.get("epoch").getAsInt();
        boolean changed=switch(op){
            case "choose"->owned.choose(p,n);
            case "toggle"->owned.toggle(p,n,e);
            case "end"->owned.end(p,e);
            case "guess"->owned.guess(p,n,e);
            case "chat"->{
                String text=GuessWhoThemes.clean(q.get("text").getAsString());long now=System.currentTimeMillis();
                if(owned.finished()||text.isBlank()||text.length()>150||now-chatAt.getOrDefault(actor,0L)<450)yield false;
                chatAt.put(actor,now);chat.addLast((p==0?"Host: ":"Guest: ")+text);while(chat.size()>8)chat.removeFirst();yield true;
            }
            default->false;
        };
        if(changed){revision++;publish();}
    }
    private static void publish(){
        if(!authority())return;lastPublish=System.currentTimeMillis();
        for(int p=0;p<2;p++){
            var q=new JsonObject();q.addProperty("guesswho",true);q.addProperty("room",room);q.addProperty("id",id);q.addProperty("to",roster.get(p));q.addProperty("revision",revision);
            q.addProperty("phase",owned.finished()?2:owned.setup()?0:1);q.addProperty("epoch",owned.epoch());q.addProperty("turn",roster.get(owned.turn()));
            q.addProperty("secret",owned.secret(p));q.addProperty("mask",owned.eliminated(p));q.addProperty("opponentReady",owned.secret(1-p)>=0);
            q.addProperty("winner",owned.winner()<0?"":roster.get(owned.winner()));q.addProperty("opponent",roster.get(1-p));q.addProperty("theme",theme);
            q.add("heads",GuessWhoThemes.encode(heads));q.add("anchor",GuessWhoBoard.encode(anchor));var a=new JsonArray();for(String m:chat)a.add(m);q.add("chat",a);
            if(p==0)accept(q,false);else send(VIEW,q);
        }
    }
    public static void receive(String actor,String event,JsonObject q){
        try{
            if(q==null||!q.has("guesswho")||!q.get("guesswho").getAsBoolean()||!q.get("room").getAsString().equals(PartyGamesRelayClient.lobbyCode())||!q.get("to").getAsString().equals(me()))return;
            if(event.equals(ACTION)){if(authority()&&member(actor))apply(actor,q);return;}
            if(!event.equals(VIEW)||PartyGamesRelayClient.isHost()||PartyGamesRelayClient.players().stream().noneMatch(p->p.host()&&p.id().equals(actor)))return;
            String incoming=q.get("id").getAsString();if(!incoming.matches("[a-f0-9-]{36}")||retired.contains(incoming))return;
            if(q.has("closed")&&q.get("closed").getAsBoolean()){if(incoming.equals(id))clear();return;}
            if(!id.equals(incoming)&&(active()||blocked()))return;
            if(incoming.equals(id)&&q.get("revision").getAsInt()<revision)return;
            accept(q,true);host=actor;room=PartyGamesRelayClient.lobbyCode();
        }catch(RuntimeException ignored){}
    }
    private static void accept(JsonObject q,boolean guest){
        String incoming=q.get("id").getAsString();int nextRev=q.get("revision").getAsInt(),nextPhase=q.get("phase").getAsInt(),nextEpoch=q.get("epoch").getAsInt(),nextSecret=q.get("secret").getAsInt(),nextMask=q.get("mask").getAsInt();
        String nextOpponent=q.get("opponent").getAsString(),nextTurn=q.get("turn").getAsString(),nextWinner=q.get("winner").getAsString(),nextTheme=q.get("theme").getAsString();
        if(nextRev<1||nextPhase<0||nextPhase>2||nextEpoch<1||nextSecret< -1||nextSecret>=24||nextMask<0||nextMask>GuessWhoRules.MASK||!member(nextOpponent)||nextOpponent.equals(me())||!(nextTurn.equals(me())||nextTurn.equals(nextOpponent))||nextPhase==2&&!(nextWinner.equals(me())||nextWinner.equals(nextOpponent)))return;
        boolean fresh=!id.equals(incoming);if(guest&&fresh){
            var list=GuessWhoThemes.decode(q.getAsJsonArray("heads"),true);var a=GuessWhoBoard.decode(q.getAsJsonObject("anchor"));
            if(!a.dimension().equals(GuessWhoBoard.dimension()))return;
            clear();heads=list;anchor=a;world=Minecraft.getInstance().level;id=incoming;theme=nextTheme;
        }
        if(!id.equals(incoming))return;
        int oldPhase=phase;revision=nextRev;phase=nextPhase;epoch=nextEpoch;secret=nextSecret;mask=nextMask;opponentReady=q.get("opponentReady").getAsBoolean();opponent=nextOpponent;turn=nextTurn;winner=nextWinner;
        if(guest){lastReceive=System.currentTimeMillis();chat.clear();for(var m:q.getAsJsonArray("chat"))if(chat.size()<8&&m.getAsString().length()<=160)chat.add(m.getAsString());}
        if(guest&&fresh)notice("Match started. Stand at the board and right-click a private secret head.");
        if(oldPhase!=2&&phase==2){if(winner.equals(me()))PartyGamesAudio.playWinnerFireworks();selected=-1;}
    }
    public static ItemStack heldStack(){return myTurn()&&GuessWhoBoard.near()?new ItemStack(Items.GOLDEN_AXE):null;}
    public static boolean attack(){if(!active()||!GuessWhoBoard.near())return false;int hit=GuessWhoBoard.hit();if(hit>=0&&hit<24&&myTurn())act("toggle",hit,"");return true;}
    public static boolean use(){if(!active()||!GuessWhoBoard.near())return false;int hit=GuessWhoBoard.hit();
        if(hit>=0&&hit<24){if(setting()&&secret<0)act("choose",hit,"");else if(myTurn()){selected=hit;open();}}
        else if(hit==24&&myTurn())act("end",-1,"");
        else if(hit==25){selected=-1;open();}
        return true;
    }
    public static boolean intercepting(){return active()&&GuessWhoBoard.near();}
    public static void hud(GuiGraphicsExtractor g){
        if(!hasMatch()||!GuessWhoBoard.near()||Minecraft.getInstance().gui.screen()!=null)return;
        var f=Minecraft.getInstance().font;int cx=g.guiWidth()/2,y=10;
        g.centeredText(f,Component.literal("GUESS WHO • "+caption()),cx,y,0xffffd84d);
        g.centeredText(f,Component.literal(setting()?"Choose your own secret (right click).":phase==2?"Use /guesswho for rematch.":"LEFT: cross off • RIGHT: guess • right panel: end turn/chat"),cx,y+12,0xffffffff);
        if(!chat.isEmpty())g.centeredText(f,Component.literal(f.plainSubstrByWidth(chat.getLast(),g.guiWidth()-20)),cx,y+24,0xff9ee7d9);
    }
    private static final class Controls extends Screen {
        private EditBox message;
        private String previous="";
        Controls(){super(Component.literal("Guess Who"));}
        private Button button(String s,int x,int y,int w,Runnable action){var b=Button.builder(Component.literal(s),v->action.run()).bounds(x,y,w,20).build();addRenderableWidget(b);return b;}
        @Override protected void init(){
            previous=id+"|"+phase+"|"+revision+"|"+selected;message=null;int x=width/2-100,y=height-100;
            if(!active()){
                int row=0;for(String t:GuessWhoThemes.names().stream().sorted().toList()){if(row>=8)break;int w=98;button(t+" ("+GuessWhoThemes.get(t).size()+")",width/2-100+(row%2)*102,40+(row/2)*24,w,()->start(t));row++;}
                button("OPEN SHARED PARTY",x,height-49,200,()->SharedPartyGame.openFor("guesswho"));
                button("CLOSE",x,height-25,200,()->Minecraft.getInstance().gui.setScreen(null));return;
            }
            message=new EditBox(font,x,y+24,150,20,Component.literal("Private message"));message.setMaxLength(150);message.setHint(Component.literal("Ask or answer privately"));addRenderableWidget(message);
            button("SEND",x+153,y+24,47,()->{String v=message.getValue();if(!v.isBlank()){act("chat",-1,v);message.setValue("");}});
            if(myTurn()&&selected>=0)button("GUESS "+heads.get(selected).name()+"?",x,y,200,()->{act("guess",selected,"");selected=-1;Minecraft.getInstance().gui.setScreen(null);});
            else if(myTurn())button("END TURN",x,y,200,()->{act("end",-1,"");Minecraft.getInstance().gui.setScreen(null);});
            button("BACK TO BOARD",x,y+48,98,()->{selected=-1;Minecraft.getInstance().gui.setScreen(null);});
            button("LEAVE",x+102,y+48,98,()->{stop();Minecraft.getInstance().gui.setScreen(null);});
        }
        @Override public void tick(){super.tick();String now=id+"|"+phase+"|"+revision+"|"+selected;if(!now.equals(previous)){String draft=message==null?"":message.getValue();clearWidgets();init();if(message!=null)message.setValue(draft);}}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){
            int cx=width/2;g.fill(cx-106,9,cx+106,height-4,0xc9111827);g.centeredText(font,Component.literal("GUESS WHO"),cx,16,0xffffd84d);
            g.centeredText(font,Component.literal(hasMatch()?caption():"Choose a theme • two-player party"),cx,29,0xffffffff);
            if(active()){int y=45;for(String m:chat){if(y>=height-108)break;g.centeredText(font,Component.literal(font.plainSubstrByWidth(m,202)),cx,y,0xffcef3e9);y+=11;}}
            if(!status.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(status,202)),cx,height-8,0xfff8c978);
            super.extractRenderState(g,mx,my,d);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}
