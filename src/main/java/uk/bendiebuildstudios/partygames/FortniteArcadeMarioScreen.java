package uk.bendiebuildstudios.partygames;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Fifteen scrolling platforming stages; the second mode adds a following AI companion, never a race. */
public final class FortniteArcadeMarioScreen extends Screen {
    private static final int W=360,H=204,LEFT=10,TOP=43,VIEW=340,TILE=18;
    private static final int WHITE=0xfff8f5ff,GOLD=0xffffdf68,DIM=0xffa3bdd2;
    private final boolean partner;private FortniteArcadeMarioModel model;
    private float scale=1,ox,oy;private boolean jumpWas,downWas;
    private FortniteArcadeMarioScreen(boolean withFriend){super(Component.literal("Mario Arcade"));partner=withFriend;reset();}
    public static void open(int id){Minecraft.getInstance().gui.setScreen(new FortniteArcadeMarioScreen(id==33));}
    private void reset(){model=new FortniteArcadeMarioModel(new Random(),partner);jumpWas=downWas=false;}
    @Override public void onClose(){FortniteArcadeHub.open();}
    @Override public boolean isPauseScreen(){return false;}
    private static boolean held(long h,int a,int b){return GLFW.glfwGetKey(h,a)==GLFW.GLFW_PRESS||GLFW.glfwGetKey(h,b)==GLFW.GLFW_PRESS;}
    @Override public void tick(){
        super.tick();long h=GLFW.glfwGetCurrentContext();if(h==0||GLFW.glfwGetWindowAttrib(h,GLFW.GLFW_FOCUSED)==0)return;
        int direction=(held(h,GLFW.GLFW_KEY_D,GLFW.GLFW_KEY_RIGHT)?1:0)-(held(h,GLFW.GLFW_KEY_A,GLFW.GLFW_KEY_LEFT)?1:0);
        boolean jump=held(h,GLFW.GLFW_KEY_W,GLFW.GLFW_KEY_UP)||GLFW.glfwGetKey(h,GLFW.GLFW_KEY_SPACE)==GLFW.GLFW_PRESS,down=held(h,GLFW.GLFW_KEY_S,GLFW.GLFW_KEY_DOWN);
        model.tick(direction,jump&&(!jumpWas||model.underwater()),down&&!downWas);jumpWas=jump;downWas=down;
        if(!model.cue.isBlank())FortniteArcadeAudio.play(model.cue);
    }
    private void layout(){scale=Math.max(.15f,Math.min(width/(float)W,height/(float)H));ox=(width-W*scale)/2;oy=(height-H*scale)/2;}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()!=0)return super.mouseClicked(e,twice);layout();double x=(e.x()-ox)/scale,y=(e.y()-oy)/scale;
        if(x>=5&&x<=52&&y>=4&&y<=19){onClose();return true;}
        if(x>=300&&x<=355&&y>=4&&y<=19){if(model.won||model.lost)reset();else model.setup();FortniteArcadeAudio.play("click");return true;}
        if((model.won||model.lost)&&y>=126&&y<=146&&x>=116&&x<=244){reset();return true;}
        return super.mouseClicked(e,twice);
    }
    private void txt(GuiGraphicsExtractor g,String s,int x,int y,int c){g.centeredText(font,Component.literal(s),x,y,c);}
    private void box(GuiGraphicsExtractor g,double x,double y,double w,double h,int c){
        int a=(int)Math.round(x),b=(int)Math.round(y),r=(int)Math.round(x+w),t=(int)Math.round(y+h);
        if(a<0)a=0;if(r>W)r=W;if(b<0)b=0;if(t>H)t=H;if(r>a&&t>b)g.fill(a,b,r,t,c);
    }
    private void scene(GuiGraphicsExtractor g,double x,double y,double w,double h,int c){
        double a=Math.max(LEFT,x),b=Math.max(TOP,y),r=Math.min(LEFT+VIEW,x+w),t=Math.min(190,y+h);if(r>a&&t>b)box(g,a,b,r-a,t-b,c);
    }
    private double sx(double x){return LEFT+(x-(model.underground||model.castle?0:model.camera))*TILE;}
    private double sy(double y){return TOP+y*TILE;}
    private void button(GuiGraphicsExtractor g,String s,int x,int y,int w,int h){box(g,x,y,w,h,0xff374862);box(g,x,y,w,1,GOLD);txt(g,s,x+w/2,y+(h-8)/2,WHITE);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        layout();g.fill(0,0,width,height,0xff101624);g.pose().pushMatrix();
        try{
            g.pose().translate(ox,oy);g.pose().scale(scale,scale);box(g,0,0,W,H,0xff182132);box(g,0,0,W,23,0xff29374f);box(g,0,22,W,1,GOLD);
            button(g,"‹ BACK",5,4,47,15);button(g,"RETRY",300,4,55,15);txt(g,partner?"MARIO & FRIEND ADVENTURE":"MARIO ADVENTURE",180,7,GOLD);
            txt(g,"LEVEL "+model.level+"/15  •  LIVES "+model.lives+"  •  SCORE "+model.score+(model.player.big?"  •  SUPER":""),180,28,WHITE);
            renderWorld(g);txt(g,model.notice,180,181,WHITE);txt(g,"A/D or arrows • SPACE jumps/swims • DOWN enters pipes",180,195,DIM);
            if(model.won||model.lost){box(g,90,70,180,84,0xe91a263a);box(g,90,70,180,2,model.won?0xff59dfb9:0xffff6d86);txt(g,model.won?"ALL 15 LEVELS CLEARED!":"GAME OVER",180,87,WHITE);txt(g,"SCORE "+model.score,180,106,GOLD);button(g,"PLAY AGAIN",116,126,128,20);}
            else if(model.deathPause>0||model.levelPause>0){box(g,105,88,150,37,0xe91a263a);txt(g,model.notice,180,96,model.deathPause>0?0xffff778e:GOLD);txt(g,"LIVES "+model.lives,180,111,WHITE);}
        }finally{g.pose().popMatrix();}
        super.extractRenderState(g,mx,my,delta);
    }
    private void renderWorld(GuiGraphicsExtractor g){
        int sky=model.castle?0xff292539:model.underground?0xff30293b:model.underwater()?0xff398cbf:0xff79c8ee;scene(g,LEFT,TOP,VIEW,147,sky);
        if(!model.underground&&!model.castle&&!model.underwater())for(int i=0;i<6;i++){
            double x=LEFT+((i*81-(model.camera*8))%390+390)%390-25,y=TOP+9+(i%3)*8;
            scene(g,x,y,27,5,WHITE);scene(g,x+5,y-4,14,4,WHITE);
        }
        if(model.underwater())for(int i=0;i<10;i++){double x=LEFT+(i*41+model.clock*.2)%VIEW,y=TOP+(i*19-model.clock*.3+5000)%110;scene(g,x,y,3,3,0xffa5e9ff);}
        double cam=model.underground||model.castle?0:model.camera;
        for(int col=Math.max(0,(int)cam-1);col<Math.min(model.worldWidth(),cam+20);col++){
            double x=sx(col),ground=sy(FortniteArcadeMarioModel.FLOOR);
            if(!model.gap(col)){
                scene(g,x,ground,TILE,33,model.castle?0xff7e687c:model.underground?0xff7c634c:0xffaa734b);
                scene(g,x,ground,TILE,3,model.castle?0xffc46e58:model.underwater()?0xffd4b477:0xff67b94d);
                scene(g,x+1,ground+8,TILE-2,1,0xff8d603d);
            }else{scene(g,x,ground,TILE,33,0xff182337);}
            if(model.pipe(col)||model.underground&&(col==1||col==15)){
                double y=sy(model.underground?4.45:4.3);
                scene(g,x+2,y,TILE-4,ground-y,0xff439b51);scene(g,x,y,TILE,5,0xff79d35e);scene(g,x+4,y+5,3,ground-y-5,0xff2f723f);
                if(model.piranhaVisible(col)){scene(g,x+6,y-12,5,13,0xff417b47);scene(g,x+3,y-15,12,8,0xffdf4c55);scene(g,x+5,y-12,8,2,WHITE);}
            }
            if(!model.underground&&!model.castle&&model.blocks.containsKey(col)){
                int type=model.blocks.get(col);double y=sy(3.45);int c=type==FortniteArcadeMarioModel.MYSTERY?0xffedb747:type==FortniteArcadeMarioModel.USED?0xff99754a:0xffb66f42;
                scene(g,x,y,TILE-1,16,c);scene(g,x+1,y+1,TILE-3,2,0xffe9b679);
                if(type==FortniteArcadeMarioModel.MYSTERY&&x>=LEFT&&x+TILE<=350)txt(g,"?",(int)x+8,(int)y+4,0xff3e2a27);
                if(type==FortniteArcadeMarioModel.BRICK){scene(g,x+1,y+8,TILE-3,1,0xff80472f);scene(g,x+8,y+1,1,7,0xff80472f);}
            }
            if(model.castle&&(col==4||col==5||col==13)){double y=sy(3.8);scene(g,x,y,TILE-1,16,0xff8f7b89);}
            if((model.underground?model.undergroundCoins:model.coins).contains(col)&&!model.castle){
                scene(g,x+6,sy(FortniteArcadeMarioModel.FLOOR)-17,6,10,0xffffd54f);scene(g,x+8,sy(FortniteArcadeMarioModel.FLOOR)-15,2,6,0xfffff5af);}
        }
        if(model.castle){
            scene(g,sx(15.5),sy(5.7),8,9,0xffdfb443);scene(g,sx(model.bossX)-10,sy(model.bossY)-20,20,20,0xff6dba62);scene(g,sx(model.bossX)-7,sy(model.bossY)-27,14,9,0xffe1b556);scene(g,sx(model.bossX)-11,sy(model.bossY)-29,5,8,0xfff1e4b7);scene(g,sx(model.bossX)+7,sy(model.bossY)-29,5,8,0xfff1e4b7);
            for(var f:model.fires){scene(g,sx(f.x)-3,sy(f.y)-3,6,6,0xffff6f42);scene(g,sx(f.x)-1,sy(f.y)-1,3,3,0xffffd74e);}
        }else if(!model.underground){
            for(var e:model.enemies)if(e.alive){double x=sx(e.x),y=sy(e.y);
                scene(g,x-6,y-11,12,9,model.underwater()?0xffdf8649:0xff93592f);scene(g,x-5,y-3,4,3,0xff45333a);scene(g,x+1,y-3,4,3,0xff45333a);scene(g,x-4,y-8,3,3,WHITE);scene(g,x+1,y-8,3,3,WHITE);}
            for(var item:model.items){double x=sx(item.x),y=sy(item.y);scene(g,x-5,y-10,10,5,item.type==1?0xffeb5153:item.type==2?0xffffd95e:0xff59cf73);scene(g,x-3,y-5,6,5,0xfff8e0b8);}
            if(model.camera>50){double x=sx(70.5);scene(g,x,sy(1.8),2,sy(FortniteArcadeMarioModel.FLOOR)-sy(1.8),0xffeff9ef);scene(g,x+2,sy(1.8),13,8,0xff46b65d);}
        }
        if(partner)actor(g,model.friend,0xff4fb86a);
        if(model.invulnerable%6<3||model.invulnerable==0)actor(g,model.player,model.star>0&&model.clock%6<3?GOLD:0xffe94d52);
        double ratio=model.underground||model.castle?model.player.x/18:model.player.x/72;scene(g,LEFT,TOP+143,VIEW*ratio,3,GOLD);
    }
    private void actor(GuiGraphicsExtractor g,FortniteArcadeMarioModel.Actor a,int cap){
        double x=sx(a.x),foot=sy(a.y),h=a.height()*TILE;
        scene(g,x-5,foot-h,10,3,cap);scene(g,x-4,foot-h+3,8,4,0xffffc28e);scene(g,x-2,foot-h+5,5,1,0xff6b463c);
        double body=foot-h+7;scene(g,x-4,body,8,Math.max(3,foot-body-2),0xff477ec7);scene(g,x-6,body,2,4,cap);scene(g,x+4,body,2,4,cap);
        scene(g,x-4,foot-2,3,2,0xff573a30);scene(g,x+1,foot-2,4,2,0xff573a30);
    }
}
