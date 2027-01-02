package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.state.level.LevelRenderState;

/** Moving story-parade scenes 27–34. All geometry/actors are client-local and use the parade route. */
final class StoryParadeLate {
    private StoryParadeLate(){}
    private static final int BLACK=0xff171520,STEEL=0xff5d6475,SILVER=0xffc9d2d9,GOLD=0xffffcb48,
        WHITE=0xfff8f4ed,RED=0xffd92939,BLUE=0xff268bd7,CYAN=0xff71e8ff,GREEN=0xff61ae36,
        PURPLE=0xff6132aa,PINK=0xffe86cae,BROWN=0xff75452a,CREAM=0xffeacb9a,NAVY=0xff252751;
    private static final int[] COLORS={RED,GOLD,GREEN,CYAN,BLUE,PURPLE,PINK};
    record V(double x,double y,double z){}
    private static void cube(List<PartyParade.Box> b,double x,double y,double z,double w,double h,double d,int c){
        if(w>0&&h>0&&d>0)PartyParade.add(b,x-w/2,y,z-d/2,x+w/2,y+h,z+d/2,c);
    }
    private static void center(List<PartyParade.Box> b,V p,double w,double h,double d,int c){cube(b,p.x,p.y-h/2,p.z,w,h,d,c);}
    private static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    private static double phase(long t,long period){return Math.floorMod(t,period)/(double)period;}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static V mix(V a,V b,double u){return new V(mix(a.x,b.x,u),mix(a.y,b.y,u),mix(a.z,b.z,u));}
    private static double wave(long age){return Math.sin(Math.PI*2*phase(age,2600));}
    private static int tint(int c,double f){return 0xff000000|((int)Math.min(255,((c>>16)&255)*f)<<16)|((int)Math.min(255,((c>>8)&255)*f)<<8)|(int)Math.min(255,(c&255)*f);}
    private static void beam(List<PartyParade.Box> b,V a,V z,double thickness,int c){
        int n=Math.min(28,Math.max(1,(int)Math.ceil(Math.sqrt(Math.pow(z.x-a.x,2)+Math.pow(z.y-a.y,2)+Math.pow(z.z-a.z,2))/Math.max(.14,thickness*.6))));
        for(int i=0;i<=n;i++)center(b,mix(a,z,i/(double)n),thickness,thickness,thickness,c);
    }
    private static void oval(List<PartyParade.Box> b,double x,double y,double z,double rx,double ry,double thick,int c){
        for(int i=0;i<24;i++){double a=i*Math.PI/12;center(b,new V(x+rx*Math.cos(a),y+ry*Math.sin(a),z),thick,thick,thick,c);}
    }
    private static void disc(List<PartyParade.Box> b,double x,double y,double z,double rx,double ry,double d,int c){
        for(int i=-5;i<=5;i++){double q=i/5.5;cube(b,x,y+q*ry-ry/11,z,2*rx*Math.sqrt(1-q*q),2*ry/11+.015,d,c);}
    }
    private static void base(List<PartyParade.Box> b,double w,double d,int body,int trim,long age){
        for(int x:new int[]{-1,1})for(int z:new int[]{-1,1}){
            cube(b,x*(w/2-.35),.02,z*(d/2-.85),.62,.68,.72,BLACK);
            cube(b,x*(w/2-.02),.22,z*(d/2-.85),.12,.27,.31,STEEL);
        }
        cube(b,0,.32,0,w,.54,d,body);cube(b,0,.86,0,w+.12,.17,d+.12,trim);cube(b,0,1.03,0,w-.16,.16,d-.16,tint(body,1.22));
        for(int s:new int[]{-1,1})for(double z=-d/2+.45;z<d/2-.2;z+=.47)
            cube(b,s*(w/2+.035),.62,z,.10,.16,.15,tint(trim,.71+.29*Math.sin(age*.004+z*2+s)));
        for(int s:new int[]{-1,1})for(double x=-w/2+.35;x<w/2-.16;x+=.48)
            cube(b,x,.62,s*(d/2+.035),.16,.16,.10,trim);
    }
    private static void leaf(List<PartyParade.Box> b,double x,double y,double z,double h,int c){
        beam(b,new V(x,y,z),new V(x-.10,y+h,z+.08),.13,BROWN);
        for(int i=0;i<7;i++){double a=i*Math.PI*2/7;beam(b,new V(x-.10,y+h,z+.08),new V(x+Math.cos(a)*h*.42,y+h*.66,z+Math.sin(a)*h*.42),h*.13,c);}
    }
    private static void humanoid(List<PartyParade.Box> b,double x,double y,double z,double s,int skin,int top,int bottom,int hair,long age,boolean big){
        double a=wave(age)*.18*s;
        cube(b,x-.16*s,y,z,.29*s,.18*s,.41*s,bottom);cube(b,x+.16*s,y,z,.29*s,.18*s,.41*s,bottom);
        cube(b,x-.16*s,y+.16*s,z,.29*s,.57*s,.30*s,bottom);cube(b,x+.16*s,y+.16*s,z,.29*s,.57*s,.30*s,bottom);
        cube(b,x,y+.70*s,z,(big?.86:.64)*s,.63*s,.39*s,top);
        cube(b,x,y+.82*s,z+.21*s,.46*s,.14*s,.045*s,tint(top,.72));
        cube(b,x,y+1.31*s,z,.47*s,.48*s,.43*s,skin);cube(b,x,y+1.77*s,z,.49*s,.13*s,.46*s,hair);
        cube(b,x-.24*s,y+1.40*s,z-.10*s,.075*s,.36*s,.34*s,hair);cube(b,x+.24*s,y+1.40*s,z-.10*s,.075*s,.36*s,.34*s,hair);
        for(int side:new int[]{-1,1}){
            cube(b,x+side*.11*s,y+1.58*s,z+.222*s,.075*s,.055*s,.035*s,BLACK);
            beam(b,new V(x+side*.41*s,y+1.19*s,z),new V(x+side*.55*s,y+.78*s,z+side*a),.20*s,top);
            center(b,new V(x+side*.55*s,y+.72*s,z+side*a),.22*s,.22*s,.22*s,skin);
        }
        cube(b,x,y+1.42*s,z+.22*s,.19*s,.045*s,.035*s,tint(skin,.64));
    }
    private static void gorilla(List<PartyParade.Box> b,double x,double y,double z,double scale,long age){
        int fur=0xff413437,face=0xff78665d,shade=0xff272128;double pulse=wave(age);
        cube(b,x-.49*scale,y,z,.78*scale,.65*scale,.88*scale,fur);cube(b,x+.49*scale,y,z,.78*scale,.65*scale,.88*scale,fur);
        cube(b,x,y+.55*scale,z,1.80*scale,1.43*scale,1.12*scale,fur);
        cube(b,x,y+.95*scale,z+.57*scale,1.35*scale,.78*scale,.13*scale,face);
        for(int s:new int[]{-1,1}){
            cube(b,x+s*.35*scale,y+1.19*scale,z+.66*scale,.57*scale,.39*scale,.14*scale,tint(face,1.13));
            V shoulder=new V(x+s*.91*scale,y+1.65*scale,z);
            V elbow=new V(x+s*(1.16+.22*pulse*s)*scale,y+(.92+.19*pulse*s)*scale,z+.38*scale);
            V fist=new V(x+s*(.39+.20*(1+pulse*s))*scale,y+(1.21+.15*pulse*s)*scale,z+.82*scale);
            beam(b,shoulder,elbow,.64*scale,fur);beam(b,elbow,fist,.47*scale,fur);center(b,fist,.52*scale,.39*scale,.53*scale,face);
            cube(b,x+s*.54*scale,y+1.86*scale,z,.22*scale,.32*scale,.22*scale,fur);
        }
        cube(b,x,y+1.83*scale,z,1.08*scale,.86*scale,.92*scale,fur);
        cube(b,x,y+2.01*scale,z+.48*scale,.86*scale,.40*scale,.17*scale,face);
        cube(b,x,y+2.37*scale,z+.45*scale,.9*scale,.16*scale,.18*scale,shade);
        for(int s:new int[]{-1,1}){cube(b,x+s*.23*scale,y+2.24*scale,z+.57*scale,.16*scale,.12*scale,.046*scale,BLACK);cube(b,x+s*.23*scale,y+2.28*scale,z+.60*scale,.047*scale,.04*scale,.025*scale,WHITE);}
        cube(b,x,y+1.89*scale,z+.57*scale,.49*scale,.30*scale,.22*scale,face);
        cube(b,x,y+2.04*scale,z+.69*scale,.28*scale,.11*scale,.04*scale,shade);
        cube(b,x,y+1.92*scale,z+.69*scale,.41*scale,.055*scale,.04*scale,shade);
    }
    private static void jungle(List<PartyParade.Box> b,long age){
        base(b,5.7,7.3,0xff374a2b,0xffd6bc61,age);
        for(int s:new int[]{-1,1})for(int k=0;k<4;k++){
            double z=-2.8+k*1.65;leaf(b,s*2.48,1.18,z,.75+.22*(k%3),tint(GREEN,.68+k*.09));
            cube(b,s*2.3,1.18,z,.70,.26,.63,0xff4c5a43);
        }
        for(int s:new int[]{-1,1})cube(b,s*.9,1.19,-2.5,1.1,.30,1.3,0xff6a724c);
        gorilla(b,-1.1,1.32,-.8,1.42,age);
        humanoid(b,1.55,1.27,1.25,1.72,0xff70ac42,0xff70ac42,0xff672887,0xff222c21,age+900,true);
        // Hulk torn trousers, emerald fists, and a broken concrete pedestal.
        for(int i=0;i<6;i++)cube(b,1.03+i*.16,1.19,1.55+.15*Math.sin(i),.24,.12,.27,STEEL);
    }
    private static List<V> handPoints(){
        var pts=new ArrayList<V>();
        for(int y=0;y<3;y++)for(int x=0;x<4;x++)pts.add(new V((x-1.5)*.47,1.95+y*.45,.0));
        for(int f=0;f<4;f++)for(int j=0;j<(f==0||f==3?2:3);j++)pts.add(new V((f-1.5)*.47,3.30+j*.43,0));
        pts.add(new V(-1.01,2.04,0));pts.add(new V(-1.31,2.38,0));pts.add(new V(-1.54,2.72,0));
        pts.add(new V(-.24,1.48,0));pts.add(new V(.24,1.48,0));return pts;
    }
    private static V waved(V p,long age,double amp){
        double angle=wave(age)*amp,cy=1.45;double x=p.x,y=p.y-cy;
        return new V(x*Math.cos(angle)-y*Math.sin(angle),cy+x*Math.sin(angle)+y*Math.cos(angle),p.z);
    }
    private static void monkey(List<PartyParade.Box> b,V p,double scale,int c,long age,int index){
        double x=p.x,y=p.y,z=p.z,s=scale;cube(b,x,y-s*.31,z,s*.55,s*.52,s*.41,c);
        cube(b,x,y+s*.16,z,s*.59,s*.44,s*.42,c);
        cube(b,x,y+s*.20,z+s*.23,s*.39,s*.28,.10*s,CREAM);
        for(int side:new int[]{-1,1}){
            cube(b,x+side*.32*s,y+s*.23,z,.17*s,.20*s,.20*s,c);
            cube(b,x+side*.13*s,y+s*.34,z+.29*s,.06*s,.07*s,.05*s,BLACK);
            beam(b,new V(x+side*.25*s,y+.1*s,z),new V(x+side*.42*s,y+.20*s+.08*s*Math.sin(age*.009+index),z),.12*s,c);
            cube(b,x+side*.15*s,y-.39*s,z,.20*s,.14*s,.25*s,c);
        }
        cube(b,x,y+s*.22,z+.29*s,.16*s,.045*s,.04*s,BROWN);
        beam(b,new V(x,y-.15*s,z-.16*s),new V(x+.25*s,y-.35*s,z-.35*s),.10*s,c);
    }
    private static double handAmount(long age){
        double u=phase(age,12000);
        if(u<.18)return smooth(u/.18);
        if(u>.78)return 1-smooth((u-.78)/.22);
        return 1;
    }
    private static void monkeys(List<PartyParade.Box> b,long age){
        base(b,4.9,6.2,0xffa53b2a,GOLD,age);
        // Open toy barrel: rings/slats surround an empty interior; individual monkeys climb and form a waving hand.
        for(int k=0;k<24;k++){
            double a=k*Math.PI/12,x=1.55*Math.cos(a),z=1.63*Math.sin(a);
            cube(b,x,1.20,z,.34,1.15,.35,k%2==0?RED:0xffff6d43);
            cube(b,x,1.43,z,.54,.15,.53,GOLD);cube(b,x,2.19,z,.54,.16,.53,GOLD);
        }
        double f=handAmount(age);var pts=handPoints();
        for(int i=0;i<pts.size();i++){
            double a=i*2.399963, r=.30+.66*(i%5)/4;
            V start=new V(Math.cos(a)*r,1.55+.19*(i%4),Math.sin(a)*r);
            V end=waved(pts.get(i),age,.24);V p=mix(start,end,f);
            monkey(b,p,.38,i%3==0?0xffa94723:i%3==1?0xffbe5429:0xffd06c37,age,i);
        }
    }
    private static void nanotech(List<PartyParade.Box> b,long age){
        base(b,5.1,7.1,NAVY,CYAN,age);double f=handAmount(age);var pts=handPoints();
        // Modules originate from the sculpted robot transport, align into palm/fingers, then reform.
        for(int i=0;i<pts.size();i++){
            int row=i/6,col=i%6;V origin=new V((col-2.5)*.48,1.48+.42*row,-.65+.15*(row%2));
            V dst=waved(pts.get(i),age,.24);V p=mix(origin,new V(dst.x,dst.y,dst.z-.32),f);
            int c=i%5==0?CYAN:i%3==0?0xff282a4b:STEEL;
            center(b,p,.42,.40,.44,c);center(b,new V(p.x,p.y+.035,p.z+.238),.24,.10,.05,i%5==0?WHITE:0xff0d222d);
        }
        for(int s:new int[]{-1,1}){
            cube(b,s*1.95,1.19,-1.8,.50,.72,.70,0xff393d62);
            for(int q=0;q<4;q++)cube(b,s*1.95,1.28+q*.15,-1.39,.38,.065,.055,CYAN);
            cube(b,s*1.65,1.19,2.36,.48,.40,.70,STEEL);
        }
    }
    private static V carpet(long age){double a=phase(age,7800)*Math.PI*2;return new V(1.35*Math.cos(a),2.30+.30*Math.sin(a*2),1.38*Math.sin(a));}
    private static void lamp(List<PartyParade.Box> b,double x,double y,double z,double s){
        for(int i=0;i<5;i++)cube(b,x,y+i*.13*s,z,(1.2-.20*Math.abs(i-2))*s,.14*s,.68*s,GOLD);
        cube(b,x,y+.67*s,z,.50*s,.16*s,.49*s,GOLD);cube(b,x,y+.84*s,z,.15*s,.13*s,.15*s,GOLD);
        beam(b,new V(x+.45*s,y+.31*s,z),new V(x+1.12*s,y+.67*s,z),.17*s,GOLD);
        oval(b,x-.66*s,y+.42*s,z,.26*s,.27*s,.12*s,GOLD);
    }
    private static void genie(List<PartyParade.Box> b,long age){
        base(b,5.5,7.4,0xff2d2b79,GOLD,age);
        for(int i=0;i<16;i++){double a=i*Math.PI/8;cube(b,2.03*Math.cos(a),1.20,2.56*Math.sin(a),.35,.30,.32,i%2==0?GOLD:CYAN);}
        lamp(b,-1.35,1.17,-1.95,1.05);
        for(int i=0;i<14;i++){double s=i/13d,a=6.4*s+age*.0015;center(b,new V(-1.35+.37*Math.cos(a)*(1+s),1.93+s*2.05,-1.95+.35*Math.sin(a)),.26+s*.27,.24,.26+s*.27,tint(BLUE,.72+.29*s));}
        V c=carpet(age);double a=phase(age,7800)*Math.PI*2;
        // The rug rotates as a tile mosaic; corners, fringe and diamond pattern stay attached.
        for(int x=-5;x<=5;x++)for(int z=-3;z<=3;z++){
            double u=x*.25,v=z*.25;double xx=c.x+u*Math.cos(a)-v*Math.sin(a),zz=c.z+u*Math.sin(a)+v*Math.cos(a);
            int col=Math.abs(x)==5||Math.abs(z)==3?GOLD:(Math.abs(x)+Math.abs(z)<3?CYAN:PURPLE);
            cube(b,xx,c.y,zz,.29,.09,.29,col);
        }
        for(int x:new int[]{-1,1})for(int z:new int[]{-1,1}){
            double u=x*1.35,v=z*.80;cube(b,c.x+u*Math.cos(a)-v*Math.sin(a),c.y-.13,c.z+u*Math.sin(a)+v*Math.cos(a),.13,.20,.13,GOLD);
        }
    }
    private static void rabbit(List<PartyParade.Box> b,long age){
        double h=.09*Math.abs(wave(age));double x=0,y=h,z=0;
        cube(b,x-.25,y,z,.37,.18,.55,WHITE);cube(b,x+.25,y,z,.37,.18,.55,WHITE);
        cube(b,x,y+.17,z,.67,.64,.46,RED);cube(b,x,y+.57,z+.24,.51,.25,.065,CREAM);
        cube(b,x,y+.81,z,.67,.54,.56,WHITE);
        for(int s:new int[]{-1,1}){
            cube(b,x+s*.23,y+1.30,z,.19,.56,.22,WHITE);cube(b,x+s*.23,y+1.40,z+.13,.10,.36,.045,PINK);
            cube(b,x+s*.15,y+1.08,z+.29,.15,.14,.055,BLACK);cube(b,x+s*.15,y+1.10,z+.33,.06,.07,.035,WHITE);
            cube(b,x+s*.42,y+.35,z,.20,.36,.23,RED);cube(b,x+s*.42,y+.23,z,.23,.17,.25,WHITE);
        }
        cube(b,x,y+.91,z+.31,.21,.12,.12,PINK);
        // Pocket watch, hands and gold chain.
        disc(b,.43,y+.60,z+.28,.23,.23,.08,GOLD);disc(b,.43,y+.60,z+.33,.18,.18,.035,WHITE);
        beam(b,new V(.43,y+.60,z+.37),new V(.43,y+.74,z+.37),.035,BLACK);
        beam(b,new V(.43,y+.60,z+.37),new V(.53,y+.55,z+.37),.035,BLACK);
        beam(b,new V(.17,y+.53,z+.29),new V(.41,y+.83,z+.29),.055,GOLD);
    }
    private static double antPhase(long age){return phase(age,14000);}
    static double antScale(long age){
        double u=antPhase(age);
        if(u<.22)return mix(1,.18,smooth(u/.22));
        if(u<.42)return .18;
        if(u<.63)return mix(.18,2.5,smooth((u-.42)/.21));
        if(u<.84)return 2.5;
        return mix(2.5,1,smooth((u-.84)/.16));
    }
    private static void doom(List<PartyParade.Box> b,long age){
        base(b,5.6,7.5,0xff223934,0xff8bc878,age);
        double u=antPhase(age),opening=smooth((u-.18)/.07)*(1-smooth((u-.43)/.10));
        int armor=0xff818e94,hood=0xff2d593b,shadow=0xff293335;
        for(int s:new int[]{-1,1}){
            cube(b,s*.68,1.19,-.48,.95,1.45,1.25,armor);cube(b,s*.68,1.19,.07,1.08,.44,1.40,shadow);
            cube(b,s*1.4,3.02,-.62,.89,.94,.99,armor);
            beam(b,new V(s*1.50,3.28,-.4),new V(s*1.76,2.1,.3+.25*wave(age)),.60,armor);
            cube(b,s*1.76,1.79,.37+.25*wave(age),.62,.54,.60,shadow);
            cube(b,s*.89,2.48,-.95,.33,1.62,.96,hood);
        }
        cube(b,0,2.45,-.65,1.60,1.37,.90,armor);cube(b,0,2.85,-.15,1.22,.69,.10,BLACK);
        for(int s:new int[]{-1,1})cube(b,s*(.30+.55*opening),2.83,-.065,.57,.67,.16,hood);
        cube(b,0,3.81,-.55,1.35,1.27,1.19,hood);cube(b,0,4.03,.045,.96,.75,.20,SILVER);
        for(int s:new int[]{-1,1})cube(b,s*.26,4.47,.16,.34,.13,.065,BLACK);
        cube(b,0,4.18,.17,.22,.32,.075,STEEL);
        for(int i=0;i<4;i++)cube(b,(i-1.5)*.15,4.09,.18,.075,.15,.06,BLACK);
        cube(b,0,2.60,-1.28,2.02,1.87,.17,hood);cube(b,0,2.06,-1.38,2.22,.72,.16,hood);
        // Ant-Man enters the opened chest then grows into a giant on the forward stage.
        double progress=u<.42?smooth((u-.19)/.23):1-smooth((u-.42)/.16);
        double az=mix(2.35,.18,progress);double ay=1.18+1.65*progress;
        double sc=antScale(age),ax=0;
        if(u>=.42){az=mix(.18,2.35,smooth((u-.42)/.16));ay=mix(2.83,1.18,smooth((u-.42)/.16));}
        // Helmet has red lenses, silver trim, two antennae; armor has chest and belt accents.
        humanoid(b,ax,ay,az,sc,BLACK,0xffad2229,0xff2b303d,SILVER,age,false);
        cube(b,ax,ay+1.45*sc,az+.24*sc,.47*sc,.31*sc,.13*sc,SILVER);
        for(int s:new int[]{-1,1}){
            cube(b,ax+s*.125*sc,ay+1.59*sc,az+.316*sc,.14*sc,.10*sc,.035*sc,RED);
            cube(b,ax+s*.22*sc,ay+1.85*sc,az,.06*sc,.20*sc,.065*sc,STEEL);
        }
        cube(b,ax,ay+.76*sc,az+.23*sc,.49*sc,.09*sc,.03*sc,SILVER);
    }
    private static void dragon(List<PartyParade.Box> b,long age){
        base(b,5.7,8.3,0xff262127,0xff9ddb41,age);
        for(int k=0;k<7;k++){double z=-3.5+k*1.1;for(int s:new int[]{-1,1}){
            cube(b,s*2.50,1.18,z,.42,.63,.51,0xff4e365f);cube(b,s*2.5,1.81,z,.23,.20,.24,0xff9e66cb);
        }}
        int body=0xff191628,membrane=0xff713b91,spine=0xff9865cf;
        cube(b,0,1.58,-.75,1.63,1.56,2.52,body);cube(b,0,1.82,.54,.94,1.15,1.36,membrane);
        for(int s:new int[]{-1,1}){
            beam(b,new V(s*.62,2.28,-.55),new V(s*1.02,1.39,.0),.61,body);
            cube(b,s*1.03,1.21,.21,.77,.27,.91,body);
            for(int j=0;j<3;j++)cube(b,s*1.03+(j-1)*.21,1.22,.68,.095,.11,.30,SILVER);
            double flap=.67*wave(age);
            V[] wing={new V(s*.6,2.90,-.82),new V(s*1.72,4.05+flap,-1.08),new V(s*2.66,4.32+flap,-1.68),new V(s*2.82,2.80+flap,-2.03),new V(s*1.80,2.55,-1.58)};
            for(int i=0;i<wing.length-1;i++)beam(b,wing[i],wing[i+1],.22,body);
            for(int i=1;i<wing.length-1;i++)for(int t=1;t<7;t++){
                V v=mix(wing[i],wing[i+1],t/7d);beam(b,mix(wing[0],v,.20),v,.21,membrane);
            }
            beam(b,wing[0],wing[2],.16,spine);beam(b,wing[0],wing[3],.16,spine);
        }
        V prev=new V(0,2.7,.48);
        for(int k=1;k<=6;k++){V next=new V(.15*Math.sin(age*.002+k*.29),2.65+k*.26,.48+k*.25);beam(b,prev,next,.77-k*.04,body);cube(b,next.x,next.y+.31,next.z,.20,.36,.23,spine);prev=next;}
        double hx=prev.x,hy=prev.y,hz=prev.z,jaw=.17+.14*(1+wave(age+400));
        cube(b,hx,hy-.21,hz,.92,.67,1.03,body);cube(b,hx,hy-.18,hz+.56,.78,.32,.72,body);
        cube(b,hx,hy-.24-jaw,hz+.51,.70,.13,.65,body);
        for(int s:new int[]{-1,1}){
            beam(b,new V(hx+s*.34,hy+.39,hz-.31),new V(hx+s*.50,hy+.97,hz-.43),.16,spine);
            cube(b,hx+s*.40,hy+.12,hz+.40,.13,.12,.21,0xfff0fb47);
            for(int j=0;j<3;j++)cube(b,hx+s*.25,hy-.21,hz+.31+j*.17,.10,.14,.09,SILVER);
        }
        double spit=phase(age,5600);
        if(spit>.45&&spit<.84){double len=smooth((spit-.45)/.15)*(1-smooth((spit-.72)/.12));
            for(int i=0;i<12;i++){double d=i*.18*len;cube(b,hx+.13*Math.sin(i*2+age*.012),hy-.20-jaw*.5,hz+.93+d,.19*(1+d*.45),.18*(1+d*.45),.24,i%3==0?0xffffff86:i%3==1?0xffb4ff32:0xff73c916);}
        }
        for(int i=0;i<11;i++){
            double z=-1.7-i*.21;double x=.58*Math.sin(i*.28+age*.0012),y=2.02-.064*i;
            cube(b,x,y,z,.68-i*.044,.39-i*.020,.51,body);cube(b,x,y+.34-i*.02,z,.16,.25,.17,spine);
        }
    }
    private static void clubhouse(List<PartyParade.Box> b,long age){
        // Travelling Clubhouse vehicle. The finale at the saved marker is a separate scene.
        base(b,6.0,8.3,RED,GOLD,age);
        for(int s:new int[]{-1,1}){
            cube(b,s*2.02,1.20,-1.35,1.36,.86,1.70,GOLD);
            cube(b,s*2.02,1.83,-.90,1.30,.26,1.65,GOLD);
            cube(b,s*2.31,1.26,2.95,.73,.72,.74,BLUE);
            cube(b,s*2.31,1.98,2.95,.83,.15,.84,WHITE);
        }
        cube(b,0,1.19,-.4,3.28,1.70,2.96,RED);cube(b,0,2.84,-.4,3.36,.20,3.05,GOLD);
        // Round mouse-shaped roof and two round ears, paneled red walls, door and blue windows.
        disc(b,0,3.45,-.38,1.56,1.29,1.55,BLACK);
        for(int s:new int[]{-1,1})disc(b,s*1.19,4.55,-.38,.73,.72,.86,BLACK);
        disc(b,0,2.06,1.11,.51,.72,.14,GOLD);cube(b,0,1.21,1.19,.70,1.10,.12,0xffb97b27);
        for(int s:new int[]{-1,1}){
            disc(b,s*1.03,2.13,1.12,.42,.46,.13,WHITE);disc(b,s*1.03,2.13,1.19,.34,.37,.06,CYAN);
            cube(b,s*1.03,1.78,1.24,.06,.72,.04,BLUE);cube(b,s*1.03,2.11,1.24,.63,.06,.04,BLUE);
        }
        for(int i=0;i<12;i++)cube(b,((i%6)-2.5)*.45,3.06,-1.91+(i/6)*.05,.22,.13,.14,COLORS[(i+(int)(age/220))%COLORS.length]);
        // Rotating colourful pinwheel on the forward balcony.
        for(int k=0;k<6;k++){double a=k*Math.PI/3+age*.0016;beam(b,new V(0,2.1,2.82),new V(.73*Math.cos(a),2.1+.73*Math.sin(a),2.82),.17,COLORS[k]);}
        cube(b,0,2.02,2.86,.22,.22,.16,WHITE);
    }
    static List<PartyParade.Box> geometry(int scene,long age){
        var b=new ArrayList<PartyParade.Box>();
        switch(scene){
            case 27->jungle(b,age);case 28->monkeys(b,age);case 29->nanotech(b,age);
            case 30->genie(b,age);case 31->rabbit(b,age);case 32->doom(b,age);
            case 33->dragon(b,age);case 34->clubhouse(b,age);default->{}
        }return b;
    }
    static void render(LevelRenderContext ctx,PoseStack stack,int scene,ParadeTimeline.Pose p,long age){
        if(p!=null)PartyParade.draw(ctx,stack,p,geometry(scene,(scene==28||scene==29)?PartyParade.elapsed():age));
    }
    private static void actor(LevelRenderState state,String key,String role,ParadeTimeline.Pose p,long age,float yaw,float scale){
        PartyParade.renderActor(state,"story_late_"+key,role,p,yaw,(float)(Math.sin(age*.003)*4), (float)(.45+.35*wave(age)),"",scale);
    }
    static void extract(LevelRenderState state,int scene,ParadeTimeline.Pose p,long age){
        if(p==null)return;
        switch(scene){
            case 29->actor(state,"hiro","story_hiro",p.local(0,1.2,2.50),age,p.yaw(),.90f);
            case 30->{
                V c=carpet(age);double a=phase(age,7800)*Math.PI*2;
                float yaw=p.yaw()+(float)Math.toDegrees(a);
                actor(state,"aladdin","story_aladdin",p.local(c.x-.37*Math.cos(a),c.y+.10,c.z-.37*Math.sin(a)),age,yaw,.88f);
                actor(state,"jasmine","story_jasmine",p.local(c.x+.37*Math.cos(a),c.y+.10,c.z+.37*Math.sin(a)),age+450,yaw,.88f);
                actor(state,"genie","story_genie",p.local(-1.35,3.77,-1.95),age,p.yaw(),1.32f);
            }
            case 31->{
                for(int i=0;i<6;i++){
                    int s=i%2==0?-1:1,k=i/2;double sway=.23*Math.sin(age*.003+i);
                    actor(state,"dancer"+i,i%2==0?"marcher_a":"marcher_b",p.local(s*(.95+k*.54)+sway,.05,-1.2+.83*k),age+i*250,p.yaw()+(float)(15*Math.sin(age*.003+i)),.90f);
                }
            }
            case 34->{
                actor(state,"clubhouse_mickey","mickey",p.local(-1.35,1.30,2.52),age,p.yaw(),.91f);
                actor(state,"clubhouse_minnie","minnie",p.local(1.35,1.30,2.52),age+350,p.yaw(),.91f);
            }
            default->{}
        }
    }
}
