package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import java.util.*;

final class StoryParadeMiddleB {
    private StoryParadeMiddleB(){}
    private static final int RED=0xffd43238, ORANGE=0xffff9a32, GOLD=0xffffdc68, CREAM=0xfff7e6bd,
        BROWN=0xffa66836, DARK=0xff49314e, BLACK=0xff272939, WHITE=0xfff8f7ef,
        BLUE=0xff286bd5, CYAN=0xff58efff, GREEN=0xff6dc53b, PINK=0xfff59bb9,
        PURPLE=0xff9753c2, SILVER=0xffadc0cc, NAVY=0xff1c3266;
    private static final int[] COLORS={RED,GOLD,GREEN,CYAN,BLUE,PURPLE,PINK};
    private static final int[] DOORS={0xffe18eb9,0xff4ac2d3,0xffe9ca54,0xffb38ce2};

    static void render(LevelRenderContext ctx,PoseStack stack,int scene,ParadeTimeline.Pose p,long ageMs){
        if(scene<18||scene>26||p==null)return;
        List<PartyParade.Box> b=geometry(scene,Math.max(0,ageMs));
        PartyParade.draw(ctx,stack,p,b);
    }
    static List<PartyParade.Box> geometry(int scene,long ms){
        var b=new ArrayList<PartyParade.Box>();
        double t=ms/1000.0;
        switch(scene){
            case 18->incredible(b,t);
            case 19->pasture(b,t);
            case 20->doors(b,t);
            case 21->fantastic(b,t);
            case 22->cleanup(b,t);
            case 23->ginger(b,t);
            case 24->circus(b,t);
            case 25->hat(b,t);
            case 26->dragon(b,t);
            default->{}
        }
        return b;
    }
    private static void box(List<PartyParade.Box>b,double x,double y,double z,double X,double Y,double Z,int c){
        PartyParade.add(b,x,y,z,X,Y,Z,c);
    }
    private static void cube(List<PartyParade.Box>b,double x,double y,double z,double r,int c){
        box(b,x-r,y-r,z-r,x+r,y+r,z+r,c);
    }
    private static double wave(double t){return Math.sin(t*Math.PI*2);}
    private static double cycle(double t,double period){return t/period-Math.floor(t/period);}
    private static double mix(double a,double b,double u){return a+(b-a)*u;}
    private static double smooth(double u){u=Math.max(0,Math.min(1,u));return u*u*(3-2*u);}
    private static int withAlpha(int c){return c;}
    private static void disk(List<PartyParade.Box>b,double x,double y,double z,double radius,double thick,int c){
        // Vertical pixel-stepped disc, front towards the audience (+Z).
        for(int i=-5;i<=5;i++){double v=i/5.5,dy=radius/5.5;double half=radius*Math.sqrt(Math.max(0,1-v*v));
            box(b,x-half,y+i*dy-dy/2,z-thick/2,x+half,y+i*dy+dy/2,z+thick/2,c);}
    }
    private static void base(List<PartyParade.Box>b,double w,double length,int a,int c,int edge){
        box(b,-w,.10,-length,w,.42,length,DARK);
        box(b,-w-.12,.42,-length-.12,w+.12,.70,length+.12,a);
        box(b,-w,.70,-length,w,1.04,length,c);
        for(int i=0;i<10;i++){double z=mix(-length+.2,length-.2,i/9.0);
            for(int s:new int[]{-1,1})box(b,s*(w-.04)-.1,.50,z-.12,s*(w-.04)+.1,.66,z+.12,edge);}
        for(int i=0;i<7;i++){double x=mix(-w+.2,w-.2,i/6.0);
            for(int s:new int[]{-1,1})box(b,x-.11,.50,s*length-.08,x+.11,.66,s*length+.08,edge);}
    }
    private static void line(List<PartyParade.Box>b,double x,double y,double z,double X,double Y,double Z,double r,int c,int n){
        for(int i=0;i<=n;i++){double u=i/(double)n;cube(b,mix(x,X,u),mix(y,Y,u),mix(z,Z,u),r,c);}
    }
    private static void stairs(List<PartyParade.Box>b,double x,double z,int c){
        for(int i=0;i<4;i++)box(b,x-.75,.75+i*.18,z+i*.32,x+.75,.93+i*.18,z+1.28,c);
    }
    private static double jackY(double t){double c=cycle(t,20);return 1.12+(c>.55&&c<.78?1.5*Math.sin((c-.55)/.23*Math.PI):.08*wave(t*.7));}
    private static void incredible(List<PartyParade.Box>b,double t){
        base(b,2.5,4.25,RED,ORANGE,GOLD);
        disk(b,0,2.05,-3.8,1.55,.18,BLACK);disk(b,0,2.05,-3.68,.94,.10,GOLD);
        box(b,-.18,1.55,-3.59,.18,2.28,-3.50,BLACK);cube(b,0,2.53,-3.55,.23,BLACK);
        for(int i=0;i<5;i++){double x=-2+i;box(b,x-.2,1.04,-3.2,x+.2,1.45,-2.95,ORANGE);}
        double c=cycle(t,20),yy=jackY(t);
        // Cookie moves close to giant actor's face, bite gradually reduces cookie.
        if(c<.31){
            double r=.95*(1-.45*smooth((c-.12)/.19)),z=mix(.8,.4,smooth(c/.2));
            disk(b,.15,yy+2.68,z,r,.27,BROWN);
            for(int i=0;i<8;i++){double a=i*2.4;cube(b,.15+r*.64*Math.sin(a),yy+2.68+r*.64*Math.cos(a),z+.16,.10,DARK);}
            if(c>.16)for(int i=0;i<6;i++){double a=i*1.7;cube(b,.15+.5*Math.cos(a),yy+2.55-(cycle(t+i*.11,1.0))*1.3,.85+.23*Math.sin(a),.06,BROWN);}
        }
        // Fire transformation and the laser duel: purely decorative staged rays.
        if(c>.32&&c<.55)for(int i=0;i<22;i++){
            double a=i*2.4, r=1.05+.32*wave(t+i*.14);
            double y=yy+.35+2.8*cycle(t*.73+i*.17,1);
            cube(b,r*Math.cos(a),y,r*Math.sin(a),.10+(i%3)*.035,i%2==0?ORANGE:GOLD);
        }
        if(c>.79){
            double x=1.9,z=2.65;
            double facing=wave(t*.45)*.28;
            for(int i=-1;i<=1;i+=2)line(b,i*.19,yy+3.32,.58,x*.46+i*.11,2.95,z*.52,.075,RED,18);
            line(b,x,2.72,z-.25,x*.46,2.95,z*.52+facing,.10,0xffff4461,18);
            for(int i=0;i<13;i++)cube(b,x*.46+.42*wave(t*2+i*.13),2.95+.42*wave(t*2+i*.27),z*.52+.42*wave(t*2+i*.41),.07,GOLD);
        }
        for(int i=0;i<24;i++)cube(b,(i%2==0?-1:1)*2.25,1.2+.12*wave(t+i*.1),-3.65+(i/2)*.63,.07,COLORS[(i+(int)(t*4))%7]);
    }
    private static double sheepX(int i,double t){return -1.73+i*.82+.27*wave(t*.36+i*.17);}
    private static double sheepZ(int i,double t){return -.7+1.1*wave(t*.16+i*.24);}
    private static void sheep(List<PartyParade.Box>b,double x,double z,double t){
        double y=1.12+.07*wave(t);
        box(b,x-.32,y+.20,z-.40,x+.32,y+.65,z+.34,CREAM);
        box(b,x-.25,y+.27,z+.28,x+.25,y+.62,z+.59,WHITE);
        box(b,x-.18,y+.37,z+.53,x+.18,y+.54,z+.68,BLACK);
        for(int s:new int[]{-1,1}){
            box(b,x+s*.17-.055,y,z-.27,x+s*.17+.055,y+.27,z-.12,BROWN);
            box(b,x+s*.17-.055,y,z+.15,x+s*.17+.055,y+.27,z+.29,BROWN);
            cube(b,x+s*.12,y+.55,z+.65,.045,BLACK);
            cube(b,x+s*.27,y+.52,z+.40,.09,CREAM);
        }
        for(int i=0;i<8;i++)cube(b,x+(i%2==0?-.27:.27),y+.57,z-.3+(i/2)*.17,.14,WHITE);
    }
    private static void pasture(List<PartyParade.Box>b,double t){
        base(b,2.45,4.3,CREAM,GREEN,GOLD);
        for(int s:new int[]{-1,1}){
            for(int i=0;i<8;i++){
                double z=-4+i*1.08;box(b,s*2.25-.07,1.04,z-.07,s*2.25+.07,1.75,z+.07,WHITE);
                if(i<7)for(double h:new double[]{1.23,1.54})box(b,s*2.25-.035,h,z,s*2.25+.035,h+.08,z+1.08,CREAM);}
        }
        for(int i=0;i<5;i++)sheep(b,sheepX(i,t),sheepZ(i,t),t*2+i*.2);
        for(int i=0;i<12;i++){double x=-1.9+(i%4)*1.2,z=-3.5+(i/4)*.55;cube(b,x,1.13,z,.13,GOLD);}
        // Tall shepherd crook, flower beds and pastel bow at the rear.
        line(b,-1.65,1.08,-2.55,-1.65,3.03,-2.55,.08,PINK,15);
        for(int k=0;k<=12;k++){double a=k*Math.PI/12;cube(b,-1.35+.30*Math.cos(a),3.03+.30*Math.sin(a),-2.55,.08,PINK);}
        for(int i=0;i<10;i++){double z=2.25+(i%5)*.38,x=i<5?-1.85:1.85;cube(b,x,1.25,z,.10,PINK);cube(b,x,1.16,z,.08,GOLD);}
    }
    private static double doorOpen(int i,double t){double a=cycle(t+i*1.75,8);return smooth(Math.min(a/.17,(.70-a)/.16));}
    private static double doorX(int i){return i%2==0?-1.25:1.25;}
    private static double doorZ(int i){return i<2?-2.55:1.65;}
    private static void doors(List<PartyParade.Box>b,double t){
        base(b,2.7,4.3,NAVY,SILVER,CYAN);
        for(int s:new int[]{-1,1}){
            box(b,s*2.25-.18,1.04,-3.9,s*2.25+.18,4.05,3.9,NAVY);
            box(b,s*2.25-.40,3.85,-4.05,s*2.25+.40,4.20,4.05,GOLD);}
        for(int i=0;i<4;i++){
            double x=doorX(i),z=doorZ(i),u=doorOpen(i,t);
            box(b,x-.86,1.04,z-.12,x+.86,3.53,z+.15,DARK);
            box(b,x-.94,1.04,z-.19,x-.80,3.68,z+.20,GOLD);
            box(b,x+.80,1.04,z-.19,x+.94,3.68,z+.20,GOLD);
            box(b,x-.94,3.50,z-.19,x+.94,3.68,z+.20,GOLD);
            double shift=(i%2==0?-1:1)*1.30*u;
            box(b,x-.76+shift,1.06,z+.17,x+.76+shift,3.44,z+.29,DOORS[i]);
            box(b,x-.57+shift,1.28,z+.29,x+.57+shift,2.05,z+.34,CREAM);
            cube(b,x+.56+shift,2.22,z+.35,.075,GOLD);
        }
        for(int i=0;i<5;i++){double x=-1.9+i*.95;box(b,x-.28,1.04,3.02,x+.28,1.42,3.55,DARK);box(b,x-.25,1.39,3.04,x+.25,1.46,3.52,PURPLE);}
        for(int i=0;i<16;i++){double x=-2.2+(i%8)*.63,z=i<8?-3.9:3.9;cube(b,x,3.94,z,.12,i%2==0?CYAN:GOLD);}
    }
    private static void fantastic(List<PartyParade.Box>b,double t){
        base(b,2.6,4.3,BLUE,NAVY,CYAN);
        disk(b,0,2.4,-3.7,1.65,.19,WHITE);disk(b,0,2.4,-3.83,1.89,.16,BLUE);
        line(b,-.55,2.56,-3.56,.43,3.42,-3.56,.12,BLUE,12);
        box(b,-.66,2.45,-3.56,.70,2.66,-3.42,BLUE);box(b,.28,1.58,-3.56,.52,3.35,-3.42,BLUE);
        for(int i=0;i<4;i++){double x=i%2==0?-1.28:1.28,z=i<2?-1.9:1.9;
            box(b,x-.85,1.04,z-.87,x+.85,1.23,z+.87,SILVER);
            for(int k=0;k<16;k++){double a=k*Math.PI/8,r=.86;cube(b,x+r*Math.cos(a),1.25,z+r*Math.sin(a),.08,COLORS[(i+k+(int)t)%7]);}}
        // Flexible stretching arm prop, energy shield, floating torch flames and rock impact.
        double ext=.45+.85*(.5+.5*wave(t*.35));
        line(b,-1.3,2.0,-1.8,-1.3-ext,2.0+.40*wave(t*.35),-.7,.15,BLUE,15);
        for(int i=0;i<12;i++){double a=i*Math.PI/6;cube(b,1.28+.85*Math.cos(a),2.4+.85*Math.sin(a),-1.15,.075,CYAN);}
        for(int i=0;i<16;i++){double a=i*2.39,r=.45+.1*wave(t+i);cube(b,-1.28+r*Math.cos(a),1.52+cycle(t+i*.09,1.2)*2.0,1.9+r*Math.sin(a),.10,i%2==0?GOLD:ORANGE);}
        for(int i=0;i<8;i++){double a=i*Math.PI/4;cube(b,1.28+Math.cos(a)*.8,1.38+.12*wave(t*2+i),1.9+Math.sin(a)*.8,.16,BROWN);}
    }
    private static double chaseX(double t){return 1.3*wave(t*.22);}
    private static double chaseZ(double t){return .9+1.7*wave(t*.22-.25);}
    private static void cleanup(List<PartyParade.Box>b,double t){
        base(b,2.4,4.1,GOLD,SILVER,BLACK);
        for(int s:new int[]{-1,1})for(int i=0;i<7;i++){double z=-3.9+i*1.24;box(b,s*2.27-.12,1.05,z-.25,s*2.27+.12,1.25,z+.25,i%2==0?BLACK:GOLD);}
        // Rounded warning beacons, caution gates, decontamination hose.
        for(int s:new int[]{-1,1}){
            box(b,s*1.85-.25,1.04,-3.8,s*1.85+.25,2.34,-3.3,BLACK);
            cube(b,s*1.85,2.50,-3.55,.27,cycle(t,1)<.5?RED:ORANGE);
            line(b,s*1.85,1.7,-3.2,s*.8,1.2,-1.8,.08,DARK,9);}
        for(int i=0;i<8;i++)box(b,-1.92+i*.48,1.06,3.52,-1.68+i*.48,1.17,3.98,i%2==0?BLACK:GOLD);
        double x=chaseX(t),z=chaseZ(t);
        // Roz carries a recognisable white striped sock, in front and slightly to the side.
        box(b,x+.37,2.11,z+.15,x+.57,2.62,z+.31,WHITE);
        box(b,x+.37,2.11,z+.14,x+.75,2.30,z+.31,WHITE);
        box(b,x+.37,2.43,z+.14,x+.57,2.48,z+.32,RED);
    }
    private static void ginger(List<PartyParade.Box>b,double t){
        base(b,2.65,4.3,BROWN,CREAM,PINK);
        // Gingerbread cottage with icing clad gables and windows.
        box(b,-1.85,1.05,-3.85,1.85,3.4,-1.4,BROWN);
        for(int i=0;i<8;i++){double r=1.98-i*.23;
            box(b,-r,3.4+i*.19,-4, r,3.58+i*.19,-1.23,i%2==0?CREAM:BROWN);}
        box(b,-.52,1.05,-1.39,.52,2.66,-1.21,DARK);
        for(int s:new int[]{-1,1}){
            box(b,s*1.13-.42,1.75,-1.39,s*1.13+.42,2.60,-1.27,WHITE);
            box(b,s*1.13-.29,1.87,-1.25,s*1.13+.29,2.48,-1.20,CYAN);
            for(int i=0;i<9;i++)cube(b,s*2.27,1.13+i*.17,3.60,.13,i%2==0?RED:WHITE);
            disk(b,s*2.27,2.86,3.6,.44,.19,RED);
            disk(b,s*2.27,2.86,3.72,.23,.08,WHITE);
        }
        for(int i=0;i<16;i++){double a=i*2.4;cube(b,2.2*Math.cos(a),1.20,2.3+1.35*Math.sin(a),.10,COLORS[i%7]);}
    }
    private static double elephantY(double t){return 1.18+.45*(.5+.5*wave(t*.23));}
    private static void circus(List<PartyParade.Box>b,double t){
        base(b,2.6,4.15,RED,BLUE,GOLD);
        for(int i=0;i<5;i++){double r=2.43-i*.10;
            box(b,-r,1.04+i*.08,-r,r,1.11+i*.08,r,i%2==0?GOLD:RED);}
        double y=elephantY(t),z=.0;
        // Bespoke chunky Dumbo with ears, legs, raised trunk and tiny hat.
        box(b,-.7,y+.43,z-1.28,.7,y+1.65,z+.78,SILVER);
        box(b,-.61,y+1.03,z+.70,.61,y+2.1,z+1.59,SILVER);
        for(int s:new int[]{-1,1}){
            double flap=.14*wave(t*.8+s*.1);
            box(b,s*.65-.22,y+.83+flap,z+.54,s*.65+.22,y+2.19+flap,z+1.25,SILVER);
            box(b,Math.min(s*.78,s*1.42),y+1.00+flap,z+.67,Math.max(s*.78,s*1.42),y+1.98+flap,z+1.28,PINK);
            for(double leg:new double[]{-.92,.38})box(b,s*.40-.23,y,leg-.22,s*.40+.23,y+.65,leg+.22,SILVER);
            cube(b,s*.31,y+1.72,z+1.60,.09,BLACK);
        }
        for(int i=0;i<7;i++){double a=i/6.;cube(b,0,y+1.22-.35*Math.sin(a*Math.PI)+.94*a*a,z+1.55+.95*a,.16,SILVER);}
        box(b,-.43,y+2.08,1.0,.43,y+2.19,1.54,RED);box(b,-.26,y+2.19,1.08,.26,y+2.68,1.47,GOLD);
        for(int i=0;i<12;i++){double a=i*Math.PI/6;cube(b,2.22*Math.cos(a),1.42,2.22*Math.sin(a),.13,COLORS[(i+(int)(t*4))%7]);}
    }
    private static double hatU(double t){return smooth(.5+.5*wave(t*.20));}
    private static void hat(List<PartyParade.Box>b,double t){
        base(b,2.4,4.2,PURPLE,BROWN,GOLD);
        // Aladdin market vs WALL-E salvage stack, with hat visibly travelling between actors.
        for(int i=0;i<6;i++){
            double x=-2.15+(i%3)*.60,z=-3.65+(i/3)*.66;
            box(b,x,1.04,z,x+.48,1.52+(i%2)*.4,z+.52,i%2==0?GOLD:ORANGE);
            box(b,x+.05,1.18,z+.53,x+.43,1.25,z+.56,DARK);}
        box(b,-2.05,2.45,-3.85,.20,2.64,-1.6,PURPLE);
        for(int i=0;i<6;i++)box(b,-2.06+i*.38,2.28,-1.61,-1.89+i*.38,2.46,-1.38,i%2==0?GOLD:RED);
        for(int i=0;i<9;i++){
            double x=.9+(i%3)*.47,z=-3.7+(i/3)*.65;
            box(b,x,1.04,z,x+.43,1.45+(i%3)*.33,z+.47,i%2==0?SILVER:NAVY);}
        double u=hatU(t),x=mix(-1.25,1.25,u),y=2.26+.75*Math.sin(u*Math.PI),z=.7;
        box(b,x-.32,y,z-.29,x+.32,y+.10,z+.29,PURPLE);
        box(b,x-.23,y+.10,z-.20,x+.23,y+.45,z+.20,PURPLE);
        box(b,x-.24,y+.25,z-.21,x+.24,y+.34,z+.21,GOLD);
        cube(b,x,y+.43,z+.21,.09,RED);
    }
    private static void dragon(List<PartyParade.Box>b,double t){
        base(b,2.7,4.5,RED,DARK,GOLD);
        for(int s:new int[]{-1,1})for(int i=0;i<6;i++){
            double z=-4.2+i*1.6;box(b,s*2.4-.10,1.04,z-.10,s*2.4+.10,2.6,z+.10,RED);
            cube(b,s*2.4,2.7+.08*wave(t+i),z,.26,GOLD);}
        // Long sinuous red dragon, stepped body, head, horns, fire ribbon.
        double hx=0,hy=3.78+.22*wave(t*.45),hz=-1.35;
        for(int i=0;i<29;i++){
            double u=i/28.,x=.96*Math.sin(u*7.1+t*.65),y=1.34+2.35*u+.38*Math.sin(u*6.28+t*.8),z=-4.0+2.65*u;
            double r=.15+.27*u;cube(b,x,y,z,r,RED);cube(b,x,y+r,z,.13,GOLD);
            if(i==28){hx=x;hy=y;hz=z;}
        }
        box(b,hx-.49,hy-.32,hz-.35,hx+.49,hy+.38,hz+.46,RED);
        box(b,hx-.33,hy-.17,hz+.44,hx+.33,hy+.11,hz+.92,GOLD);
        box(b,hx-.28,hy-.34,hz+.48,hx+.28,hy-.15,hz+.83,DARK);
        for(int s:new int[]{-1,1}){
            cube(b,hx+s*.27,hy+.11,hz+.45,.12,WHITE);
            cube(b,hx+s*.26,hy+.12,hz+.57,.05,BLACK);
            line(b,hx+s*.36,hy+.26,hz,hx+s*.65,hy+.83,hz-.24,.09,GOLD,7);
            line(b,hx+s*.32,hy-.05,hz+.56,hx+s*.87,hy+.17,hz+.86,.045,GOLD,10);
        }
        if(cycle(t,6)<.6)for(int i=0;i<30;i++){
            double u=cycle(t*1.6+i*.037,1),a=i*2.4,r=.10+u*.42;
            cube(b,hx+r*Math.cos(a),hy-.24-u*.38+r*Math.sin(a),hz+.89+u*1.62,.07+(i%3)*.04,i%2==0?ORANGE:GOLD);}
        // Fallen petals and duellists' central platform.
        box(b,-1.65,1.05,.1,1.65,1.25,3.15,CREAM);
        for(int i=0;i<12;i++){double a=i*2.4;cube(b,2.10*Math.cos(a),1.09,2.25+1.26*Math.sin(a),.11,PINK);}
    }
    private static void actor(LevelRenderState state,ParadeTimeline.Pose p,int scene,String key,String role,double x,double y,double z,float yaw,float pitch,float swing,float scale){
        var at=p.local(x,y,z);
        String skin=switch(role){case "bo_peep","buzz","marcher_a","marcher_b"->role;default->"story_"+role;};
        PartyParade.renderActor(state,"story_"+scene+"_"+key,skin,at,p.yaw()+yaw,pitch,swing,"",scale);
    }
    static void extract(LevelRenderState state,int scene,ParadeTimeline.Pose p,long ageMs){
        if(p==null)return;
        double t=Math.max(0,ageMs)/1000.0;
        float walk=(float)(.3+.3*wave(t*2.2)),dance=(float)(.5+.48*wave(t*1.5));
        switch(scene){
            case 18->{
                double c=cycle(t,20);
                float yaw=c>.55&&c<.78?(float)(360*smooth((c-.55)/.23)):0;
                actor(state,p,scene,"jack","jack_jack",0,jackY(t),0,yaw, c<.31?14:0,dance,2.25f);
                actor(state,p,scene,"cyclops","cyclops",1.9,1.1,2.65,135,-4,c>.79?1:walk,1.05f);
            }
            case 19->{
                double a=t*1.65;actor(state,p,scene,"dash","dash",1.6*Math.cos(a),1.06,.35+1.5*Math.sin(a),(float)(-Math.toDegrees(a)),0,walk,.86f);
                actor(state,p,scene,"bo","bo_peep",-1.18,1.06,-2.48,(float)(35*wave(t*.33)),(float)(8*wave(t*.5)),dance,1);
                actor(state,p,scene,"buzz","buzz",.72,1.06,-2.18,-30,0,walk,1);
            }
            case 20->{
                for(int i=0;i<2;i++){double u=doorOpen(i,t);if(u>.38)actor(state,p,scene,"door"+i,i==0?"mike":"sulley",doorX(i),1.05,doorZ(i)+.43+.50*u,0,0,dance,i==0?.72f:1.35f);}
                int spot=(int)(t/1.7)%5;double u=cycle(t,1.7),rise=Math.sin(Math.PI*u);
                if(rise>.15)actor(state,p,scene,"randall","randall",-1.9+spot*.95,1.05+.50*rise,3.25,(float)(35*wave(t)),0,walk,.73f);
            }
            case 21->{
                actor(state,p,scene,"fantastic","mr_fantastic",-1.28,1.23,-1.9,(float)(20*wave(t*.35)),0,dance,1);
                actor(state,p,scene,"invisible","invisible_woman",1.28,1.23,-1.9,0,0,walk,1);
                actor(state,p,scene,"torch","human_torch",-1.28,1.38+.65*(.5+.5*wave(t*.35)),1.9,(float)(40*wave(t*.35)),0,dance,1);
                actor(state,p,scene,"thing","the_thing",1.28,1.23,1.9,0,0,dance,1.16f);
            }
            case 22->{
                actor(state,p,scene,"roz","roz",chaseX(t),1.06,chaseZ(t),(float)(-90*wave(t*.22)),0,.15f,1.08f);
                for(int i=0;i<3;i++){double u=t-.30-i*.23;
                    actor(state,p,scene,"cda"+i,"cda",chaseX(u)+.13*(i-1),1.05,chaseZ(u)-.32,(float)(-90*wave(u*.22)),0,walk,.93f);}
            }
            case 23->{
                for(int i=0;i<6;i++){double x=(i%3-1)*1.32,z=.55+(i/3)*1.65;actor(state,p,scene,"dancer"+i,i<3?"gingerbread":i%2==0?"marcher_a":"marcher_b",x+.17*wave(t+i*.3),1.07+.11*Math.abs(wave(t+i*.3)),z,(float)(30*wave(t*.5+i*.23)),0,dance,.88f);}
            }
            case 24->actor(state,p,scene,"piglet","piglet",0,elephantY(t)+1.60,-.12,0,0,dance,.65f);
            case 25->{
                double u=hatU(t);
                actor(state,p,scene,"abu","abu",-1.25,1.06+.16*wave(t*.6),.7,45,0,(float)(1-u),.79f);
                actor(state,p,scene,"walle","wall_e",1.25,1.06,.7,-45,0,(float)u,.92f);
            }
            case 26->{
                double x=.86+.25*wave(t*.6);
                actor(state,p,scene,"mulan","mulan",-x,1.25+.07*Math.abs(wave(t*1.4)),1.6,90,0,dance,1);
                actor(state,p,scene,"pocahontas","pocahontas",x,1.25+.07*Math.abs(wave(t*1.4+.3)),1.6,-90,0,1-dance,1);
            }
            default->{}
        }
    }
}
