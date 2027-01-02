package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Local two-item, totem-style reveal; uses only already-authoritatively revealed choices. */
final class RpsRoundPresentation {
    static final int DURATION=QuickDuelState.RPS_REVEAL_MS;
    private static final int IMPACT=950;
    private static Object world;
    private static String match="";
    private static int round=-1,left=-1,right=-1,win=-1;
    private static boolean finalRound;
    private static long started;
    private RpsRoundPresentation(){}
    private static void clear(){match="";round=left=right=win=-1;started=0;finalRound=false;}
    static void observe(Minecraft mc){
        if(world!=mc.level){world=mc.level;clear();}
        if(mc.level==null||!QuickDuelState.hasMatch()||QuickDuelState.game()!=QuickDuelState.Game.ROCK_PAPER_SCISSORS){clear();return;}
        int side=QuickDuelState.localSide(),a=QuickDuelState.choice(side),b=QuickDuelState.choice(1-side);
        if(a<0||b<0){left=right=-1;started=0;return;}
        String id=QuickDuelState.matchId();int n=QuickDuelState.roundNumber();
        if(!id.equals(match)||n!=round||left<0||right<0){
            match=id;round=n;left=a;right=b;win=a==b?-1:(a+2)%3==b?0:1;
            finalRound=!QuickDuelState.active();started=System.currentTimeMillis();
        }
    }
    private static long age(){return System.currentTimeMillis()-started;}
    static boolean animating(){long ms=age();return started>0&&left>=0&&right>=0&&ms>=0&&ms<DURATION;}
    static boolean concealing(){return animating()&&age()<IMPACT;}
    private static float ease(float value){float v=Math.max(0f,Math.min(1f,value));return v*v*(3f-2f*v);}
    private static int alpha(int rgb,int a){return (Math.max(0,Math.min(255,a))<<24)|(rgb&0xffffff);}
    private static void text(GuiGraphicsExtractor g,String value,int x,int y,float scale,int colour,int maxWidth){
        var f=Minecraft.getInstance().font;String label=f.plainSubstrByWidth(value,Math.max(1,(int)(maxWidth/scale)));
        var pose=g.pose();pose.pushMatrix();try{pose.translate(x,y);pose.scale(scale,scale);g.centeredText(f,Component.literal(label),0,0,colour);}finally{pose.popMatrix();}
    }
    private static void ring(GuiGraphicsExtractor g,int x,int y,int radius,int colour,int opacity){
        for(int i=0;i<24;i++){double angle=i*Math.PI/12d;int px=x+(int)Math.round(Math.cos(angle)*radius),py=y+(int)Math.round(Math.sin(angle)*radius*.68);g.fill(px-1,py-1,px+2,py+2,alpha(colour,opacity));}
    }
    private static void item(GuiGraphicsExtractor g,int choice,float x,float y,float size,float flip,float roll){
        var pose=g.pose();pose.pushMatrix();try{pose.translate(x,y);pose.rotate(roll);pose.scale(size/16f*flip,size/16f);g.item(QuickDuelUi.rpsItem(choice),-8,-8);}finally{pose.popMatrix();}
    }
    static void draw(GuiGraphicsExtractor g){
        if(!animating())return;long ms=age();boolean result=ms>=IMPACT;
        int w=g.guiWidth(),h=g.guiHeight(),cx=w/2,cy=h/2;
        if(w<80||h<55)return;
        int panelW=Math.min(w-12,358),panelH=Math.min(h-10,Math.max(56,Math.min(166,panelW*52/100)));
        int x=cx-panelW/2,y=cy-panelH/2,span=panelW*27/100,iy=y+panelH*52/100;
        int hue=!result?0xffe4c978:win<0?0xffffd265:win==0?0xff78f6b2:0xffff8188;
        float exit=ease((ms-2850)/350f);int opacity=(int)(237*(1-exit));
        g.fill(x-2,y-2,x+panelW+2,y+panelH+2,alpha(hue,opacity));g.fill(x,y,x+panelW,y+panelH,alpha(0x101827,opacity));
        g.fill(x+3,y+3,x+panelW-3,y+panelH-3,alpha(0x26364b,(int)(105*(1-exit))));
        int labelY=y+Math.max(4,panelH/12),footerY=y+panelH-Math.max(14,panelH/8);
        String title=!result?"ROCK • PAPER • SCISSORS":win<0?"ROUND DRAW":win==0?(finalRound?"YOU WIN THE MATCH!":"YOU WIN THE ROUND!"):(finalRound?"YOU LOSE THE MATCH":"OPPONENT WINS THE ROUND");
        text(g,title,cx,labelY,Math.max(.85f,Math.min(1.6f,panelW/205f)),hue,panelW-12);
        float enter=ease(ms/760f),base=Math.max(8f,Math.min(71f,Math.min(panelH*.41f,panelW*.22f)));
        for(int side=0;side<2;side++){
            int sign=side==0?-1:1,px=cx+sign*span;boolean victorious=result&&win==side,loser=result&&win>=0&&win!=side;
            float rise=ease((ms-IMPACT)/270f),settle=(float)Math.sin((ms-IMPACT)/140d)*(1-rise);
            float dx=sign*(1-enter)*panelW*.125f;float py=iy+(1-enter)*panelH*.19f+(loser?rise*base*.13f:0)-((victorious?rise:0)*base*.08f);
            float size=base*(.24f+.76f*enter)*(victorious?1+.20f*rise+.09f*settle:loser?1-.29f*rise:1);
            float yaw=(float)Math.cos(4*Math.PI*enter);if(Math.abs(yaw)<.12f)yaw=yaw<0?-.12f:.12f;
            float roll=sign*(float)(2*Math.PI*(1-enter))+ (loser?sign*.31f*rise:0);
            int ringColour=victorious?0xff78f6b2:loser?0xffe57580:win<0&&result?0xffffd265:0xffb7c9e7;
            ring(g,px,iy,(int)(base*.56f),ringColour,victorious?230:80);
            if(victorious&&ms<2600){for(int i=0;i<14;i++){double a=i*Math.PI*2/14d;double t=((ms-IMPACT)+i*37)%760/760d;int sx=px+(int)(Math.cos(a)*base*(.48+.45*t)),sy=iy+(int)(Math.sin(a)*base*(.42+.40*t));g.fill(sx-1,sy-1,sx+2,sy+2,alpha(i%2==0?0xfffbba:0x65f6be,(int)(225*(1-t))));}}
            item(g,side==0?left:right,px+dx,py,size*(1-.92f*exit),yaw,roll);
            String name=side==0?"YOU":QuickDuelState.playerName(1-QuickDuelState.localSide()).toUpperCase(java.util.Locale.ROOT);
            text(g,name,px,footerY,1f,side==0?0xfff6d86c:0xffd0dff8,panelW/2-12);
            if(panelH>=105&&result)text(g,QuickDuelUi.choiceName(side==0?left:right),px,footerY-11,.9f,ringColour,panelW/2-12);
        }
        text(g,win<0&&result?"=":result?"VS":"•",cx,iy-5,1.2f,hue,24);
        if(panelH>=105&&result)text(g,QuickDuelState.score(QuickDuelState.localSide())+" : "+QuickDuelState.score(1-QuickDuelState.localSide()),cx,y+panelH-12,.9f,0xfff3f7ff,42);
    }
}
