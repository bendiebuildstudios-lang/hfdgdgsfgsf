package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import org.lwjgl.glfw.GLFW;

/** Giant virtual memory-orb board. No blocks, entities, inventory or game packets are created on the park server. */
public final class PartyMemoryFour {
    private PartyMemoryFour(){}
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("partygames-memory-four.json");
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    private static final Random RNG=new Random();
    private static final int[] COLORS={0xffff3c40,0xffffdc34,0xff37a3ff,0xff36d568};
    private static final String[] NAMES={"Anger","Joy","Sadness","Disgust"};
    private static final int NEUTRAL=0xffa1a7bd,FRAME=0xff514b99,FULL_BRIGHT=15728880;
    private static final float CELL=1.04f,Y0=.90f,BOARD_TOP=6.75f,ORB_RADIUS=.37f;
    private record Arena(String name,String scope,double x,double y,double z,float yaw,String warp){}
    private record Invite(String id,String host,Arena arena,long expiry){}
    private record Drop(int side,int col,int row,long at){}
    private record Target(int color,int column){}
    private record Box(float x,float y,float z,float w,float h,float d,int color){}
    private record Orb(float x,float y,float z,float radius,int color){}
    private static final Map<String,Arena> ARENAS=new LinkedHashMap<>();
    private static String selected="",session="",opponent="",authority="";
    private static boolean loaded,preview,shared;
    private static Object world;
    private static Arena arena;
    private static MemoryFourRules rules;
    private static Invite invitation;
    private static long inviteExpiry,seq,lastUse,botAt;
    private static int pressedButtons;
    private static Drop drop;
    private static String scope(){return PartyNightShowSetup.scope();}
    private static String key(String name){return scope()+"|"+name.toLowerCase(Locale.ROOT);}
    private static String safe(String name){if(name==null||!name.matches("[A-Za-z0-9_-]{1,48}"))throw new IllegalArgumentException("Use letters, digits, _ or -.");return name;}
    private static void load(){
        if(loaded)return;loaded=true;try{if(!Files.isRegularFile(FILE)||Files.size(FILE)>262144)return;JsonObject j=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for(JsonElement e:j.getAsJsonArray("boards")){Arena a=GSON.fromJson(e,Arena.class);if(valid(a)&&ARENAS.size()<128)ARENAS.put(a.scope()+"|"+a.name().toLowerCase(Locale.ROOT),a);}
            selected=j.has("selected")?j.get("selected").getAsString():"";
        }catch(Exception ignored){}
    }
    private static boolean valid(Arena a){
        return a!=null&&a.name()!=null&&a.name().matches("[A-Za-z0-9_-]{1,48}")&&a.scope()!=null&&a.scope().length()<512&&Double.isFinite(a.x())&&Double.isFinite(a.y())&&Double.isFinite(a.z())&&Math.abs(a.x())<30_000_000&&Math.abs(a.z())<30_000_000&&Math.abs(a.y())<2048&&Float.isFinite(a.yaw())&&a.warp()!=null&&(a.warp().isBlank()||a.warp().matches("[A-Za-z0-9_-]{1,80}"));
    }
    private static void save()throws Exception{
        Files.createDirectories(FILE.getParent());JsonObject j=new JsonObject();j.add("boards",GSON.toJsonTree(ARENAS.values()));j.addProperty("selected",selected);
        Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,GSON.toJson(j));try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
    }
    private static Arena current(){load();Arena a=ARENAS.get(selected);return a!=null&&a.scope().equals(scope())?a:ARENAS.values().stream().filter(v->v.scope().equals(scope())).findFirst().orElse(null);}
    private static int feedback(FabricClientCommandSource s,String text,boolean ok){s.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void notice(String text){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§d[Memory Four] §r"+text));}
    private static int place(String name,FabricClientCommandSource src){
        try{load();safe(name);var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||!(mc.hitResult instanceof BlockHitResult hit)||hit.getDirection()!=Direction.UP)return feedback(src,"Look at the floor where the center of the board should stand.",false);
            var b=hit.getBlockPos();String k=key(name);Arena old=ARENAS.get(k);if(old==null&&ARENAS.size()>=128)return feedback(src,"Board limit reached.",false);
            Arena a=new Arena(name,scope(),b.getX()+.5,hit.getLocation().y,b.getZ()+.5,Math.round(mc.player.getYRot()/90f)*90f,old==null?"":old.warp());
            if(!valid(a))return feedback(src,"Invalid floor location.",false);
            String was=selected;ARENAS.put(k,a);selected=k;try{save();}catch(Exception ex){if(old==null)ARENAS.remove(k);else ARENAS.put(k,old);selected=was;throw ex;}preview=true;
            return feedback(src,"Saved "+name+". The board is seven blocks wide and about seven high; leave room for both sets of orbs.",true);
        }catch(Exception ex){return feedback(src,"Could not save board: "+ex.getMessage(),false);}
    }
    private static String me(){return PartyGamesRelayClient.playerId();}
    private static boolean member(String id){return id!=null&&!id.isBlank()&&PartyGamesRelayClient.isConnected()&&PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));}
    private static boolean partyHost(String id){return PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id)&&p.host());}
    private static boolean localAuthority(){return !shared||authority.equals(me());}
    private static int side(){return localAuthority()?0:1;}
    public static boolean active(){return rules!=null;}
    static boolean tabletopActive(){return rules!=null&&rules.winner()<0;}
    static void closeFinishedTabletop(){if(rules!=null&&rules.winner()>=0)stop(true);}
    public static boolean visible(){return active()||preview&&current()!=null;}
    private static boolean otherGame(){return QuickDuelState.active()||PartyCheckersState.active();}
    private static boolean nearby(Arena a){var p=Minecraft.getInstance().player;if(p==null||a==null)return false;double x=p.getX()-a.x(),y=p.getY()-a.y(),z=p.getZ()-a.z();return x*x+y*y+z*z<=196;}
    private static boolean solo(){
        if(!PartyTabletopPolicy.allow("memoryfour"))return false;if(active()){notice("Finish your current Memory Four game first.");return false;}Arena a=current();if(!nearby(a)){notice("Select a saved board and stand nearby first.");return false;}
        install(a,"","","",false);notice("Right-click a colored memory orb, then /memoryfour start. Click the held color to return it; click another free orb to swap.");return true;
    }
    private static void install(Arena a,String id,String h,String peer,boolean party){
        arena=a;world=Minecraft.getInstance().level;rules=new MemoryFourRules();session=id;authority=h;opponent=peer;shared=party;seq=0;drop=null;botAt=0;lastUse=0;pressedButtons=0;preview=false;inviteExpiry=0;
    }
    private static void clear(){rules=null;arena=null;world=null;shared=false;session=authority=opponent="";seq=0;drop=null;inviteExpiry=botAt=0;invitation=null;}
    private static void send(JsonObject j,boolean hostOnly){PartyGamesRelayClient.sendMemoryFourEvent(j,hostOnly);}
    private static JsonObject packet(String kind){JsonObject j=new JsonObject();j.addProperty("kind",kind);j.addProperty("session",session);j.addProperty("target",localAuthority()?opponent:authority);return j;}
    static void leaveForWorld(){if(active())stop(true);}
    private static void stop(boolean outgoing){if(outgoing&&shared&&member(localAuthority()?opponent:authority)){JsonObject j=packet(localAuthority()?"stop":"leave");send(j,localAuthority());}clear();}
    private static boolean invite(String name){
        if(!PartyTabletopPolicy.allow("memoryfour")||active()){notice("Finish the current tabletop game first.");return false;}
        if(!member(me())||!partyHost(me())){notice("Create/join a shared party as leader first.");return false;}
        String target=PartyGamesRelayClient.players().stream().filter(p->p.name().equalsIgnoreCase(name)||p.id().equals(name)).map(p->p.id()).findFirst().orElse("");
        if(target.equals(me())||!member(target)){notice("Choose another party member by name.");return false;}
        Arena a=current();if(!nearby(a)){notice("Stand near a saved board first.");return false;}
        install(a,UUID.randomUUID().toString(),me(),target,true);inviteExpiry=System.currentTimeMillis()+45000;
        JsonObject j=packet("invite");j.add("arena",GSON.toJsonTree(a));j.addProperty("expiry",inviteExpiry);send(j,true);notice("Invitation sent. Ask your opponent to /memoryfour join.");return true;
    }
    private static boolean join(){
        Invite i=invitation;if(i==null||System.currentTimeMillis()>i.expiry()||!member(i.host())||active()||otherGame()){notice("No available Memory Four invitation.");return false;}
        if(!nearby(i.arena())||!scope().equals(i.arena().scope())){notice("Go to the invited board first.");return false;}
        install(i.arena(),i.id(),i.host(),me(),true);invitation=null;send(packet("accept"),false);notice("Accepted. Pick a memory orb when the board opens.");return true;
    }
    private static JsonArray array(int[] values){JsonArray a=new JsonArray();for(int i:values)a.add(i);return a;}
    private static int[] ints(JsonElement e,int size){JsonArray a=e.getAsJsonArray();if(a.size()!=size)throw new IllegalArgumentException();int[] b=new int[size];for(int i=0;i<size;i++)b[i]=a.get(i).getAsInt();return b;}
    private static void publish(){
        if(!shared||!localAuthority()||inviteExpiry!=0)return;JsonObject j=packet("state");j.addProperty("seq",++seq);j.add("board",array(rules.board()));j.add("colors",array(rules.colors()));j.add("score",array(rules.score()));j.addProperty("turn",rules.turn());j.addProperty("winner",rules.winner());j.addProperty("started",rules.started());
        if(drop!=null&&System.currentTimeMillis()-drop.at()<700){j.addProperty("col",drop.col());j.addProperty("row",drop.row());j.addProperty("side",drop.side());}
        send(j,true);
    }
    public static void receive(String actor,JsonObject j){
        try{if(!member(actor)||j==null||!me().equals(j.get("target").getAsString()))return;String kind=j.get("kind").getAsString(),id=j.get("session").getAsString();UUID.fromString(id);long now=System.currentTimeMillis();
            if(kind.equals("invite")){if(!partyHost(actor)||active()||otherGame())return;long expiry=j.get("expiry").getAsLong();Arena a=GSON.fromJson(j.get("arena"),Arena.class);if(expiry<=now||expiry>now+60000||!valid(a)||!scope().equals(a.scope()))return;invitation=new Invite(id,actor,a,expiry);notice("Memory Four invitation near "+a.name()+". Stand nearby and /memoryfour join.");return;}
            if(!active()||!shared||!session.equals(id))return;
            if(localAuthority()){
                if(!opponent.equals(actor))return;
                switch(kind){case "accept"->{if(inviteExpiry>now){inviteExpiry=0;publish();notice("Opponent joined. Choose your orbs.");}}case "select"->{if(inviteExpiry==0)choose(1,j.get("color").getAsInt());}case "drop"->{if(inviteExpiry==0)play(1,j.get("column").getAsInt());}case "leave"->stop(true);default->{}}
            }else{
                if(!authority.equals(actor)||!partyHost(actor))return;
                if(kind.equals("stop")){clear();notice("The host ended Memory Four.");return;}
                if(kind.equals("state")){long version=j.get("seq").getAsLong();if(version<=seq||version>1000000)return;int[] before=rules.board();int[] b=ints(j.get("board"),42),c=ints(j.get("colors"),2),s=ints(j.get("score"),2);if(!rules.restore(b,c,s,j.get("turn").getAsInt(),j.get("winner").getAsInt(),j.get("started").getAsBoolean()))return;seq=version;
                    if(j.has("col")&&j.has("row")&&j.has("side")){int col=j.get("col").getAsInt(),row=j.get("row").getAsInt(),player=j.get("side").getAsInt();if(col>=0&&col<7&&row>=0&&row<6&&player>=0&&player<2&&before[row*7+col]==0&&b[row*7+col]==player+1)drop=new Drop(player,col,row,now);}
                }
            }
        }catch(RuntimeException ignored){}
    }
    private static boolean choose(int player,int color){
        if(rules==null||inviteExpiry!=0)return false;
        if(!localAuthority()){JsonObject j=packet("select");j.addProperty("color",color);send(j,false);return true;}
        if(!rules.select(player,color)){if(player==side())notice("That color is already claimed.");return false;}
        if(!shared&&player==0&&rules.colors()[1]<0){for(int i=0;i<4;i++)if(i!=rules.colors()[0]){rules.select(1,i);break;}}
        publish();return true;
    }
    private static boolean play(int player,int col){
        if(rules==null||inviteExpiry!=0)return false;
        if(!localAuthority()){JsonObject j=packet("drop");j.addProperty("column",col);send(j,false);return true;}
        if(drop!=null&&System.currentTimeMillis()-drop.at()<380)return false;
        int row=rules.drop(player,col);if(row<0){if(player==side())notice("Choose an orb, wait for your turn, and select a non-full column.");return false;}
        drop=new Drop(player,col,row,System.currentTimeMillis());publish();if(!shared&&rules.turn()==1&&rules.winner()<0)botAt=System.currentTimeMillis()+650+RNG.nextInt(400);return true;
    }
    private static boolean start(){
        if(rules==null||!localAuthority()||inviteExpiry!=0||!rules.start()){notice("Both players must choose an orb. Only the host starts.");return false;}
        publish();if(!shared&&rules.turn()==1)botAt=System.currentTimeMillis()+700;return true;
    }
    private static boolean rematch(){if(rules==null||!localAuthority()||rules.winner()<0)return false;rules.reset();drop=null;publish();return true;}
    static void tick(Minecraft mc){
        if(invitation!=null&&System.currentTimeMillis()>invitation.expiry())invitation=null;
        if(!active())return;
        if(world!=mc.level||mc.player==null||otherGame()||shared&&(!member(authority)||!partyHost(authority)||!member(opponent))){stop(false);return;}
        long handle=GLFW.glfwGetCurrentContext();if(handle!=0){if(GLFW.glfwGetMouseButton(handle,GLFW.GLFW_MOUSE_BUTTON_LEFT)!=GLFW.GLFW_PRESS)pressedButtons&=~1;if(GLFW.glfwGetMouseButton(handle,GLFW.GLFW_MOUSE_BUTTON_RIGHT)!=GLFW.GLFW_PRESS)pressedButtons&=~2;}
        long now=System.currentTimeMillis();if(inviteExpiry>0&&now>inviteExpiry){stop(true);notice("Invitation expired.");return;}
        if(!shared&&rules.started()&&rules.winner()<0&&rules.turn()==1&&botAt>0&&now>=botAt){botAt=0;int col=rules.bot(RNG);if(col>=0)play(1,col);}
    }
    private static Vec3 local(Vec3 p,Arena a,boolean point){
        double angle=Math.toRadians(-a.yaw()),cs=Math.cos(angle),sn=Math.sin(angle);double x=p.x-(point?a.x():0),y=p.y-(point?a.y():0),z=p.z-(point?a.z():0);
        return new Vec3(cs*x-sn*z,y,sn*x+cs*z);
    }
    private static float cx(int col){return (col-3)*CELL;}private static float cy(int row){return Y0+row*CELL;}
    private static float px(int color){return (color-1.5f)*1.18f;}
    private static double sphere(Vec3 from,Vec3 dir,double x,double y,double z,double r){double a=from.x-x,b=from.y-y,c=from.z-z;double dot=a*dir.x+b*dir.y+c*dir.z;double q=dot*dot-(a*a+b*b+c*c-r*r);if(q<0)return Double.POSITIVE_INFINITY;double t=-dot-Math.sqrt(q);return t>=0?t:Double.POSITIVE_INFINITY;}
    private static Target target(){
        var c=Minecraft.getInstance();if(!active()||!nearby(arena)||c.player==null||c.gui.screen()!=null)return null;
        Vec3 p=local(c.player.getEyePosition(1f),arena,true),d=local(c.player.getViewVector(1f),arena,false).normalize();int player=side();float pedestal=player==0?-2.5f:2.5f;
        double best=9;Target result=null;for(int color=0;color<4;color++){double t=sphere(p,d,px(color),1.05,pedestal,.50);if(t<best){best=t;result=new Target(color,-1);}}
        if(Math.abs(d.z)>.0001){double z=p.z<0?-.32:.32,t=(z-p.z)/d.z;if(t>=0&&t<best){double x=p.x+d.x*t,y=p.y+d.y*t;int col=(int)Math.floor(x/CELL+3.5);if(col>=0&&col<7&&y>=.35&&y<=BOARD_TOP)return new Target(-1,col);}}
        return result;
    }
    /** Called at both vanilla attack and use entry points. Only consumes a hit on virtual geometry. */
    public static boolean interact(int button){
        Target t=target();if(t==null)return false;int bit=1<<(button==0?0:1);if((pressedButtons&bit)!=0)return true;pressedButtons|=bit;long now=System.currentTimeMillis();if(now-lastUse>=170){lastUse=now;if(t.color()>=0)choose(side(),t.color());else play(side(),t.column());var p=Minecraft.getInstance().player;if(p!=null)p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,false);}return true;
    }
    public static boolean aiming(){return target()!=null;}
    private static boolean warp(){Arena a=current();var p=Minecraft.getInstance().player;if(a==null||a.warp().isBlank()||p==null){notice("No warp set for this board.");return false;}p.connection.sendCommand("warp "+a.warp());return true;}
    public static void open(){if(!PartyTabletopPolicy.allow("memoryfour"))return;notice("§eMemory Four: §f/memoryfour solo • /memoryfour party <player> • /memoryfour join • /memoryfour start • /memoryfour stop. Choose the physical orb and click a column.");}
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(String name){
        var root=ClientCommands.literal(name).executes(c->{open();return 1;});
        root.then(ClientCommands.literal("solo").executes(c->solo()?1:0)).then(ClientCommands.literal("party").then(ClientCommands.argument("player",StringArgumentType.word()).executes(c->invite(StringArgumentType.getString(c,"player"))?1:0))).then(ClientCommands.literal("join").executes(c->join()?1:0)).then(ClientCommands.literal("start").executes(c->start()?1:0)).then(ClientCommands.literal("stop").executes(c->{stop(true);return 1;})).then(ClientCommands.literal("leave").executes(c->{stop(true);return 1;})).then(ClientCommands.literal("end").executes(c->{if(!localAuthority())return PartyGameLeave.hostOnly(c.getSource());stop(true);return 1;})).then(ClientCommands.literal("rematch").executes(c->rematch()?1:0)).then(ClientCommands.literal("warp").executes(c->warp()?1:0));
        root.then(ClientCommands.literal("color").then(ClientCommands.argument("color",IntegerArgumentType.integer(1,4)).executes(c->choose(side(),IntegerArgumentType.getInteger(c,"color")-1)?1:0)));
        root.then(ClientCommands.literal("column").then(ClientCommands.argument("column",IntegerArgumentType.integer(1,7)).executes(c->play(side(),IntegerArgumentType.getInteger(c,"column")-1)?1:0)));
        return root;
    }
    public static LiteralArgumentBuilder<FabricClientCommandSource> setupCommands(){
        var root=ClientCommands.literal("memoryfour").requires(s->PartyGamesClient.authorizedDeveloper());
        for(String cmd:new String[]{"create","anchor"})root.then(ClientCommands.literal(cmd).then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->place(StringArgumentType.getString(c,"name"),c.getSource()))));
        root.then(ClientCommands.literal("select").then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->{load();String k=key(StringArgumentType.getString(c,"name"));if(!ARENAS.containsKey(k))return feedback(c.getSource(),"Unknown board in this world.",false);selected=k;return feedback(c.getSource(),"Selected "+current().name(),true);})));
        root.then(ClientCommands.literal("list").executes(c->{load();for(Arena a:ARENAS.values())if(a.scope().equals(scope()))c.getSource().sendFeedback(Component.literal("§e"+a.name()+" §7"+Math.round(a.x())+" "+Math.round(a.y())+" "+Math.round(a.z())));return 1;}));
        root.then(ClientCommands.literal("warp").then(ClientCommands.argument("warp",StringArgumentType.word()).executes(c->{Arena a=current();String w=StringArgumentType.getString(c,"warp");if(a==null||!w.matches("[A-Za-z0-9_-]{1,80}"))return feedback(c.getSource(),"Select a board and valid warp.",false);ARENAS.put(key(a.name()),new Arena(a.name(),a.scope(),a.x(),a.y(),a.z(),a.yaw(),w));try{save();}catch(Exception ex){ARENAS.put(key(a.name()),a);return feedback(c.getSource(),"Could not save warp.",false);}return feedback(c.getSource(),"Saved warp "+w,true);})));
        root.then(ClientCommands.literal("preview").executes(c->{preview=!preview;return feedback(c.getSource(),"Preview "+(preview?"on":"off"),true);}));
        root.then(ClientCommands.literal("test").executes(c->solo()?1:0));
        root.then(ClientCommands.literal("guide").executes(c->{c.getSource().sendFeedback(Component.literal("§6Memory Four setup: §fLook at the floor center, face the board, /amap memoryfour create <name>, /amap memoryfour warp <warp>, /amap memoryfour test. Pick your orb on the near side. /memoryfour start."));return 1;}));
        return root;
    }
    private static int color(int id){return id>=0&&id<4?COLORS[id]:NEUTRAL;}
    private static String colorName(int id){return id>=0&&id<4?NAMES[id]:"Unselected";}
    static void hud(GuiGraphicsExtractor g){
        if(!active()||!nearby(arena))return;var mc=Minecraft.getInstance();int w=g.guiWidth(),h=g.guiHeight(),center=w/2;int[] c=rules.colors(),s=rules.score();String status=inviteExpiry>0?"Waiting for opponent • /memoryfour stop":rules.winner()==2?"DRAW • /memoryfour rematch":rules.winner()>=0?(rules.winner()==side()?"YOU WIN!":"OPPONENT WINS")+" • /memoryfour rematch":!rules.started()?(side()==0?"Choose near-side orbs • /memoryfour start":"Choose far-side orbs • await host"):rules.turn()==side()?"YOUR TURN • select a column":"OPPONENT TURN";
        g.fill(0,0,w,37,0xe619142c);g.centeredText(mc.font,Component.literal("MEMORY FOUR  •  "+arena.name()),center,3,0xffffedb9);g.centeredText(mc.font,Component.literal(status),center,15,0xffffffff);
        g.centeredText(mc.font,Component.literal(colorName(c[0])+" "+s[0]+"  :  "+s[1]+" "+colorName(c[1])),center,26,0xffe1d8ff);
        Target target=target();if(target!=null){String hint=target.color()>=0?(c[1-side()]==target.color()?"Claimed by opponent":c[side()]==target.color()?"Click to return "+colorName(target.color()):"Click to claim "+colorName(target.color())):"Click column "+(target.column()+1);g.centeredText(mc.font,Component.literal(hint),center,h/2+15,target.color()>=0?color(target.color()):0xffffffff);}
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        Arena a=active()?arena:preview?current():null;if(a==null||!nearby(a))return;
        int[] cells=active()?rules.board():new int[42],colors=active()?rules.colors():new int[]{-1,-1};long now=System.currentTimeMillis();List<Box> boxes=new ArrayList<>();List<Orb> orbs=new ArrayList<>();
        boxes.add(new Box(-3.95f,.08f,-.43f,7.90f,.26f,.86f,FRAME));boxes.add(new Box(-3.95f,BOARD_TOP-.17f,-.38f,7.90f,.20f,.76f,FRAME));
        for(int i=0;i<8;i++)boxes.add(new Box(cx(0)-CELL*.5f+i*CELL-.055f,.34f,-.30f,.11f,6.2f,.60f,FRAME));
        for(int i=0;i<7;i++)boxes.add(new Box(-3.68f,Y0-CELL*.5f+i*CELL-.055f,-.30f,7.36f,.11f,.60f,FRAME));
        // Decorative base feet and luminous seat color indicators.
        for(float x:new float[]{-3.6f,3.25f})boxes.add(new Box(x,0,-.75f,.35f,.20f,1.50f,0xff3a346f));
        for(int seat=0;seat<2;seat++){float z=seat==0?-2.5f:2.5f;for(int c=0;c<4;c++){float x=px(c);boxes.add(new Box(x-.32f,0,z-.32f,.64f,.53f,.64f,colors[1-seat]==c?0xff35364c:0xff665a98));boxes.add(new Box(x-.37f,.52f,z-.37f,.74f,.10f,.74f,color(c)));
                if(colors[seat]!=c)orbs.add(new Orb(x,1.05f,z,.32f,colors[1-seat]==c?0xff454650:color(c)));else orbs.add(new Orb(x,.79f,z,.08f,color(c)));
            }}
        for(int i=0;i<42;i++){int owner=cells[i]-1;if(owner<0)continue;int row=i/7,col=i%7;float y=cy(row);
            if(drop!=null&&drop.col()==col&&drop.row()==row&&drop.side()==owner){float f=Math.max(0,Math.min(1,(now-drop.at())/480f));y=y+(BOARD_TOP+.25f-y)*(1-f*f);}
            orbs.add(new Orb(cx(col),y,0,ORB_RADIUS,color(colors[owner])));
        }
        stack.pushPose();stack.translate(a.x(),a.y(),a.z());stack.mulPose(Axis.YP.rotationDegrees(-a.yaw()));
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png")),(p,o)->{for(Box b:boxes)box(o,p,b);for(Orb orb:orbs)sphere(o,p,orb);});stack.popPose();
        if(active()){
            var mc=Minecraft.getInstance();int own=side();if(mc.player!=null&&colors[own]>=0){var eye=mc.player.getEyePosition(1f);var look=mc.player.getViewVector(1f);var hand=eye.add(look.scale(.78)).add(-look.z*.24,-.28,look.x*.24);held(ctx,stack,hand,color(colors[own]));}
            if(shared&&colors[1-own]>=0){String peer=localAuthority()?opponent:authority;String name=PartyGamesRelayClient.players().stream().filter(v->v.id().equals(peer)).map(v->v.name()).findFirst().orElse("");for(var p:mc.level.players())if(p!=mc.player&&p.getName().getString().equalsIgnoreCase(name)){var eye=p.getEyePosition(1f);var look=p.getViewVector(1f);held(ctx,stack,eye.add(look.scale(.5)).add(-look.z*.23,-.5,look.x*.23),color(colors[1-own]));break;}}
        }
    }
    private static void held(LevelRenderContext ctx,PoseStack stack,Vec3 p,int c){stack.pushPose();stack.translate(p.x,p.y,p.z);ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(Identifier.fromNamespaceAndPath("minecraft","textures/block/white_wool.png")),(pose,out)->sphere(out,pose,new Orb(0,0,0,.18f,c)));stack.popPose();}
    private static int shade(int c,float f){return 0xff000000|Math.min(255,Math.round(((c>>16)&255)*f))<<16|Math.min(255,Math.round(((c>>8)&255)*f))<<8|Math.min(255,Math.round((c&255)*f));}
    private static void sphere(VertexConsumer out,PoseStack.Pose p,Orb orb){
        final int rings=9,segments=14;for(int r=0;r<rings;r++){double a=-Math.PI/2+r*Math.PI/rings,b=-Math.PI/2+(r+1)*Math.PI/rings;for(int j=0;j<segments;j++){double u=j*Math.PI*2/segments,v=(j+1)*Math.PI*2/segments;orbVertex(out,p,orb,a,u);orbVertex(out,p,orb,b,u);orbVertex(out,p,orb,b,v);orbVertex(out,p,orb,a,v);}}
    }
    private static void orbVertex(VertexConsumer o,PoseStack.Pose p,Orb b,double a,double az){float nx=(float)(Math.cos(a)*Math.cos(az)),ny=(float)Math.sin(a),nz=(float)(Math.cos(a)*Math.sin(az));float light=.80f+.28f*ny+.12f*nz;int col=shade(b.color(),light);if(ny>.56f&&nz<-.35f&&nx<-.25f)col=0xfff8f6ff;
        o.addVertex(p,b.x()+nx*b.radius(),b.y()+ny*b.radius(),b.z()+nz*b.radius()).setColor(col).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);
    }
    private static void box(VertexConsumer o,PoseStack.Pose p,Box b){float x=b.x(),y=b.y(),z=b.z(),X=x+b.w(),Y=y+b.h(),Z=z+b.d();int c=b.color();face(o,p,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,c);face(o,p,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,c);face(o,p,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,c);face(o,p,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,c);face(o,p,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,c);face(o,p,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,c);}
    private static void face(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float a,float b,float c,float d,float e,float f,float g,float h,float i,float nx,float ny,float nz,int col){vertex(o,p,x,y,z,0,1,nx,ny,nz,col);vertex(o,p,a,b,c,1,1,nx,ny,nz,col);vertex(o,p,d,e,f,1,0,nx,ny,nz,col);vertex(o,p,g,h,i,0,0,nx,ny,nz,col);}
    private static void vertex(VertexConsumer o,PoseStack.Pose p,float x,float y,float z,float u,float v,float nx,float ny,float nz,int c){o.addVertex(p,x,y,z).setColor(c).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p,nx,ny,nz);}
}
