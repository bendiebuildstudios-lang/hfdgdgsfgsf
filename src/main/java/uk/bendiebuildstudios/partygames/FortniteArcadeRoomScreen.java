package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Shape-built, Habbo-inspired room presentation for local player and animated virtual bots. */
final class FortniteArcadeRoomScreen extends Screen {
    private static final int INK=0xff111b30,WHITE=0xfff6f8ff,GOLD=0xffffd65c,CYAN=0xff54dfff,RED=0xffee6868;
    private static final int[] COLORS={GOLD,0xff3c9cf6,0xffd94a68,0xff58bd58,0xff9d6be9,0xffff9c45,0xffeb69b9,0xff46d9df,0xffa3cf53,0xff5389be,0xffff785e,0xff3c976e,0xff3447bd,0xff854691,0xffcc9d35,0xff39aa9b};
    private final int id;private FortniteArcadeRoomGame game;private double scale=1,ox,oy;private long lastMove;private boolean spaceWasDown;private long origin;
    private static final double GRID_X=110,GRID_Y=185,TILE_W=61,TILE_H=61;
    static void open(int id){Minecraft.getInstance().gui.setScreen(new FortniteArcadeRoomScreen(id));}
    private FortniteArcadeRoomScreen(int id){super(Component.literal(title(id)));this.id=id;reset();}
    private void reset(){game=new FortniteArcadeRoomGame(id,System.nanoTime());origin=System.nanoTime();lastMove=-1000;spaceWasDown=false;}
    private static String title(int id){return switch(id){case 67->"MUSICAL CHAIRS";case 68->"FALLING FURNI";case 69->"DICE ELIMINATION";case 70->"FRIDGE GAME";default->"ROOM GAME";};}
    @Override public void onClose(){FortniteArcadeHub.open();}
    @Override public boolean isPauseScreen(){return false;}
    private long now(){return (System.nanoTime()-origin)/1_000_000;}
    private void input(long now){
        long w=GLFW.glfwGetCurrentContext();if(w==0||GLFW.glfwGetWindowAttrib(w,GLFW.GLFW_FOCUSED)==0){spaceWasDown=false;return;}
        boolean space=isKey(w,GLFW.GLFW_KEY_SPACE);
        if(space&&!spaceWasDown)game.action(now);spaceWasDown=space;
        if(now-lastMove<FortniteArcadeRoomGame.WALK_MS)return;
        int dx=0,dy=0;if(isKey(w,GLFW.GLFW_KEY_W)||isKey(w,GLFW.GLFW_KEY_UP))dy=-1;else if(isKey(w,GLFW.GLFW_KEY_S)||isKey(w,GLFW.GLFW_KEY_DOWN))dy=1;
        else if(isKey(w,GLFW.GLFW_KEY_A)||isKey(w,GLFW.GLFW_KEY_LEFT))dx=-1;else if(isKey(w,GLFW.GLFW_KEY_D)||isKey(w,GLFW.GLFW_KEY_RIGHT))dx=1;
        if(dx!=0||dy!=0){lastMove=now;game.move(dx,dy);}
    }
    private static boolean isKey(long window,int key){return GLFW.glfwGetKey(window,key)==GLFW.GLFW_PRESS;}
    private void audio(){String cue=game.takeCue();if(!cue.isEmpty())FortniteArcadeAudio.play(cue);}
    private int sx(double x){return (int)Math.round(ox+x*scale);}private int sy(double y){return (int)Math.round(oy+y*scale);}
    private void rect(GuiGraphicsExtractor g,double x,double y,double w,double h,int color){if(w<=0||h<=0)return;int a=sx(x),b=sy(y),c=sx(x+w),d=sy(y+h);if(c>a&&d>b)g.fill(a,b,c,d,color);}
    private void outline(GuiGraphicsExtractor g,double x,double y,double w,double h,int c){rect(g,x,y,w,3,c);rect(g,x,y+h-3,w,3,c);rect(g,x,y,3,h,c);rect(g,x+w-3,y,3,h,c);}
    private void text(GuiGraphicsExtractor g,String s,double x,double y,int c){g.centeredText(font,Component.literal(s),sx(x),sy(y)-4,c);}
    private void button(GuiGraphicsExtractor g,String label,double x,double y,double w,double h,int c){rect(g,x,y,w,h,c);outline(g,x,y,w,h,WHITE);text(g,label,x+w/2,y+h/2,INK);}
    private double cx(int cell){return GRID_X+FortniteArcadeRoomGame.x(cell)*TILE_W+TILE_W/2;}
    private double cy(int cell){return GRID_Y+FortniteArcadeRoomGame.y(cell)*TILE_H+TILE_H/2;}
    private static boolean inside(double x,double y,double a,double b,double w,double h){return x>=a&&x<a+w&&y>=b&&y<b+h;}
    private void lamp(GuiGraphicsExtractor g,double x,double y){rect(g,x,y,30,35,0xffb2a77d);rect(g,x+4,y+6,22,23,0xffffe7a1);rect(g,x+12,y+35,6,22,0xff69593d);}
    private void plant(GuiGraphicsExtractor g,double x,double y){rect(g,x-12,y+8,24,19,0xffb36a4a);rect(g,x-2,y-16,4,25,0xff407248);rect(g,x-18,y-15,17,10,0xff4e9d55);rect(g,x+2,y-23,18,12,0xff4d9d59);rect(g,x-10,y-28,20,12,0xff68aa5e);}
    private void room(GuiGraphicsExtractor g){
        int wall=id==70?0xff465a45:id==68?0xff1e6296:0xff727b90;int floor=id==70?0xffc7ab7a:0xffb8c4d1;
        rect(g,25,88,950,535,0xff28354a);rect(g,39,90,922,100,wall);rect(g,39,172,922,18,0xff4b4a52);rect(g,39,190,922,425,floor);
        for(int r=0;r<7;r++)for(int c=0;c<12;c++){double x=GRID_X+c*TILE_W,y=GRID_Y+r*TILE_H;int shade=(r+c)%2==0?floor:id==70?0xffdac193:0xffc8d3df;rect(g,x,y,TILE_W-2,TILE_H-2,shade);}
        // Framed windows, wall trim, shelves, plants and furniture detail.
        for(int i=0;i<3;i++){double x=155+i*240;rect(g,x,102,135,58,0xff413e37);rect(g,x+6,108,123,46,0xff9fd6e6);rect(g,x+63,108,4,46,0xffe1e8e7);rect(g,x+6,130,123,4,0xffe1e8e7);}
        lamp(g,82,109);lamp(g,899,109);plant(g,78,575);plant(g,914,573);
        rect(g,42,615,916,8,0xff6b6359);if(id==68){rect(g,110,183,732,28,0xff74442f);if(game.phase==FortniteArcadeRoomGame.Phase.LOBBY){for(int i=0;i<12;i++)rect(g,113+i*61,181,8,70,0xff333e4e);text(g,"WAITING ROOM — GATE CLOSED",475,136,WHITE);}else{text(g,"GATE OPEN",475,136,WHITE);rect(g,110,183,70,29,0xff5c4036);rect(g,775,183,67,29,0xff5c4036);}}
        host(g);
        if(id==70)fridge(g,65,535,game.phase==FortniteArcadeRoomGame.Phase.ITEM||game.phase==FortniteArcadeRoomGame.Phase.CHOOSE||game.item>0);
    }
    private void host(GuiGraphicsExtractor g){double hx=888,hy=260;chair(g,hx,hy,1,true);avatar(g,99,hx,hy,true,false);text(g,"HOST",hx,hy-42,WHITE);if(id==69){die(g,hx,hy+48,game.hostRoll,40,true);}}
    private void chair(GuiGraphicsExtractor g,double x,double y,int span,boolean occupied){double w=span==2?TILE_W+46:46;int c=occupied?0xffe6cf9c:0xffbca781;rect(g,x-w/2,y-20,w,40,0xff4a484a);rect(g,x-w/2+3,y-18,w-6,22,c);rect(g,x-w/2+3,y+5,w-6,13,0xffd3bd90);rect(g,x-w/2+5,y+18,6,7,0xff77777d);rect(g,x+w/2-11,y+18,6,7,0xff77777d);if(span==2)rect(g,x-1,y-14,2,30,0xff978665);}
    private void avatar(GuiGraphicsExtractor g,int who,double x,double y,boolean sitting,boolean turn){int c=who>=COLORS.length?0xff4f566e:COLORS[who];double top=y-29;
        if(turn)outline(g,x-24,top-4,48,58,GOLD);rect(g,x-10,top,20,16,0xffe8bc97);rect(g,x-12,top-3,24,6,who%3==0?0xff604c42:who%3==1?0xff3b2f34:0xffa87a4a);rect(g,x-5,top+6,3,3,INK);rect(g,x+3,top+6,3,3,INK);
        rect(g,x-10,top+17,20,18,c);rect(g,x-15,top+17,5,14,0xffe8bc97);rect(g,x+10,top+17,5,14,0xffe8bc97);rect(g,x-9,top+35,7,sitting?6:12,0xff353a50);rect(g,x+2,top+35,7,sitting?6:12,0xff353a50);
        if(who==0)text(g,"YOU",x,top-12,GOLD);else if(who<game.count)text(g,"B"+(who+1),x,top-10,WHITE);
    }
    private void die(GuiGraphicsExtractor g,double x,double y,int value,double sz,boolean master){rect(g,x-sz/2,y-sz/2,sz,sz,0xff515566);rect(g,x-sz/2+3,y-sz/2+3,sz-6,sz-6,master?GOLD:WHITE);if(value<=0){text(g,"?",x,y,INK);return;}double d=sz*.22,p=Math.max(3,sz*.12);if(value%2==1)rect(g,x-p/2,y-p/2,p,p,INK);if(value>=2){rect(g,x-d-p/2,y-d-p/2,p,p,INK);rect(g,x+d-p/2,y+d-p/2,p,p,INK);}if(value>=4){rect(g,x+d-p/2,y-d-p/2,p,p,INK);rect(g,x-d-p/2,y+d-p/2,p,p,INK);}if(value==6){rect(g,x-d-p/2,y-p/2,p,p,INK);rect(g,x+d-p/2,y-p/2,p,p,INK);}}
    private void fridge(GuiGraphicsExtractor g,double x,double y,boolean open){rect(g,x-25,y-55,50,98,0xff393e48);rect(g,x-21,y-51,42,90,open?0xff9fe6fa:WHITE);rect(g,x-20,y-7,40,4,0xff959caf);rect(g,x+12,y-40,4,22,0xff555a68);rect(g,x+12,y+2,4,22,0xff555a68);text(g,"FRIDGE",x,y-70,WHITE);}
    private void seats(GuiGraphicsExtractor g){for(int i=0;i<game.shown;i++){var seat=game.seats.get(i);if(i>0&&game.seats.get(i-1).group()==seat.group())continue;boolean duo=i+1<game.shown&&game.seats.get(i+1).group()==seat.group();double x=cx(seat.cell())+(duo?TILE_W/2:0),y=cy(seat.cell());chair(g,x,y,duo?2:1,game.owner[i]>=0);}}
    private void contestants(GuiGraphicsExtractor g){
        int amount=id==68&&game.phase==FortniteArcadeRoomGame.Phase.LOBBY?game.lobbyCount:game.count;
        var order=new ArrayList<Integer>();for(int i=0;i<amount;i++)if(game.alive[i])order.add(i);order.sort(Comparator.comparingInt(i->game.cells[i]));
        for(int who:order){int cell=game.cells[who];double x=cx(cell),y=cy(cell);if(game.seated[who]<0){x+=(who%3-1)*5;y+=(who/3%3-1)*3;}avatar(g,who,x,y,game.seated[who]>=0,game.turn==who&&(id==69||id==70));if(id==69&&game.seated[who]>=0)die(g,x,y+25,game.dice[who],21,false);}
        if(id==68&&game.goals[0]>=0&&game.alive[0])outline(g,cx(game.goals[0])-TILE_W/2+1,cy(game.goals[0])-TILE_H/2+1,TILE_W-2,TILE_H-2,CYAN);
    }
    private String help(){return switch(id){case 67->"WASD MOVE • SPACE CLAIMS A CHAIR WHEN MUSIC STOPS";case 68->"CLICK A TILE OR CHAIR • SAME WALK SPEED FOR ALL";case 69->"ROLL YOUR HOLODICE • MATCH THE HOST = OUT";case 70->"WASD TO FRIDGE • SPACE OPENS IT • ICE CREAM KICKS";default->"";};}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        scale=Math.max(.05,Math.min(width/1000.0,(height-8)/740.0));ox=(width-1000*scale)/2;oy=(height-740*scale)/2;
        long now=now();game.tick(now);input(now);audio();
        g.fill(0,0,width,height,INK);rect(g,0,0,1000,740,0xff192843);text(g,title(id),500,15,CYAN);text(g,"ROUND "+game.round+"       "+game.aliveCount()+" / "+game.count+" LEFT"+(game.alive[0]?"":"     SPECTATING"),500,40,GOLD);
        room(g);seats(g);contestants(g);
        if(id==69){text(g,"MASTER NUMBER",894,345,INK);if(game.turn==0&&game.phase==FortniteArcadeRoomGame.Phase.TURN)button(g,"ROLL DICE",400,642,200,44,GREEN);}
        if(id==70&&game.item>0){String item=switch(game.item){case 1->"CARROT — OUT";case 2->"ICE CREAM — CHOOSE A PLAYER";default->"SODA — SAFE";};rect(g,285,97,430,48,0xff27334a);outline(g,285,97,430,48,GOLD);text(g,item,500,121,GOLD);}
        if(id==70&&game.turn==0&&game.phase==FortniteArcadeRoomGame.Phase.CHOOSE){for(int i=1;i<game.count;i++)if(game.alive[i])outline(g,cx(game.cells[i])-TILE_W/2+1,cy(game.cells[i])-TILE_H/2+1,TILE_W-2,TILE_H-2,GOLD);}
        if(id==67&&game.phase==FortniteArcadeRoomGame.Phase.MUSIC)text(g,"♪ MUSIC PLAYING ♪",500,163,WHITE);
        text(g,game.status,500,630,WHITE);
        if(!game.started()){rect(g,270,260,460,175,0xf20b1428);outline(g,270,260,460,175,CYAN);text(g,title(id),500,294,WHITE);text(g,help(),500,320,GOLD);button(g,"START",365,355,270,58,GOLD);}
        if(game.ended()){rect(g,25,88,950,535,0xcc090f1d);rect(g,220,222,560,248,0xff203557);outline(g,220,222,560,248,game.winner==0?GOLD:CYAN);text(g,game.winner==0?"WINNER!":"SPECTATOR RESULT",500,260,GOLD);text(g,game.status,500,299,WHITE);text(g,"SURVIVED TO ROUND "+game.round,500,335,WHITE);button(g,"PLAY AGAIN",280,375,210,60,GOLD);button(g,"ARCADE MENU",510,375,210,60,CYAN);}
        text(g,help(),500,696,WHITE);button(g,"MENU",8,704,150,34,CYAN);button(g,"RESTART",842,704,150,34,GOLD);
    }
    private static final int GREEN=0xff74e08c;
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()!=0)return super.mouseClicked(e,doubleClick);double x=(e.x()-ox)/scale,y=(e.y()-oy)/scale;long now=now();game.tick(now);
        if(inside(x,y,8,704,150,34)){onClose();return true;}if(inside(x,y,842,704,150,34)){reset();return true;}
        if(game.ended()){if(inside(x,y,280,375,210,60))reset();else if(inside(x,y,510,375,210,60))onClose();return true;}
        if(!game.started()){game.start(now);return true;}
        if(id==69&&inside(x,y,400,642,200,44))game.action(now);
        else if(inside(x,y,GRID_X,GRID_Y,12*TILE_W,7*TILE_H)){int c=FortniteArcadeRoomGame.cell((int)((x-GRID_X)/TILE_W),(int)((y-GRID_Y)/TILE_H));game.clickCell(c,now);}
        audio();return true;
    }
}
