package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Compact, accessible party-card table. Only the local player's hand is rendered. */
final class PartyFamilyCardScreen extends Screen {
    private static final int BG=0xff101520,PANEL=0xff202938,GOLD=0xffffcd70,WHITE=0xfff8f3e7,MUTED=0xffaab8cb;
    private static final int BLUE=0xff3b659d,TEAL=0xff287b71,RED=0xffa04451;
    private final ArrayList<Hit> hits=new ArrayList<>();
    private record Hit(int x,int y,int w,int h,Runnable run){}
    private int page;
    private String pageKey="";
    private boolean scoreView;
    private int mx,my;
    PartyFamilyCardScreen(){super(Component.literal("Party Cards"));PartyFamilyCardPopout.disableForFull();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(e.button()==0)for(Hit h:List.copyOf(hits))if(e.x()>=h.x&&e.x()<h.x+h.w&&e.y()>=h.y&&e.y()<h.y+h.h){h.run.run();return true;}
        return super.mouseClicked(e,dbl);
    }
    private void label(GuiGraphicsExtractor g,String t,int x,int y,int color){
        g.centeredText(font,Component.literal(t),x,y,color);
    }
    private String fit(String s,int max){if(s==null)return "";return font.plainSubstrByWidth(s,Math.max(1,max));}
    private void wrapped(GuiGraphicsExtractor g,String content,int x,int y,int w,int lines,int color){
        List<String> out=new ArrayList<>();String line="";
        for(String part:content.split("\\s+")){
            String next=line.isEmpty()?part:line+" "+part;
            if(font.width(next)>w&&!line.isEmpty()){out.add(fit(line,w));line=part;}
            else line=next;
        }
        if(!line.isEmpty())out.add(fit(line,w));
        int shown=Math.min(lines,out.size());
        for(int i=0;i<shown;i++)label(g,out.get(i),x,y+i*11,color);
    }
    private void button(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,int color,Runnable action){
        if(w<8||h<8)return;
        boolean hover=action!=null&&mx>=x&&mx<x+w&&my>=y&&my<y+h;
        g.fill(x+1,y+2,x+w+1,y+h+2,0xff090d14);
        g.fill(x,y,x+w,y+h,hover?GOLD:0xff42536b);
        g.fill(x+1,y+1,x+w-1,y+h-1,action==null?0xff28303b:color);
        label(g,fit(text,w-6),x+w/2,y+(h-9)/2,action==null?MUTED:WHITE);
        if(action!=null)hits.add(new Hit(x,y,w,h,action));
    }
    private void panel(GuiGraphicsExtractor g,int x,int y,int w,int h){
        g.fill(x,y,x+w,y+h,0xff35465b);g.fill(x+1,y+1,x+w-1,y+h-1,PANEL);
    }
    private void screenBack(){Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());}
    private void footer(GuiGraphicsExtractor g,boolean pageButtons,int pages){
        int y=height-24;
        boolean compact=PartyFamilyCardPopout.canOpen();
        int count=compact?4:3,w=Math.max(40,Math.min(112,(width-12-6*(count-1))/count)),x=(width-count*w-6*(count-1))/2;
        button(g,"BACK TO HUB",x,y,w,20,BLUE,this::screenBack);
        button(g,scoreView?"CARDS":"SCORES",x+w+6,y,w,20,BLUE,()->{scoreView=!scoreView;page=0;});
        if(compact)button(g,"POPOUT",x+2*(w+6),y,w,20,TEAL,PartyFamilyCardPopout::open);
        button(g,PartyFamilyCards.localHost()?"CLOSE TABLE":"LEAVE TABLE",x+(count-1)*(w+6),y,w,20,RED,()->{PartyFamilyCards.stop();scoreView=false;page=0;});
        if(pageButtons&&pages>1){
            button(g,"PREV",width/2-78,y-20,52,16,BLUE,()->page=Math.max(0,page-1));
            label(g,(page+1)+" / "+pages,width/2,y-17,MUTED);
            button(g,"NEXT",width/2+26,y-20,52,16,BLUE,()->page=Math.min(pages-1,page+1));
        }
    }
    private String playerName(PartyFamilyCards.View v,String id){
        if(id.equals(PartyFamilyCards.me()))return "You";
        return v.scores().stream().filter(s->s.id().equals(id)).map(PartyFamilyCards.Score::name).findFirst().orElse("Party member");
    }
    private void menu(GuiGraphicsExtractor g,PartyFamilyCards.View v,int left,int wide){
        int cx=width/2;
        label(g,"Pick the funniest answer to a silly sentence.",cx,43,WHITE);
        if(v!=null&&!v.joined()&&v.phase()!=PartyCardRules.Phase.LOBBY)
            label(g,"A party table is already playing.",cx,55,GOLD);
        else label(g,"A family-friendly card game for everyone.",cx,55,MUTED);
        int y=height/2-18,h=23;
        button(g,"SOLO PRACTICE  •  2 BOTS",left,y,wide,h,TEAL,()->{PartyFamilyCards.practice();scoreView=false;});
        if(PartyFamilyCards.canHost())
            button(g,"OPEN SHARED PARTY TABLE",left,y+28,wide,h,BLUE,()->{PartyFamilyCards.createTable();scoreView=false;});
        else if(v!=null&&v.phase()==PartyCardRules.Phase.LOBBY&&!v.joined())
            button(g,"JOIN PARTY TABLE  •  "+v.scores().size()+" PLAYERS",left,y+28,wide,h,BLUE,PartyFamilyCards::join);
        else if(PartyGamesRelayClient.hasPartyMembership())
            button(g,"WAITING FOR PARTY HOST",left,y+28,wide,h,BLUE,null);
        else button(g,"OPEN SHARED PARTY",left,y+28,wide,h,BLUE,()->SharedPartyGame.openFor("partycards"));
        if(!PartyFamilyCards.notice().isBlank())label(g,fit(PartyFamilyCards.notice(),width-12),cx,height-39,GOLD);
        button(g,"BACK TO HUB",cx-75,height-24,150,20,BLUE,this::screenBack);
    }
    private void drawScores(GuiGraphicsExtractor g,PartyFamilyCards.View v,int top,int bottom){
        List<PartyFamilyCards.Score> sc=new ArrayList<>(v.scores());
        sc.sort(Comparator.comparingInt(PartyFamilyCards.Score::points).reversed());
        int avail=Math.max(1,bottom-top),per=Math.max(1,avail/18),pages=Math.max(1,(sc.size()+per-1)/per);
        page=Math.max(0,Math.min(page,pages-1));
        int w=Math.min(width-20,360),x=(width-w)/2;
        for(int i=0;i<per&&page*per+i<sc.size();i++){
            PartyFamilyCards.Score s=sc.get(page*per+i);
            int y=top+i*18;
            panel(g,x,y,w,16);
            label(g,fit((s.id().equals(PartyFamilyCards.me())?"You":s.name())+(s.id().equals(v.judge())?"  •  JUDGE":"")+"  —  "+s.points()+" pt",w-8),w/2+x,y+4,i==0?GOLD:WHITE);
        }
        footer(g,true,pages);
    }
    private void lobby(GuiGraphicsExtractor g,PartyFamilyCards.View v,int left,int wide){
        int cx=width/2;
        label(g,v.scores().size()+" players seated • 3 minimum • 12 maximum",cx,45,GOLD);
        int cols=width>=340?3:2,top=61,available=Math.max(22,height-116),rows=Math.max(1,available/18);
        int per=cols*rows,pages=Math.max(1,(v.scores().size()+per-1)/per);
        page=Math.max(0,Math.min(page,pages-1));int cell=(wide-4*(cols-1))/cols;
        for(int i=0;i<per&&page*per+i<v.scores().size();i++){
            PartyFamilyCards.Score p=v.scores().get(page*per+i);int x=left+(i%cols)*(cell+4),y=top+(i/cols)*18;
            panel(g,x,y,cell,16);label(g,fit(playerName(v,p.id()),cell-4),x+cell/2,y+4,WHITE);
        }
        if(PartyFamilyCards.localHost())button(g,"START ROUNDS",width/2-75,height-49,150,20,TEAL,v.scores().size()>=3?PartyFamilyCards::start:null);
        else label(g,"Waiting for the host to start.",cx,height-46,MUTED);
        if(pages>1){
            button(g,"<",left,height-48,24,18,BLUE,()->page=Math.max(0,page-1));
            button(g,">",left+wide-24,height-48,24,18,BLUE,()->page=Math.min(pages-1,page+1));
        }
        if(!PartyFamilyCards.notice().isBlank())label(g,fit(PartyFamilyCards.notice(),width-10),cx,height-61,GOLD);
        footer(g,false,1);
    }
    private void card(GuiGraphicsExtractor g,int id,int x,int y,int w,int h,boolean enabled,boolean judging){
        boolean hover=enabled&&mx>=x&&mx<x+w&&my>=y&&my<y+h;
        g.fill(x+2,y+3,x+w+2,y+h+3,0xff090d14);
        g.fill(x,y,x+w,y+h,hover?GOLD:0xffcad5e7);
        g.fill(x+2,y+2,x+w-2,y+h-2,enabled?0xfffcf8ee:0xffc7ccd3);
        g.fill(x+2,y+2,x+w-2,y+5,judging?0xff69bbaa:0xffe7b66c);
        int maxLines=Math.max(1,(h-16)/11);
        wrapped(g,PartyCardRules.answerText(id),x+w/2,y+10,w-12,maxLines,0xff192436);
        if(enabled)hits.add(new Hit(x,y,w,h,()->{if(judging)PartyFamilyCards.choose(id);else PartyFamilyCards.submit(id);}));
    }
    private void cards(GuiGraphicsExtractor g,List<Integer> values,int left,int top,int wide,int bottom,boolean enabled,boolean judging){
        int cols=height<210?1:width>=460?3:2,rows=Math.max(1,Math.min(2,(bottom-top)/48));
        int per=cols*rows,pages=Math.max(1,(values.size()+per-1)/per);
        page=Math.max(0,Math.min(page,pages-1));
        int w=(wide-(cols-1)*7)/cols,h=Math.max(25,(bottom-top-(rows-1)*7)/rows);
        for(int i=0;i<per&&page*per+i<values.size();i++)card(g,values.get(page*per+i),left+(i%cols)*(w+7),top+(i/cols)*(h+7),w,h,enabled,judging);
        footer(g,true,pages);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        super.extractRenderState(g,mouseX,mouseY,delta);
        mx=mouseX;my=mouseY;hits.clear();
        g.fill(0,0,width,height,BG);
        for(int y=7;y<height;y+=30)for(int x=7;x<width;x+=30)g.fill(x,y,x+1,y+1,0xff303b49);
        int cx=width/2,wide=Math.min(width-24,540),left=cx-wide/2;
        g.fill(0,0,width,32,0xff0d1420);g.fill(0,30,width,32,GOLD);
        label(g,"PARTY CARDS",cx,6,GOLD);label(g,"Pick the funniest fill-in-the-blank answer",cx,18,MUTED);
        PartyFamilyCards.View v=PartyFamilyCards.view();
        String key=v==null?"menu":v.session()+v.phase()+v.round()+v.joined()+scoreView;
        if(!pageKey.equals(key)){pageKey=key;page=0;}
        if(v==null||!v.joined()){int mw=Math.min(wide,290);menu(g,v,(width-mw)/2,mw);return;}
        if(v.phase()==PartyCardRules.Phase.LOBBY){if(scoreView)drawScores(g,v,44,height-48);else lobby(g,v,left,wide);return;}
        if(v.phase()==PartyCardRules.Phase.FINISHED){
            label(g,"TABLE COMPLETE",cx,42,GOLD);
            int best=v.scores().stream().mapToInt(PartyFamilyCards.Score::points).max().orElse(0);
            String winners=v.scores().stream().filter(s->s.points()==best).map(s->playerName(v,s.id())).reduce((a,b)->a+", "+b).orElse("No winner");
            label(g,fit(winners+"  •  "+best+" points",width-18),cx,57,WHITE);
            drawScores(g,v,73,height-48);return;
        }
        int promptH=height<220?34:44;
        panel(g,left,36,wide,promptH);
        wrapped(g,PartyCardRules.promptText(v.prompt()),cx,42,wide-16,Math.max(1,(promptH-8)/11),WHITE);
        int infoY=36+promptH+4;
        String judge=playerName(v,v.judge());
        label(g,"Round "+v.round()+"   •   Judge: "+judge+"   •   "+PartyFamilyCards.remainingSeconds()+"s",cx,infoY,GOLD);
        int top=infoY+24,bottom=height-48;
        if(scoreView){drawScores(g,v,top,bottom);return;}
        if(v.phase()==PartyCardRules.Phase.SUBMIT){
            String status=PartyFamilyCards.localJudge()?"You are judging • wait for answers":v.submitted()?"Answer locked in!":"Choose one answer from your hand";
            label(g,fit(status+"   ("+v.submittedCount()+"/"+Math.max(1,v.scores().size()-1)+" played)",width-12),cx,infoY+11,WHITE);
            if(PartyFamilyCards.localJudge()||v.submitted()){
                label(g,"The answers will be shuffled before judging.",cx,Math.max(top,height/2+12),MUTED);
                footer(g,false,1);
            }else cards(g,v.hand(),left,top,wide,bottom,PartyFamilyCards.canSubmit(),false);
        }else if(v.phase()==PartyCardRules.Phase.JUDGE){
            label(g,PartyFamilyCards.localJudge()?"Choose the funniest answer!":"The judge is choosing an answer...",cx,infoY+11,WHITE);
            cards(g,v.options(),left,top,wide,bottom,PartyFamilyCards.canChoose(),true);
        }else{
            label(g,v.winner().isBlank()?fit(v.message(),width-10):playerName(v,v.winner())+" wins this round!",cx,infoY+11,GOLD);
            if(v.winningCard()>=0)card(g,v.winningCard(),cx-wide/4,top,wide/2,Math.max(28,bottom-top),false,true);
            footer(g,false,1);
        }
    }
}
