package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Original local pixel-art Among Us presentation. No game rules or server actions. */
final class AmongGamePresentation {
    private static final int[] COLOURS={0xFFE34B59,0xFF5599FF,0xFF55D878,0xFFFFD34E,0xFFB46BE8,0xFF35D8D0,0xFFFF9A42,0xFFFF83B8,0xFF9BDF48,0xFFFF55E5,0xFF8ADCF0,0xFFBFC7D2,0xFF777777,0xFF9A6846,0xFF292929,0xFFF2F2F2};
    private AmongGamePresentation(){}
    private static int colour(int index){return COLOURS[Math.floorMod(index,COLOURS.length)];}
    private static float clamp(float value){return Math.max(0f,Math.min(1f,value));}
    private static float ease(float value){float t=clamp(value);return t*t*(3-2*t);}
    private static String winningRole(){String value=PartyMinigameState.winner();if(value.startsWith("CREWMATES WIN"))return "CREWMATE";if(value.startsWith("IMPOSTOR WINS")||value.startsWith("IMPOSTORS WIN"))return "IMPOSTOR";return "";}
    static boolean resultActive(){return PartyMinigameState.game()==PartyMinigameState.Game.AMONG_US&&!PartyMinigameState.active()&&PartyMinigameState.resultVisible()&&PartyMinigameState.player(PartyMinigameState.localPlayerId())!=null&&(!winningRole().isEmpty()||PartyMinigameState.winner().equals("PRACTICE TEST FINISHED"));}
    private static int alpha(int rgb,int a){return (Math.max(0,Math.min(255,a))<<24)|(rgb&0xffffff);}
    private static void glow(GuiGraphicsExtractor g,int cx,int cy,int rx,int ry,int rgb){
        for(int i=9;i>=1;i--){double scale=i/9d;int xRadius=Math.max(1,(int)(rx*scale)),yRadius=Math.max(1,(int)(ry*scale));
            int step=Math.max(1,yRadius/11);int shade=alpha(rgb,9+(10-i)*2);
            for(int y=-yRadius;y<yRadius;y+=step){double n=(y+step*.5)/yRadius;int x=(int)(xRadius*Math.sqrt(Math.max(0,1-n*n)));g.fill(cx-x,cy+y,cx+x,cy+Math.min(yRadius,y+step),shade);}
        }
    }
    private static void title(GuiGraphicsExtractor g,Minecraft c,String value,int x,int y,float size,int rgb){
        g.pose().pushMatrix();try{g.pose().translate(x,y);g.pose().scale(size,size);g.centeredText(c.font,Component.literal(value),0,0,rgb);}finally{g.pose().popMatrix();}
    }
    private static void suit(GuiGraphicsExtractor g,float x,float y,float size,float rotation,int col,boolean mirror,boolean ghost){
        g.pose().pushMatrix();try{
            g.pose().translate(x,y);g.pose().rotate(rotation);g.pose().scale(mirror?-size:size,size);
            PartyMeetingScreen.suit(g,0,0,col);
            g.fill(-4,-7,0,-6,0x65ffffff);g.fill(-5,1,6,3,0x36152135);
            if(ghost){g.fill(-6,5,7,9,col);g.fill(-6,9,-3,11,col);g.fill(-3,10,1,13,col);g.fill(1,9,5,11,col);g.fill(2,6,5,8,0x5037d6f0);}
        }finally{g.pose().popMatrix();}
    }
    static void result(GuiGraphicsExtractor g,Minecraft c){
        if(!resultActive())return;int w=g.guiWidth(),h=g.guiHeight(),cx=w/2;
        String role=winningRole();var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());boolean practice=role.isBlank(),won=!practice&&me!=null&&role.equals(me.role);
        int bright=practice?0xfff0db8b:won?0xff5bd8ff:0xffec454d,rgb=practice?0xffa9852a:won?0xff0686cd:0xffbd112b;
        g.fill(0,0,w,h,0xff030407);glow(g,cx,(int)(h*.59),Math.max(45,w*45/100),Math.max(27,h*32/100),rgb);
        title(g,c,practice?"Practice complete":won?"Victory":"Defeat",cx,Math.max(7,(int)(h*.14)),Math.min(3.4f,Math.max(1.45f,Math.min(w/115f,h/50f))),bright);
        List<PartyMinigameState.PlayerState> lineup=new ArrayList<>();
        for(var player:PartyMinigameState.players())if(practice||role.equals(player.role))lineup.add(player);
        lineup.sort(Comparator.comparingInt((PartyMinigameState.PlayerState p)->p.id.equals(PartyMinigameState.localPlayerId())?0:p.alive?1:2).thenComparing(p->p.id));
        int count=lineup.size(),baseY=(int)(h*.60);float size=Math.max(1.25f,Math.min(4.0f,h/44f));float step=Math.min(37f,Math.max(8f,(w-36f)/Math.max(2,count+1)));
        for(int i=count-1;i>=0;i--){var player=lineup.get(i);int rank=(i+1)/2;float offset=rank*step*(i%2==1?-1:1),s=size*(i==0?1f:Math.max(.57f,.80f-rank*.025f));
            float y=baseY-rank*1.6f;int sh=Math.max(4,Math.round(s*8));g.fill(Math.round(cx+offset)-sh,Math.round(y+s*10),Math.round(cx+offset)+sh,Math.round(y+s*11),0x90000000);
            suit(g,cx+offset,y,s,0f,colour(player.woolColour),offset>0,!player.alive);
        }
        String subtitle=practice?"Map practice completed":role.equals("CREWMATE")?"CREWMATES WIN":"IMPOSTORS WIN";
        int y=Math.min(h-27,(int)(h*.82));g.centeredText(c.font,Component.literal(subtitle),cx,y,bright);
        String reason=practice?"Ready for a real match":PartyMinigameState.winner().toLowerCase(java.util.Locale.ROOT).contains("task")?"All crew tasks completed":role.equals("CREWMATE")?"The impostors were stopped":"The impostors took control";
        g.centeredText(c.font,Component.literal(reason),cx,Math.min(h-12,y+13),0xffd0d7dc);
    }
    static void death(GuiGraphicsExtractor g,Minecraft c){
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());if(me==null)return;long now=System.currentTimeMillis();var victim=PartyMinigameState.players().stream().filter(p->p.deadBody&&now>=p.deathTime&&now-p.deathTime<=2200&&(p.id.equals(me.id)||"IMPOSTOR".equals(me.role))).max(Comparator.comparingLong(p->p.deathTime)).orElse(null);if(victim==null)return;
        long ms=now-victim.deathTime;boolean local=victim.id.equals(me.id);float arrival=ease(ms/510f),impact=ease((ms-520)/310f),exit=ease((ms-1720)/480f);
        int w=g.guiWidth(),h=g.guiHeight(),cx=w/2,cy=h/2,half=Math.max(29,Math.min(68,h/3));float scale=Math.max(1.4f,Math.min(4.4f,half/13f));
        int fade=(int)(235*(1-exit));g.fill(0,0,w,h,alpha(0x030408,(int)(180*(1-exit))));g.fill(0,cy-half,w,cy+half,alpha(0x431421,fade));
        glow(g,cx,cy,Math.max(20,w*40/100),half,0xffb51e3f);g.fill(0,cy-half,w,cy-half+2,alpha(0xffbe4254,fade));g.fill(0,cy+half-2,w,cy+half,alpha(0xffbe4254,fade));
        for(int i=0;i<12;i++){int x=Math.floorMod(i*71-(int)(ms*.6),Math.max(1,w));int y=cy-half+6+i*Math.max(1,half*2-19)/12;g.fill(x,y,Math.min(w,x+13+i%3*7),y+1,alpha(0xf97870,65));}
        float attackerX=cx-scale*30+(scale*24)*arrival-scale*10*impact,victimX=cx+scale*10+scale*7*impact;
        suit(g,attackerX,cy-5,scale*.94f,0,local?0xff8d2543:colour(me.woolColour),false,false);
        suit(g,victimX,cy-5+scale*4*impact,scale,impact*1.24f,colour(victim.woolColour),true,false);
        if(ms>=465&&ms<=920){float phase=clamp((ms-465)/455f);for(int i=0;i<22;i++){int x=cx-(int)(scale*12)+(int)(phase*scale*25)+i, y=cy+10-i*2;int a=(int)(230*(1-phase));g.fill(x,y,x+Math.max(2,(int)(3*scale)),y+2,alpha(0xffead4,a));}
            if(ms>=520&&ms<600)g.fill(0,cy-half,w,cy+half,alpha(0xffede0,(int)(100*(1-(ms-520)/80f))));}
        if(ms>650&&ms<1420){float t=(ms-650)/770f;for(int i=0;i<13;i++){double a=i*Math.PI*2/13;int x=(int)(victimX+Math.cos(a)*scale*12*t),y=(int)(cy+Math.sin(a)*scale*9*t);g.fill(x,y,x+2,y+2,alpha(0xffc05e,(int)(200*(1-t))));}}
        if(ms>720){int y=cy+half-22;g.centeredText(c.font,Component.literal(local?"YOU WERE ELIMINATED":victim.name+" eliminated"),cx,y,alpha(0xffffff,fade));g.centeredText(c.font,Component.literal(local&&"CREWMATE".equals(me.role)?"Continue your tasks as a ghost":local?"You are now a ghost":"ELIMINATION CONFIRMED"),cx,y+11,alpha(0xffbfc5,fade));}
    }
}
