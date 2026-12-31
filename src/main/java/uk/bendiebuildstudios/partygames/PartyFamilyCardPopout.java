package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact presentation of the very same Party Cards table. T opens cursor; Escape resumes walking. */
public final class PartyFamilyCardPopout {
    private PartyFamilyCardPopout(){}
    private static boolean enabled,hidden,dragging,scoreView;
    private static double anchorX=1,anchorY=1;
    private static int preferredW=228,preferredH=190;
    private static PopoutGeometry.Resize resize;
    private static double resizeDx,resizeDy;
    private static Object world;
    private static int page;
    private static String pageKey="";
    private static final int BG=0xee142031,GOLD=0xffffcd70,WHITE=0xfff8f3e7,MUTED=0xffb7c6da;
    private static final int BLUE=0xff365781,TEAL=0xff267d71;
    private record Box(int x,int y,int w,int h){int right(){return x+w;}int bottom(){return y+h;}}
    private record CardBox(int id,Box box){}
    private record Layout(Box box,Box full,Box hide,Box previous,Box next,Box scores,
                          int promptY,int promptH,int statusY,int contentY,int contentBottom,int pages,
                          List<CardBox> cards,List<PartyFamilyCards.Score> scoreRows){}
    public static boolean canOpen(){
        var v=PartyFamilyCards.view();
        return v!=null&&v.joined()&&v.phase()!=PartyCardRules.Phase.LOBBY;
    }
    public static boolean enabled(){return enabled&&canOpen();}
    public static void open(){
        if(!canOpen())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        world=mc.level;enabled=true;hidden=false;dragging=false;resize=null;page=0;pageKey="";scoreView=false;
        mc.gui.setScreen(null);
    }
    public static void disableForFull(){enabled=false;hidden=false;dragging=false;resize=null;}
    public static void toggleVisibility(){if(enabled()){hidden=!hidden;dragging=false;resize=null;}}
    public static void tick(Minecraft mc){
        if(enabled&&(mc.level==null||mc.level!=world||!canOpen()))disableForFull();
        if(!(mc.gui.screen() instanceof ChatScreen)){dragging=false;resize=null;}
    }
    private static PopoutGeometry.Area area(int sw,int sh){
        return new PopoutGeometry.Area(6,sh<175?4:25,Math.max(7,sw-6),Math.max(sh<175?5:26,sh-(sh<175?16:29)));
    }
    private static PopoutGeometry.Rect rect(Box b){return new PopoutGeometry.Rect(b.x,b.y,b.w,b.h);}
    private static Box bounds(int sw,int sh){
        var b=PopoutGeometry.anchored(area(sw,sh),preferredW,preferredH,112,100,anchorX,anchorY);
        return new Box(b.x(),b.y(),b.w(),b.h());
    }
    private static void anchor(PopoutGeometry.Area a,PopoutGeometry.Rect r){
        anchorX=PopoutGeometry.fraction(r.x(),a.left(),a.right()-r.w());
        anchorY=PopoutGeometry.fraction(r.y(),a.top(),a.bottom()-r.h());
    }
    private static Box chip(int sw){return new Box(Math.max(2,sw-120),25,114,16);}
    private static boolean hit(Box b,double x,double y){return x>=b.x&&x<b.right()&&y>=b.y&&y<b.bottom();}
    private static String playerName(PartyFamilyCards.View v,String id){
        if(PartyFamilyCards.me().equals(id))return "You";
        return v.scores().stream().filter(s->s.id().equals(id)).map(PartyFamilyCards.Score::name).findFirst().orElse("Party member");
    }
    /** Single source for click targets and the render layout, recomputed after every phase/page/resize. */
    private static Layout layout(int sw,int sh,PartyFamilyCards.View v){
        Box b=bounds(sw,sh);
        String key=v.session()+"|"+v.round()+"|"+v.phase()+"|"+scoreView;
        if(!key.equals(pageKey)){pageKey=key;page=0;}
        Box hide=new Box(b.right()-16,b.y+3,13,13);
        Box full=new Box(hide.x-32,b.y+3,29,13);
        int footerY=b.bottom()-18;
        Box prev=new Box(b.x+4,footerY,17,14),next=new Box(b.x+23,footerY,17,14);
        int scoresW=Math.min(44,Math.max(20,b.w-54-PopoutGeometry.GRIP));
        Box scores=new Box(b.right()-4-PopoutGeometry.GRIP-scoresW,footerY,scoresW,14);
        int promptY=b.y+19,promptH=b.h>=160?34:b.h>=112?25:b.h>=90?18:10,statusY=promptY+promptH+3;
        int contentY=statusY+21,contentBottom=footerY-3;
        if(contentBottom-contentY<20)contentY=statusY+12;
        if(b.h<88)contentY=promptY+promptH+2; // keep at least one readable card on very short windows
        int avail=Math.max(1,contentBottom-contentY);
        List<CardBox> cardBoxes=new ArrayList<>();List<PartyFamilyCards.Score> scoreRows=new ArrayList<>();
        int pages=1;
        if(scoreView||v.phase()==PartyCardRules.Phase.FINISHED){
            List<PartyFamilyCards.Score> sc=new ArrayList<>(v.scores());
            sc.sort(Comparator.comparingInt(PartyFamilyCards.Score::points).reversed());
            int per=Math.max(1,avail/13);pages=Math.max(1,(sc.size()+per-1)/per);
            page=Math.max(0,Math.min(page,pages-1));
            for(int i=0;i<per&&page*per+i<sc.size();i++)scoreRows.add(sc.get(page*per+i));
        }else{
            List<Integer> ids=switch(v.phase()){
                case SUBMIT -> PartyFamilyCards.localJudge()||v.submitted()?List.of():v.hand();
                case JUDGE -> v.options();
                case RESULT -> v.winningCard()>=0?List.of(v.winningCard()):List.of();
                default -> List.of();
            };
            int cols=b.w>=176&&avail>=28?2:1;
            if(v.phase()==PartyCardRules.Phase.RESULT)cols=1;
            int rows=Math.max(1,Math.min(2,avail/42)),per=cols*rows;
            pages=Math.max(1,(ids.size()+per-1)/per);
            page=Math.max(0,Math.min(page,pages-1));
            int cw=Math.max(1,(b.w-10-(cols-1)*4)/cols),ch=Math.max(1,(avail-(rows-1)*4)/rows);
            if(v.phase()==PartyCardRules.Phase.RESULT){rows=1;ch=avail;}
            for(int i=0;i<per&&page*per+i<ids.size();i++){
                cardBoxes.add(new CardBox(ids.get(page*per+i),new Box(b.x+5+(i%cols)*(cw+4),contentY+(i/cols)*(ch+4),cw,ch)));
            }
        }
        return new Layout(b,full,hide,prev,next,scores,promptY,promptH,statusY,contentY,contentBottom,pages,List.copyOf(cardBoxes),List.copyOf(scoreRows));
    }
    private static String fit(String s,int w){
        return Minecraft.getInstance().font.plainSubstrByWidth(s==null?"":s,Math.max(1,w));
    }
    private static void label(GuiGraphicsExtractor g,String s,int cx,int y,int max,int color){
        var font=Minecraft.getInstance().font;
        g.centeredText(font,Component.literal(fit(s,max)),cx,y,color);
    }
    private static void wrapped(GuiGraphicsExtractor g,String words,int cx,int y,int max,int lines,int color){
        if(lines<=0)return;
        var font=Minecraft.getInstance().font;List<String> wrapped=new ArrayList<>();String line="";
        for(String word:words.split("\\s+")){
            String combined=line.isEmpty()?word:line+" "+word;
            if(!line.isEmpty()&&font.width(combined)>max){wrapped.add(fit(line,max));line=word;}
            else line=combined;
        }
        if(!line.isEmpty())wrapped.add(fit(line,max));
        for(int i=0;i<Math.min(lines,wrapped.size());i++)label(g,wrapped.get(i),cx,y+10*i,max,color);
    }
    private static void button(GuiGraphicsExtractor g,Box b,String text,int bg,boolean enabled){
        g.fill(b.x,b.y,b.right(),b.bottom(),enabled?0xff7892b0:0xff3c4757);
        g.fill(b.x+1,b.y+1,b.right()-1,b.bottom()-1,enabled?bg:0xff28303b);
        label(g,text,b.x+b.w/2,b.y+Math.max(1,(b.h-9)/2),b.w-3,enabled?WHITE:MUTED);
    }
    private static void drawCard(GuiGraphicsExtractor g,CardBox card,boolean actionable,boolean judging){
        Box b=card.box();
        if(b.h<12)return;
        g.fill(b.x,b.y,b.right(),b.bottom(),0xff8998aa);
        g.fill(b.x+1,b.y+1,b.right()-1,b.bottom()-1,actionable?0xfff9f5e9:0xffc8d1da);
        g.fill(b.x+1,b.y+1,b.right()-1,b.y+4,judging?0xff51bfac:GOLD);
        wrapped(g,PartyCardRules.answerText(card.id()),b.x+b.w/2,b.y+6,b.w-8,Math.max(1,(b.h-6)/10),0xff1b2634);
    }
    public static void render(GuiGraphicsExtractor g){
        if(!enabled())return;
        var screen=Minecraft.getInstance().gui.screen();
        if(screen!=null&&!(screen instanceof ChatScreen))return;
        if(hidden){button(g,chip(g.guiWidth()),"+ PARTY CARDS (F8)",BLUE,true);return;}
        var v=PartyFamilyCards.view();if(v==null)return;
        Layout l=layout(g.guiWidth(),g.guiHeight(),v);
        Box b=l.box;int cx=b.x+b.w/2;
        g.fill(b.x,b.y,b.right(),b.bottom(),BG);
        g.fill(b.x,b.y,b.right(),b.y+2,GOLD);
        g.fill(b.x,b.y+17,b.right(),b.y+18,0xff617088);
        label(g,"PARTY CARDS",b.x+PopoutGeometry.GRIP+(l.full.x-b.x-PopoutGeometry.GRIP)/2,b.y+5,l.full.x-b.x-PopoutGeometry.GRIP-4,GOLD);
        button(g,l.full,"FULL",BLUE,true);button(g,l.hide,"-",BLUE,true);
        if(v.phase()==PartyCardRules.Phase.FINISHED){
            label(g,"TABLE COMPLETE",cx,l.promptY+2,b.w-8,GOLD);
        }else{
            g.fill(b.x+5,l.promptY,b.right()-5,l.promptY+l.promptH,0xff293a50);
            wrapped(g,PartyCardRules.promptText(v.prompt()),cx,l.promptY+3,b.w-18,Math.max(1,(l.promptH-5)/10),WHITE);
        }
        String judge=playerName(v,v.judge());
        if(b.h>=88){
            if(v.phase()==PartyCardRules.Phase.FINISHED)label(g,"Final scores",cx,l.statusY,b.w-6,GOLD);
            else label(g,"R"+v.round()+"  •  "+judge+" judges  •  "+PartyFamilyCards.remainingSeconds()+"s",cx,l.statusY,b.w-6,GOLD);
        }
        String status=switch(v.phase()){
            case SUBMIT -> PartyFamilyCards.localJudge()?"Waiting for answers":v.submitted()?"Answer locked!":"Choose your answer";
            case JUDGE -> PartyFamilyCards.localJudge()?"Choose the funniest answer":"The judge is choosing";
            case RESULT -> v.winner().isBlank()?v.message():playerName(v,v.winner())+" wins!";
            case FINISHED -> "";
            default -> "";
        };
        if(scoreView&&v.phase()!=PartyCardRules.Phase.FINISHED)status="Scoreboard";
        if(l.contentY>=l.statusY+20)label(g,status,cx,l.statusY+10,b.w-6,WHITE);
        boolean actionable=v.phase()==PartyCardRules.Phase.SUBMIT?PartyFamilyCards.canSubmit():v.phase()==PartyCardRules.Phase.JUDGE&&PartyFamilyCards.canChoose();
        if(scoreView||v.phase()==PartyCardRules.Phase.FINISHED){
            for(int i=0;i<l.scoreRows.size();i++){
                var row=l.scoreRows.get(i);int y=l.contentY+i*13;
                g.fill(b.x+5,y,b.right()-5,y+12,0xff26384b);
                label(g,playerName(v,row.id())+"  —  "+row.points()+" pt",cx,y+2,b.w-16,i==0?GOLD:WHITE);
            }
        }else{
            for(CardBox card:l.cards)drawCard(g,card,actionable,v.phase()!=PartyCardRules.Phase.SUBMIT);
            if(l.cards.isEmpty())label(g,status,cx,l.contentY+2,b.w-8,MUTED);
        }
        button(g,l.previous,"<",BLUE,page>0);button(g,l.next,">",BLUE,page+1<l.pages);
        button(g,l.scores,scoreView?"CARDS":"SCORE",TEAL,v.phase()!=PartyCardRules.Phase.FINISHED);
        int middle=(l.next.right()+l.scores.x)/2,max=Math.max(8,l.scores.x-l.next.right()-4);
        String footer=l.pages>1?(page+1)+"/"+l.pages+"  •  T":"T TO PLAY";
        label(g,footer,middle,l.previous.y+3,max,MUTED);
        PopoutGrip.draw(g,rect(b));
    }
    public static boolean click(Screen screen,MouseButtonEvent e){
        if(!enabled()||!(screen instanceof ChatScreen))return false;
        double x=e.x(),y=e.y();
        if(hidden){if(!hit(chip(screen.width),x,y))return false;if(e.button()==0)hidden=false;return true;}
        var v=PartyFamilyCards.view();if(v==null)return false;
        Layout l=layout(screen.width,screen.height,v);
        if(!hit(l.box,x,y))return false;
        if(e.button()!=0)return true;
        var corner=PopoutGeometry.corner(rect(l.box),x,y);
        if(corner!=null){resizeDx=resizeDy=0;resize=new PopoutGeometry.Resize(rect(l.box),corner,x,y);dragging=false;return true;}
        if(hit(l.full,x,y)){PartyFamilyCards.open();return true;}
        if(hit(l.hide,x,y)){hidden=true;dragging=false;resize=null;return true;}
        if(y<l.box.y+18){dragging=true;return true;}
        if(hit(l.previous,x,y)){page=Math.max(0,page-1);return true;}
        if(hit(l.next,x,y)){page=Math.min(l.pages-1,page+1);return true;}
        if(hit(l.scores,x,y)){if(v.phase()!=PartyCardRules.Phase.FINISHED){scoreView=!scoreView;page=0;}return true;}
        for(CardBox card:l.cards)if(hit(card.box,x,y)){
            if(v.phase()==PartyCardRules.Phase.SUBMIT&&PartyFamilyCards.canSubmit())PartyFamilyCards.submit(card.id());
            else if(v.phase()==PartyCardRules.Phase.JUDGE&&PartyFamilyCards.canChoose())PartyFamilyCards.choose(card.id());
            return true;
        }
        return true;
    }
    public static boolean drag(Screen screen,MouseButtonEvent e,double dx,double dy){
        if(!enabled()||hidden||e.button()!=0||!(screen instanceof ChatScreen))return false;
        var a=area(screen.width,screen.height);
        if(resize!=null){
            resizeDx+=dx;resizeDy+=dy;
            var r=PopoutGeometry.resize(a,resize,resize.mouseX()+resizeDx,resize.mouseY()+resizeDy,112,100);
            preferredW=r.w();preferredH=r.h();anchor(a,r);return true;
        }
        if(!dragging)return false;
        anchor(a,PopoutGeometry.move(a,rect(bounds(screen.width,screen.height)),dx,dy));
        return true;
    }
    public static boolean release(Screen screen,MouseButtonEvent e){
        if((!dragging&&resize==null)||e.button()!=0||!(screen instanceof ChatScreen))return false;
        dragging=false;resize=null;return true;
    }
}
