package uk.bendiebuildstudios.partygames;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

import static uk.bendiebuildstudios.partygames.StoryParadeFinaleTiming.*;

/** Original show-specific virtual scenery and choreography; no blocks, particles,
 * attack packets, time/weather commands or server entities are created. */
final class StoryParadeFinale {
    static final long DURATION_MS=StoryParadeFinaleTiming.DURATION_MS;
    private static final int BLACK=0xff24212a,WHITE=0xfff7f4e9,GOLD=0xffffca55,RED=0xffe93c4b,BLUE=0xff48b1f6,
        CYAN=0xff88f3ff,VIOLET=0xff9560e9,GRAY=0xff898994,STONE=0xffb9b4c0,INK=0xff121624;
    private static final String[] VILLAINS_ROLES={"story_cruella","story_ursula","story_jafar","hook","story_evilqueen","story_facilier"};
    private static final String[] GIANT_NAMES={"CodeBendie","Wa1aWaka","DaddyLana"};
    private static final Map<String,PartySkinPlayer> ACTORS=new HashMap<>();
    private static Object level;
    private static long lastTime=-1;
    private StoryParadeFinale(){}
    private static void box(List<PartyParade.Box> b,double x,double y,double z,double w,double h,double d,int c){
        if(w>.001&&h>.001&&d>.001)PartyParade.add(b,x-w/2,y-h/2,z-d/2,x+w/2,y+h/2,z+d/2,c);
    }
    private static void dot(List<PartyParade.Box> b,double x,double y,double z,double size,int c){box(b,x,y,z,size,size,size,c);}
    private static void beam(List<PartyParade.Box> b,double x,double y,double z,double X,double Y,double Z,double size,int c){
        int n=Math.min(54,Math.max(2,(int)(Math.sqrt((X-x)*(X-x)+(Y-y)*(Y-y)+(Z-z)*(Z-z))/.55)));
        for(int j=0;j<=n;j++){double f=j/(double)n;dot(b,mix(x,X,f),mix(y,Y,f),mix(z,Z,f),size,c);}
    }
    private static int shade(int c,double f){return 0xff000000|((int)(((c>>16)&255)*f)<<16)|((int)(((c>>8)&255)*f)<<8)|(int)((c&255)*f);}
    private static int lerp(int c,int to,double p){p=unit(p);return 0xff000000|((int)mix((c>>16)&255,(to>>16)&255,p)<<16)|((int)mix((c>>8)&255,(to>>8)&255,p)<<8)|(int)mix(c&255,to&255,p);}
    private static double hash(int i){return (Math.sin(i*127.127+21.37)*43758.5453)%1;}
    private static double rand(int i){double h=hash(i);return h<0?h+1:h;}
    private static void sphere(List<PartyParade.Box>b,double x,double y,double z,double rad,int color,double time){
        // Visible lattice (not a physically colliding globe). Rotating great
        // circles show Violet's force-field volume without blocking the cast.
        for(int j=0;j<5;j++){
            double tilt=j*Math.PI/5+time*.26;
            for(int k=0;k<48;k++){
                double a=k*Math.PI/24,px=Math.cos(a)*rad,py=Math.sin(a)*rad;
                dot(b,x+px*Math.cos(tilt),y+py,z+px*Math.sin(tilt),.16+rad*.023,(k+j)%5==0?0xffe4c8ff:color);
            }
        }
        for(int k=0;k<64;k++){double a=k*Math.PI/32;dot(b,x+rad*Math.cos(a),y,z+rad*Math.sin(a),.17+rad*.016,0xffc89cff);}
    }
    private static void droneHead(List<PartyParade.Box> b,long ms){
        double q=progress(ms,DRONES,DRONES+8500),fade=1-progress(ms,GAUNTLET-1000,GAUNTLET+4000);int count=0;
        double yy=22;
        for(int row=-12;row<=14;row++)for(int col=-17;col<=17;col++){
            double x=col,y=row;
            boolean face=x*x+y*y<105,ear=(x-10)*(x-10)+(y-10)*(y-10)<35||(x+10)*(x+10)+(y-10)*(y-10)<35;
            if(!face&&!ear)continue;
            int id=count++;if(rand(id+12)>q||rand(id+380)>fade)continue;
            boolean cheek=(Math.abs(x)<8&&y<6&&face),eye=(Math.abs(x-3)<=1&&y>=1&&y<=4)||(Math.abs(x+3)<=1&&y>=1&&y<=4);
            boolean nose=Math.abs(x)<2&&Math.abs(y+1)<1.4;
            boolean smile=Math.abs(x)<6&&Math.abs(y+5-Math.abs(x)*.4)<.8;
            int c=ear||!cheek?0xff70c6ff:eye||nose||smile?0xff795fff:0xffffdcb8;
            double drift=(1-q)*18*(rand(id+17)-.5);
            dot(b,x*.83+drift,yy+y*.83+(1-q)*(rand(id+80)*12),-10+(1-q)*(rand(id+99)*12),.22,c);
        }
        if(ms>=TONGUE&&ms<GAUNTLET){
            double t=progress(ms,TONGUE,TONGUE+4000);
            for(int i=0;i<17;i++){double f=i/16d;
                for(int side=-2;side<=2;side++)dot(b,side*.65*(1-f*.4),yy-5-12*f*t,-9+7*f*t,.28,side==2||side==-2?0xffff91b0:0xffe63c69);
            }
        }
    }
    private static void button(List<PartyParade.Box>b,long ms){
        double press=progress(ms,PRESS-600,PRESS+500);
        box(b,0,.16,0,4.1,.32,3.45,INK);box(b,0,.58,0,3.65,.58,3.1,GRAY);
        box(b,0,.92,0,3.17,.14,2.75,GOLD);
        box(b,0,1.06-.10*press,0,2.10,.32,1.82,0xffa51e30);
        box(b,0,1.23-.28*press,0,1.77,.40,1.50,RED);
        box(b,0,1.42-.28*press,0,1.29,.12,1.04,0xffff8592);
        for(int j=0;j<10;j++)dot(b,-1.55+j*.34,.94,1.42,.13,j%2==0?BLACK:GOLD);
        // Floor vent hatch, intentionally visual only.
        double x=4.4,z=1.5,open=progress(ms,VENT,VENT+2500);
        box(b,x,.03,z,2.1,.06,1.8,BLACK);
        box(b,x+open*1.2,.15+open*.65,z,2.01,.19,1.65,GRAY);
        for(int i=-3;i<=3;i++)box(b,x+i*.24+open*1.2,.26+open*.65,z,.095,.035,1.30,INK);
    }
    private static void vermin(List<PartyParade.Box>b,double x,double y,double z,double k,int color){
        box(b,x,y+1.15*k,z,.94*k,1.40*k,.78*k,color);box(b,x,y+1.61*k,z,.90*k,.56*k,.76*k,color);
        box(b,x,y+.91*k,z-.51*k,.64*k,.91*k,.36*k,shade(color,.7));
        box(b,x,y+1.57*k,z+.39*k,.82*k,.49*k,.10*k,INK);box(b,x+.03*k,y+1.59*k,z+.455*k,.70*k,.37*k,.10*k,CYAN);box(b,x+.15*k,y+1.71*k,z+.51*k,.34*k,.09*k,.035*k,WHITE);
        for(int side:new int[]{-1,1})box(b,x+side*.26*k,y+.24*k,z,.36*k,.52*k,.59*k,color);
    }
    private static void humanoid(List<PartyParade.Box>b,double x,double y,double z,double k,int skin,int hair,int clothing,int pants,double wave,double pitch){
        double h=y+1.62*k+pitch*.004*k;
        box(b,x,h,z+.012*k,.49*k,.47*k,.47*k,skin);box(b,x,h+.22*k,z-.035*k,.51*k,.16*k,.51*k,hair);
        for(int side:new int[]{-1,1}){box(b,x+side*.10*k,h+.035*k,z+.25*k,.072*k,.064*k,.035*k,INK);
            box(b,x+side*.36*k,y+1.12*k+wave*side*.20*k,z+wave*side*.20*k,.20*k,.69*k,.24*k,clothing);
            box(b,x+side*.36*k,y+.75*k+wave*side*.20*k,z+wave*side*.20*k,.20*k,.18*k,.24*k,skin);
            box(b,x+side*.145*k,y+.39*k,z,.26*k,.74*k,.29*k,pants);
            box(b,x+side*.145*k,y+.07*k,z+.065*k,.27*k,.17*k,.40*k,BLACK);}
        box(b,x,y+1.09*k,z,.56*k,.73*k,.32*k,clothing);
    }
    private static void thanos(List<PartyParade.Box>b,double x,double y,double z,double k,long ms){
        double wave=Math.sin(ms*.006)*.8;humanoid(b,x,y,z,k,0xff9866ba,0xff5d4387,0xff374467,0xff28324e,wave,0);
        box(b,x,y+1.65*k,z,.63*k,.18*k,.54*k,GOLD);box(b,x,y+1.91*k,z,.54*k,.16*k,.45*k,GOLD);
        box(b,x,y+1.34*k,z,.70*k,.20*k,.37*k,GOLD);box(b,x,y+.77*k,z,.58*k,.13*k,.36*k,GOLD);
        box(b,x-.40*k,y+1.11*k+wave*.24*k,z+.34*k,.37*k,.58*k,.34*k,GOLD);
        int[] stones={0xff35d96c,0xff41c6fa,0xffff4b62,0xffffc35a,0xffae66e9,0xffef7b30};
        for(int i=0;i<6;i++)dot(b,x-.54*k+(i%3)*.12*k,y+1.25*k+wave*.24*k-(i/3)*.15*k,z+.53*k,.095*k,stones[i]);
        if(in(ms,GAUNTLET,VILLAINS)){
            for(int n=0;n<3;n++){double a=ms*.0012+n*2.10;beam(b,x-.44*k,y+1.3*k,z+.5*k,x+Math.sin(a)*21,13+7*Math.cos(a*1.2),z+Math.cos(a)*21,.28,stones[(n+(int)(ms/300))%6]);}
        }
    }
    private static void violet(List<PartyParade.Box>b,double x,double y,double z,double k,long ms){
        humanoid(b,x,y,z,k,0xffedbd9d,0xff161a25,0xffd5393f,INK,.8*Math.sin(ms*.004),-8);
        box(b,x,y+1.65*k,z+.255*k,.48*k,.13*k,.03*k,INK);box(b,x,y+1.22*k,z+.17*k,.19*k,.20*k,.04*k,GOLD);
        box(b,x,y+1.09*k,z+.18*k,.085*k,.16*k,.05*k,INK);
    }
    private static void alice(List<PartyParade.Box>b,double x,double y,double z,double k,long ms){
        humanoid(b,x,y,z,k,0xffffd7af,0xffeccf6b,0xff62b8e9,0xfff5eedb,.8*Math.sin(ms*.005),0);
        box(b,x,y+.67*k,z,.92*k,.79*k,.62*k,0xff69bae9);box(b,x,y+.59*k,z+.34*k,.53*k,.78*k,.065*k,WHITE);
        box(b,x,y+1.81*k,z,.52*k,.10*k,.53*k,BLACK);
        if(in(ms,GROW,GROW+1800)){box(b,x-.43*k,y+1.32*k,z+.25*k,.18*k,.18*k,.085*k,0xffc99552);}
    }
    private static void otherVisitor(List<PartyParade.Box>b,int i,double x,double y,double z,long ms){
        switch(i){
            case 0->{ // Rocket: small fur silhouette and ears, mask, ringed tail.
                humanoid(b,x,y,z,.87,0xffac987f,0xff514332,0xffe38039,0xff525c60,.4,0);
                for(int side:new int[]{-1,1}){box(b,x+side*.21,y+1.64,z,.22,.29,.22,0xff514332);box(b,x+side*.12,y+1.45,z+.23,.17,.12,.04,BLACK);}
                for(int j=0;j<5;j++)box(b,x+.15*j,y+.62+j*.11,z-.18-.14*j,.24,.22,.25,j%2==0?0xff76604c:0xff332f2d);
            }
            case 4->{humanoid(b,x,y,z,.92,0xffb97a4d,0xff26232b,0xff99caed,0xff366e9c,.45*Math.sin(ms*.005),0);box(b,x,y+1.03,z+.16,.29,.37,.08,0xff2a6baf);}
            case 5->{humanoid(b,x,y,z,1.05,0xffebbd4b,0xfff9d65e,WHITE,0xffd8d7cd,.25*Math.sin(ms*.005),0);
                for(int side:new int[]{-1,1})box(b,x+side*.24,y+1.84,z,.23,.22,.23,0xffc79732);
                box(b,x,y+1.42,z+.28,.53,.07,.045,0xff7ac8ef);box(b,x,y+1.02,z-.24,.52,.61,.21,GRAY);box(b,x,y+1.16,z+.19,.28,.18,.04,RED);}
            default->{}
        }
    }
    private static void rocket(List<PartyParade.Box>b,int i,long ms){
        var r=StoryParadeFinaleTiming.rocket(ms,i);
        double x=r.x(),y=r.y(),z=r.z();int accent=new int[]{0xffed873d,0xff64c8ff,0xffc889f4,0xffffd36c,0xff7ed4ad,0xffef9579,0xff68e8bb}[i];
        box(b,x,y+1.3,z,2.5,2.6,2.45,GRAY);box(b,x,y+4.65,z,2.35,4.1,2.35,WHITE);
        box(b,x,y+6.92,z,1.87,.72,1.87,accent);box(b,x,y+7.57,z,1.32,.64,1.32,WHITE);
        box(b,x,y+8.04,z,.69,.31,.69,accent);
        for(int side:new int[]{-1,1}){box(b,x+side*1.55,y+1.15,z,.75,2.30,1.18,accent);box(b,x+side*1.31,y+2.22,z,.44,1.1,1.1,GRAY);}
        box(b,x,y+4.9,z+1.19,1.22,.96,.10,INK);box(b,x,y+4.9,z+1.25,1.07,.80,.06,CYAN);
        box(b,x,y+1.80,z+1.27,1.55,2.74,.10,INK);
        // Two leaves slide sideways so each named character disembarks from
        // its own labelled vehicle instead of teleporting through a solid fuselage.
        for(int side:new int[]{-1,1})box(b,x+side*(.39+r.door()*.80),y+1.80,z+1.35,.78,2.69,.14,accent);
        box(b,x,y+.22,z+1.55,1.6,.17,.75,GRAY);
        if(y>.4)for(int j=0;j<5;j++)dot(b,x+Math.sin(i+j*3+ms*.02)*.25,y-.35-j*.43,z,.55-j*.07,j%2==0?CYAN:GOLD);
    }
    private static void rift(List<PartyParade.Box>b,double x,double y,double z,double scale,long ms){
        double t=ms*.001;for(int n=0;n<9;n++){
            double a=n*Math.PI*2/9+t*.35,rad=scale*(2+rand(n+41)*1.8),px=Math.cos(a)*rad,py=Math.sin(a)*rad;
            beam(b,x,y,z,x+px*.5,y+py*.5,z+Math.sin(a*2)*scale*.22,.19*scale,WHITE);
            beam(b,x+px*.5,y+py*.5,z+Math.sin(a*2)*scale*.22,x+px,y+py,z,.13*scale,CYAN);
        }
        for(int n=0;n<36;n++){double a=n*Math.PI/18+t,rr=scale*(.95+.16*Math.sin(n*2+t));dot(b,x+Math.cos(a)*rr,y+Math.sin(a)*rr,z+.16*Math.sin(a*3),.19*scale,n%3==0?WHITE:BLUE);}
    }
    private static void castle(List<PartyParade.Box>b,long ms){
        double d=castleDamage(ms),storm=storm(ms);
        // Original scenic castle silhouette: overlapping towers and gate; a
        // visual facade is dismantled into rubble and rebuilt backwards. This does
        // not remove, hide, or alter any real server castle blocks.
        int stone=lerp(0xffc9b7c3,0xff686a70,storm),roof=lerp(0xff527ab9,0xff51545a,storm);
        for(int i=0;i<7;i++){
            double x=(i-3)*3.7,h=8+(i==3?10:i%2==0?5:2),w=i==3?5.6:3.6;
            for(int layer=0;layer<h;layer++){
                double collapse=unit(d*1.25-rand(i*31+layer)*.70);
                if(collapse<.98){
                    double dx=(rand(i*71+layer)-.5)*collapse*8,dy=collapse*collapse*layer;
                    box(b,x+dx,layer+.5-dy,-16+(rand(i*14+layer)-.5)*collapse*4,w*(1-collapse*.35),.98,3.4,stone);
                }
            }
            for(int n=0;n<6;n++){double w2=w*(1-n*.13),lift=h+n*.63,fall=d*(h*.95+n*.4);
                box(b,x+(i-3)*d*.9,lift-fall,-16,w2,.66,w2*.84,roof);}
            if(d<.60)box(b,x,h+4-(h+4)*d,-16,.15,.85,.15,GOLD);
        }
        if(d<.4){box(b,0,2.2,-14.15,3.8,4.4,.22,INK);box(b,0,4.5,-14.1,4.6,.65,.34,GOLD);}
        if(d>.03)for(int i=0;i<85;i++){double a=rand(i+981)*Math.PI*2,r=rand(i+317)*20*d;
            box(b,Math.cos(a)*r,.18+rand(i+10)*.65+Math.sin(d*Math.PI)*rand(i+113)*5,-16+Math.sin(a)*r,.40+rand(i+32)*1.20,.3+rand(i+75)*.70,.5+rand(i+93)*.8,lerp(stone,GRAY,.35));}
        if(in(ms,PRESS,PRESS+6800)||in(ms,REWIND+3500,REWIND+18000)){
            double q=in(ms,PRESS,PRESS+6800)?progress(ms,PRESS,PRESS+6800):1-progress(ms,REWIND+3500,REWIND+18000);
            for(int i=0;i<100;i++){double a=rand(i+70)*Math.PI*2,r=(3+rand(i+91)*19)*q;
                dot(b,Math.cos(a)*r,2+q*(4+rand(i+31)*18),-16+Math.sin(a)*r,.28+rand(i+54)*.65,i%4==0?GOLD:GRAY);}
        }
    }
    private static void rain(List<PartyParade.Box>b,long ms){
        double q=storm(ms);if(q<=0)return;
        for(int i=0;i<180*q;i++){double x=(rand(i+38)-.5)*48,z=(rand(i+81)-.5)*42,y=26-Math.floorMod(ms*19+i*1773L,26000)/1000d;
            box(b,x,y,z,.045,.8+rand(i+76)*.6,.045,0xff9aaebc);}
    }
    private static void timeEye(List<PartyParade.Box>b,long ms){
        double q=progress(ms,REWIND,REWIND+1500)*(1-progress(ms,REWIND+17500,SNAP)),t=ms*.002;
        if(q<=0)return;
        for(int ring=0;ring<3;ring++)for(int n=0;n<80;n++){double a=n*Math.PI/40+(ring%2==0?t:-t),r=(5+ring*2.6)*q;
            dot(b,Math.cos(a)*r,19+Math.sin(a)*r,-7,.15+q*.15,n%10==0?GOLD:0xff70edb1);}
        for(int n=0;n<36;n++){double a=n*Math.PI/18,r=4*q,yy=Math.sin(a)*r*.46;dot(b,Math.cos(a)*r,19+yy,-6.8,.25,0xffa8ffcb);}
        box(b,0,19,-6.8,.8*q,2.2*q,.35,0xffe3ffc9);
    }
    private static void pixieDust(List<PartyParade.Box>b,long ms){
        double q=pixie(ms);for(int i=0;i<340;i++){
            if(rand(i+411)<q*.35)continue;
            double x=(rand(i+12)-.5)*37*(1-q*.5),z=(rand(i+37)-.5)*28,y=rand(i+13)*3+q*(13+rand(i+71)*12);
            dot(b,x+Math.sin(i+q*8)*q*2,y,z,.07+rand(i+19)*.19,i%4==0?GOLD:i%4==1?CYAN:WHITE);
        }
    }
    private static final Map<Character,String> FONT=Map.ofEntries(
        Map.entry('T',"11111/00100/00100/00100/00100/00100/00100"),Map.entry('H',"10001/10001/10001/11111/10001/10001/10001"),
        Map.entry('E',"11111/10000/10000/11110/10000/10000/11111"),Map.entry('N',"10001/11001/10101/10011/10001/10001/10001"),
        Map.entry('D',"11110/10001/10001/10001/10001/10001/11110"),Map.entry('A',"01110/10001/10001/11111/10001/10001/10001"),
        Map.entry('K',"10001/10010/10100/11000/10100/10010/10001"),Map.entry('Y',"10001/10001/01010/00100/00100/00100/00100"),
        Map.entry('O',"01110/10001/10001/10001/10001/10001/01110"),Map.entry('U',"10001/10001/10001/10001/10001/10001/01110"),
        Map.entry('F',"11111/10000/10000/11110/10000/10000/10000"),Map.entry('R',"11110/10001/10001/11110/10100/10010/10001"),
        Map.entry('W',"10001/10001/10001/10101/10101/11011/10001"),Map.entry('C',"01111/10000/10000/10000/10000/10000/01111"),
        Map.entry('I',"11111/00100/00100/00100/00100/00100/11111"),Map.entry('G',"01110/10001/10000/10111/10001/10001/01110"),
        Map.entry('L',"10000/10000/10000/10000/10000/10000/11111"),Map.entry(' ',"00000/00000/00000/00000/00000/00000/00000"));
    private static void droneText(List<PartyParade.Box>b,String text,double y,double pixel,long ms,int tint){
        double q=progress(ms,END_TEXT,END_TEXT+4500),fade=1-progress(ms,GIANTS-1500,GIANTS+1500);
        for(int i=0;i<text.length();i++){String[] rows=FONT.getOrDefault(text.charAt(i),FONT.get(' ')).split("/");
            for(int r=0;r<7;r++)for(int c=0;c<5;c++)if(rows[r].charAt(c)=='1'){
                int id=i*35+r*5+c;if(rand(id+32)>q||rand(id+81)>fade)continue;
                double x=(text.length()*6-1)*pixel/2-(i*6+c)*pixel;
                dot(b,x+(1-q)*(rand(id+18)-.5)*12,y-r*pixel,-11+(1-q)*rand(id+41)*8,.20,tint);}
        }
    }
    private static void mickeyFireworks(List<PartyParade.Box>b,long ms){
        for(int n=0;n<4;n++){long age=ms-(END_TEXT+2200+n*3900);if(age<0||age>3800)continue;
            double phase=progress(age,400,1350),fade=1-progress(age,2600,3800),x=(n%2==0?-1:1)*(17+n%2*4),y=26+4*(n%2),z=-5;
            int col=new int[]{GOLD,CYAN,0xffff8dbb,WHITE}[n];
            if(age<470){beam(b,x,0,z,x,y*progress(age,0,470),z,.11,GOLD);continue;}
            for(int ring=0;ring<3;ring++)for(int j=0;j<32;j++){
                if(rand(j+n*41+ring*11)>fade)continue;
                double a=j*Math.PI/16,rad=(ring==0?3.8:2.2)*phase;
                double xx=x+(ring==0?0:(ring==1?-3.3:3.3)*phase),yy=y+(ring==0?0:3.4*phase);
                dot(b,xx+Math.cos(a)*rad,yy+Math.sin(a)*rad,z,.15,col);}
        }
    }
    private static void scene(List<PartyParade.Box>b,long ms){
        if(ms<0||ms>=DURATION_MS)return;
        if(in(ms,DRONES,GAUNTLET+4000))droneHead(b,ms);
        if(in(ms,DRONES-2500,TONGUE+1500)){
            double a=Math.sin(ms*.007),x=-.76+.22*a,y=1.75+.12*Math.cos(ms*.008);
            beam(b,x,y,5.88,x-.40*a,y+.84,6.05,.10,WHITE);
            dot(b,x-.40*a,y+.86,6.05,.27,GOLD);
            for(int i=0;i<8;i++){double theta=i*Math.PI/4+ms*.004;dot(b,x-.40*a+Math.cos(theta)*.45,y+.86+Math.sin(theta)*.45,6.05,.085,CYAN);}
        }
        if(in(ms,TONGUE,SNAP)){
            double q=progress(ms,TONGUE+1500,GAUNTLET-800);
            thanos(b,6*(1-q),20*(1-q),-4+q*4,2.3,ms);
        }
        if(in(ms,VILLAINS,SNAP)){
            button(b,ms);double vq=progress(ms,VILLAINS+6000,VILLAINS+12000);
            if(vq>0){double thrown=bubbleThrown(ms),rad=violetRadius(ms)*(1-progress(ms,REWIND+1500,REWIND+14500));
                if(rad>.15)sphere(b,-7*thrown,2.1+thrown*18,0,rad,0xffa36bef,ms*.001);}
            violet(b,-4.4,0,2.1,1.1,ms);
            if(in(ms,VENT,PRESS+5000)){
                double rise=progress(ms,VENT+500,VENT+3000),walk=progress(ms,VENT+3000,PRESS-1000);
                vermin(b,mix(4.4,1.10,walk),-1.5*(1-rise),mix(1.5,.70,walk),.83,RED);
            }
        }
        if(in(ms,VENT+3500,SNAP+300))castle(b,ms);
        rain(b,ms);
        if(in(ms,RIFT,VISITORS+4000)){
            double q=progress(ms,RIFT,RIFT+2000)*(1-progress(ms,VISITORS,VISITORS+4000));
            if(q>.01)rift(b,0,27,-8,3.8*q,ms);
            // Individual rocket silhouettes with seven independent descent and door phases.
            for(int i=0;i<7;i++)if(ms>=RIFT+1300+i*600)rocket(b,i,ms);
            // White armored Visitor leads the landing, with bright blue visor.
            double landing=progress(ms,RIFT+650,ROCKETS+2500),vy=26*(1-landing);
            humanoid(b,0,vy,-8+landing*14,1.45,0xffc4cbd3,0xff585c6a,0xffe2e6e7,0xff707987,.35,0);
            box(b,0,vy+2.35,-8+landing*14+.34,.65,.30,.08,INK);box(b,0,vy+2.38,-8+landing*14+.39,.50,.12,.045,BLUE);
            if(vy>.1)for(int i=0;i<4;i++)dot(b,0,vy-.35-i*.35,-8+landing*14,.32,CYAN);
        }
        if(in(ms,ROCKETS+1000,SNAP)){
            for(int i:new int[]{0,1,4,5}){
                var r=StoryParadeFinaleTiming.rocket(ms,i);double x=r.x(),z=r.z()+2.1+r.exit()*4;
                if(r.exit()<.005)continue;
                if(i==1)alice(b,mix(x,-5,progress(ms,GROW,GROW+2500)),r.y(),mix(z,2.6,progress(ms,GROW,GROW+2500)),aliceScale(ms),ms);
                else otherVisitor(b,i,x,r.y(),z,ms);
            }
        }
        if(in(ms,ROCKETS+1000,SNAP)){
            var future=StoryParadeFinaleTiming.rocket(ms,2);
            if(future.exit()>.005){double x=future.x(),y=future.y(),z=future.z()+2.1+future.exit()*4;
                // Metallic future-Mickey jetpack and two luminous side panels
                // stay behind the original skin rather than hiding his face.
                box(b,x,y+1.55,z-.42,.82,.92,.35,GRAY);
                for(int j:new int[]{-1,1}){box(b,x+j*.53,y+1.52,z-.44,.21,.77,.32,CYAN);dot(b,x+j*.53,y+1.04,z-.44,.14,BLUE);}
            }
        }
        if(in(ms,REWIND,SNAP))timeEye(b,ms);
        if(in(ms,SNAP,END_TEXT))pixieDust(b,ms);
        if(in(ms,END_TEXT,GIANTS+1500)){
            droneText(b,"THE END",30,1.0,ms,GOLD);droneText(b,"THANK YOU FOR",22,.65,ms,WHITE);droneText(b,"WATCHING LOL",16,.68,ms,CYAN);mickeyFireworks(b,ms);
        }
        if(in(ms,GIANT_RIFT,DURATION_MS)){double q=progress(ms,GIANT_RIFT,GIANT_RIFT+2200);rift(b,0,13+giantExit(ms)*10,3,4.0*q,ms);}
        // All virtual scenery loses its color as magic fades; a new rift starts
        // restoring a little color and Strange's rewind returns it fully.
        double gray=storm(ms)*(1-.25*progress(ms,RIFT,RIFT+3000));
        if(gray>0)for(int i=0;i<b.size();i++){var a=b.get(i);int c=a.color(),l=(int)(((c>>16)&255)*.2126+((c>>8)&255)*.7152+(c&255)*.0722);int color=lerp(c,0xff000000|(l<<16)|(l<<8)|l,gray);b.set(i,new PartyParade.Box(a.x1(),a.y1(),a.z1(),a.x2(),a.y2(),a.z2(),color));}
    }
    /** Local noninteractive gray veil complements world-space rain and the
     * desaturated virtual set. It does not change server weather or camera. */
    static void hud(GuiGraphicsExtractor g,long ms){
        double q=storm(ms);if(q<=.001)return;
        int w=g.guiWidth(),h=g.guiHeight(),alpha=(int)(q*98);
        g.fill(0,0,w,h,(alpha<<24)|0x868991);
        for(int i=0;i<34*q;i++){
            int x=(int)(rand(i+913)*w),y=(int)(Math.floorMod(ms*7+i*313L,Math.max(1,h*20L))/20);
            g.fill(x,y,Math.min(w,x+1),Math.min(h,y+Math.max(2,h/45)),((int)(q*58)<<24)|0xc4d2df);
        }
    }
    static void render(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose center,long ms){
        if(center==null||ms<0||ms>=DURATION_MS)return;
        List<PartyParade.Box> b=new ArrayList<>();scene(b,ms);PartyParade.draw(ctx,stack,center,b);
    }
    private static void nativeRole(LevelRenderState state,ParadeTimeline.Pose center,String key,String role,double x,double y,double z,float scale,float pitch,float wave){
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        try{
            String name="wardrobe_parade_"+role;
            var texture=Identifier.fromNamespaceAndPath("partygames","textures/entity/parade/"+role+".png");
            PartyNpcPet actor=(PartyNpcPet)ACTORS.computeIfAbsent(key,id->new PartyNpcPet(mc.level,name,texture));
            actor.setId(-456000-Math.floorMod(key.hashCode(),12000));
            if(!actor.hasResolvedRideSkin())return;
            submit(state,center,actor,x,y,z,scale,pitch,wave);
        }catch(RuntimeException ignored){}
    }
    private static void submit(LevelRenderState state,ParadeTimeline.Pose center,PartySkinPlayer actor,double x,double y,double z,float scale,float pitch,float wave){
        var mc=Minecraft.getInstance();var p=center.local(x,y,z);if(!PartyParade.near(p))return;
        float yaw=center.yaw()+180;
        actor.setPos(p.x(),p.y(),p.z());actor.setYRot(yaw);actor.yBodyRot=yaw;actor.setYHeadRot(yaw);actor.setXRot(pitch);actor.attackAnim=wave;
        var extracted=mc.getEntityRenderDispatcher().extractEntity(actor,1f);
        if(extracted instanceof AvatarRenderState av){av.x=p.x();av.y=p.y();av.z=p.z();av.nameTag=null;av.lightCoords=15728880;av.scale=scale;av.bodyRot=yaw;av.yRot=0;av.xRot=pitch;av.walkAnimationSpeed=Math.abs(wave)*.55f;av.walkAnimationPos=wave*8;state.entityRenderStates.add(av);}
    }
    private static void giant(LevelRenderState state,ParadeTimeline.Pose center,String name,double x,double y,double z,float pitch,float wave){
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        // The established public-name skin cache resolves the exact account.
        // An unresolved name is not replaced with some other user's skin.
        var portrait=PartyLobbySkins.portrait(name);if(!portrait.ready()||portrait.uuid()==null)return;
        PlayerSkin skin=portrait.skin();
        PartySkinPlayer actor=ACTORS.computeIfAbsent("giant_"+name,key->new PartySkinPlayer(mc.level,new GameProfile(portrait.uuid(),portrait.name())){@Override public PlayerSkin getSkin(){return skin;}});
        actor.setId(-470000-Math.floorMod(name.hashCode(),10000));submit(state,center,actor,x,y,z,5.1f,pitch,wave);
    }
    static void extract(LevelRenderState state,ParadeTimeline.Pose center,long ms){
        var mc=Minecraft.getInstance();if(mc.level!=level||ms<lastTime-1000){ACTORS.clear();level=mc.level;}lastTime=ms;
        if(center==null||ms<0||ms>=DURATION_MS||mc.level==null){ACTORS.clear();return;}
        // Prewarm the three real named profiles while the earlier act is playing.
        if(ms<8000)for(String name:GIANT_NAMES)PartyLobbySkins.portrait(name);
        if(ms<SNAP){
            float wave=(float)(.5+.45*Math.sin(ms*.008));
            nativeRole(state,center,"mickey","mickey",0,0,5.6,1.3f,in(ms,VILLAINS,VENT)?-12:0,wave);
        }
        if(in(ms,VILLAINS,SNAP))for(int i=0;i<VILLAINS_ROLES.length;i++){
            double a=i*Math.PI/3+Math.PI/6,q=progress(ms,VILLAINS+i*350,VILLAINS+3500+i*300);
            nativeRole(state,center,"villain_"+i,VILLAINS_ROLES[i],Math.cos(a)*mix(15,6.5,q),0,Math.sin(a)*mix(15,6.5,q),1.55f,0,(float)(.45+.42*Math.sin(ms*.006+i)));
        }
        if(in(ms,ROCKETS+1000,SNAP))for(int i:new int[]{2,3,6}){
            var r=StoryParadeFinaleTiming.rocket(ms,i);if(r.exit()<.005)continue;
            String role=i==2?"mickey":i==3?"walt":"doctor_strange";
            double x=r.x(),z=r.z()+2.1+r.exit()*4;if(i==6){double q=progress(ms,REWIND-1400,REWIND+1000);x=mix(x,4.2,q);z=mix(z,3.1,q);}
            nativeRole(state,center,"rocket_"+i,role,x,r.y(),z,1.5f,0,(float)(.5+.45*Math.sin(ms*.009+i)));
        }
        if(in(ms,GIANTS,DURATION_MS)){
            double bow=giantBow(ms),thrown=giantThrow(ms),exit=giantExit(ms),enter=progress(ms,GIANTS,GIANTS+1600);
            giant(state,center,GIANT_NAMES[0],0,exit*32-bow*.44,5+8*(1-enter),(float)(bow*39-12*exit),(float)(.45+.45*Math.sin(ms*.008)));
            for(int i=1;i<3;i++){double sign=i==1?-1:1;double pickup=progress(ms,GIANTS+7200,GIANT_THROW),y=pickup*3+thrown*22+Math.sin(thrown*Math.PI)*8-bow*.44;
                if(thrown<1)giant(state,center,GIANT_NAMES[i],sign*(mix(7,2.8,pickup)+thrown*19),y,5+8*(1-enter)+thrown*7,(float)(bow*39-thrown*55),.8f);}
        }
    }
}
