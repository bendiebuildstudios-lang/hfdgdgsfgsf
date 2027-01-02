package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Developer registry browser and exact item-model copy workflow. No real inventory writes. */
final class PartyCosmeticTransferScreen extends Screen {
    enum Game {
        HG("Hunger Games"),RIDE("Beat Saber / Ride"),BINGO("Bingo"),OTHER("Other games");
        final String label;Game(String s){label=s;}
    }
    private enum Page {CATALOG,GAME,ROLE,CONFIRM}
    private enum Kind {HAT,HG_NEW,HG_EXISTING,BULLET,RIDE,RIDE_PROP,GUESS_ADD,GUESS_REPLACE}
    private record Entry(Game game,String id,String name,String role,String model,String fitPet,String fitItem){}
    private record Destination(Game game,Kind kind,String title,String target,String before,int slot,HungerArsenal.Type type,HungerArsenal.Model existing,boolean replace){}
    private static final int PANEL=0xff182741,WHITE=0xfff3f6ff,MUTED=0xffacbfd9,ACCENT=0xff66e3cd,GOLD=0xffffd46c;
    private Game game=Game.HG,destinationGame;
    private Page page=Page.CATALOG;
    private Entry selected;
    private Destination destination;
    private List<Entry> entries=List.of();
    private List<Destination> roles=List.of();
    private ItemStack preview=ItemStack.EMPTY;
    private int listPage,rolePage;
    private String status="";
    private PartyCosmeticTransferScreen(){super(Component.literal("Party Games Cosmetics"));}
    static void open(){
        var c=Minecraft.getInstance();
        if(!PartyGamesClient.authorizedDeveloper()){if(c.player!=null)c.player.sendSystemMessage(Component.literal("§cDeveloper access required."));return;}
        c.gui.setScreen(new PartyCosmeticTransferScreen());
    }
    private static String display(String name,String snapshot,String fallback){
        if(name!=null&&!name.isBlank())return name;
        var stack=HeldModel.decode(snapshot,"");return stack.isEmpty()?fallback:stack.getHoverName().getString();
    }
    private static void add(List<Entry> out,Game game,String id,String name,String role,String model,String fitPet,String fitItem){
        if(model==null||model.isBlank())return;
        out.add(new Entry(game,id,display(name,model,role),role,model,fitPet,fitItem));
    }
    private static List<Entry> catalog(Game group){
        List<Entry> out=new ArrayList<>();
        if(group==Game.HG){
            for(var m:HungerArsenal.models())add(out,group,"arsenal:"+m.id(),m.name(),"Virtual "+roleName(m.type()),m.stack(),m.type()==HungerArsenal.Type.GUN?m.id():null,m.type()==HungerArsenal.Type.GUN?"gun":null);
            for(var b:HungerBulletCosmetic.registered()){
                var gun=HungerArsenal.resolve(HungerArsenal.models(),b.gunId());
                add(out,group,"bullet:"+b.gunId(),b.name(),b.gunId().isBlank()?"Default bullet":gun==null?"Saved gun bullet":"Bullet • "+gun.name(),b.model(),b.gunId().isBlank()?"default":gun==null?null:gun.id(),"bullet");
            }
        }else if(group==Game.RIDE){
            for(int i=0;i<2;i++){
                String lane=i==0?"Red":"Blue";
                add(out,group,"ride:"+i,PartyRhythmRideCosmetics.savedName(i),lane+" saber",PartyRhythmRideCosmetics.savedModel(i),null,null);
            }
            if(RideShop.deadpoolKatanasUnlocked()&&PartyRhythmRideCosmetics.hasDeadpoolSnapshot())for(int i=0;i<2;i++)add(out,group,"deadpool:"+i,PartyRhythmRideCosmetics.deadpoolName(i),"Deadpool "+(i==0?"red":"blue")+" saber",PartyRhythmRideCosmetics.deadpoolModel(i),null,null);
            for(var prop:RidePassingProps.catalog())add(out,group,"rideprop:"+prop.id(),prop.name(),"Passing prop • "+prop.songTitle(),prop.model(),null,null);
        }else if(group==Game.BINGO){
            for(var h:CosmeticProfile.customHats())add(out,group,"hat:"+h.id(),h.name(),"Pet hat • "+h.availability(),h.model(),null,h.id());
            for(String type:List.of("companion","rare","mythic"))add(out,group,"crate:"+type,"",type+" crate model",CosmeticProfile.crateModelSnapshot(type),null,null);
        }else{
            for(String theme:GuessWhoThemes.names().stream().sorted().toList()){
                List<GuessWhoThemes.Head> heads=GuessWhoThemes.get(theme);
                for(int i=0;i<heads.size();i++){var h=heads.get(i);add(out,group,"guess:"+theme+":"+i,h.name(),"Guess Who • "+theme+" #"+(i+1),h.stack(),null,null);}
            }
        }
        for(String id:MenuIcons.ALL){
            Game tab=id.equals("hungergames")?Game.HG:id.equals("ride")?Game.RIDE:MenuIcons.BINGO.contains(id)||MenuIcons.PAGES.contains(id)?Game.BINGO:Game.OTHER;
            if(group==tab)add(out,group,"icon:"+id,"","Menu icon • "+id,CosmeticProfile.menuIconModel(id),null,null);
        }
        String copied=ModelClipboard.exactModel();if(!copied.isBlank())add(out,group,"clipboard",ModelClipboard.sourceName(),"Model clipboard • Send To",copied,null,null);
        out.sort(Comparator.comparingInt((Entry e)->e.id().equals("clipboard")?0:1).thenComparing(Entry::name,String.CASE_INSENSITIVE_ORDER).thenComparing(Entry::id));return List.copyOf(out);
    }
    private static String roleName(HungerArsenal.Type type){return switch(type){case SWING->"Sword / melee";case THROW->"Returning throw";case GRENADE->"Grenade";case FOOD->"Food";case SHIELD->"Shield drink";case GUN->"Gun";case THROWABLE_SHIELD->"Throwable shield";case THROWABLE->"Throwable";case MUSHROOM->"Big mushroom";case MINI_MUSHROOM->"Mini mushroom";case JETPACK->"Jetpack";};}
    private String exactModel(){
        if(selected==null||preview.isEmpty())return "";
        if(selected.model().startsWith("nbt64:"))return selected.model(); // already verified by registry-aware decode
        var verified=RideCosmeticSnapshot.capture(preview);
        return verified.ok()?verified.model():"";
    }
    private List<Destination> destinations(Game target){
        List<Destination> out=new ArrayList<>();
        if(target==Game.BINGO)out.add(new Destination(target,Kind.HAT,"Create new named shop hat (0 Bingold)","","",-1,null,null,false));
        else if(target==Game.RIDE){
            for(int i=0;i<2;i++)out.add(new Destination(target,Kind.RIDE,"Set "+(i==0?"red":"blue")+" saber",Integer.toString(i),PartyRhythmRideCosmetics.savedModel(i),i,null,null,true));
            String title=RidePassingProps.selectedTitle();if(!title.isBlank())out.add(new Destination(target,Kind.RIDE_PROP,"Create passing prop • "+title,PartyRhythmRide.selectedSongId(),"",-1,null,null,false));
        }else if(target==Game.HG){
            for(var type:HungerArsenal.Type.values())out.add(new Destination(target,Kind.HG_NEW,"New virtual "+roleName(type),"","",-1,type,null,false));
            for(var model:HungerArsenal.transferTargets())out.add(new Destination(target,Kind.HG_EXISTING,"Replace model • "+model.name(),model.id(),model.stack(),-1,model.type(),model,true));
            out.add(new Destination(target,Kind.BULLET,"Set default bullet model","",HungerBulletCosmetic.exactSaved(""),-1,null,null,true));
            for(var m:HungerArsenal.models())if(m.type()==HungerArsenal.Type.GUN)out.add(new Destination(target,Kind.BULLET,"Set bullet • "+m.name(),m.id(),HungerBulletCosmetic.exactSaved(m.id()),-1,null,null,true));
        }else if(GuessWhoThemes.acceptsTransfer(preview)){
            for(String t:GuessWhoThemes.names().stream().sorted().toList()){
                var heads=GuessWhoThemes.get(t);
                if(heads.size()<24)out.add(new Destination(target,Kind.GUESS_ADD,t+" • add head #"+(heads.size()+1),t,"",heads.size(),null,null,false));
                for(int i=0;i<heads.size();i++){
                    var h=heads.get(i);out.add(new Destination(target,Kind.GUESS_REPLACE,t+" #"+(i+1)+" • "+h.name(),t,h.name()+"\n"+h.stack(),i,null,null,true));
                }
            }
        }
        return List.copyOf(out);
    }
    private void refresh(){clearWidgets();init();}
    private void setGame(Game next){game=next;page=Page.CATALOG;listPage=0;selected=null;preview=ItemStack.EMPTY;status="";refresh();}
    private void select(Entry entry){selected=entry;preview=HeldModel.decode(entry.model(),"");status=preview.isEmpty()?"Saved model cannot be decoded in this world. No copy allowed.":"";refresh();}
    private void chooseGame(Game next){destinationGame=next;roles=destinations(next);rolePage=0;page=Page.ROLE;status=roles.isEmpty()?"No compatible registry role for this actual item.":"";refresh();}
    private void chooseRole(Destination role){destination=role;page=Page.CONFIRM;status="";refresh();}
    private void back(){
        switch(page){case CATALOG->{onClose();return;}case GAME->page=Page.CATALOG;case ROLE->page=Page.GAME;case CONFIRM->page=Page.ROLE;}
        status="";refresh();
    }
    private void fit(){
        if(selected==null)return;
        var c=Minecraft.getInstance();
        if(selected.game()==Game.HG&&selected.fitPet()!=null)c.gui.setScreen(new PartyAccessoriesScreen(true,selected.fitPet(),selected.fitItem()));
        else if(selected.game()==Game.BINGO&&selected.fitItem()!=null)c.gui.setScreen(new PartyAccessoriesScreen(false,null,selected.fitItem()));
    }
    private void transfer(){
        if(!PartyGamesClient.authorizedDeveloper()||Minecraft.getInstance().level==null){status="Developer access and a loaded world are required.";return;}
        if(selected==null||destination==null)return;
        if(catalog(selected.game()).stream().noneMatch(e->e.id().equals(selected.id())&&e.model().equals(selected.model())&&e.name().equals(selected.name()))){status="Source registration changed. Return to the catalog and select again.";return;}
        String model=exactModel(),name=selected.name();if(model.isBlank()){status="Could not preserve the complete model. Nothing changed.";return;}
        Destination d=destination;boolean ok=false;String detail="";
        switch(d.kind()){
            case HAT->{
                if(name.length()>48||model.length()>32768){detail="Name/model too large for a shareable Bingo hat; nothing was truncated.";break;}
                if(CosmeticProfile.findCustomHat(name)!=null){detail="A Bingo hat with that exact name exists. It was not overwritten.";break;}
                String item=BuiltInRegistries.ITEM.getKey(preview.getItem()).toString();
                ok=!CosmeticProfile.registerCustomHat(name,item,model,"shop",0).isBlank();detail="Created a new named Bingo shop hat.";
            }
            case HG_NEW->{ok=!HungerArsenal.transferNew(name,model,d.type()).isBlank();detail="New virtual HG model saved (standard role settings).";}
            case HG_EXISTING->{ok=HungerArsenal.transferExisting(d.existing(),name,model);detail="Copied into selected HG role; gameplay settings unchanged.";}
            case BULLET->{ok=HungerBulletCosmetic.transfer(d.target(),d.before(),name,model);detail="Selected visual bullet saved for the next round.";}
            case RIDE->{
                if(!Objects.equals(PartyRhythmRideCosmetics.savedModel(d.slot()),d.before())){detail="The selected saber changed; choose its target again.";break;}
                ok=PartyRhythmRideCosmetics.transfer(d.slot(),name,model);detail="Saved exact "+(d.slot()==0?"red":"blue")+" saber model for the base saber style.";
            }
            case RIDE_PROP->{
                if(!Objects.equals(PartyRhythmRide.selectedSongId(),d.target())){detail="The selected song changed; choose its target again.";break;}
                ok=RidePassingProps.transferSelected(name,model);detail="Created an independent passing prop for the selected Ride song.";
            }
            case GUESS_ADD,GUESS_REPLACE->{
                var heads=GuessWhoThemes.get(d.target());
                if(d.kind()==Kind.GUESS_ADD&&heads.size()!=d.slot()||d.kind()==Kind.GUESS_REPLACE&&(d.slot()>=heads.size()||!d.before().equals(heads.get(d.slot()).name()+"\n"+heads.get(d.slot()).stack()))){detail="Guess Who theme changed; choose a slot again.";break;}
                detail=GuessWhoThemes.transfer(d.target(),d.slot(),name,model);ok=detail.startsWith("Saved");
            }
        }
        if(!ok){status=detail.startsWith("Name")||detail.startsWith("A Bingo")||detail.contains("changed")||d.kind()==Kind.GUESS_ADD||d.kind()==Kind.GUESS_REPLACE?detail:"Copy rejected (duplicate name, size limit, changed target or save failure). No original was removed.";return;}
        status=detail+" Source remains unchanged.";
        page=Page.CATALOG;selected=null;preview=ItemStack.EMPTY;refresh();
    }
    private Button button(String text,int x,int y,int w,int h,boolean enabled,Runnable action){
        var b=Button.builder(Component.literal(font.plainSubstrByWidth(text,Math.max(6,w-8))),v->action.run()).bounds(x,y,Math.max(9,w),h).build();b.active=enabled;addRenderableWidget(b);return b;
    }
    private int panelWidth(){return Math.max(150,Math.min(580,width-12));}
    private int panelX(){return (width-panelWidth())/2;}
    private int catalogRows(){return Math.max(1,(height-125)/21);}
    private int roleRows(){return Math.max(1,(height-108)/21);}
    @Override protected void init(){
        int w=panelWidth(),x=panelX(),cx=width/2;int footer=height-24;
        if(page==Page.CATALOG){
            entries=catalog(game);int tab=(w-9)/4;
            for(int i=0;i<Game.values().length;i++){Game g=Game.values()[i];button(g.label,x+i*(tab+3),26,tab,20,g!=game,()->setGame(g));}
            int left=Math.max(80,(int)(w*.54)),rows=catalogRows(),pages=Math.max(1,(entries.size()+rows-1)/rows);
            listPage=Math.min(listPage,pages-1);
            for(int i=0;i<rows&&listPage*rows+i<entries.size();i++){Entry e=entries.get(listPage*rows+i);button(e.name()+" • "+e.role(),x,52+i*21,left,19,selected==null||!selected.id().equals(e.id()),()->select(e));}
            if(pages>1){button("<",x,height-50,28,16,listPage>0,()->{listPage--;refresh();});button(">",x+left-28,height-50,28,16,listPage+1<pages,()->{listPage++;refresh();});}
            int px=x+left+7,pw=w-left-7;button("SEND TO",px,height-69,pw,20,selected!=null&&!preview.isEmpty(),()->{page=Page.GAME;status="";refresh();});
            button("FIT / ADJUST",px,height-47,pw,18,selected!=null&&selected.fitItem()!=null&&(selected.game()!=Game.HG||selected.fitPet()!=null),this::fit);
            button("CLOSE",x,footer,w/3-3,18,true,this::onClose);
            if(game==Game.HG)button("HG ARSENAL",x+w/3,footer,w/3-3,18,true,()->Minecraft.getInstance().gui.setScreen(new HungerArsenalScreen()));
            if(game==Game.BINGO)button("PET FITTING",x+w/3,footer,w/3-3,18,true,()->Minecraft.getInstance().gui.setScreen(new PartyAccessoriesScreen()));
        }else if(page==Page.GAME){
            int bw=Math.min(226,w-12),bx=cx-bw/2,y=55;
            for(Game g:Game.values()){boolean compatible=!destinations(g).isEmpty();button(g.label,bx,y,bw,22,compatible,()->chooseGame(g));y+=25;}
            button("BACK",x,footer,w/2-3,18,true,this::back);
        }else if(page==Page.ROLE){
            int rows=roleRows(),pages=Math.max(1,(roles.size()+rows-1)/rows);rolePage=Math.min(rolePage,pages-1);
            for(int i=0;i<rows&&rolePage*rows+i<roles.size();i++){
                Destination d=roles.get(rolePage*rows+i);button((d.replace()?"SET • ":"ADD • ")+d.title(),x,50+i*21,w,19,true,()->chooseRole(d));
            }
            if(pages>1){button("<",x,height-48,30,17,rolePage>0,()->{rolePage--;refresh();});button(">",x+w-30,height-48,30,17,rolePage+1<pages,()->{rolePage++;refresh();});}
            button("BACK",x,footer,w/2-3,18,true,this::back);
        }else{
            button(destination.replace()?"CONFIRM SET / REPLACE":"CONFIRM CREATE COPY",x+w/2,footer,w-w/2,18,true,this::transfer);
            button("BACK",x,footer,w/2-3,18,true,this::back);
        }
    }
    private void text(GuiGraphicsExtractor g,String t,int cx,int y,int color,int w){g.centeredText(font,Component.literal(font.plainSubstrByWidth(t,Math.max(8,w))),cx,y,color);}
    private void item(GuiGraphicsExtractor g,int cx,int cy,int size){
        if(preview.isEmpty())return;var pose=g.pose();pose.pushMatrix();try{pose.translate(cx,cy);pose.scale(size/16f,size/16f);g.item(preview,-8,-8);}finally{pose.popMatrix();}
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        int w=panelWidth(),x=panelX(),cx=width/2;
        g.fill(0,0,width,height,0xff101a30);g.fill(x-4,4,x+w+4,height-4,PANEL);
        text(g,"PARTY GAMES • COSMETIC EDITOR",cx,10,ACCENT,w);
        if(page==Page.CATALOG){
            int left=Math.max(80,(int)(w*.54)),px=x+left+7,pw=w-left-7;
            g.fill(px,52,px+pw,Math.max(53,height-72),0xff263a57);
            if(selected!=null){text(g,selected.name(),px+pw/2,57,GOLD,pw-8);text(g,selected.role(),px+pw/2,69,MUTED,pw-8);item(g,px+pw/2,(82+Math.max(82,height-76))/2,Math.max(15,Math.min(60,Math.min(pw-8,height-155))));}
            else text(g,"Select a saved model",px+pw/2,70,MUTED,pw-8);
            if(entries.isEmpty())text(g,"No registered item models in "+game.label,x+left/2,62,WHITE,left-4);
            int pages=Math.max(1,(entries.size()+catalogRows()-1)/catalogRows());if(pages>1)text(g,(listPage+1)+"/"+pages,x+left/2,height-47,MUTED,left);
        }else if(page==Page.GAME){text(g,"Send "+selected.name()+" to a game",cx,33,GOLD,w);text(g,"Only compatible actual registry roles are offered.",cx,45,MUTED,w);}
        else if(page==Page.ROLE){text(g,"Destination: "+destinationGame.label,cx,31,GOLD,w);text(g,"Choose exactly one role",cx,42,MUTED,w);int pages=Math.max(1,(roles.size()+roleRows()-1)/roleRows());if(pages>1)text(g,(rolePage+1)+"/"+pages,cx,height-44,MUTED,w);}
        else {
            text(g,selected.name()+" → "+destination.game().label,cx,32,GOLD,w);
            text(g,destination.title(),cx,47,WHITE,w);
            item(g,cx,Math.max(75,(height-34)/2),Math.max(16,Math.min(52,height-135)));
            text(g,destination.replace()?"This changes only the explicitly selected destination model.":"Creates a separate registration. No real inventory is changed.",cx,height-55,destination.replace()?GOLD:MUTED,w);
            if(destination.kind()==Kind.HG_EXISTING)text(g,"Existing weapon settings/rarity remain unchanged.",cx,height-43,MUTED,w);
        }
        if(!status.isBlank())text(g,status,cx,height-35,GOLD,w);
        super.extractRenderState(g,mx,my,dt);
    }
    @Override public void onClose(){if(page!=Page.CATALOG){back();return;}Minecraft.getInstance().gui.setScreen(null);}
    @Override public boolean isPauseScreen(){return false;}
}
