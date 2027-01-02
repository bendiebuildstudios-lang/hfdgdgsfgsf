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
    private static GuessWhoBoard.HeadStyle matchStyle=GuessWhoBoard.HeadStyle.MODELS;
    private static GuessWhoBoard.Layout matchLayout=GuessWhoBoard.Layout.QUARTZ;
    private static final int[] layoutVotes={-1,-1};
    private static boolean layoutResolved;
    private static int ownVote=-1,voteCount,quartzVotes,rusticVotes;
    static boolean votingLayout(){return hasMatch()&&!layoutResolved;}
    static boolean oppositeSide(){return hasMatch()&&!PartyGamesRelayClient.isHost();}
    static GuessWhoBoard.HeadStyle headStyle(){return matchStyle;}
    static GuessWhoBoard.Layout layout(){return matchLayout;}
    private static String assignedSide(){return oppositeSide()?"Walk around to the BACK room (guest).":"Stand in the FRONT room (host).";}
    private static long lastReceive,lastPublish,lastAction;
    private static final ArrayDeque<String> chat=new ArrayDeque<>();
    private static final LinkedHashSet<String> retired=new LinkedHashSet<>();
    public static boolean hasMatch(){return !id.isBlank();}
    public static boolean active(){return hasMatch()&&phase!=2;}
    static boolean setting(){return active()&&phase==0;}
    static boolean myTurn(){return active()&&phase==1&&turn.equals(me());}
    static int secret(){return secret;}
    static int mask(){return mask;}
    static List<GuessWhoThemes.Head> heads(){return heads;}
    static GuessWhoBoard.Anchor anchor(){return anchor;}
    static String theme(){return theme;}
    static String caption(){return votingLayout()?"VOTE FOR ROOM STYLE":phase==2?(winner.equals(me())?"YOU WIN!":"OPPONENT WINS"):phase==0?(secret<0?"RIGHT-CLICK YOUR SECRET HEAD":opponentReady?"Starting…":"Waiting for opponent's secret"):myTurn()?"YOUR TURN":"OPPONENT'S TURN";}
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
            .then(ClientCommands.literal("style").executes(c->feedback(c.getSource(),"Head style: "+(hasMatch()?headStyle():GuessWhoBoard.configuredStyle()).display(),true))
                .then(ClientCommands.literal("models").executes(c->style(c.getSource(),GuessWhoBoard.HeadStyle.MODELS)))
                .then(ClientCommands.literal("skulls").executes(c->style(c.getSource(),GuessWhoBoard.HeadStyle.SKULLS))))
            .then(ClientCommands.literal("layout").executes(c->feedback(c.getSource(),"Layout: "+(hasMatch()?layout():GuessWhoBoard.previewLayout()).display(),true))
                .then(ClientCommands.literal("quartz").executes(c->layout(c.getSource(),GuessWhoBoard.Layout.QUARTZ)))
                .then(ClientCommands.literal("rustic").executes(c->layout(c.getSource(),GuessWhoBoard.Layout.RUSTIC))))
            .then(ClientCommands.literal("start").then(ClientCommands.argument("theme",StringArgumentType.word()).executes(c->start(StringArgumentType.getString(c,"theme"))?1:0)))
            .then(ClientCommands.literal("choose").then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,24)).executes(c->{act("choose",IntegerArgumentType.getInteger(c,"slot")-1,"");return 1;})))
            .then(ClientCommands.literal("guess").then(ClientCommands.argument("slot",IntegerArgumentType.integer(1,24)).executes(c->{act("guess",IntegerArgumentType.getInteger(c,"slot")-1,"");return 1;})))
            .then(ClientCommands.literal("endturn").executes(c->{act("end",-1,"");return 1;}))
            .then(ClientCommands.literal("chat").executes(c->{open();return 1;}))
            .then(ClientCommands.literal("leave").executes(c->{stop();return 1;}))
            .then(themeCommands);
    }
    private static int style(FabricClientCommandSource src,GuessWhoBoard.HeadStyle next){
        boolean ok=GuessWhoBoard.setStyle(next);return feedback(src,ok?"Saved "+next.display()+". Unassigned skins use marked defaults.":"Finish the match first, or the style could not be saved.",ok);
    }
    private static int layout(FabricClientCommandSource src,GuessWhoBoard.Layout next){
        if(votingLayout()){if(ownVote>=0)return feedback(src,"Your layout vote is already locked.",false);act("layout",next.ordinal(),"");return feedback(src,"Voted for "+next.display(),true);}
        if(active())return feedback(src,"Finish the match before changing preview layout.",false);
        GuessWhoBoard.previewLayout(next);return feedback(src,"Preview layout: "+next.display()+". Both players vote before the match.",true);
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
        heads=list;theme=GuessWhoThemes.key(raw);anchor=a;world=Minecraft.getInstance().level;revision=1;phase=3;
        matchStyle=GuessWhoBoard.configuredStyle();layoutResolved=false;ownVote=-1;voteCount=quartzVotes=rusticVotes=0;Arrays.fill(layoutVotes,-1);
        publish();Minecraft.getInstance().gui.setScreen(new Controls());return true;
    }
    private static void clear(){
        if(!id.isBlank()){retired.add(id);while(retired.size()>32)retired.remove(retired.iterator().next());}
        owned=null;id=room=host=theme=status=winner=turn=opponent="";roster=List.of();heads=List.of();anchor=null;world=null;
        secret=selected=-1;mask=phase=epoch=revision=0;opponentReady=false;layoutResolved=false;ownVote=-1;voteCount=quartzVotes=rusticVotes=0;Arrays.fill(layoutVotes,-1);matchStyle=GuessWhoBoard.HeadStyle.MODELS;matchLayout=GuessWhoBoard.Layout.QUARTZ;lastReceive=lastPublish=lastAction=0;chat.clear();chatAt.clear();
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
        if(votingLayout()){if(!type.equals("layout")||ownVote>=0)return;}
        else if(type.equals("layout")||type.equals("choose")&&(!setting()||secret>=0)||!type.equals("choose")&&!type.equals("chat")&&!myTurn())return;
        var q=action(type,slot,GuessWhoThemes.clean(msg));
        if(authority())apply(me(),q);else send(ACTION,q);
    }
    private static final Map<String,Long> chatAt=new HashMap<>();
    private static void apply(String actor,JsonObject q){
        if(!authority()||!roster.contains(actor)||!id.equals(q.get("id").getAsString())||!room.equals(q.get("room").getAsString()))return;
        String op=q.get("op").getAsString();if(op.equals("leave")){sendClose();clear();return;}
        int p=roster.indexOf(actor),n=q.get("slot").getAsInt(),e=q.get("epoch").getAsInt();
        if(!layoutResolved){
            if(!op.equals("layout")||n<0||n>1||layoutVotes[p]>=0)return;
            layoutVotes[p]=n;
            if(layoutVotes[0]>=0&&layoutVotes[1]>=0){
                // Both votes locked. Same choice wins; split vote uses stable match-ID tie-break.
                int pick=layoutVotes[0]==layoutVotes[1]?layoutVotes[0]:layoutVotes[Math.floorMod(id.hashCode(),2)];
                matchLayout=GuessWhoBoard.Layout.values()[pick];layoutResolved=true;
            }
            revision++;publish();return;
        }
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
            q.addProperty("phase",!layoutResolved?3:owned.finished()?2:owned.setup()?0:1);q.addProperty("epoch",owned.epoch());q.addProperty("turn",roster.get(owned.turn()));
            q.addProperty("secret",owned.secret(p));q.addProperty("mask",owned.eliminated(p));q.addProperty("opponentReady",owned.secret(1-p)>=0);
            q.addProperty("headStyle",matchStyle.id());q.addProperty("layout",layoutResolved?matchLayout.id():"");q.addProperty("myLayoutVote",layoutVotes[p]);q.addProperty("layoutVoteCount",(layoutVotes[0]>=0?1:0)+(layoutVotes[1]>=0?1:0));q.addProperty("quartzVotes",(layoutVotes[0]==0?1:0)+(layoutVotes[1]==0?1:0));q.addProperty("rusticVotes",(layoutVotes[0]==1?1:0)+(layoutVotes[1]==1?1:0));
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
        if(nextRev<1||nextPhase<0||nextPhase>3||nextEpoch<1||nextSecret< -1||nextSecret>=24||nextMask<0||nextMask>GuessWhoRules.MASK||!member(nextOpponent)||nextOpponent.equals(me())||!(nextTurn.equals(me())||nextTurn.equals(nextOpponent))||nextPhase==2&&!(nextWinner.equals(me())||nextWinner.equals(nextOpponent)))return;
        String styleId=q.has("headStyle")?q.get("headStyle").getAsString():"models",layoutId=q.has("layout")?q.get("layout").getAsString():"quartz";
        int nextVote=q.has("myLayoutVote")?q.get("myLayoutVote").getAsInt():-1,nextVotes=q.has("layoutVoteCount")?q.get("layoutVoteCount").getAsInt():0;
        int nextQuartz=q.has("quartzVotes")?q.get("quartzVotes").getAsInt():0,nextRustic=q.has("rusticVotes")?q.get("rusticVotes").getAsInt():0;
        if(!(styleId.equals("models")||styleId.equals("skulls"))||nextPhase==3&&!layoutId.isBlank()||nextPhase!=3&&!(layoutId.equals("quartz")||layoutId.equals("rustic"))||nextVote< -1||nextVote>1||nextVotes<0||nextVotes>2||nextQuartz<0||nextRustic<0||nextQuartz+nextRustic!=nextVotes)return;
        boolean fresh=!id.equals(incoming);if(guest&&fresh){
            var list=GuessWhoThemes.decode(q.getAsJsonArray("heads"),true);var a=GuessWhoBoard.decode(q.getAsJsonObject("anchor"));
            if(!a.dimension().equals(GuessWhoBoard.dimension()))return;
            clear();heads=list;anchor=a;world=Minecraft.getInstance().level;id=incoming;theme=nextTheme;
        }
        if(!id.equals(incoming))return;
        int oldPhase=phase;revision=nextRev;phase=nextPhase;epoch=nextEpoch;secret=nextSecret;mask=nextMask;
        matchStyle=GuessWhoBoard.HeadStyle.read(styleId);layoutResolved=nextPhase!=3;matchLayout=GuessWhoBoard.Layout.read(layoutId);ownVote=nextVote;voteCount=nextVotes;quartzVotes=nextQuartz;rusticVotes=nextRustic;opponentReady=q.get("opponentReady").getAsBoolean();opponent=nextOpponent;turn=nextTurn;winner=nextWinner;
        if(guest){lastReceive=System.currentTimeMillis();chat.clear();for(var m:q.getAsJsonArray("chat"))if(chat.size()<8&&m.getAsString().length()<=160)chat.add(m.getAsString());}
        if(guest&&fresh&&votingLayout()){
            notice("Vote for your Guess Who room. Open /guesswho if the vote screen is not visible.");
            if(Minecraft.getInstance().gui.screen()==null||Minecraft.getInstance().gui.screen() instanceof Controls)Minecraft.getInstance().gui.setScreen(new Controls());
        }else if(guest&&fresh||oldPhase==3&&phase==0){
            notice("Room: "+layout().display()+". "+assignedSide()+" Right-click your secret head.");
            if(Minecraft.getInstance().gui.screen() instanceof Controls)Minecraft.getInstance().gui.setScreen(null);
        }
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
        if(!hasMatch()||Minecraft.getInstance().gui.screen()!=null)return;
        if(votingLayout()){var f=Minecraft.getInstance().font;g.centeredText(f,Component.literal("GUESS WHO • Vote for your room using /guesswho"),g.guiWidth()/2,10,0xffffd84d);return;}
        if(!GuessWhoBoard.near())return;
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
            previous=id+"|"+phase+"|"+revision+"|"+selected+"|"+GuessWhoBoard.configuredStyle();message=null;int x=width/2-100,y=height-100;
            if(!active()){
                button("HEAD STYLE: "+GuessWhoBoard.configuredStyle().display(),x,40,200,()->{if(!GuessWhoBoard.setStyle(GuessWhoBoard.configuredStyle()==GuessWhoBoard.HeadStyle.MODELS?GuessWhoBoard.HeadStyle.SKULLS:GuessWhoBoard.HeadStyle.MODELS))notice("Could not save style.");clearWidgets();init();});
                int row=0;for(String t:GuessWhoThemes.names().stream().sorted().toList()){if(row>=8||64+(row/2)*22+20>height-52)break;int w=98;button(t+" ("+GuessWhoThemes.get(t).size()+")",width/2-100+(row%2)*102,64+(row/2)*22,w,()->start(t));row++;}
                button("OPEN SHARED PARTY",x,height-49,200,()->SharedPartyGame.openFor("guesswho"));
                button("CLOSE",x,height-25,200,()->Minecraft.getInstance().gui.setScreen(null));return;
            }
            if(votingLayout()){
                int w=cardWidth(),cx=(width-2*w-12)/2,by=cardTop()+cardHeight()+19;
                Button a=button(ownVote==0?"VOTED":"VOTE",cx,by,w,()->act("layout",0,""));a.active=ownVote<0;
                Button b=button(ownVote==1?"VOTED":"VOTE",cx+w+12,by,w,()->act("layout",1,""));b.active=ownVote<0;
                button("LEAVE",x,height-25,200,()->{stop();Minecraft.getInstance().gui.setScreen(null);});return;
            }
            message=new EditBox(font,x,y+24,150,20,Component.literal("Private message"));message.setMaxLength(150);message.setHint(Component.literal("Ask or answer privately"));addRenderableWidget(message);
            button("SEND",x+153,y+24,47,()->{String v=message.getValue();if(!v.isBlank()){act("chat",-1,v);message.setValue("");}});
            if(myTurn()&&selected>=0)button("GUESS "+heads.get(selected).name()+"?",x,y,200,()->{act("guess",selected,"");selected=-1;Minecraft.getInstance().gui.setScreen(null);});
            else if(myTurn())button("END TURN",x,y,200,()->{act("end",-1,"");Minecraft.getInstance().gui.setScreen(null);});
            button("BACK TO BOARD",x,y+48,98,()->{selected=-1;Minecraft.getInstance().gui.setScreen(null);});
            button("LEAVE",x+102,y+48,98,()->{stop();Minecraft.getInstance().gui.setScreen(null);});
        }
        @Override public void tick(){super.tick();String now=id+"|"+phase+"|"+revision+"|"+selected+"|"+GuessWhoBoard.configuredStyle();if(!now.equals(previous)){String draft=message==null?"":message.getValue();clearWidgets();init();if(message!=null)message.setValue(draft);}}
        private int cardWidth(){return Math.max(68,Math.min(232,(width-30)/2));}
        private int cardHeight(){return Math.max(20,Math.min(cardWidth()*9/16,height-136));}
        private int cardTop(){return 40;}
        private void patch(GuiGraphicsExtractor g,int x,int y,int w,int h,int a,int b,int c,int cols,int rows){
            for(int r=0;r<rows;r++)for(int k=0;k<cols;k++){int t=(r*13+k*7)%7;g.fill(x+k*w/cols,y+r*h/rows,x+(k+1)*w/cols,y+(r+1)*h/rows,t==0?c:t<3?b:a);}
        }
        /** Original landscape card illustration: room colours, recessed 6x4 board,
         *  columns, tiled floor, left secret pedestal, right turn sign. */
        private void previewCard(GuiGraphicsExtractor g,int x,int y,int w,int h,boolean rustic,boolean picked){
            int outer=picked?0xff60a55c:0xff9da5b1;g.fill(x-2,y-2,x+w+2,y+h+2,outer);
            int wall=rustic?0xff8b8b80:0xfff1f1ee,shade=rustic?0xff72766d:0xffd2d6d8,trim=rustic?0xff655747:0xffe8e8e5;
            patch(g,x,y,w,h,wall,shade,rustic?0xff7c9069:0xfffbfaf8,14,9);
            int side=Math.max(5,w/11),floor=Math.max(5,h/6);
            patch(g,x,y+h-floor,w,floor,rustic?0xff77786c:0xffdedee0,rustic?0xff8b8d7d:0xffc6c6c9,wall,12,2);
            int bx=x+side+side/2,by=y+h/8,bw=w-3*side,bh=h-floor-h/5;
            g.fill(bx-4,by-4,bx+bw+4,by+bh+4,shade);g.fill(bx-2,by-2,bx+bw+2,by+bh+2,trim);
            patch(g,bx,by,bw,bh,rustic?0xff324b82:0xffb82b3e,rustic?0xff3d5896:0xffd43e49,rustic?0xff50639d:0xff922335,6,4);
            for(int row=0;row<4;row++)for(int col=0;col<6;col++){
                int a=bx+col*bw/6,b=by+row*bh/4,c=bx+(col+1)*bw/6,d=by+(row+1)*bh/4;
                int f=Math.max(2,Math.min((c-a)/3,(d-b)/3)),hx=(a+c)/2-f/2,hy=(b+d)/2-f/2;
                int[] heads={0xffe6bc8d,0xff6b91b8,0xffd9b56b,0xff8bb881,0xffbc82af,0xffb7a7c7};
                g.fill(a+1,d-2,c-1,d-1,0xffe5ded0);g.fill(hx,hy,hx+f,hy+f,heads[(row*6+col)%heads.length]);
                if(f>=4)g.fill(hx+1,hy+1,hx+f-1,hy+2,0xff45434c);
            }
            g.fill(x+2,y+2,x+side/2,y+h-floor,trim);g.fill(x+w-side/2,y+2,x+w-2,y+h-floor,trim);
            if(!rustic){g.fill(x+side/2,y+h/4,x+side+2,y+h/2,0xffb8d8e6);g.fill(x+w-side-2,y+h/4,x+w-side/2,y+h/2,0xffb8d8e6);}
            else{g.fill(x+side/2,y+4,x+side,y+h-floor,0xff806748);g.fill(x+w-side,y+4,x+w-side/2,y+h-floor,0xff806748);g.fill(x+side,y+h/5,x+side+5,y+h/5+5,0xffe7ca76);}
            int px=x+side/2,py=y+h-floor-4;g.fill(px,py,px+side,py+floor,trim);g.fill(px-1,py-2,px+side+1,py,0xffeee8db);
            int head=Math.max(3,side/2);g.fill(px+(side-head)/2,py-head-2,px+(side+head)/2,py-2,0xffc8a884);
            int sx=x+w-side-side/2;g.fill(sx,y+h/3,sx+side,y+h/3+Math.max(4,h/9),0xffd4b67a);
        }
        private void renderVote(GuiGraphicsExtractor g){
            g.fill(0,0,width,height,0xfff9f9f8);int cx=width/2,w=cardWidth(),h=cardHeight(),x=(width-2*w-12)/2,y=cardTop();
            g.centeredText(font,Component.literal("VOTE FOR YOUR GUESS WHO ROOM"),cx,8,0xff243140);
            g.centeredText(font,Component.literal("Both players choose • "+voteCount+"/2 votes"),cx,21,0xff596778);
            previewCard(g,x,y,w,h,false,ownVote==0);previewCard(g,x+w+12,y,w,h,true,ownVote==1);
            g.centeredText(font,Component.literal("QUARTZ • RED BOARD"),x+w/2,y+h+6,0xff333d4a);
            g.centeredText(font,Component.literal("RUSTIC • BLUE BOARD"),x+w+12+w/2,y+h+6,0xff333d4a);
            g.centeredText(font,Component.literal(quartzVotes+" VOTE"+(quartzVotes==1?"":"S")),x+w/2,y+h+43,0xff405367);
            g.centeredText(font,Component.literal(rusticVotes+" VOTE"+(rusticVotes==1?"":"S")),x+w+12+w/2,y+h+43,0xff405367);
            g.centeredText(font,Component.literal(ownVote<0?"Select a layout. Split votes use a fair tie-break.":"Vote locked • waiting for the other player"),cx,height-38,0xff49576a);
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){
            if(votingLayout()){renderVote(g);super.extractRenderState(g,mx,my,d);return;}
            int cx=width/2;g.fill(cx-106,9,cx+106,height-4,0xc9111827);g.centeredText(font,Component.literal("GUESS WHO"),cx,16,0xffffd84d);
            g.centeredText(font,Component.literal(hasMatch()?caption():"Choose a theme • two-player party"),cx,29,0xffffffff);
            if(votingLayout()){
                g.centeredText(font,Component.literal("Votes cast: "+voteCount+"/2"),cx,104,0xffd0e8f8);
                g.centeredText(font,Component.literal(ownVote<0?"Pick a room. Split votes use a tie-break.":"Your vote: "+GuessWhoBoard.Layout.values()[ownVote].display()),cx,116,0xfff8c978);
            }else if(active()){int y=45;for(String m:chat){if(y>=height-108)break;g.centeredText(font,Component.literal(font.plainSubstrByWidth(m,202)),cx,y,0xffcef3e9);y+=11;}}
            if(!status.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(status,202)),cx,height-8,0xfff8c978);
            super.extractRenderState(g,mx,my,d);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}
