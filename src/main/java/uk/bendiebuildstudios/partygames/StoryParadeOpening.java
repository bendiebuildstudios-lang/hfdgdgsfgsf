package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Original opening procession and alternate-ending villains, all client-rendered.
 * Local coordinates are relative to the parade's actual moving route pose. */
final class StoryParadeOpening {
    private static final int BLACK=0xff24212d,WHITE=0xfff8f1e3,RED=0xffb72c47,GOLD=0xffe7bc60,CREAM=0xfff0cf9a,CYAN=0xffa8e8ee,WOOD=0xff81502d,DARK=0xff432b2d,PINK=0xffee83bc,GREEN=0xff5da763,PURPLE=0xff74458e;
    private static final String[] RIDERS={"woody","story_pocahontas","story_mulan","jessie","story_kristoff","story_jiminy"};
    private static final double[] HX={0,-1.18,1.18,-1.18,1.18,-1.18,1.18};
    private static final double[] HZ={0,-3.25,-5.95,-6.60,-9.20,-12.0,-12.7};
    private static final int[] HORSE={0xffa77542,0xff875536,0xffd0a675,0xffd9b684,0xff966b48,0xff7d665b,0xffb77f45};
    private StoryParadeOpening(){}
    private static double pulse(long ms,double rate,double phase){return Math.sin(ms*rate+phase);}
    private static void b(List<PartyParade.Box>a,double x,double y,double z,double X,double Y,double Z,int c){if(X>x&&Y>y&&Z>z)PartyParade.add(a,x,y,z,X,Y,Z,c);}
    private static void c(List<PartyParade.Box>a,double x,double y,double z,double w,double h,double d,int color){b(a,x-w/2,y,z-d/2,x+w/2,y+h,z+d/2,color);}
    private static void line(List<PartyParade.Box>a,double x,double y,double z,double X,double Y,double Z,double thick,int color){
        double d=Math.sqrt((X-x)*(X-x)+(Y-y)*(Y-y)+(Z-z)*(Z-z));int n=Math.max(1,Math.min(22,(int)Math.ceil(d/(thick*.75))));
        for(int i=0;i<=n;i++){double f=i/(double)n;c(a,x+(X-x)*f,y+(Y-y)*f-thick*.5,z+(Z-z)*f,thick,thick,thick,color);}
    }
    private static void chain(List<PartyParade.Box>a,double x,double y,double z,double X,double Y,double Z){
        double len=Math.sqrt((X-x)*(X-x)+(Y-y)*(Y-y)+(Z-z)*(Z-z));int count=Math.max(3,Math.min(16,(int)Math.ceil(len/.19)));
        for(int i=0;i<=count;i++){
            double f=i/(double)count,px=x+(X-x)*f,py=y+(Y-y)*f-.10*Math.sin(f*Math.PI),pz=z+(Z-z)*f;
            if(i%2==0){c(a,px-.095,py-.08,pz,.045,.18,.055,GOLD);c(a,px+.095,py-.08,pz,.045,.18,.055,GOLD);c(a,px,py+.075,pz,.20,.04,.055,GOLD);c(a,px,py-.085,pz,.20,.04,.055,GOLD);}
            else c(a,px,py-.045,pz,.12,.11,.075,0xffa28c60);
        }
    }
    private static void platform(List<PartyParade.Box>a,double w,double d,int body,int trim,long ms){
        for(int side:new int[]{-1,1})for(int end:new int[]{-1,1}){
            c(a,side*(w/2-.25),.08,end*(d/2-.74),.56,.62,.78,BLACK);
            c(a,side*(w/2+.035),.25,end*(d/2-.74),.075,.26,.31,0xffb7a795);
        }
        c(a,0,.31,0,w-.12,.48,d-.15,body);c(a,0,.79,0,w,.19,d,trim);c(a,0,.98,0,w-.14,.16,d-.12,body);
        for(int side:new int[]{-1,1})for(double z=-d/2+.35;z<d/2-.19;z+=.55)c(a,side*w/2,.65,z,.07,.10,.24,(Math.sin(ms*.004+z*2+side)>.4)?WHITE:trim);
    }
    private static void flower(List<PartyParade.Box>a,double x,double y,double z,int color,double r){
        c(a,x,y,z,.07,r*1.7,.07,GREEN);c(a,x-r*.30,y+r*.46,z,r*.6,.075,r*.22,GREEN);
        c(a,x,y+r*1.6,z,r*1.5,r*.34,r*.50,color);c(a,x,y+r*1.6,z,r*.50,r*.34,r*1.5,color);c(a,x,y+r*1.9,z,r*.48,r*.11,r*.48,GOLD);
    }
    private static void burst(List<PartyParade.Box>a,double x,double y,double z,long ms,int color,int seed){
        double phase=Math.floorMod(ms+seed*490L,2100)/2100d;
        if(phase<.16)return;double f=(phase-.16)/.84,r=.18+f*1.2,sz=.11*(1-f)+.035;
        for(int i=0;i<18;i++){double ang=i*2*Math.PI/18;double lift=.25*Math.sin(i*1.8);c(a,x+Math.cos(ang)*r,y+Math.sin(ang)*r-.20*f*f,z+lift,sz,sz,sz,color);}
    }
    private static void horse(List<PartyParade.Box>a,double x,double y,double z,int coat,int mane,long ms,int index,boolean antlers){
        double stride=pulse(ms,.012,index*.9),bob=.045*Math.abs(stride);
        double bodyY=y+.76+bob;int shade=coat==WHITE?0xffb8a9a0:coat;
        c(a,x,bodyY,z,.70,.67,1.40,coat);c(a,x,bodyY-.08,z-.30,.76,.60,.75,coat);
        c(a,x,bodyY+.46,z-.21,.62,.13,.72,RED);c(a,x,bodyY+.57,z-.21,.49,.08,.61,WOOD);
        for(int side:new int[]{-1,1})for(int end:new int[]{-1,1}){
            double phase=pulse(ms,.012,index*.9+side*end*1.57),baseX=x+side*.23,baseZ=z+end*.47;
            double kneeZ=baseZ+.16*phase,footZ=baseZ+.24*phase,footY=y+.08+Math.max(0,phase)*.10;
            line(a,baseX,bodyY+.04,baseZ,baseX,y+.43,kneeZ,.21,shade);line(a,baseX,y+.43,kneeZ,baseX,footY,footZ,.15,shade);
            c(a,baseX,footY-.06,footZ+.045,.22,.16,.29,DARK);
        }
        for(int i=0;i<5;i++)c(a,x,bodyY+.32+i*.16,z+.37+i*.10,.42-i*.035,.22,.58-i*.04,coat);
        c(a,x,bodyY+1.04,z+.89,.47,.53,.46,coat);c(a,x,bodyY+1.00,z+1.11,.41,.24,.34,shade);
        c(a,x,bodyY+.99,z+1.27,.38,.13,.12,DARK);
        for(int side:new int[]{-1,1}){
            c(a,x+side*.16,bodyY+1.49,z+.83,.14,.25,.14,coat);
            c(a,x+side*.242,bodyY+1.25,z+.96,.045,.095,.095,BLACK);
            c(a,x+side*.24,bodyY+1.10,z+1.08,.04,.10,.26,GOLD);
        }
        for(int i=0;i<5;i++)c(a,x,bodyY+1.1-i*.14,z+.59-i*.07,.16,.25,.24,mane);
        line(a,x,bodyY+.46,z-.72,x+.17*pulse(ms,.008,index),y+.43,z-1.15,.17,mane);
        if(antlers)for(int side:new int[]{-1,1}){
            line(a,x+side*.17,bodyY+1.65,z+.83,x+side*.38,bodyY+2.20,z+.79,.10,CREAM);
            line(a,x+side*.28,bodyY+1.93,z+.81,x+side*.57,bodyY+2.10,z+.91,.08,CREAM);
            line(a,x+side*.34,bodyY+2.07,z+.81,x+side*.45,bodyY+2.40,z+.68,.07,CREAM);
        }
    }
    private static void lion(List<PartyParade.Box>a,double x,double y,double z,long ms,double size,boolean seated){
        int tawny=0xffe9b85c,brown=0xffad773e;double r=size;
        c(a,x,y+.21*r,z,.64*r,.41*r,.73*r,tawny);c(a,x,y+.46*r,z+.29*r,.50*r,.46*r,.43*r,tawny);
        c(a,x,y+.51*r,z+.50*r,.36*r,.23*r,.16*r,CREAM);
        for(int s:new int[]{-1,1}){c(a,x+s*.19*r,y+.14*r,z+.28*r,.18*r,.22*r,.23*r,brown);c(a,x+s*.20*r,y+.90*r,z+.29*r,.16*r,.16*r,.15*r,brown);c(a,x+s*.11*r,y+.75*r,z+.515*r,.070*r,.080*r,.04*r,BLACK);
            if(!seated)c(a,x+s*.20*r,y+.01,z-.22*r+s*pulse(ms,.013,0)*.1,.18*r,.27*r,.22*r,tawny);}
        c(a,x,y+.65*r,z+.60*r,.10*r,.075*r,.045*r,BLACK);
        line(a,x,y+.32*r,z-.37*r,x+.28*r*pulse(ms,.008,0),y+.65*r,z-.80*r,.085*r,brown);
        c(a,x+.28*r*pulse(ms,.008,0),y+.62*r,z-.80*r,.14*r,.18*r,.14*r,DARK);
    }
    private static void opening(List<PartyParade.Box>a,long ms){
        for(int i=0;i<HX.length;i++)horse(a,HX[i],0,HZ[i],HORSE[i],i==0?0xff69422c:i==1?BLACK:i==2?0xff442d2d:0xff6c4832,ms,i,i==4);
        // Simba is a small visible cub riding his own mount; Jiminy sits on the
        // former animal's head, rather than floating in the parade procession.
        lion(a,HX[6],1.43,HZ[6]-.20,ms,.80,true);
        double bounce=.10*Math.abs(pulse(ms,.016,0));
        horse(a,0,1.78+bounce,-16.1,0xff9a6d4e,0xff4d382b,ms,9,false);
        // Strongman carries a horse high and runs below it. The visible support
        // is a render-only saddle strap, not an actual entity mount.
        c(a,0,1.50+bounce,-16.1,.78,.32,.47,RED);
    }
    private static void cruella(List<PartyParade.Box>a,long ms){
        platform(a,5.6,6.5,WHITE,RED,ms);
        // Layered irregular fur, alternating black polka-dot discs and shag.
        for(int side:new int[]{-1,1})for(int i=0;i<12;i++){double z=-2.90+i*.52,yy=1.10+.14*Math.sin(i*1.9);c(a,side*2.49,yy,z,.60,.62+.19*Math.sin(i*.9),.55,WHITE);c(a,side*2.70,yy+.19,z,.14,.30,.32,i%2==0?BLACK:0xffe2dcd0);if(i%3==0)c(a,side*2.60,yy+.39,z+.14,.19,.21,.19,BLACK);}
        for(int i=0;i<9;i++)for(int j=0;j<8;j++){double x=-2.2+i*.55,z=-2.5+j*.68;int k=(i*31+j*17)%7;if(k<3)c(a,x,1.14,z,.27+k*.045,.06,.27+k*.045,BLACK);}
        c(a,0,1.14,0,1.92,.35,1.92,BLACK);c(a,0,1.49,0,1.78,.08,1.78,RED);
        for(int side:new int[]{-1,1}){c(a,side*1.3,1.18,-2.68,1.18,2.18,.32,WHITE);for(int i=0;i<4;i++)c(a,side*(1.1+.48*Math.sin(i*2)),1.39+i*.48,-2.45,.44,.34,.12,BLACK);}
        c(a,0,3.35,-2.68,3.75,.21,.36,RED);c(a,0,1.23,3.03,2.74,.17,.42,RED);
        // Coat tails fan behind the mannequin, with spotted fur and bright lining.
        for(int side:new int[]{-1,1})for(int i=0;i<4;i++){c(a,side*(.36+i*.15),1.55+i*.28,-.28-i*.10,.40,.56,.40,WHITE);c(a,side*(.43+i*.15),1.68+i*.28,-.05-i*.10,.14,.18,.11,BLACK);}
    }
    private static void wedding(List<PartyParade.Box>a,long ms){
        platform(a,5.8,7.0,0xffeee4ed,PINK,ms);c(a,0,1.14,0,5.13,.19,6.28,WHITE);
        for(int side:new int[]{-1,1}){
            for(int i=0;i<11;i++){double z=-2.85+i*.56;flower(a,side*2.42,1.28,z,i%3==0?PINK:i%3==1?RED:WHITE,.32);c(a,side*2.52,1.18,z,.28,.10,.55,GOLD);}
            c(a,side*1.96,1.34,-1.96,.22,2.50,.22,GOLD);
            for(int i=0;i<7;i++)flower(a,side*(1.96-i*.27),3.53+.61*Math.sin(i*Math.PI/12),-1.96,i%2==0?PINK:WHITE,.27);
        }
        c(a,0,3.98,-1.96,.52,.15,.25,GOLD);
        c(a,0,1.32,.13,3.04,.25,2.64,0xffd5b7d6);c(a,0,1.56,.13,2.86,.07,2.46,WHITE);
        // Ursula's octopus mantle and eight animated curling tentacles.
        for(int i=0;i<8;i++){double angle=i*Math.PI/4,px=-.76,pz=.04;for(int j=0;j<8;j++){double f=j/7d,r=.24+f*1.20,h=1.49+.21*Math.sin(f*Math.PI)+f*.17*pulse(ms,.007,i);double x=px+Math.cos(angle+f*.31)*r,z=pz+Math.sin(angle+f*.31)*r;double size=.32-f*.20;c(a,x,h,z,size,size*.74,size,0xff402746);if(j%2==0)c(a,x,h+.16,z,.10,.06,.10,PURPLE);}}
        // Oversized silver fork stolen from Ariel, mounted on front crest.
        c(a,0,1.18,3.14,.16,1.42,.14,CYAN);c(a,0,2.46,3.14,.77,.16,.16,CYAN);
        for(int i=-2;i<=2;i++)c(a,i*.18,2.59,3.14,.09,.47- Math.abs(i)*.035,.13,CYAN);
        for(int i=0;i<3;i++)burst(a,(i-1)*1.65,3.80+(i%2)*.44,-.90,ms,PINK,i);
    }
    private static void dome(List<PartyParade.Box>a,double x,double y,double z,double r,int color){for(int i=0;i<7;i++){double f=i/7d,w=r*(1-f*.78);c(a,x,y+i*r*.14,z,w*2,r*.17,w*2,color);}c(a,x,y+r*1.12,z,.10,r*.48,.10,GOLD);}
    private static void palace(List<PartyParade.Box>a,long ms){
        platform(a,6.2,7.2,0xffbd934e,0xffe9c46f,ms);c(a,0,1.14,-1.37,4.52,1.64,1.96,CREAM);
        for(int side:new int[]{-1,1}){c(a,side*2.10,1.14,-1.67,.83,2.65,.83,CREAM);dome(a,side*2.10,3.78,-1.67,.57,GOLD);c(a,side*2.10,2.34,-1.13,.15,.48,.08,0xff355d78);}
        c(a,0,2.75,-1.38,2.08,.35,1.68,GOLD);dome(a,0,3.06,-1.38,1.17,GOLD);c(a,0,1.15,-.33,1.04,1.55,.16,0xff5d3b51);
        // A giant cobra coils round the palace, hood raised over Jafar.
        for(int i=0;i<36;i++){
            double t=i/35d,angle=t*Math.PI*2.6,rad=2.62-t*.37;double x=Math.cos(angle)*rad,z=-.85+Math.sin(angle)*rad*.68,y=1.17+t*1.43;
            c(a,x,y,z,.58,.48,.58,i%3==0?0xff657a3c:0xff38543b);
        }
        for(int i=0;i<9;i++)c(a,-.32+.25*Math.sin(i*.27),2.10+i*.25,-2.38,.60,.43,.57,0xff405d38);
        c(a,-.28,4.15,-2.37,1.6,1.03,.28,0xff466539);c(a,-.28,4.22,-2.12,.64,.68,.58,0xff5f7f44);
        for(int side:new int[]{-1,1}){c(a,-.28+side*.19,4.56,-1.81,.14,.10,.05,RED);c(a,-.28+side*.57,4.27,-2.17,.16,.68,.10,0xffb89b52);}
        // Hourglass with open glass-blue frame, upper sand diminishing as lower fills.
        double sand=Math.floorMod(ms,19000)/19000d;
        for(int i=0;i<8;i++){double q=i/7d,r=.69-.49*Math.sin(q*Math.PI);double y=1.32+i*.26;
            for(int side:new int[]{-1,1}){c(a,1.68+side*r,y,.31,.07,.27,.07,CYAN);c(a,1.68+side*r,y,1.68,.07,.27,.07,CYAN);}
            for(int end:new int[]{-1,1})c(a,1.68,y,.995+end*r,r*2,.035,.065,CYAN);
        }
        c(a,1.68,1.17,1.0,1.52,.17,1.52,GOLD);c(a,1.68,3.42,1.0,1.52,.17,1.52,GOLD);
        c(a,1.68,1.34,1.0,.96,.10+.39*sand,.96,0xffd5a75d);c(a,1.68,3.15-.20*sand,1.0,.80,.15*(1-sand)+.02,.80,0xffd5a75d);
        for(int i=0;i<6;i++)c(a,1.68,1.84+Math.floorMod(ms+i*160L,900)/900d*1.21,1.0,.045,.045,.045,GOLD);
        // Lamp and curved handles with chained Genie at opposite side.
        c(a,-1.67,1.22,1.18,.79,.24,.49,GOLD);c(a,-1.67,1.45,1.18,.54,.12,.38,GOLD);line(a,-1.42,1.41,1.18,-.88,1.59,1.25,.11,GOLD);
        line(a,-2.02,1.44,1.19,-2.22,1.64,1.19,.10,GOLD);line(a,-2.22,1.64,1.19,-1.98,1.73,1.19,.09,GOLD);
        chain(a,-1.67,1.49,1.18,-1.87,2.6,.20);chain(a,-1.67,1.49,1.18,-2.18,2.48,.20);
    }
    private static void croc(List<PartyParade.Box>a,double x,double y,double z,long ms,double size){
        double s=size;int green=0xff56884d;
        c(a,x,y+.14*s,z,.7*s,.40*s,1.3*s,green);c(a,x,y+.30*s,z+.55*s,.56*s,.40*s,.64*s,green);
        c(a,x,y+.26*s,z+1.03*s,.58*s,.15*s,.62*s,0xffbdb76a);
        c(a,x,y+.45*s+.055*pulse(ms,.009,0),z+1.03*s,.60*s,.16*s,.64*s,green);
        for(int side:new int[]{-1,1}){c(a,x+side*.20*s,y+.61*s,z+.67*s,.17*s,.13*s,.15*s,GOLD);c(a,x+side*.20*s,y+.64*s,z+.754*s,.065*s,.07*s,.035*s,BLACK);
            for(int j=0;j<4;j++)c(a,x+side*.23*s,y+.40*s,z+.79*s+j*.14*s,.065*s,.09*s,.065*s,WHITE);
            c(a,x+side*.43*s,y+.035,z-.30*s,.35*s,.10*s,.32*s,GREEN);c(a,x+side*.43*s,y+.035,z+.30*s,.35*s,.10*s,.32*s,GREEN);}
        for(int i=0;i<6;i++){double f=i/6d;c(a,x+.23*s*Math.sin(f*2+ms*.007)*f,y+.16*s,z-.69*s-f*1.08*s,(.36-f*.23)*s,(.27-f*.14)*s,.25*s,green);}
    }
    private static void hook(List<PartyParade.Box>a,long ms){
        // Original tiered pirate hull and black sails, cut-open deck for visible actors.
        for(int i=0;i<4;i++)c(a,0,.30+i*.31,0,3.58+i*.57,.36,6.75-i*.30,i%2==0?DARK:WOOD);
        c(a,0,1.54,0,5.10,.18,5.93,WOOD);
        for(int side:new int[]{-1,1}){c(a,side*2.46,1.71,0,.19,.49,5.75,DARK);c(a,side*2.43,2.15,0,.22,.11,5.75,GOLD);for(int i=0;i<8;i++)c(a,side*2.54,1.72,-2.58+i*.72,.06,.29,.26,BLACK);}
        c(a,0,1.70,-2.33,2.88,.56,1.26,WOOD);c(a,0,2.24,-2.33,2.94,.11,1.31,GOLD);
        for(int i=0;i<2;i++){double z=-1.45+i*2.55,y=1.70;c(a,0,y,z,.20,4.65-i*.65,.20,DARK);
            for(int j=0;j<5;j++){double w=2.7-j*.13;c(a,0,3.58+j*.31-i*.50,z+.11+ .065*pulse(ms,.004,j),w,.32,.13,BLACK);}
            c(a,0,4.96-i*.50,z,.3,.29,.15,WHITE);for(int s:new int[]{-1,1})c(a,s*.075,5.09-i*.50,z+.10,.065,.070,.045,BLACK);
            line(a,-1.8,1.92,z-.8,0,5.9-i*.5,z,.055,GOLD);line(a,1.8,1.92,z-.8,0,5.9-i*.5,z,.055,GOLD);}
        // Pan's green hat hangs on a decorative prop sword on the quarterdeck.
        line(a,1.02,2.18,-2.22,1.58,3.24,-1.80,.13,0xffd5d4d5);c(a,1.03,2.24,-2.22,.54,.10,.16,GOLD);
        c(a,1.58,3.18,-1.80,.48,.13,.34,GREEN);c(a,1.58,3.28,-1.80,.35,.21,.25,0xff3a8650);line(a,1.73,3.27,-1.80,1.94,3.54,-1.80,.07,RED);
        // Tink's lantern remains open framed, with gold rim, tiny glowing pixie.
        c(a,-1.63,1.72,1.77,.76,.15,.76,GOLD);c(a,-1.63,2.67,1.77,.78,.15,.78,GOLD);
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})c(a,-1.63+sx*.32,1.85,1.77+sz*.32,.07,.83,.07,GOLD);
        c(a,-1.63,2.82,1.77,.38,.11,.38,GOLD);
        for(int i=0;i<7;i++)c(a,-1.63+.22*Math.cos(i+ms*.008),1.94+i*.08,1.77+.22*Math.sin(i+ms*.008),.045,.045,.045,GOLD);
        // Captured croc at prow on a platform, chain attached to the ship.
        c(a,0,1.44,3.09,2.14,.18,1.56,DARK);croc(a,0,1.63,3.01,ms,.91);chain(a,0,2.16,2.23,0,1.98,3.40);
    }
    private static void apple(List<PartyParade.Box>a,double x,double y,double z,double s,int color){
        c(a,x,y,z,.64*s,.52*s,.64*s,color);c(a,x,y+.12*s,z,.80*s,.34*s,.78*s,color);c(a,x,y+.50*s,z,.10*s,.16*s,.11*s,DARK);c(a,x+.13*s,y+.59*s,z,.24*s,.055*s,.13*s,GREEN);
    }
    private static final Map<Character,String[]> FONT=font();
    private static Map<Character,String[]> font(){
        var m=new HashMap<Character,String[]>();
        m.put('A',new String[]{"010","101","111","101","101"});m.put('E',new String[]{"111","100","110","100","111"});m.put('F',new String[]{"111","100","110","100","100"});
        m.put('H',new String[]{"101","101","111","101","101"});m.put('I',new String[]{"111","010","010","010","111"});m.put('L',new String[]{"100","100","100","100","111"});
        m.put('M',new String[]{"101","111","111","101","101"});m.put('N',new String[]{"101","111","111","111","101"});m.put('O',new String[]{"111","101","101","101","111"});
        m.put('Q',new String[]{"111","101","101","111","001"});m.put('R',new String[]{"110","101","110","101","101"});m.put('S',new String[]{"111","100","111","001","111"});
        m.put('T',new String[]{"111","010","010","010","010"});m.put('U',new String[]{"101","101","101","101","111"});m.put('W',new String[]{"101","101","111","111","101"});
        return Map.copyOf(m);
    }
    private static void words(List<PartyParade.Box>a,String text,double x,double y,double z,double s,int color){
        double start=x-text.length()*4*s/2;
        for(int ch=0;ch<text.length();ch++){String[] rows=FONT.get(text.charAt(ch));if(rows==null)continue;for(int j=0;j<5;j++)for(int i=0;i<3;i++)if(rows[j].charAt(i)=='1')c(a,start+(ch*4+i+.5)*s,y+(4-j)*s,z,s*.94,s*.94,.045,color);}
    }
    private static void queen(List<PartyParade.Box>a,long ms){
        platform(a,5.8,6.75,0xff3d244d,PURPLE,ms);
        for(int s:new int[]{-1,1})for(int i=0;i<11;i++)apple(a,s*(2.49-.04*Math.sin(i)),1.15,-2.8+i*.55,.53+.12*(i%2),i%3==0?0xff7e993e:RED);
        c(a,0,1.16,-.23,1.67,.33,1.62,0xff623466);c(a,0,1.47,-.23,1.56,.11,1.51,GOLD);
        // Glass coffin: open translucent-colored edges preserve the prone figure.
        double x=1.70,z=.83,y=1.23;
        c(a,x,y,z,.94,.17,2.10,GOLD);c(a,x,y+.17,z,.77,.10,1.89,0xffd5eced);
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})c(a,x+sx*.43,y+.26,z+sz*.98,.055,.73,.055,CYAN);
        for(int sx:new int[]{-1,1})c(a,x+sx*.43,y+.99,z,.055,.055,1.99,CYAN);
        for(int sz:new int[]{-1,1})c(a,x,y+.99,z+sz*.98,.91,.055,.055,CYAN);
        // Snow White rests in her familiar blue bodice, yellow skirt and bow.
        c(a,x,y+.31,z-.16,.54,.29,.92,0xffdfb746);c(a,x,y+.31,z+.30,.49,.27,.52,0xff326ab1);c(a,x,y+.31,z+.73,.45,.27,.41,0xff23212d);c(a,x,y+.47,z+.74,.29,.14,.30,0xffefcfb9);
        c(a,x,y+.63,z+.85,.29,.055,.11,RED);c(a,x-.13,y+.59,z+.17,.17,.07,.30,0xffedccb1);c(a,x+.13,y+.59,z+.17,.17,.07,.30,0xffedccb1);
        // Mirror, an original stepped oval frame, faces down Main Street.
        double mx=-1.55,mz=-2.10;
        for(int i=0;i<13;i++){double q=(i-6)/6d,r=.95*Math.sqrt(Math.max(0,1-q*q));c(a,mx,1.43+i*.22,mz,2*r+.13,.22,.26,GOLD);if(r>.17)c(a,mx,1.46+i*.22,mz+.16,2*r-.08,.18,.08,0xff516b70);}
        c(a,mx,1.21,mz,.34,.23,.39,GOLD);
        double eye=.09+.035*pulse(ms,.006,0);for(int s:new int[]{-1,1})c(a,mx+s*.26,3.05,mz+.218,.22,eye,.035,CYAN);
        c(a,mx,2.79,mz+.218,.16+.13*Math.abs(pulse(ms,.011,0)),.08,.035,CYAN);
        c(a,mx,2.10,mz+.22,1.70,.55,.07,BLACK);
        String[] line={"THE QUEEN","IS FAIREST","OF THEM ALL"};String phrase=line[(int)(Math.floorMod(ms,9000)/3000)];
        words(a,phrase,mx,2.24,mz+.28,.040,WHITE);
        apple(a,-.63,1.17,2.25,1.10,0xff9b3545);apple(a,.53,1.17,2.44,.73,RED);
    }
    private static void deer(List<PartyParade.Box>a,double x,double y,double z,long ms){
        int tan=0xffb8824f,cream=0xffebc99a;double bob=.045*Math.abs(pulse(ms,.014,0));
        c(a,x,y+.61+bob,z,.62,.58,1.02,tan);c(a,x,y+.69+bob,z-.15,.40,.38,.56,cream);
        for(int s:new int[]{-1,1})for(int end:new int[]{-1,1}){double f=pulse(ms,.014,s*end*1.6);line(a,x+s*.19,y+.72,z+end*.34,x+s*.19,y+.15,z+end*.34+f*.22,.12,tan);c(a,x+s*.19,y+.04+Math.max(0,f)*.09,z+end*.34+f*.22,.17,.16,.23,DARK);}
        line(a,x,y+1.00,z+.32,x,y+1.47,z+.61,.31,tan);
        c(a,x,y+1.35,z+.66,.46,.43,.42,tan);c(a,x,y+1.36,z+.87,.34,.20,.20,cream);c(a,x,y+1.44,z+.99,.14,.09,.08,BLACK);
        for(int s:new int[]{-1,1}){c(a,x+s*.26,y+1.65,z+.64,.18,.26,.14,tan);c(a,x+s*.26,y+1.69,z+.71,.10,.15,.04,cream);c(a,x+s*.237,y+1.56,z+.75,.04,.10,.09,BLACK);for(int i=0;i<3;i++)c(a,x+s*.315,y+.97,z-.31+i*.23,.04,.075,.075,WHITE);}
        c(a,x,y+1.07,z-.60,.14,.20,.20,cream);
    }
    private static void rabbit(List<PartyParade.Box>a,double x,double y,double z,double s,long ms){
        int grey=0xffa9a6ad;double bounce=.055*Math.abs(pulse(ms,.02,0))*s;
        c(a,x,y+bounce,z,.48*s,.40*s,.44*s,grey);c(a,x,y+.22*s+bounce,z+.07*s,.33*s,.34*s,.34*s,WHITE);
        c(a,x,y+.44*s+bounce,z+.09*s,.44*s,.38*s,.39*s,grey);
        for(int side:new int[]{-1,1}){c(a,x+side*.12*s,y+.78*s+bounce,z+.06*s,.13*s,.34*s,.12*s,grey);c(a,x+side*.12*s,y+.84*s+bounce,z+.136*s,.07*s,.22*s,.034*s,PINK);c(a,x+side*.11*s,y+.64*s+bounce,z+.29*s,.065*s,.08*s,.045*s,BLACK);
            c(a,x+side*.16*s,y+bounce,z+.14*s,.17*s,.11*s,.32*s,WHITE);}
        c(a,x,y+.54*s+bounce,z+.30*s,.13*s,.07*s,.08*s,PINK);c(a,x,y+.48*s+bounce,z+.32*s,.08*s,.08*s,.045*s,WHITE);c(a,x,y+.16*s+bounce,z-.24*s,.15*s,.15*s,.15*s,WHITE);
    }
    private static void woodland(List<PartyParade.Box>a,long ms){deer(a,0,0,0,ms);rabbit(a,0,1.23,-.15,.78,ms);}
    private static void foxTail(List<PartyParade.Box>a,double x,double y,double z,long ms,int k){for(int i=0;i<7;i++){double f=i/6d;c(a,x+.25*Math.sin(ms*.009+f*2+k)*f,y+.08+.20*f,z-.23-f*.13,.25-f*.10,.24-f*.10,.22,i>4?WHITE:0xffb86b3e);}}
    private static long facilierPhase(long ms){return Math.floorMod(ms,21200);}
    static boolean transformed(int index,long ms){long t=facilierPhase(ms);return t>=6000+index*1600L&&t<17400;}
    private static void frog(List<PartyParade.Box>a,double x,double y,double z,long ms){double j=.15*Math.abs(pulse(ms,.011,0));c(a,x,y+j,z,.53,.27,.48,GREEN);c(a,x,y+.22+j,z+.11,.56,.24,.44,0xff84bf65);for(int side:new int[]{-1,1}){c(a,x+side*.20,y+.39+j,z+.21,.15,.14,.16,GOLD);c(a,x+side*.20,y+.43+j,z+.285,.06,.07,.035,BLACK);c(a,x+side*.30,y+.03+j,z-.13,.27,.10,.38,GREEN);}c(a,x,y+.25+j,z+.35,.31,.055,.04,DARK);}
    private static void fox(List<PartyParade.Box>a,double x,double y,double z,long ms){
        int orange=0xffd88948;double j=.06*Math.abs(pulse(ms,.016,0));c(a,x,y+.25+j,z,.44,.42,.65,orange);c(a,x,y+.53+j,z+.28,.43,.34,.39,orange);c(a,x,y+.53+j,z+.49,.31,.17,.18,WHITE);c(a,x,y+.60+j,z+.59,.12,.09,.07,BLACK);
        for(int side:new int[]{-1,1}){c(a,x+side*.18,y+.82+j,z+.28,.14,.19,.14,orange);c(a,x+side*.11,y+.70+j,z+.49,.07,.08,.035,BLACK);for(int end:new int[]{-1,1})c(a,x+side*.15,y+.05+j,z+end*.21,.13,.25,.17,DARK);}foxTail(a,x,y+.29+j,z-.14,ms,0);
    }
    private static void facilier(List<PartyParade.Box>a,long ms){
        platform(a,6.05,6.45,0xff30243e,0xffb25a87,ms);c(a,0,1.14,0,4.98,.17,5.60,0xff312b43);
        c(a,0,1.31,-2.72,5.15,3.03,.20,0xff5d3c69);
        for(int side:new int[]{-1,1}){c(a,side*2.48,1.32,-2.56,.20,3.14,.27,GOLD);c(a,side*2.48,4.45,-2.56,.46,.17,.44,PURPLE);}
        // Painted animated shadows have independently articulated silhouettes.
        for(int i=0;i<5;i++){double x=(i-2)*.89,y=1.54+.12*pulse(ms,.011,i),z=-2.57;double swing=.33*pulse(ms,.011,i*1.5);c(a,x,y+.88,z,.36,.87,.055,BLACK);c(a,x,y+1.73,z,.42,.41,.055,BLACK);c(a,x,y+2.10,z,.60,.10,.055,BLACK);c(a,x,y+2.18,z,.33,.19,.055,BLACK);for(int side:new int[]{-1,1}){line(a,x+side*.12,y+1.56,z,x+side*(.37+swing*side),y+2.0+swing*side,z,.095,BLACK);line(a,x+side*.08,y+.98,z,x+side*.26,y+.28+side*swing,z,.10,BLACK);}}
        c(a,0,1.30,.08,1.40,.34,1.25,0xff6d3e7b);c(a,0,1.62,.08,1.28,.08,1.12,GOLD);
        // Tarot cards and pulsing purple magic, one dancer morphs at a time.
        for(int i=0;i<3;i++){double x=(i-1)*1.68,z=1.70;long phase=facilierPhase(ms)-(6000+i*1600L);c(a,x,1.30,z,1.16,.18,1.20,PURPLE);c(a,x,1.48,z,1.06,.07,1.06,GOLD);
            if(transformed(i,ms)){if(i==0)rabbit(a,x,1.55,z,.88,ms);if(i==1)frog(a,x,1.56,z,ms);if(i==2)fox(a,x,1.55,z,ms);}
            if(Math.abs(phase)<650||Math.abs(facilierPhase(ms)-17400)<650){for(int j=0;j<15;j++){double q=j*Math.PI/7.5+ms*.015,r=.36+.28*pulse(ms,.008,j);c(a,x+Math.cos(q)*r,1.68+j*.09,z+Math.sin(q)*r,.11,.11,.11,j%3==0?PINK:PURPLE);}}
        }
    }
    static void render(LevelRenderContext ctx,PoseStack stack,int scene,ParadeTimeline.Pose p,long ageMs){
        if(p==null||!PartyParade.near(p))return;
        var boxes=new ArrayList<PartyParade.Box>();
        switch(scene){case 0->opening(boxes,ageMs);case 1->cruella(boxes,ageMs);case 2->wedding(boxes,ageMs);case 3->palace(boxes,ageMs);case 4->hook(boxes,ageMs);case 5->queen(boxes,ageMs);case 6->woodland(boxes,ageMs);case 7->{foxTail(boxes,-.47,.78,.10,ageMs,0);foxTail(boxes,.47,.78,-.14,ageMs,1);}case 8->facilier(boxes,ageMs);default->{return;}}
        PartyParade.draw(ctx,stack,p,boxes);
    }
    private static void actor(LevelRenderState state,long ms,String key,String role,ParadeTimeline.Pose base,double x,double y,double z,float yaw,float pitch,float swing,float scale,boolean riding,float walking,String hat){
        int before=state.entityRenderStates.size();var p=base.local(x,y,z);
        PartyParade.renderActor(state,"story_open_"+key,role,p,base.yaw()+yaw,pitch,swing,hat);
        if(state.entityRenderStates.size()>before&&state.entityRenderStates.getLast() instanceof AvatarRenderState avatar){
            avatar.scale=scale;avatar.isPassenger=riding;
            if(key.equals("strongman")){avatar.leftArmPose=net.minecraft.client.model.HumanoidModel.ArmPose.THROW_TRIDENT;avatar.rightArmPose=net.minecraft.client.model.HumanoidModel.ArmPose.THROW_TRIDENT;}
            if(walking>0){avatar.walkAnimationPos=(float)(ms*.009);avatar.walkAnimationSpeed=walking;}
        }
    }
    static void extract(LevelRenderState state,int scene,ParadeTimeline.Pose p,long ms){
        if(p==null||!PartyParade.near(p))return;float wave=(float)(.45+.36*pulse(ms,.012,0));
        switch(scene){
            case 0->{
                for(int i=0;i<RIDERS.length;i++){
                    double y=i==5?2.48:1.58+.045*Math.abs(pulse(ms,.012,i*.9)),z=HZ[i]+(i==5?.89:-.21);
                    actor(state,ms,"rider_"+i,RIDERS[i],p,HX[i],y,z,0,0,wave,i==5?.34f:1f,true,0,i==0||i==3?"accessory_hat":"");
                }
                actor(state,ms,"strongman","mr_incredible",p,0,0,-16.1,0,-17,1.0f,1.12f,false,.90f,"");
            }
            case 1->actor(state,ms,"cruella","story_cruella",p,0,1.54,0,(float)(18*pulse(ms,.003,0)),0,wave,1.18f,false,0,"");
            case 2->{actor(state,ms,"ursula","story_ursula",p,-.76,1.72,.04,12,-3,wave,1.30f,false,0,"");actor(state,ms,"eric","story_eric",p,.88,1.62,.08,-10,0,wave,1f,false,0,"");}
            case 3->{actor(state,ms,"jafar","story_jafar",p,0,1.17,.57,0,-5,wave,1.12f,false,0,"");actor(state,ms,"jasmine","story_jasmine",p,1.68,1.45,.99,0,8,0.12f,.82f,false,0,"");actor(state,ms,"genie","story_genie",p,-1.92,1.38,.32,19,-8,.18f,.94f,false,0,"");}
            case 4->{actor(state,ms,"hook","hook",p,-.08,2.35,-2.25,0,0,wave,1.07f,false,0,"");actor(state,ms,"tink","story_tink",p,-1.63,1.95+.08*pulse(ms,.008,0),1.77,0,0,wave,.30f,false,0,"");}
            case 5->actor(state,ms,"queen","story_evilqueen",p,0,1.58,-.23,0,-4,wave,1.16f,false,0,"");
            case 7->{actor(state,ms,"nick","nick",p,-.47,.04,.10,8,0,wave,1f,false,.71f,"");actor(state,ms,"robin","story_robinhood",p,.47,.04,-.14,-10,0,wave,1.05f,false,.68f,"");}
            case 8->{actor(state,ms,"facilier","story_facilier",p,0,1.70,.08,(float)(16*pulse(ms,.005,0)),-4,wave,1.20f,false,0,"");for(int i=0;i<3;i++)if(!transformed(i,ms))actor(state,ms,"dancer_"+i,"marcher_"+(char)('a'+i),p,(i-1)*1.68,1.55,1.70,(float)(35*pulse(ms,.009,i)),3,wave,1f,false,.65f,"");}
            default->{}
        }
    }
}
