package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.nio.file.*;
import java.io.*;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Original local arcade simulations, rendered entirely inside a Minecraft menu. */
public final class FortniteArcadeSimScreen extends Screen {
    static final int W=360,H=240, WHITE=0xfff5f7ff,INK=0xff1b2438,MUTED=0xffb4c5e2,GOLD=0xffffd36e,TEAL=0xff7ee8ba;
    private record Hit(int x,int y,int w,int h,Runnable action){}
    private final ArrayList<Hit> buttons=new ArrayList<>();
    private final Random rng=new Random();
    private final int id; private float scale=1;private int ox,oy,mx,my,tick;
    private String toast="";
    private final Blockland block; private final Pet pet; private final Ben ben;private final Wash wash;private final Salon salon;
    public static void open(int id){Minecraft.getInstance().gui.setScreen(new FortniteArcadeSimScreen(id));}
    private FortniteArcadeSimScreen(int id){
        super(Component.literal(switch(id){case 17->"Blockland 2D";case 39->"Pou Pet Care";case 40->"Talking Ben";case 59->"Power Wash Simulator";default->"Beauty Makeover Salon";}));
        this.id=id;block=id==17?new Blockland():null;pet=id==39?new Pet():null;ben=id==40?new Ben():null;wash=id==59?new Wash():null;salon=id==63?new Salon():null;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(pet!=null)pet.save();FortniteArcadeHub.open();}
    @Override public void tick(){tick++;if(block!=null)block.update();if(pet!=null)pet.update();if(wash!=null&&held(GLFW.GLFW_MOUSE_BUTTON_LEFT))wash.clean(mx,my);if(salon!=null&&held(GLFW.GLFW_MOUSE_BUTTON_LEFT))salon.use(mx,my,0);}
    private static boolean held(int key){long h=GLFW.glfwGetCurrentContext();return h!=0&&GLFW.glfwGetWindowAttrib(h,GLFW.GLFW_FOCUSED)!=0&&GLFW.glfwGetMouseButton(h,key)==GLFW.GLFW_PRESS;}
    private static boolean key(int key){long h=GLFW.glfwGetCurrentContext();return h!=0&&GLFW.glfwGetWindowAttrib(h,GLFW.GLFW_FOCUSED)!=0&&GLFW.glfwGetKey(h,key)==GLFW.GLFW_PRESS;}
    private void cue(String cue){FortniteArcadeAudio.play(cue);}
    private static boolean inside(int x,int y,int a,int b,int w,int h){return x>=a&&x<a+w&&y>=b&&y<b+h;}
    private static void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){if(w>0&&h>0)g.fill(x,y,x+w,y+h,c);}
    private static void outline(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){rect(g,x,y,w,1,c);rect(g,x,y+h-1,w,1,c);rect(g,x,y,1,h,c);rect(g,x+w-1,y,1,h,c);}
    private static void ellipse(GuiGraphicsExtractor g,int x,int y,int rx,int ry,int c){if(rx<=0||ry<=0)return;for(int i=-ry;i<=ry;i++){int r=(int)(rx*Math.sqrt(Math.max(0,1-i*i/(double)(ry*ry))));rect(g,x-r,y+i,2*r+1,1,c);}}
    private void text(GuiGraphicsExtractor g,String s,int x,int y,int color){g.centeredText(font,Component.literal(s),x,y,color);}
    private void left(GuiGraphicsExtractor g,String s,int x,int y,int color){g.text(font,Component.literal(s),x,y,color);}
    private void button(GuiGraphicsExtractor g,String s,int x,int y,int w,int h,boolean sel,Runnable action){
        boolean hover=inside(mx,my,x,y,w,h);rect(g,x,y,w,h,sel?0xff477fb7:hover?0xff3e5c84:0xff293954);outline(g,x,y,w,h,sel?0xff79dfff:0xff5a7395);
        text(g,font.plainSubstrByWidth(s,Math.max(2,w-4)),x+w/2,y+(h-8)/2,WHITE);buttons.add(new Hit(x,y,w,h,action));
    }
    private void bar(GuiGraphicsExtractor g,String s,int x,int y,int value,int c){left(g,s,x,y,WHITE);rect(g,x,y+11,76,6,0xff202835);rect(g,x,y+11,76*value/100,6,c);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        scale=Math.max(.25f,Math.min(width/(float)W,height/(float)H));ox=(int)((width-W*scale)/2);oy=(int)((height-H*scale)/2);
        mx=(int)((mouseX-ox)/scale);my=(int)((mouseY-oy)/scale);buttons.clear();
        g.fill(0,0,width,height,0xff101825);var pose=g.pose();pose.pushMatrix();try{pose.translate(ox,oy);pose.scale(scale,scale);
            rect(g,0,0,W,H,INK);rect(g,0,0,W,24,0xff263b5a);text(g,getTitle().getString().toUpperCase(Locale.ROOT),W/2,8,GOLD);
            button(g,"BACK",4,3,48,18,false,this::onClose);
            if(block!=null)block.draw(g);if(pet!=null)pet.draw(g);if(ben!=null)ben.draw(g);if(wash!=null)wash.draw(g);if(salon!=null)salon.draw(g);
            if(!toast.isBlank())text(g,font.plainSubstrByWidth(toast,W-12),W/2,228,TEAL);
        }finally{pose.popMatrix();}super.extractRenderState(g,mouseX,mouseY,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean dbl){
        int x=(int)((event.x()-ox)/scale),y=(int)((event.y()-oy)/scale);
        if(event.button()==0)for(Hit h:List.copyOf(buttons))if(inside(x,y,h.x,h.y,h.w,h.h)){cue("click");h.action.run();return true;}
        if(block!=null){block.click(x,y,event.button());return true;}if(pet!=null){pet.click(x,y);return true;}if(ben!=null){ben.click(x,y);return true;}if(wash!=null){wash.clean(x,y);return true;}if(salon!=null){salon.use(x,y,event.button());return true;}return super.mouseClicked(event,dbl);
    }
    private class Blockland{
        final int C=36,R=26,VW=24,VH=13,S=12,L=36,T=51;
        final int[] colors={0xff82bde6,0xff895831,0xff737983,0xff589646,0xffbe8748,0xffe3cb86,0xffa24644,0xffad954b,0xff4a4c54,0xff519b56,0xffafdee8,0xffff662b,0xffaf292f,0xffffb34a,0xff292936,0xffaa8a73};
        final String[] names={"Air","Dirt","Stone","Grass","Wood","Sand","Brick","Gold","Coal","Leaves","Glass","Lava","Bed","Torch","Bedrock","Iron"};
        final int[][] map=new int[R][C];final int[] stock=new int[16];
        int px=6,py=5,camX,camY,chosen=1,hp=100,hunger=100,day=0,wood=0;boolean creative=true;int vx=0,fall=0;
        final int[] critters={3,13,24}; final int[] animalY={5,5,5};
        Blockland(){generate();}
        void generate(){
            for(int[] a:map)Arrays.fill(a,0);Arrays.fill(stock,0);stock[1]=12;stock[4]=8;stock[13]=3;
            for(int x=0;x<C;x++)for(int y=8;y<R;y++){int surface=8+(int)(2*Math.sin(x*.42));if(y<surface)continue;
                int tile=y==R-1?14:y==surface?3:y<surface+3?1:2;
                if(y>12&&y<R-1&&Math.sin(x*.52+y*.67)+Math.cos(x*.31-y*.41)>1.08)tile=0;
                else if(tile==2&&rng.nextInt(11)==0)tile=new int[]{7,8,15}[rng.nextInt(3)];
                if(y>20&&tile==0&&rng.nextBoolean())tile=11;map[y][x]=tile;}
            for(int x=4;x<C-3;x+=8){int y=surface(x);if(y>=4){for(int i=1;i<=3;i++)map[y-i][x]=4;for(int i=-1;i<=1;i++)map[y-4][x+i]=9;map[y-5][x]=9;}}
            px=6;py=surface(px)-1;hp=100;hunger=100;day=0;toast="New landscape";
            for(int i=0;i<critters.length;i++)animalY[i]=surface(critters[i])-1;
        }
        int surface(int x){for(int y=6;y<R;y++)if(map[y][x]!=0)return y;return R-1;}
        boolean solid(int x,int y){return x<0||x>=C||y>=R||(y>=0&&map[y][x]!=0&&map[y][x]!=11&&map[y][x]!=13);}
        void update(){
            if(tick%4!=0)return;day++;if(!creative){
                int dx=(key(GLFW.GLFW_KEY_D)?1:0)-(key(GLFW.GLFW_KEY_A)?1:0);
                if(dx!=0&&!solid(px+dx,py))px+=dx;else if(dx!=0&&!solid(px+dx,py-1)&&!solid(px,py-1)&&solid(px,py+1)){px+=dx;py--;}
                if((key(GLFW.GLFW_KEY_W)||key(GLFW.GLFW_KEY_SPACE))&&solid(px,py+1)&&!solid(px,py-1)){fall=-2;cue("jump");}
                if(fall<0){if(py>0&&!solid(px,py-1))py--;fall++;}
                else if(!solid(px,py+1))py=Math.min(R-2,py+1);
                if(map[py][px]==11||map[Math.min(R-1,py+1)][px]==11)hp-=8;
                if(day%40==0){hunger=Math.max(0,hunger-1);if(hunger==0)hp--;else if(hp<100&&hunger>50)hp++;}
                if(hp<=0){px=6;py=surface(px)-1;hp=hunger=100;cue("bad");toast="Respawned at camp";}camX=Math.max(0,Math.min(C-VW,px-VW/2));camY=Math.max(0,Math.min(R-VH,py-VH/2));
            }
            if(day%12==0)for(int i=0;i<critters.length;i++){critters[i]=Math.max(2,Math.min(C-2,critters[i]+(rng.nextBoolean()?1:-1)));animalY[i]=surface(critters[i])-1;}
        }
        void draw(GuiGraphicsExtractor g){
            button(g,creative?"CREATIVE":"SURVIVAL",5,27,83,18,true,()->{creative=!creative;toast=creative?"Free building • arrows pan":"WASD / SPACE move • mouse mine/place";});
            button(g,"NEW WORLD",91,27,70,18,false,this::generate);text(g,(day%480<300?"DAY":"NIGHT")+(creative?"":" • HP "+hp+" • Food "+hunger),240,32,WHITE);
            rect(g,L,T,VW*S,VH*S,day%480<300?0xff83c5e8:0xff18243d);
            for(int y=0;y<VH;y++)for(int x=0;x<VW;x++){int tile=map[camY+y][camX+x];int ix=L+x*S,iy=T+y*S;if(tile==0){if(camY+y>10)rect(g,ix,iy,S,S,0xff343442);continue;}rect(g,ix,iy,S,S,colors[tile]);outline(g,ix,iy,S,S,0xff3d3744);if(tile==7||tile==8||tile==15){rect(g,ix+2,iy+3,3,3,0xffdad5bd);rect(g,ix+7,iy+7,2,2,colors[tile]);}if(tile==3)rect(g,ix+1,iy+1,S-2,3,0xff94c451);}
            for(int i=0;i<critters.length;i++){int x=critters[i]-camX,y=animalY[i]-camY;if(x>=0&&x<VW&&y>=0&&y<VH){rect(g,L+x*S+1,T+y*S+5,10,5,i==1?0xffefb3b1:0xffe9e5d5);rect(g,L+x*S+8,T+y*S+2,4,6,0xffbf856c);}}
            if(!creative&&px>=camX&&px<camX+VW&&py>=camY&&py<camY+VH){int x=L+(px-camX)*S,y=T+(py-camY)*S;rect(g,x+3,y+1,6,4,0xffeabe91);rect(g,x+2,y+5,8,7,0xff30b3bc);}
            if(creative){button(g,"<",6,102,24,19,false,()->camX=Math.max(0,camX-4));button(g,">",330,102,24,19,false,()->camX=Math.min(C-VW,camX+4));button(g,"UP",4,73,29,19,false,()->camY=Math.max(0,camY-4));button(g,"DN",327,73,29,19,false,()->camY=Math.min(R-VH,camY+4));}
            for(int i=1;i<=15;i++){int k=i,x=4+(i-1)*23;button(g,creative?names[i].substring(0,Math.min(3,names[i].length())):""+stock[i],x,209,22,15,chosen==i,()->chosen=k);rect(g,x+2,210,5,5,colors[i]);}
            if(!inside(mx,my,L,T,VW*S,VH*S))text(g,names[chosen]+(creative?"":" • right-click place"),180,42,WHITE);
        }
        void click(int x,int y,int m){if(!inside(x,y,L,T,VW*S,VH*S))return;int xx=camX+(x-L)/S,yy=camY+(y-T)/S;
            if(!creative&&Math.abs(px-xx)+Math.abs(py-yy)>5){toast="Move closer";return;}
            int val=map[yy][xx];if(m==0){if(val==14&&!creative)return;if(val!=0){map[yy][xx]=0;if(!creative&&val!=11)stock[val]++;cue("impact");}else if(!creative){for(int i=0;i<critters.length;i++)if(critters[i]==xx&&animalY[i]==yy){hunger=Math.min(100,hunger+20);critters[i]=(xx+11)%C;animalY[i]=surface(critters[i])-1;cue("good");}}}
            else if(m==1){if(!creative&&chosen==12&&val==12){day=0;hp=Math.min(100,hp+20);cue("good");return;}if(val==0&&!(xx==px&&yy==py&&!creative)&&(creative||stock[chosen]>0)){map[yy][xx]=chosen;if(!creative)stock[chosen]--;cue("click");}}
        }
    }
    private class Pet{
        final Path file=FabricLoader.getInstance().getConfigDir().resolve("arcade-pou.properties");
        final String[] rooms={"Kitchen","Bathroom","Game","Bedroom","Therapy","Garden","Concert","Moon"};
        final int[] roomColors={0xffb58b61,0xff67aebc,0xff805d9e,0xff405176,0xff548c93,0xff63976d,0xff694d91,0xff222d50};
        final String[] visitorNames={"Blue Fluff","Hopper","Bubbles","Spike","Tiny Dragon","Cloudlet","Froggy","Star Wing","Pink Puff","One Eye","Long Legs","Mini Horn"};
        final int[] visitors={0,0,0,0,0,0,0,0,0,0,0,0};
        final int[] plants={0,0,0,0,0,0};
        int food=80,clean=80,energy=80,fun=80,coins=30,level=1,room,seed,visitor=-1,accidents,steps;boolean asleep,planting;int lastSave;
        Pet(){load();}
        int clamp(int n){return Math.max(0,Math.min(100,n));}
        int num(Properties p,String name,int d){try{return Integer.parseInt(p.getProperty(name,String.valueOf(d)));}catch(Exception e){return d;}}
        void load(){try{if(!Files.isRegularFile(file)||Files.size(file)>8192)return;Properties p=new Properties();try(var in=Files.newInputStream(file)){p.load(in);}food=clamp(num(p,"food",80));clean=clamp(num(p,"clean",80));energy=clamp(num(p,"energy",80));fun=clamp(num(p,"fun",80));coins=Math.max(0,Math.min(999999,num(p,"coins",30)));level=Math.max(1,Math.min(40,num(p,"level",1)));for(int i=0;i<plants.length;i++)plants[i]=Math.max(0,Math.min(5,num(p,"plant."+i,0)));for(int i=0;i<visitors.length;i++)visitors[i]=num(p,"visitor."+i,0)>0?1:0;accidents=Math.max(0,Math.min(3,num(p,"accidents",0)));}catch(Exception ignored){}}
        void save(){try{Properties p=new Properties();p.setProperty("food",""+food);p.setProperty("clean",""+clean);p.setProperty("energy",""+energy);p.setProperty("fun",""+fun);p.setProperty("coins",""+coins);p.setProperty("level",""+level);p.setProperty("accidents",""+accidents);for(int i=0;i<plants.length;i++)p.setProperty("plant."+i,""+plants[i]);for(int i=0;i<visitors.length;i++)p.setProperty("visitor."+i,""+visitors[i]);Files.createDirectories(file.getParent());Path tmp=Files.createTempFile(file.getParent(),"pou-",".tmp");try{try(var out=Files.newOutputStream(tmp)){p.store(out,"Local pet house");}try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}}catch(Exception ignored){toast="Could not save pet house";}}
        void update(){if(tick%100==0){food=clamp(food-1);clean=clamp(clean-1);fun=clamp(fun-1);energy=clamp(energy+(asleep?7:-1));if(asleep&&energy==100)asleep=false;if(clean<40&&rng.nextInt(3)==0)accidents=Math.min(3,accidents+1);if(tick%400==0){for(int i=0;i<plants.length;i++)if(plants[i]>0)plants[i]=Math.min(5,plants[i]+1);if(visitor<0&&rng.nextBoolean()){visitor=rng.nextInt(visitors.length);toast=visitorNames[visitor]+" is visiting!";}}save();}}
        void reward(int n,String s){coins=Math.min(999999,coins+n);toast=s;cue("good");save();}
        void petArt(GuiGraphicsExtractor g,int x,int y){int bob=asleep?0:(int)(3*Math.sin(tick/7.0));y+=bob;ellipse(g,x,y+43,51,10,0xff433044);ellipse(g,x,y+17,53,45,0xff7e4f40);ellipse(g,x,y-4,39,40,0xffa16a4e);ellipse(g,x,y+21,44,30,0xffb67d55);ellipse(g,x-18,y-12,11,15,WHITE);ellipse(g,x+18,y-12,11,15,WHITE);ellipse(g,x-16,y-11,5,7,INK);ellipse(g,x+16,y-11,5,7,INK);if(asleep) {rect(g,x-29,y-13,22,4,0xff956044);rect(g,x+7,y-13,22,4,0xff956044);}ellipse(g,x,y+14,12,fun>50?5:2,0xff502d32);if(clean<45)for(int i=0;i<7;i++)ellipse(g,x-35+(i*21)%70,y-25+(i*19)%55,4,3,0xff65473d);}
        void draw(GuiGraphicsExtractor g){
            for(int i=0;i<rooms.length;i++){int r=i;button(g,rooms[i],4+(i%4)*88,27+(i/4)*19,85,17,room==i,()->{room=r;asleep=false;toast="";});}
            rect(g,4,68,352,118,roomColors[room]);rect(g,4,165,352,21,0xff3a4455);
            text(g,"Lv "+level+"  •  Coins "+coins+"  •  Friends "+Arrays.stream(visitors).sum()+"/12",180,70,WHITE);
            if(room==5){for(int i=0;i<plants.length;i++){int x=38+i*55;rect(g,x-18,145,36,25,0xff8e6442);if(plants[i]>0){rect(g,x-2,143-plants[i]*8,4,plants[i]*8,0xff2f7b46);ellipse(g,x,141-plants[i]*8,plants[i]*3,plants[i]*3,new int[]{0xffe66d73,0xff5aaaff,0xff80d97c,0xffffd76a,0xffc48be0,0xffff92ba}[i]);}int j=i;button(g,plants[i]==0?"Plant":plants[i]==5?"Harvest":"Growing",x-25,171,50,13,false,()->{if(plants[j]==0&&coins>=3){coins-=3;plants[j]=1;reward(0,"Seed planted");}else if(plants[j]==5){plants[j]=0;reward(12,"Harvest sold");}else toast="Seeds cost 3 coins • plants grow with time";});}if(visitor>=0)text(g,"Visitor: "+visitorNames[visitor],180,85,GOLD);}
            else {petArt(g,180,120);if(accidents>0&&room==1)for(int i=0;i<accidents;i++)ellipse(g,258+i*24,174,8,4,0xff754d33);bar(g,"Food",8,94,food,0xffeec473);bar(g,"Clean",8,118,clean,0xff6ed5f1);bar(g,"Rest",274,94,energy,0xffaa9de9);bar(g,"Mood",274,118,fun,TEAL);}
            switch(room){
                case 0->{button(g,"Snack • 2",8,192,110,26,false,()->feed(2,18));button(g,"Meal • 5",125,192,110,26,false,()->feed(5,40));button(g,"Drink • 1",242,192,110,26,false,()->feed(1,8));}
                case 1->{button(g,"SOAP",8,192,110,26,false,()->{clean=clamp(clean+15);reward(0,"Scrub the pet");});button(g,"RINSE",125,192,110,26,false,()->{clean=clamp(clean+12);reward(1,"Rinsed!");});button(g,"SPONGE",242,192,110,26,false,()->{if(accidents>0){accidents--;reward(3,"Cleaned the floor");}else{clean=clamp(clean+8);reward(0,"Fresh and clean");}});}
                case 2->{button(g,"PLAY BALL",8,192,110,26,false,()->{fun=clamp(fun+12);energy=clamp(energy-3);reward(3,"Fun!");});button(g,"TOY",125,192,110,26,false,()->{fun=clamp(fun+15);reward(1,"Happy pet");});button(g,"HUG",242,192,110,26,false,()->{fun=clamp(fun+8);reward(0,"Aww");});}
                case 3->button(g,asleep?"WAKE UP":"TURN OFF LIGHT",100,192,160,26,asleep,()->{asleep=!asleep;toast=asleep?"Sleeping restores energy":"Good morning";});
                case 4->{button(g,"OPEN THERAPY DOOR",10,192,166,26,false,()->{fun=clamp(fun+20);reward(0,"We talked it through");});button(g,"CHEER UP",184,192,166,26,false,()->{fun=clamp(fun+10);reward(0,"Feeling better");});}
                case 5->{button(g,"WELCOME VISITOR",8,192,166,26,false,()->{if(visitor>=0){visitors[visitor]=1;visitor=-1;reward(5,"New friend!");}else toast="A visitor will arrive soon";});button(g,"UPGRADE HOUSE • "+level*15,184,192,166,26,false,()->{int cost=level*15;if(coins>=cost&&level<40){coins-=cost;level++;reward(0,"House upgraded");}else toast="Save more coins";});}
                case 6->button(g,"DANCE",100,192,160,26,false,()->{fun=clamp(fun+12);energy=clamp(energy-4);reward(2,"Encore!");});
                default->button(g,"MOON WALK",100,192,160,26,false,()->{fun=clamp(fun+8);energy=clamp(energy-2);reward(3,"Moon mission complete");});
            }
        }
        void feed(int cost,int gain){if(coins>=cost){coins-=cost;food=clamp(food+gain);reward(0,"Yum!");}else toast="Not enough coins";}
        void click(int x,int y){if(room!=5&&inside(x,y,120,80,120,100)){fun=clamp(fun+2);cue("good");toast="Happy to see you";}}
    }
    private class Ben{
        int mode,first=-1,second=-1,reaction,until;
        String speech="Reading the newspaper...";
        final String[] answers={"Yes.","No.","Maybe.","Heh.","Hmm...","Ask me again!"};
        void react(String s,int v){speech=s;reaction=v;until=tick+55;cue(v==2?"good":"click");}
        void draw(GuiGraphicsExtractor g){
            rect(g,5,28,350,150,mode==2?0xff91aab3:0xffae866f);rect(g,5,150,350,28,0xff584e57);
            if(mode==2){rect(g,30,126,300,35,0xff354b59);for(int i=0;i<4;i++){int x=50+i*64;ellipse(g,x,125,13,22,new int[]{0xffec6ba2,0xff62cfec,0xff7bd87f,0xffe4b958}[i]);rect(g,x-4,97,8,12,0xffe4e7eb);}text(g,first<0?"Choose a chemical":second<0?"Choose another chemical":"Reaction complete!",180,37,INK);if(second>=0&&tick<until)for(int i=0;i<14;i++)ellipse(g,180+(i*21)%60-30,115-(tick%20)*2-i%5,4,4,0xffdc9bf0);}
            else {rect(g,105,56,150,100,0xff7d3d4b);ellipse(g,180,132,64,46,0xff945b4b);ellipse(g,180,91,47,39,0xffbd8957);ellipse(g,140,84,13,30,0xff926443);ellipse(g,220,84,13,30,0xff926443);ellipse(g,165,87,9,11,WHITE);ellipse(g,195,87,9,11,WHITE);ellipse(g,166,90,4,6,INK);ellipse(g,194,90,4,6,INK);ellipse(g,180,108,13,9,0xff302930);ellipse(g,180,124,15,reaction==3&&tick<until?9:3,0xff4b3038);
                if(mode==0){rect(g,127,137,106,31,0xffeee8d6);text(g,"THE DAILY BEN",180,142,INK);rect(g,139,154,80,2,0xff9e9589);rect(g,139,159,70,2,0xff9e9589);}
                if(mode==1){rect(g,225,62,9,55,0xff2e6958);rect(g,217,58,22,11,0xff25524b);rect(g,217,108,22,11,0xff25524b);}
            }
            rect(g,43,29,274,18,0xfffaf0d7);text(g,font.plainSubstrByWidth(speech,260),180,34,INK);
            button(g,"LIVING ROOM",4,181,115,18,mode==0,()->{mode=0;react("Back to reading.",0);});button(g,"PHONE",122,181,115,18,mode==1,()->{mode=1;react("Hello?",3);});button(g,"LAB",240,181,115,18,mode==2,()->{mode=2;first=second=-1;react("Let's try a mixture.",0);});
            if(mode==2){for(int i=0;i<4;i++){int k=i;button(g,new String[]{"Pink","Blue","Green","Yellow"}[i],4+i*89,203,86,18,first==i,()->mix(k));}}
            else if(mode==1){button(g,"ASK QUESTION",4,203,174,18,false,()->react(answers[rng.nextInt(answers.length)],3));button(g,"HANG UP",181,203,174,18,false,()->{mode=0;react("Goodbye.",0);});}
            else {button(g,"FEED",4,203,86,18,false,()->react("Mmm, tasty.",2));button(g,"DRINK",93,203,86,18,false,()->react("Gulp!",3));button(g,"TICKLE",182,203,86,18,false,()->react("Heh heh!",2));button(g,"POKE",271,203,84,18,false,()->react("Hey!",3));}
        }
        void mix(int color){if(first<0||second>=0){first=color;second=-1;react("First chemical ready.",0);}else{second=color;react(first==second?"Not much happens.":"Fizz! A colorful reaction!",3);cue("impact");}}
        void click(int x,int y){if(mode==2&&inside(x,y,35,95,270,42)){mix(Math.max(0,Math.min(3,(x-35)/64)));}else if(mode!=2&&inside(x,y,110,50,145,125))react("Heh!",2);}
    }
    private class Wash{
        final String[] jobs={"Dirty Car","Van","Tractor","Food Truck","House Front","Playground","Arcade Machine","Boat","Garage Door","Garden Furniture","Statue","Pool Area","Bathroom"};
        final int X=30,Y=57,C=20,R=9,S=15;final int[][] dirt=new int[R][C],base=new int[R][C];int job,nozzle,total,remaining;boolean won;
        Wash(){reset();}
        int material(int x,int y){
            int red=0xffca6255,blue=0xff648cba,white=0xffd8e5e4,black=0xff353e4a,green=0xff609c69,brown=0xffa37752;
            return switch(job){
                case 0->y<3?(x>=5&&x<=14?blue:0):y<7?(x>=1&&x<=18?red:0):((x>=3&&x<=5||x>=14&&x<=16)&&y<=8?black:0);
                case 1->y<2?(x>=6&&x<=18?white:0):y<7?(x>=1&&x<=18?(x<6&&y<4?blue:white):0):((x>=3&&x<=5||x>=14&&x<=16)?black:0);
                case 2->y<3?(x>=11&&x<=15?blue:0):y<6?(x>=3&&x<=17?green:0):((x>=4&&x<=8||x>=13&&x<=17)?black:0);
                case 3->y<7&&x>=1&&x<=18?(y==3||y==4?blue:y<2?red:white):y>=7&&(x>=3&&x<=5||x>=14&&x<=16)?black:0;
                case 4->y<3?(x>=3-y&&x<17+y?red:0):(x>=2&&x<=17?(x>=8&&x<=11&&y>=5?brown:(y==4||y==5)&&(x==5||x==6||x==13||x==14)?blue:white):0);
                case 5->x==1||x==8||x==17||y==1&&x>=1&&x<=17?red:y>=4&&x>=9&&x<=17&&x-y<=10?blue:y==7&&x<=9?green:0;
                case 6->x>=5&&x<=14?(y>=2&&y<=4&&x>=7&&x<=12?blue:y==6?goldColor():black):0;
                case 7->y<=3?(x>=7&&x<=13?white:0):y<=6&&x>=1+y-4&&x<=18-(y-4)?blue:((y==7)&&(x>=5&&x<=14)?red:0);
                case 8->x>=2&&x<=17&&y>=1?(y%2==0?white:0xffbdc9ce):0;
                case 9->y==4&&x>=4&&x<=16||y>=5&&(x==4||x==16)||y>=1&&y<=3&&(x>=6&&x<=14)?brown:0;
                case 10->y<=2&&x>=8&&x<=11||y>=3&&y<=6&&x>=6&&x<=13||y>=7&&x>=4&&x<=15?white:0;
                case 11->y>=1&&y<=7&&x>=1&&x<=18?(x==1||x==18||y==1||y==7?white:blue):0;
                default->x>=2&&x<=17?(y<4?(x>=5&&x<=14?white:0):y>=6?blue:white):0;
            };
        }
        int goldColor(){return 0xffd6a850;}
        void reset(){remaining=total=0;won=false;for(int y=0;y<R;y++)for(int x=0;x<C;x++){base[y][x]=material(x,y);dirt[y][x]=base[y][x]==0?0:1+rng.nextInt(3);remaining+=dirt[y][x];}total=remaining;toast="Hold the mouse over dirt to wash";}
        void draw(GuiGraphicsExtractor g){
            button(g,"< JOB",6,29,60,19,false,()->{job=Math.floorMod(job-1,jobs.length);reset();});text(g,jobs[job]+" • "+((total-remaining)*100/Math.max(1,total))+"%",180,34,GOLD);button(g,"JOB >",294,29,60,19,false,()->{job=(job+1)%jobs.length;reset();});
            rect(g,8,Y-4,344,141,0xff526069);rect(g,8,Y+85,344,56,0xff7a868c);
            for(int y=0;y<R;y++)for(int x=0;x<C;x++)if(base[y][x]!=0){int xx=X+x*S,yy=Y+y*S;rect(g,xx,yy,S,S,base[y][x]);outline(g,xx,yy,S,S,0xff58626b);if(dirt[y][x]>0){int color=dirt[y][x]==3?0xff685341:dirt[y][x]==2?0xff96806a:0xffadad89;rect(g,xx+1,yy+1,S-2,S-2,color);rect(g,xx+3,yy+5,4,2,0xff534737);}}
            if(inside(mx,my,X,Y,C*S,R*S)){int range=nozzle==2?17:nozzle==0?8:4;outline(g,mx-range,my-range,range*2+1,range*2+1,0xff8feaff);if(held(GLFW.GLFW_MOUSE_BUTTON_LEFT))for(int i=0;i<6;i++)rect(g,mx-10+i*3,my+(tick+i)%8-4,2,3,0xffb8edff);}
            String[] modes={"NORMAL","PRECISION","WIDE"};for(int i=0;i<3;i++){int n=i;button(g,modes[i],8+i*116,203,112,19,nozzle==i,()->nozzle=n);}
        }
        void clean(int x,int y){if(won||!inside(x,y,X,Y,C*S,R*S))return;int xx=(x-X)/S,yy=(y-Y)/S,r=nozzle==2?1:0;if(nozzle==2&&tick%3!=0)return;if(nozzle!=2&&tick%2!=0)return;int removed=0;
            for(int a=yy-r;a<=yy+r;a++)for(int b=xx-r;b<=xx+r;b++)if(a>=0&&a<R&&b>=0&&b<C&&dirt[a][b]>0){int v=Math.min(dirt[a][b],nozzle==1?2:1);dirt[a][b]-=v;remaining-=v;removed+=v;}
            if(removed>0&&tick%8==0)cue("impact");if(remaining<=0){won=true;cue("win");toast="Job complete! Choose another object.";}
        }
    }
    private class Salon{
        final int[] skins={0xfff1c6a2,0xffc79573,0xffad765a,0xff8d5e42,0xffe7af8e,0xffd99c72,0xff794f3c,0xffefcfac};
        final int[] hair={0xff5d382e,0xffb78345,0xffe0ab6b,0xff292934,0xffa4493d,0xffb46da4,0xff7e9aca,0xff8a674b};
        final int[] shades={0xfff38fab,0xffbf83bd,0xffecad75,0xff71b7cf,0xff83cba1,0xffdb626d,0xffa1a0d9,0xffead7a2};
        final int[] dx=new int[20],dy=new int[20],dirt=new int[20];
        final String[] tools={"Wipe","Cotton","Shadow","Lipstick","Blush","Dress","Feed"};
        int face,tool,palette,eyeshadow=-1,lip=-1,blush=-1,dress=0,food=60;boolean animal;
        Salon(){newClient();}
        void newClient(){face=rng.nextInt(40);eyeshadow=lip=blush=-1;dress=rng.nextInt(shades.length);food=40+rng.nextInt(30);for(int i=0;i<dirt.length;i++){dx[i]=135+rng.nextInt(91);dy[i]=82+rng.nextInt(82);dirt[i]=1+rng.nextInt(2);}toast="Help your new client feel their best";}
        void draw(GuiGraphicsExtractor g){
            button(g,animal?"PET SALON":"MAKEOVER",5,27,99,19,true,()->{animal=!animal;newClient();});button(g,"NEXT CLIENT",252,27,103,19,false,this::newClient);text(g,"Client "+(face+1)+"/40",180,34,GOLD);
            rect(g,78,50,204,141,0xffd5b3ca);rect(g,84,56,192,129,0xffe9d8df);
            int sk=skins[face%skins.length],hc=hair[(face/5+face)%hair.length];
            ellipse(g,180,176,54,26,shades[dress]);rect(g,169,146,22,23,sk);
            if(animal){ellipse(g,139,86,18,30,hc);ellipse(g,221,86,18,30,hc);}
            else {ellipse(g,180,111,52,57,hc);if(face%5==1)rect(g,127,104,106,52,hc);if(face%5==2){ellipse(g,124,124,13,29,hc);ellipse(g,236,124,13,29,hc);}if(face%5==3)ellipse(g,180,54,23,11,hc);}
            int rx=42+(face%5-2)*2,ry=46+(face/8);ellipse(g,180,111,rx,ry,sk);
            if(!animal){ellipse(g,167,82,24,14,hc);if(face%2==0)ellipse(g,199,81,20,12,hc);}
            int eyeY=104+(face%3),eyeSpan=17+(face/8);
            if(eyeshadow>=0){ellipse(g,180-eyeSpan,eyeY-4,11,6,shades[eyeshadow]);ellipse(g,180+eyeSpan,eyeY-4,11,6,shades[eyeshadow]);}
            ellipse(g,180-eyeSpan,eyeY,9,5,WHITE);ellipse(g,180+eyeSpan,eyeY,9,5,WHITE);
            ellipse(g,180-eyeSpan,eyeY,4,4,shades[face%shades.length]);ellipse(g,180+eyeSpan,eyeY,4,4,shades[face%shades.length]);
            ellipse(g,180-eyeSpan,eyeY,2,3,INK);ellipse(g,180+eyeSpan,eyeY,2,3,INK);
            if(blush>=0){ellipse(g,155,126,10,6,shades[blush]);ellipse(g,205,126,10,6,shades[blush]);}
            ellipse(g,180,120,animal?8:4,animal?6:3,animal?0xff4e3740:0xffc3947b);ellipse(g,180,139,11,lip>=0?6:3,lip>=0?shades[lip]:0xffa45e67);
            // Dirt is above skin/makeup; wiping removes spots, not a random facial feature.
            for(int i=0;i<dirt.length;i++)if(dirt[i]>0&&((dx[i]-180)*(dx[i]-180)/(double)(rx*rx)+(dy[i]-111)*(dy[i]-111)/(double)(ry*ry)<1))ellipse(g,dx[i],dy[i],dirt[i]+2,dirt[i]+1,0xff85674d);
            int clean=0;for(int k:dirt)if(k==0)clean++;
            text(g,"Clean "+clean*100/dirt.length+"%",42,62,WHITE);if(animal)bar(g,"Food",5,81,food,TEAL);
            for(int i=0;i<shades.length;i++){int p=i,x=4+(i%2)*34,y=108+(i/2)*15;rect(g,x,y,30,12,shades[i]);outline(g,x,y,30,12,palette==i?WHITE:INK);buttons.add(new Hit(x,y,30,12,()->palette=p));}
            for(int i=0;i<tools.length;i++){int k=i;button(g,tools[i],285,51+i*19,70,17,tool==i,()->tool=k);}
            button(g,"FINISH CLIENT",102,196,156,24,false,()->{boolean clear=true;for(int d:dirt)if(d!=0)clear=false;if(!clear){toast="Clean remaining dirt first";cue("bad");}else if(animal&&food<70){toast="Feed your pet before finishing";cue("bad");}else{toast="Great makeover! Next client ready.";cue("win");}});
            if(inside(mx,my,120,67,120,107)&&tool<=1){ellipse(g,mx,my,8,6,tool==0?0xffa1d6d1:0xfff4f0ec);}
        }
        void use(int x,int y,int button){if(!inside(x,y,120,69,120,108)||tick%3!=0)return;
            switch(tool){
                case 0->{for(int i=0;i<dirt.length;i++)if(dirt[i]>0&&(Math.abs(dx[i]-x)<13&&Math.abs(dy[i]-y)<13||((dx[i]-180)*(dx[i]-180)/1900.0+(dy[i]-111)*(dy[i]-111)/2200.0)>1))dirt[i]--;}
                case 1->{if(y<112)eyeshadow=-1;else if(y<134)blush=-1;else lip=-1;for(int i=0;i<dirt.length;i++)if(Math.abs(dx[i]-x)<9&&Math.abs(dy[i]-y)<9&&dirt[i]>0)dirt[i]--;}
                case 2->{if(y>=92&&y<=114)eyeshadow=palette;}
                case 3->{if(y>=130&&y<150)lip=palette;}
                case 4->{if(y>=113&&y<136)blush=palette;}
                case 5->{if(y>=146)dress=palette;}
                case 6->{if(animal&&y>=130&&y<151){food=Math.min(100,food+3);toast="Yum!";}}
            }if(tick%12==0)cue("good");
        }
    }
}
