package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

/** A notebook-like vertical answer sheet; answers are never shown until the reveal. */
final class PartyNpatScreen extends Screen {
    private static final int INK=0xff243449,PAPER=0xfff8f5ea,BLUE=0xff3d70a3,GOLD=0xfff7d26c;
    private String key="";
    private final List<EditBox> boxes=new ArrayList<>();
    PartyNpatScreen(){super(Component.literal("NPAT • Categories"));}
    private String stateKey(){return PartyNpat.hasSession()+"|"+PartyNpat.phase()+"|"+PartyNpat.round()+"|"+PartyNpat.locked()+"|"+PartyNpat.readyLocal()+"|"+PartyNpat.readyCount()+"|"+PartyNpat.hasInvite();}
    private int sheetWidth(){return Math.min(390,width-24);}
    private int left(){return (width-sheetWidth())/2;}
    private int rowHeight(){return Math.max(16,Math.min(32,(height-94)/5));}
    private int top(){return 51;}
    private int labelWidth(){return Math.min(90,sheetWidth()/3);}
    private Button btn(String t,int x,int y,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(t),b->r.run()).bounds(x,y,w,20).build());}
    @Override protected void init(){
        key=stateKey();boxes.clear();int cx=width/2,l=left(),w=sheetWidth();
        if(!PartyNpat.hasSession()){
            int y=Math.max(66,height/2-35);
            if(PartyNpat.connected()){
                if(PartyNpat.isHost())btn("START PARTY GAME",cx-90,y,180,()->PartyNpat.start(false)).active=PartyNpat.canStart();
                else btn(PartyNpat.readyLocal()?"UNREADY":"READY",cx-90,y,180,PartyNpat::toggleReady).active=PartyNpat.hasInvite();
                btn("MANAGE PARTY",cx-90,y+24,180,PartyNpat::party);
            }else btn("CREATE / JOIN PARTY",cx-90,y,180,PartyNpat::party);
            btn("SOLO PRACTICE",cx-90,y+48,180,()->PartyNpat.start(true));
            btn("CLOSE",cx-45,height-25,90,()->Minecraft.getInstance().gui.setScreen(null));return;
        }
        if(PartyNpat.phase().equals("FORM")){
            List<String> cats=PartyNpat.categories(),values=PartyNpat.drafts();
            for(int i=0;i<cats.size();i++){
                final int index=i;int y=top()+i*rowHeight()+2;
                var box=new EditBox(font,l+labelWidth()+8,y,w-labelWidth()-16,rowHeight()-4,Component.literal(cats.get(i)));
                box.setMaxLength(64);box.setValue(i<values.size()?values.get(i):"");box.setEditable(!PartyNpat.locked());box.setResponder(s->PartyNpat.edit(index,s));boxes.add(addRenderableWidget(box));
            }
            btn(PartyNpat.locked()?"ANSWERS LOCKED":"DONE • LOCK ANSWERS",cx-88,height-27,176,PartyNpat::lock).active=!PartyNpat.locked();
        }else if(PartyNpat.phase().equals("RESULT")){
            btn("BACK TO PARTY",cx-90,height-28,180,()->{PartyNpat.stop();SharedPartyGame.open();});
        }
    }
    @Override public void tick(){super.tick();if(!key.equals(stateKey())){clearWidgets();init();}}
    private void text(GuiGraphicsExtractor g,String s,int x,int y,int color){g.centeredText(font,Component.literal(font.plainSubstrByWidth(s,Math.max(1,width-16))),x,y,color);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff172739);g.fill(0,0,width,37,0xff284967);g.fill(0,35,width,37,GOLD);
        text(g,"NPAT  /  CATEGORIES",width/2,7,GOLD);
        if(!PartyNpat.hasSession()){
            text(g,"5 ROUNDS  •  2 MINUTES  •  10 / 5 / 0 POINTS",width/2,23,0xfff6f7ff);
            text(g,PartyNpat.connected()?"READY: "+PartyNpat.readyCount()+"   •   2–8 PLAYERS":"PLAY WITH FRIENDS OR TWO PRACTICE BOTS",width/2,44,0xfff6f7ff);
        }else{
            var v=PartyNpat.currentView();String phase=PartyNpat.phase();
            text(g,"ROUND "+(PartyNpat.round()+1)+"/5     LETTER: "+PartyNpat.letter()+"    "+(phase.equals("FORM")?String.format(Locale.ROOT,"%d:%02d",PartyNpat.seconds()/60,PartyNpat.seconds()%60):phase.equals("REVEAL")?"REVEAL "+(PartyNpat.num(v,"reveal")+1)+"/"+PartyNpat.num(v,"players"):"FINAL SCORES"),width/2,22,0xfff6f7ff);
            int l=left(),w=sheetWidth(),rh=rowHeight();
            if(phase.equals("FORM")||phase.equals("REVEAL")){
                g.fill(l-2,top()-3,l+w+2,top()+5*rh+2,0xff8da9c0);
                var cats=PartyNpat.categories();var answers=PartyNpat.arr(v,"answers");
                for(int i=0;i<cats.size();i++){int y=top()+i*rh;g.fill(l,y,l+w,y+rh-1,PAPER);g.fill(l+labelWidth(),y,l+labelWidth()+1,y+rh-1,BLUE);
                    text(g,cats.get(i).toUpperCase(Locale.ROOT),l+labelWidth()/2,y+rh/2-4,INK);
                    if(phase.equals("REVEAL")&&i<answers.size()){
                        var a=answers.get(i).getAsJsonObject();int pts=PartyNpat.num(a,"points");String s=PartyNpat.str(a,"text");String label=s.isBlank()?"—":font.plainSubstrByWidth(s,w-labelWidth()-62);
                        text(g,label,l+labelWidth()+(w-labelWidth()-34)/2,y+rh/2-4,INK);
                        text(g,"+"+pts,l+w-22,y+rh/2-4,pts==10?0xff218443:pts==5?0xffac6e13:0xffb23a41);
                    }
                }
                if(phase.equals("FORM"))text(g,"Start each answer with "+PartyNpat.letter()+" • "+PartyNpat.num(v,"done")+"/"+PartyNpat.num(v,"players")+" ready",width/2,39,0xfff6f7ff);
                else {text(g,PartyNpat.str(v,"name")+" • +"+PartyNpat.num(v,"roundScore")+" points",width/2,39,0xfff6f7ff);text(g,"TOTAL: "+PartyNpat.num(v,"total")+"   •   Next in "+PartyNpat.seconds()+"s",width/2,height-25,GOLD);}
            }else if(phase.equals("RESULT")){
                var scores=PartyNpat.arr(v,"scores");int y=49;int best=scores.size()>0?PartyNpat.num(scores.get(0).getAsJsonObject(),"points"):0;
                for(var e:scores){var row=e.getAsJsonObject();int points=PartyNpat.num(row,"points");text(g,(points==best?"★ ":"")+PartyNpat.str(row,"name")+"   "+points+" pts",width/2,y,points==best?GOLD:0xfff6f7ff);y+=Math.max(12,Math.min(20,(height-80)/Math.max(1,scores.size())));}
            }
        }
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public void onClose(){PartyNpat.flush();super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
}
