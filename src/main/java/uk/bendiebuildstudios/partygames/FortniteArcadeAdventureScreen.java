package uk.bendiebuildstudios.partygames;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Focused, client-only arcade screens. Each game owns its own live simulation. */
public final class FortniteArcadeAdventureScreen extends Screen {
    private static final int WIDTH=360,HEIGHT=204;
    private final int game;
    private final Random rng=new Random();
    private FortniteArcadeAdventureModel.Pac pac;
    private FortniteArcadeAdventureModel.Bomber bomber;
    private FortniteArcadeAdventureModel.Slither slither;
    private FortniteArcadeAdventureModel.Agar agar;
    private boolean spaceWas;
    private float scale=1,ox,oy;
    private static final int WHITE=0xfff6f4ff,GOLD=0xffffd65f,DIM=0xffa3b9d1,TEAL=0xff54dfbb;
    private static final int[] SNAKE={0xff79d643,0xffed658c,0xff5bb9ee,0xfff3ad48};
    private final int[] GHOST={0xffff5264,0xfff1a4d3,0xff61d8ff};
    private FortniteArcadeAdventureScreen(int id){super(Component.literal("Fortnite Arcade"));game=id;reset();}
    public static void open(int id){
        if(id==30||id==36||id==41||id==42)Minecraft.getInstance().gui.setScreen(new FortniteArcadeAdventureScreen(id));
        else if(id==31||id==33)FortniteArcadeMarioScreen.open(id);
        else if(id==50||id==51||id==53||id==54)FortniteArcadePuzzleActionScreen.open(id);
        else FortniteArcadeHub.open();
    }
    private void reset(){
        if(game==30)pac=new FortniteArcadeAdventureModel.Pac(rng);
        if(game==36)bomber=new FortniteArcadeAdventureModel.Bomber(rng);
        if(game==41)slither=new FortniteArcadeAdventureModel.Slither(rng);
        if(game==42)agar=new FortniteArcadeAdventureModel.Agar(rng);
        spaceWas=false;
    }
    private static boolean key(long h,int a,int b){return GLFW.glfwGetKey(h,a)==GLFW.GLFW_PRESS||GLFW.glfwGetKey(h,b)==GLFW.GLFW_PRESS;}
    private int direction(long h){
        if(key(h,GLFW.GLFW_KEY_W,GLFW.GLFW_KEY_UP))return 0;
        if(key(h,GLFW.GLFW_KEY_S,GLFW.GLFW_KEY_DOWN))return 1;
        if(key(h,GLFW.GLFW_KEY_A,GLFW.GLFW_KEY_LEFT))return 2;
        if(key(h,GLFW.GLFW_KEY_D,GLFW.GLFW_KEY_RIGHT))return 3;return -1;
    }
    @Override public void tick(){
        super.tick();long handle=GLFW.glfwGetCurrentContext();if(handle==0||GLFW.glfwGetWindowAttrib(handle,GLFW.GLFW_FOCUSED)==0)return;
        int d=direction(handle);boolean space=GLFW.glfwGetKey(handle,GLFW.GLFW_KEY_SPACE)==GLFW.GLFW_PRESS;
        String cue="";
        if(game==30){pac.input(d);pac.tick();cue=pac.cue;}
        if(game==36){bomber.tick(d,space&&!spaceWas);cue=bomber.cue;}
        if(game==41){slither.tick(d);cue=slither.cue;}
        if(game==42){agar.tick(d);cue=agar.cue;}
        spaceWas=space;if(!cue.isBlank())FortniteArcadeAudio.play(cue);
    }
    private boolean finished(){return switch(game){case 30->pac.won||pac.lost;case 36->bomber.won||bomber.lost;case 41->slither.lost;default->agar.lost;};}
    private boolean won(){return game==30&&pac.won||game==36&&bomber.won;}
    private String titleName(){return switch(game){case 30->"PAC-MAN";case 36->"BOMBER ARENA";case 41->"SLITHER ARENA";default->"AGAR ARENA";};}
    private String controls(){return switch(game){case 30->"WASD / arrows • white power pellets • cherries for points";case 36->"WASD / arrows • SPACE plants bombs • own blasts safe";case 41->"WASD / arrows • eat food and smaller snakes";default->"WASD / arrows or click to move • eat smaller blobs";};}
    private void layout(){scale=Math.max(.15f,Math.min(width/(float)WIDTH,height/(float)HEIGHT));ox=(width-WIDTH*scale)/2;oy=(height-HEIGHT*scale)/2;}
    @Override public void onClose(){FortniteArcadeHub.open();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()!=0)return super.mouseClicked(e,twice);
        layout();float x=(float)((e.x()-ox)/scale),y=(float)((e.y()-oy)/scale);
        if(x>=5&&x<=52&&y>=4&&y<=19){FortniteArcadeAudio.play("click");onClose();return true;}
        if(x>=306&&x<=355&&y>=4&&y<=19){FortniteArcadeAudio.play("click");reset();return true;}
        if(finished()&&y>=126&&y<=146&&x>=121&&x<=239){reset();return true;}
        if(game==42&&x>=8&&x<352&&y>=43&&y<190){agar.target((x-8)*32/344,(y-43)*18/147);return true;}
        return super.mouseClicked(e,twice);
    }
    private void txt(GuiGraphicsExtractor g,String s,int x,int y,int color){g.centeredText(font,Component.literal(s),x,y,color);}
    private void box(GuiGraphicsExtractor g,double x,double y,double w,double h,int c){int a=(int)Math.round(x),b=(int)Math.round(y),r=(int)Math.round(x+w),t=(int)Math.round(y+h);g.fill(a,b,Math.max(a+1,r),Math.max(b+1,t),c);}
    private void disc(GuiGraphicsExtractor g,double x,double y,double radius,int color){
        int r=Math.max(1,(int)Math.ceil(radius));for(int dy=-r;dy<=r;dy++){double inside=radius*radius-dy*dy;if(inside<0)continue;int dx=(int)Math.ceil(Math.sqrt(inside));box(g,x-dx,y+dy,2*dx+1,1,color);}
    }
    private void button(GuiGraphicsExtractor g,String text,int x,int y,int w,int h){box(g,x,y,w,h,0xff343c56);box(g,x,y,w,1,GOLD);txt(g,text,x+w/2,y+(h-8)/2,WHITE);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        layout();g.fill(0,0,width,height,0xff101522);g.pose().pushMatrix();
        try{
            g.pose().translate(ox,oy);g.pose().scale(scale,scale);
            box(g,0,0,WIDTH,HEIGHT,0xff141a28);box(g,0,0,WIDTH,23,0xff26304a);box(g,0,22,WIDTH,1,GOLD);
            button(g,"‹ BACK",5,4,47,15);button(g,"RESTART",306,4,49,15);txt(g,titleName(),180,7,GOLD);txt(g,controls(),180,195,DIM);
            if(game==30)drawPac(g);if(game==36)drawBomber(g);if(game==41)drawSlither(g);if(game==42)drawAgar(g);
            if(finished()){box(g,93,70,174,84,0xe71b2437);box(g,93,70,174,2,won()?TEAL:0xfffb667c);
                txt(g,won()?"YOU WIN!":"GAME OVER",180,88,won()?TEAL:0xfffb667c);
                txt(g,game==30?"Score "+pac.score:game==41?"Length "+slither.best:game==42?"Mass "+(int)agar.player.mass:"Round complete",180,108,WHITE);
                button(g,"PLAY AGAIN",121,126,118,20);}
        }finally{g.pose().popMatrix();}
        super.extractRenderState(g,mx,my,delta);
    }
    private void drawPac(GuiGraphicsExtractor g){
        txt(g,"LEVEL "+pac.level+"/5   •   SCORE "+pac.score+"   •   LIVES "+pac.lives,180,28,WHITE);
        int size=10,left=85,top=40;box(g,left-1,top-1,192,152,0xff03050a);
        for(int i=0;i<pac.walls.length;i++){
            int x=left+i%19*size,y=top+i/19*size;
            if(pac.walls[i]){box(g,x,y,10,10,0xff172777);box(g,x+1,y+1,8,8,0xff284dd7);}
            else if(pac.pellets[i])disc(g,x+5,y+5,pac.power[i]?2.1:.75,pac.power[i]?0xfff8ffff:0xffffc998);
        }
        if(pac.cherry>=0){int x=left+pac.cherry%19*size+5,y=top+pac.cherry/19*size+5;disc(g,x-2,y+1,2,0xffed3e56);disc(g,x+2,y+1,2,0xffed3e56);box(g,x,y-4,1,4,0xff64c265);}
        for(int i=0;i<3;i++){
            int pos=pac.ghosts[i],x=left+pos%19*size+5,y=top+pos/19*size+5;
            int color=pac.fright>0?0xff3b6ce9:GHOST[i];if(pac.ghostWait[i]>0)color=0xff75849a;
            disc(g,x,y-1,4,color);box(g,x-4,y-1,9,5,color);box(g,x-3,y+4,2,1,color);box(g,x+1,y+4,2,1,color);
            box(g,x-2,y-2,2,2,WHITE);box(g,x+1,y-2,2,2,WHITE);
        }
        int x=left+pac.player%19*size+5,y=top+pac.player/19*size+5;
        disc(g,x,y,4.1,0xffffd731);if(pac.clock%6<3){
            if(pac.dir==0)box(g,x-1,y-5,3,5,0xff03050a);if(pac.dir==1)box(g,x-1,y,3,5,0xff03050a);if(pac.dir==2)box(g,x-5,y-1,5,3,0xff03050a);if(pac.dir==3)box(g,x,y-1,5,3,0xff03050a);}
        if(!pac.playing&&!finished()){box(g,126,106,108,16,0xe51b2437);txt(g,"WASD TO START",180,110,GOLD);}
    }
    private void drawBomber(GuiGraphicsExtractor g){
        txt(g,"YOU "+bomber.hp[0]+" ♥     •     BOT "+bomber.hp[1]+" ♥",180,28,WHITE);
        int left=75,top=40,s=14;box(g,left-1,top-1,212,156,0xff0b1720);
        for(int i=0;i<bomber.board.length;i++){
            int x=left+i%15*s,y=top+i/15*s,v=bomber.board[i];box(g,x,y,s,s,(i/15+i%15)%2==0?0xff386454:0xff315a4a);
            if(v==1){box(g,x+1,y+1,12,12,0xff677888);box(g,x+2,y+2,10,2,0xff91a3a9);}
            if(v==2){box(g,x+1,y+1,12,12,0xffb47942);box(g,x+3,y+3,8,8,0xff8d5735);box(g,x+5,y+2,2,10,0xffc99158);}
        }
        for(var f:bomber.flames){int x=left+f.cell()%15*s,y=top+f.cell()/15*s;box(g,x+1,y+1,12,12,0xfff86b37);box(g,x+4,y+4,6,6,0xfff8cf51);}
        for(var b:bomber.bombs){int x=left+b.cell()%15*s+7,y=top+b.cell()/15*s+7;disc(g,x,y,5,0xff202032);box(g,x,y-7,2,3,0xfff7cc56);if(bomber.clock%6<3)disc(g,x+2,y-7,1.5,0xffff795f);}
        for(int i=0;i<2;i++){int x=left+bomber.pos[i]%15*s+7,y=top+bomber.pos[i]/15*s+7;
            disc(g,x,y,5,i==0?0xffe6f1f6:0xffea6f8d);box(g,x-3,y-2,7,3,0xff304566);box(g,x-2,y-1,1,1,WHITE);box(g,x+2,y-1,1,1,WHITE);}
    }
    private void drawSlither(GuiGraphicsExtractor g){
        txt(g,"LENGTH "+slither.snakes.get(0).size()+"  •  SCORE "+slither.score+"  •  BEST "+slither.best,180,28,WHITE);
        int left=20,top=42,s=10;box(g,left,top,320,150,0xff0c2528);
        for(int x=0;x<32;x++)box(g,left+x*s,top,1,150,0xff17383b);
        for(int i:slither.food){int x=left+i%32*s+5,y=top+(int)((i/32)*8.7)+4;disc(g,x,y,1.6,0xffe4ce74);}
        for(int n=0;n<4;n++){boolean head=true;for(int i:slither.snakes.get(n)){int x=left+i%32*s+5,y=top+(int)((i/32)*8.7)+4;disc(g,x,y,4,SNAKE[n]);if(head){box(g,x-2,y-2,2,2,WHITE);box(g,x+1,y-2,2,2,WHITE);head=false;}}}
    }
    private void drawAgar(GuiGraphicsExtractor g){
        txt(g,"YOUR MASS "+(int)agar.player.mass+"  •  5 BOT BLOBS",180,28,WHITE);
        int left=8,top=43,w=344,h=147;box(g,left,top,w,h,0xffe6edf1);
        for(int x=0;x<32;x++)box(g,left+x*w/32.0,top,1,h,0xffd7e2e7);
        for(int y=0;y<18;y++)box(g,left,top+y*h/18.0,w,1,0xffd7e2e7);
        for(var dot:agar.food)disc(g,left+dot.x()*w/32,top+dot.y()*h/18,1.6,SNAKE[(int)(dot.x()+dot.y())%4]);
        for(int i=0;i<agar.bots.length;i++){var b=agar.bots[i];if(b.mass>0)blob(g,b,left,top,w,h,SNAKE[(i+1)%4],"BOT "+(i+1));}
        blob(g,agar.player,left,top,w,h,0xff3f8de5,"YOU");
    }
    private void blob(GuiGraphicsExtractor g,FortniteArcadeAdventureModel.Agar.Blob b,int left,int top,int w,int h,int color,String name){
        double x=left+b.x*w/32,y=top+b.y*h/18,r=FortniteArcadeAdventureModel.Agar.radius(b)*h/18;
        disc(g,x,y,r+1,0xff3b5268);disc(g,x,y,r,color);if(r>=9)txt(g,name,(int)x,(int)y-4,WHITE);
    }
}
