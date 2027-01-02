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
    private static void panelFill(GuiGraphicsExtractor g,AmongDeathSequence.Layout l,int x,int y,int x2,int y2,int col){
        int left=Math.max(l.left(),x),top=Math.max(l.top(),y),right=Math.min(l.right(),x2),bottom=Math.min(l.bottom(),y2);
        if(right>left&&bottom>top)g.fill(left,top,right,bottom,col);
    }
    private static void collapse(GuiGraphicsExtractor g,float x,float y,float scale,int color){
        g.pose().pushMatrix();try{
            g.pose().translate(x,y);g.pose().scale(scale,scale);
            // Iconic stylized split suit silhouette; no blood or real injury.
            g.fill(-8,1,8,7,0xff142030);g.fill(-7,2,7,6,color);
            g.fill(-7,6,-2,9,color);g.fill(2,6,7,9,color);
            g.fill(-4,2,4,3,0x55344859);g.fill(-1,-3,2,2,0xfff0e9dd);
            g.fill(-3,-5,0,-2,0xfff0e9dd);g.fill(1,-5,4,-2,0xfff0e9dd);
        }finally{g.pose().popMatrix();}
    }
    static void death(GuiGraphicsExtractor g,Minecraft c){
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());if(me==null)return;
        long now=System.currentTimeMillis();
        var victim=PartyMinigameState.players().stream()
            .filter(p->AmongDeathSequence.visible(p.id,p.amongKillerId,me.id,p.deadBody,now-p.deathTime))
            .max(Comparator.comparingLong(p->p.deathTime)).orElse(null);if(victim==null)return;
        long ms=now-victim.deathTime;boolean local=victim.id.equals(me.id);
        int kind=AmongDeathSequence.variant(victim.amongDeathVariant);var motion=AmongDeathSequence.motion(kind,ms);
        var l=AmongDeathSequence.layout(g.guiWidth(),g.guiHeight());int cx=l.center(),cy=l.actorY();float scale=l.scale();
        int fade=(int)(235*motion.fade()),victimColor=colour(victim.woolColour);
        int killerColor=victim.amongKillerColour>=0?colour(victim.amongKillerColour):-1;
        // No full-screen fill or giant central cutscene. The game remains
        // visible above this compact bottom-center comic panel.
        panelFill(g,l,l.left(),l.top(),l.right(),l.bottom(),alpha(0x151019,fade));
        panelFill(g,l,l.left(),l.top(),l.right(),l.top()+2,alpha(victimColor,fade));
        panelFill(g,l,l.left(),l.bottom()-2,l.right(),l.bottom(),alpha(victimColor,fade));
        int streaks=9;
        for(int i=0;i<streaks;i++){
            int x=l.left()+Math.floorMod(i*37-(int)(ms*.32),Math.max(1,l.right()-l.left()));
            int y=l.top()+4+i*Math.max(1,l.bottom()-l.top()-10)/streaks;
            panelFill(g,l,x,y,x+8+i%3*5,y+1,alpha(0xf97870,(int)(55*motion.fade())));
        }
        float attackerX=cx+motion.attackerX()*scale,victimX=cx+motion.victimX()*scale;
        if(killerColor!=-1&&motion.fade()>.05f)
            suit(g,attackerX,cy,scale*.94f,0,killerColor,false,false);
        if(motion.fade()>.05f){
            if(ms>1050)collapse(g,victimX,cy+3*scale,scale,victimColor);
            else suit(g,victimX,cy+motion.victimY()*scale,scale,motion.victimRotation(),victimColor,true,false);
        }
        if(killerColor!=-1&&ms>=500&&ms<=1000){
            float phase=motion.effect();int strength=(int)(230*(1-phase)*motion.fade());
            switch(kind){
                case AmongDeathSequence.BLAST->{
                    // Short exaggerated toy-like comic blaster pulse.
                    int sx=Math.round(attackerX+6*scale),sy=Math.round(cy-2*scale),a=Math.max(1,Math.round(scale));
                    panelFill(g,l,sx,sy,sx+4*a,sy+2*a,0xff67748e);
                    panelFill(g,l,sx+a,sy+2*a,sx+3*a,sy+4*a,0xff33405d);
                    int x=(int)(sx+(victimX-sx)*clamp(phase*2)),r=Math.max(2,(int)(scale*3*(1-phase)));
                    panelFill(g,l,x-r,sy-r,x+r,sy+r,alpha(0xffffcf67,strength));
                    panelFill(g,l,x-r/2,sy-r/2,x+r/2+1,sy+r/2+1,alpha(0xffffff,strength));
                    panelFill(g,l,sx,sy-1,Math.max(sx+1,x),sy+1,alpha(0xffe9ce85,strength/2));
                }
                case AmongDeathSequence.TENDRIL->{
                    // Distinct cartoon tongue strike, segmented and retracting.
                    float reach=(float)Math.sin(Math.min(1,phase)*Math.PI);
                    float sx=attackerX+7*scale,ex=sx+(victimX-4*scale-sx)*reach;
                    for(int i=0;i<10;i++){float f=i/10f,f2=(i+1)/10f;
                        int x=Math.round(sx+(ex-sx)*f),x2=Math.round(sx+(ex-sx)*f2),y=Math.round(cy-4*scale-(float)Math.sin(f*Math.PI)*scale*3);
                        panelFill(g,l,x,y,Math.max(x+1,x2),y+Math.max(1,(int)(scale*1.45f)),alpha(0xffc64b76,Math.max(65,strength)));
                        panelFill(g,l,x,y,Math.max(x+1,x2),y+1,alpha(0xffff9cae,Math.max(65,strength)));
                    }
                    int x=Math.round(ex),y=Math.round(cy-4*scale);
                    panelFill(g,l,x,y-1,x+Math.max(1,(int)(scale*2)),y+Math.max(1,(int)scale),alpha(0xffffa3b4,strength));
                }
                default->{
                    // Bright sweeping slash arc. Geometric pixels only.
                    for(int i=0;i<17;i++){
                        float f=i/16f;int x=Math.round(attackerX+8*scale+(victimX-attackerX-4*scale)*f),y=Math.round(cy+scale*(5-13*f));
                        if(Math.abs(f-phase*1.25f)<.42f){
                            panelFill(g,l,x-1,y-1,x+Math.max(1,(int)(scale*2)),y+2,alpha(0xffffe0a9,strength));
                            panelFill(g,l,x,y,x+Math.max(1,(int)scale),y+1,alpha(0xffffffff,strength));
                        }
                    }
                }
            }
            if(ms>=580&&ms<650)panelFill(g,l,Math.round(victimX-9*scale),Math.round(cy-8*scale),Math.round(victimX+9*scale),Math.round(cy+9*scale),alpha(0xffffff,(int)(90*(1-(ms-580)/70f))));
        }
        if(ms>710){int textY=l.bottom()-12;String msg=local?"YOU WERE ELIMINATED":victim.name+" eliminated";
            g.centeredText(c.font,Component.literal(c.font.plainSubstrByWidth(msg,Math.max(1,l.right()-l.left()-8))),cx,textY,alpha(0xffffff,fade));}
    }
}
