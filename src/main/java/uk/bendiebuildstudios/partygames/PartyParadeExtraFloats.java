package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.state.level.LevelRenderState;

/** Sculpted, client-only parade vehicles and deterministic decorative choreography. */
final class PartyParadeExtraFloats {
    private static final double LUXO=8,MARVEL=32,STITCH=48,CLAW=64,DEADPOOL=72,WALLE=82,CARS=98,TECH=112,NEMO=128,UP=144,HEROES_SIX=160;
    private static final int BLACK=0xff171b2b,STEEL=0xff566077,SILVER=0xffc2c8d1,GOLD=0xffffc44e,
        CREAM=0xffffead2,CYAN=0xff63e6ff,WHITE=0xfff5f7ff,PINK=0xffff76be;
    private PartyParadeExtraFloats(){}
    private static void box(List<PartyParade.Box> a,double x1,double y1,double z1,double x2,double y2,double z2,int color){
        PartyParade.add(a,x1,y1,z1,x2,y2,z2,color);
    }
    /** x/z center, lower y, width, height, depth. */
    private static void cub(List<PartyParade.Box> a,double x,double y,double z,double w,double h,double d,int color){
        if(w<=0||h<=0||d<=0)return;
        box(a,x-w/2,y,z-d/2,x+w/2,y+h,z+d/2,color);
    }
    private static int blend(int a,int b,double t){
        t=Math.max(0,Math.min(1,t));
        int r=(int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
        int g=(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
        int c=(int)((a&255)*(1-t)+(b&255)*t);
        return 0xff000000|(r<<16)|(g<<8)|c;
    }
    private static double beat(long t,double period,double offset){return .5+.5*Math.sin(2*Math.PI*t/period+offset);}
    private static void wheels(List<PartyParade.Box> a,double halfWidth,double z){
        for(int side:new int[]{-1,1})for(int front:new int[]{-1,1}){
            double x=side*halfWidth,sz=front*z;
            cub(a,x,.08,sz,.55,.59,.72,BLACK);
            cub(a,x+side*.28,.27,sz,.075,.20,.25,STEEL);
            cub(a,x+side*.326,.32,sz,.04,.10,.14,SILVER);
        }
    }
    private static void platform(List<PartyParade.Box> a,double width,double depth,int body,int fascia,int trim,long t){
        double h=width/2,d=depth/2;
        wheels(a,h-.26,d-.84);
        cub(a,0,.34,0,width-.18,.48,depth-.12,body);
        cub(a,0,.80,0,width,.20,depth,fascia);
        cub(a,0,1.00,0,width-.12,.12,depth-.12,trim);
        for(int side:new int[]{-1,1}){
            cub(a,side*(h-.025),.52,0,.09,.10,depth-.4,trim);
            for(double z=-d+.46;z<d-.28;z+=.65){
                int lamp=blend(trim,WHITE,beat(t,1900,z*1.25+side)*.55);
                cub(a,side*(h-.012),.69,z,.10,.125,.18,lamp);
            }
        }
        for(int front:new int[]{-1,1}){
            cub(a,0,.51,front*(d-.02),width-.35,.12,.08,trim);
            for(double x=-h+.45;x<h-.30;x+=.65)cub(a,x,.72,front*(d-.015),.19,.12,.08,blend(trim,WHITE,beat(t,1900,x+front)*.58));
        }
    }
    private static void star(List<PartyParade.Box> a,double x,double y,double z,double size,int color){
        cub(a,x,y,z,size*.34,size,.10,color);
        cub(a,x,y+size*.36,z,size,.32*size,.10,color);
        cub(a,x-size*.29,y+size*.20,z,size*.15,size*.22,.10,color);
        cub(a,x+size*.29,y+size*.20,z,size*.15,size*.22,.10,color);
        cub(a,x-size*.24,y+size*.65,z,size*.15,size*.17,.10,color);
        cub(a,x+size*.24,y+size*.65,z,size*.15,size*.17,.10,color);
    }
    private static void marvel(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.62,6.35,0xff6e1125,0xffe33d52,GOLD,ms);
        cub(a,0,1.12,-2.72,5.10,.24,.62,0xff232640);
        for(int side:new int[]{-1,1}){
            cub(a,side*2.54,1.35,-2.54,.36,2.73,.38,0xff313854);
            cub(a,side*2.54,3.88,-2.54,.58,.24,.58,GOLD);
            for(int j=0;j<6;j++)cub(a,side*(2.34-j*.26),1.64+j*.34,-2.73,.23,.30,.13,
                blend(0xfff04662,GOLD,j/6d));
            star(a,side*2.30,2.60,-2.12,.7,blend(GOLD,WHITE,beat(ms,1800,side)*.55));
            for(int j=0;j<3;j++)star(a,side*2.78,1.18+j*.38,-.18-j*.65,.32,0xfff9d55c);
        }
        cub(a,0,3.77,-2.54,4.5,.20,.24,0xff284986);
        star(a,0,3.85,-2.42,1.2,CYAN);
        // Hero sculptures stand on staggered display plinths, all facing the parade direction.
        cub(a,-1.38,1.12,-1.18,1.85,.36,1.62,0xff435d38);
        cub(a,1.37,1.12,-1.18,1.83,.36,1.60,0xff562838);
        cub(a,-1.40,1.12,1.22,1.65,.24,1.48,0xff423a5a);
        cub(a,1.38,1.12,1.29,1.68,.46,1.42,0xff2c4859);
        hulk(a,-1.38,1.48,-1.13,ms,PartyParade.decorativeGuestWave("marvel_hulk",p.local(-1.38,1.48,-1.13),ms));
        iron(a,1.38,1.48,-1.14,ms);
        starlord(a,-1.38,1.36,1.18,ms);
        rocketRaccoon(a,1.38,1.58,1.28,ms);
        // Comic-art stars along the front and a warm animated floor marquee.
        for(int j=-2;j<=2;j++)star(a,j*.92,.43,3.19,.42,blend(GOLD,WHITE,beat(ms,2200,j)*.52));
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void hulk(List<PartyParade.Box> a,double x,double y,double z,long t){hulk(a,x,y,z,t,0);}
    private static void hulk(List<PartyParade.Box> a,double x,double y,double z,long t,float greeting){
        int green=0xff59aa46,dark=0xff2b6e39,light=0xff8bc960,shorts=0xff5e387e;
        double lift=.065*beat(t,1800,0);
        y+=lift;
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.32,y,z,.55,.48,.63,green);
            cub(a,x+s*.32,y,z+.07,.58,.20,.76,dark);
            cub(a,x+s*.35,y+.48,z,.62,.37,.66,shorts);
        }
        cub(a,x,y+.78,z,1.40,1.13,.82,green);
        cub(a,x,y+.78,z+.25,1.36,.29,.38,shorts);
        cub(a,x,y+1.17,z+.44,1.08,.49,.10,light);
        cub(a,x,y+1.38,z+.36,1.46,.37,.68,green);
        for(int side:new int[]{-1,1}){
            double wave=beat(t,1300,side*1.7);
            if(side>0&&greeting>0)wave=wave*(1-greeting)+greeting*(1.10+.34*Math.sin(t*.015));
            cub(a,x+side*.78,y+1.18,z,.48,.72,.62,green);
            cub(a,x+side*.98,y+.87+wave*.32,z+.12,.55,.62+.18*wave,.64,dark);
            cub(a,x+side*.98,y+.75+wave*.39,z+.22,.50,.36,.51,green);
        }
        cub(a,x,y+1.87,z,.92,.84,.82,green);
        cub(a,x,y+2.56,z,.95,.19,.83,0xff263127);
        cub(a,x-.34,y+2.44,z+.3,.19,.20,.27,0xff263127);
        cub(a,x+.34,y+2.44,z+.3,.19,.20,.27,0xff263127);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.22,y+2.27,z+.423,.25,.11,.055,WHITE);
            cub(a,x+side*.22,y+2.27,z+.454,.095,.11,.04,BLACK);
            cub(a,x+side*.22,y+2.40,z+.44,.30,.10,.06,dark);
        }
        cub(a,x,y+2.02,z+.43,.36,.115,.075,0xff21442d);
        cub(a,x,y+2.07,z+.48,.19,.055,.035,CREAM);
    }
    private static void iron(List<PartyParade.Box> a,double x,double y,double z,long t){
        int red=0xffa91832,bright=0xfff74545,gold=0xffefb83f;
        double lift=.12+.15*beat(t,1700,1);y+=lift;
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.24,y,z,.38,.25,.52,red);
            cub(a,x+s*.24,y+.22,z,.32,.59,.36,gold);
            cub(a,x+s*.24,y+.37,z+.18,.34,.32,.13,bright);
            cub(a,x+s*.24,y-.15,z+.06,.23,.16+.14*beat(t,900,s),.25,blend(CYAN,WHITE,beat(t,1200,s)));
        }
        cub(a,x,y+.76,z,.79,.81,.45,red);
        cub(a,x,y+.91,z+.25,.63,.58,.09,bright);
        cub(a,x,y+1.25,z+.314,.24,.23,.055,blend(0xff28b2e3,WHITE,beat(t,1300,0)));
        cub(a,x,y+1.31,z+.348,.12,.11,.028,WHITE);
        cub(a,x,y+.74,z,.76,.15,.51,gold);
        for(int s:new int[]{-1,1}){
            double arm=beat(t,1700,s*.8);
            cub(a,x+s*.50,y+1.20,z,.29,.37,.37,red);
            cub(a,x+s*.59,y+.89+arm*.17,z+.12,.29,.43,.31,gold);
            cub(a,x+s*.60,y+.75+arm*.23,z+.22,.27,.24,.29,bright);
            cub(a,x+s*.60,y+.81+arm*.23,z+.376,.09,.10,.035,CYAN);
        }
        cub(a,x,y+1.56,z,.62,.71,.62,red);
        cub(a,x,y+1.65,z+.30,.47,.50,.08,gold);
        cub(a,x,y+2.06,z+.21,.57,.19,.20,red);
        for(int s:new int[]{-1,1})cub(a,x+s*.13,y+1.93,z+.357,.20,.075,.035,CYAN);
        cub(a,x,y+1.73,z+.355,.25,.055,.033,0xff563824);
    }
    private static void starlord(List<PartyParade.Box> a,double x,double y,double z,long t){
        int jacket=0xff91384d,jacketLight=0xffc15c60,trousers=0xff38384d,mask=0xff8390a3;
        y+=.04*beat(t,1450,1.3);
        for(int s:new int[]{-1,1}){
            double step=.08*Math.sin(t*.005+s*1.6);
            cub(a,x+s*.20,y,z+step,.34,.24,.46,BLACK);
            cub(a,x+s*.20,y+.2,z+step,.31,.63,.34,trousers);
            cub(a,x+s*.20,y+.48,z+step+.17,.16,.25,.08,0xff697184);
        }
        cub(a,x,y+.80,z,.72,.79,.42,jacket);
        cub(a,x,y+.88,z+.23,.32,.63,.08,0xff35465e);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.27,y+1.16,z+.24,.13,.34,.10,jacketLight);
            cub(a,x+s*.45,y+1.13,z,.25,.42,.32,jacket);
            cub(a,x+s*.51,y+.93+.12*beat(t,1250,s),z+.09,.24,.35,.28,jacketLight);
            cub(a,x+s*.51,y+.81+.12*beat(t,1250,s),z+.15,.22,.19,.24,0xffc28d6c);
        }
        cub(a,x,y+1.55,z,.61,.62,.59,mask);
        cub(a,x,y+2.04,z,.61,.17,.59,0xff765337);
        cub(a,x,y+1.63,z+.28,.53,.26,.12,0xff657487);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.13,y+1.87,z+.313,.21,.12,.06,0xff3a3844);
            cub(a,x+s*.13,y+1.90,z+.354,.15,.055,.025,0xfff35d66);
            cub(a,x+s*.22,y+1.68,z+.30,.12,.14,.11,SILVER);
        }
        cub(a,x,y+1.68,z+.37,.19,.10,.055,0xff3c4350);
        // Decorative jacket/music badge only; no simulated weapon.
        cub(a,x+.04,y+1.34,z+.29,.12,.13,.045,GOLD);
    }
    private static void rocketRaccoon(List<PartyParade.Box> a,double x,double y,double z,long t){
        int fur=0xff94745a,fawn=0xffc8ae8a,dark=0xff453f3b,jump=0xff2f5265,orange=0xffd67a39;
        y+=.04*beat(t,1450,2.1);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.16,y,z,.28,.19,.42,dark);
            cub(a,x+s*.16,y+.18,z,.27,.32,.32,jump);
        }
        cub(a,x,y+.45,z,.57,.56,.38,jump);
        cub(a,x,y+.65,z+.204,.43,.26,.07,orange);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.38,y+.57+beat(t,1450,s)*.13,z,.22,.37,.24,orange);
            cub(a,x+s*.38,y+.48+beat(t,1450,s)*.17,z+.11,.20,.18,.23,fur);
            cub(a,x+s*.30,y+1.50,z,.20,.28,.18,fur);
            cub(a,x+s*.30,y+1.58,z+.09,.11,.17,.04,0xffac786e);
        }
        cub(a,x,y+.99,z,.78,.57,.58,fur);
        cub(a,x,y+1.36,z+.13,.57,.18,.34,fawn);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.20,y+1.24,z+.30,.32,.20,.055,dark);
            cub(a,x+s*.18,y+1.29,z+.334,.10,.075,.03,CREAM);
            cub(a,x+s*.16,y+1.29,z+.351,.06,.075,.02,BLACK);
        }
        cub(a,x,y+1.04,z+.33,.42,.22,.15,fawn);
        cub(a,x,y+1.18,z+.416,.18,.095,.06,BLACK);
        for(int i=0;i<5;i++){
            double xx=x+.16*Math.sin(t*.003+i*.4),zz=z-.30-i*.15,yy=y+.45+i*.09;
            cub(a,xx,yy,zz,.27-i*.015,.25,.24,i%2==0?fur:dark);
        }
    }
    private static void stitch(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.55,6.12,0xff126b9a,0xff42c8d8,0xfff9ca66,ms);
        cub(a,0,1.12,0,4.90,.19,5.38,0xffedc987);
        // Layered wave crests and surf-shaped islands.
        for(int side:new int[]{-1,1}){
            for(int j=0;j<8;j++){
                double z=-2.48+j*.64,phase=beat(ms,2100,j*.68+side);
                cub(a,side*2.45,1.12,z,.39,.28+phase*.37,.56,0xff228fcb);
                cub(a,side*2.38,1.32+phase*.31,z,.24,.10,.52,0xff8fe9f0);
            }
            palm(a,side*2.0,1.31,-1.9,side);
            for(int j=0;j<3;j++)flower(a,side*(1.55+j*.22),1.33,1.68-j*.58,j%2==0?0xfff267b4:0xffef6155);
        }
        cub(a,0,1.31,.05,2.05,.20,2.48,0xfff1a54c);
        cub(a,0,1.51,.05,1.89,.08,2.35,0xffffe18b);
        cub(a,0,1.51,.05,.17,.09,2.24,0xff26afc5);
        stitchFigure(a,0,1.60,.07,ms,PartyParade.decorativeGuestWave("stitch",p.local(0,1.60,.07),ms));
        for(int j=-2;j<=2;j++)flower(a,j*.76,1.30,2.58,j%2==0?PINK:0xffff755d);
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void palm(List<PartyParade.Box> a,double x,double y,double z,int side){
        for(int i=0;i<5;i++){
            cub(a,x+side*i*.07,y+i*.39,z+i*.035,.31,.43,.31,i%2==0?0xff9c6a41:0xffba8753);
        }
        double tx=x+side*.28,ty=y+1.95,tz=z+.14;
        cub(a,tx,ty,tz,.48,.25,.48,0xff39895e);
        for(int d:new int[]{-1,1}){
            for(int i=1;i<=3;i++){
                double drop=ty+.13-i*.09;
                cub(a,tx+d*i*.31,drop,tz,.39,.18,.38,0xff52ad62);
                cub(a,tx,drop,tz+d*i*.31,.38,.18,.39,0xff64c56e);
            }
        }
        cub(a,tx,ty-.035,tz+.30,.25,.22,.24,0xff6d4730);
    }
    private static void flower(List<PartyParade.Box> a,double x,double y,double z,int color){
        cub(a,x,y,z,.11,.27,.11,0xff348e55);
        cub(a,x,y+.18,z,.42,.12,.17,color);
        cub(a,x,y+.18,z,.17,.12,.42,color);
        cub(a,x,y+.31,z,.15,.075,.15,0xffffd658);
    }
    private static void stitchFigure(List<PartyParade.Box> a,double x,double y,double z,long t,float greeting){
        int blue=0xff287bc7,light=0xff70c8f1,dark=0xff194a91,pink=0xffdf93bb;
        y+=.075*beat(t,1600,0);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.43,y,z+.22,.67,.37,.65,blue);
            cub(a,x+s*.43,y+.05,z+.48,.61,.20,.20,light);
            for(int i=-1;i<=1;i++)cub(a,x+s*.43+i*.14,y+.08,z+.60,.05,.10,.055,0xffcaebf1);
        }
        cub(a,x,y+.32,z,1.50,1.04,.93,blue);
        cub(a,x,y+.51,z+.45,1.05,.63,.11,light);
        for(int s:new int[]{-1,1}){
            double wave=beat(t,1400,s*1.3);
            if(s>0&&greeting>0)wave=wave*(1-greeting)+greeting*(1.55+.45*Math.sin(t*.015));
            cub(a,x+s*.83,y+.79,z,.38,.57,.52,blue);
            cub(a,x+s*.98,y+.66+wave*.22,z+.12,.43,.43,.47,light);
            for(int i=-1;i<=1;i++)cub(a,x+s*.98+i*.11,y+.71+wave*.22,z+.36,.05,.10,.05,CREAM);
        }
        cub(a,x,y+1.31,z,1.70,1.10,1.19,blue);
        cub(a,x,y+2.28,z-.05,1.45,.20,1.03,blue);
        cub(a,x,y+1.53,z+.58,1.37,.56,.10,light);
        for(int s:new int[]{-1,1}){
            double ear=beat(t,1700,s*2);
            cub(a,x+s*.89,y+1.85,z-.04,.45,.40,.41,blue);
            cub(a,x+s*1.16,y+1.85+ear*.20,z-.04,.44,.62,.33,blue);
            cub(a,x+s*1.41,y+1.97+ear*.30,z-.04,.35,.51,.27,blue);
            cub(a,x+s*1.33,y+1.99+ear*.28,z+.12,.38,.39,.055,pink);
            cub(a,x+s*.40,y+1.87,z+.62,.43,.36,.07,dark);
            cub(a,x+s*.40,y+1.90,z+.662,.34,.28,.038,BLACK);
            cub(a,x+s*.47,y+2.05,z+.684,.12,.10,.024,WHITE);
        }
        cub(a,x,y+1.67,z+.69,.44,.24,.18,dark);
        cub(a,x,y+1.64,z+.80,.31,.16,.10,BLACK);
        cub(a,x,y+1.49,z+.645,.73,.10,.06,dark);
        cub(a,x-.14,y+1.48,z+.68,.08,.07,.032,CREAM);
        cub(a,x+.14,y+1.48,z+.68,.08,.07,.032,CREAM);
        cub(a,x-.20,y+2.37,z,.20,.20,.22,dark);
        cub(a,x,y+2.42,z-.05,.21,.19,.23,dark);
        cub(a,x+.20,y+2.37,z,.20,.20,.22,dark);
        for(int i=0;i<3;i++)cub(a,x+.15*Math.sin(t*.004+i),y+.41+i*.11,z-.46-i*.14,.28,.25,.23,dark);
    }
    private static void clawVehicle(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.22,5.94,0xff3c2d76,0xff7773d7,0xffffd958,ms);
        cub(a,0,1.12,0,4.61,.18,5.18,0xff76c4d8);
        // Open-framed arcade crane: sight lines remain clear instead of opaque fake glass.
        for(int s:new int[]{-1,1})for(int e:new int[]{-1,1}){
            cub(a,s*2.27,1.30,e*2.48,.24,3.83,.24,0xff628bc7);
            cub(a,s*2.27,4.94,e*2.48,.52,.29,.52,GOLD);
            for(int i=0;i<5;i++)cub(a,s*2.41,1.75+i*.62,e*2.48,.09,.21,.18,blend(CYAN,WHITE,beat(ms,2000,i+e)*.5));
        }
        for(int s:new int[]{-1,1}){
            cub(a,s*2.27,4.96,0,.25,.25,5.13,0xff4a62a7);
            cub(a,0,4.96,s*2.48,4.77,.25,.24,0xff4a62a7);
            cub(a,s*2.30,1.30,0,.13,.16,4.75,GOLD);
        }
        cub(a,0,4.98,-.20,.92,.26,1.02,STEEL);
        cub(a,0,5.24,-.20,.56,.15,.76,SILVER);
        cub(a,0,1.29,-1.55,1.42,.12,1.40,0xffeef0c9);
        // Three individual aliens look on from separate illuminated podiums.
        for(int i=0;i<3;i++){
            double x=(i-1)*1.40,z=1.12+(i==1?.35:0);
            cub(a,x,1.30,z,1.18,.18,1.17,0xff476e91);
            alien(a,x,1.48,z,ms,i);
        }
        cub(a,0,1.28,2.60,3.10,.75,.40,0xff47438f);
        cub(a,0,1.79,2.74,2.70,.23,.22,0xffb4eef0);
        for(int i=-3;i<=3;i++)cub(a,i*.37,1.45,2.82,.17,.17,.08,blend(0xfffcbf50,CYAN,beat(ms,1800,i)));
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void alien(List<PartyParade.Box> a,double x,double y,double z,long ms,int index){
        int green=0xff85d75a,deep=0xff4aa83d,blue=0xff3466ba,collar=0xffab95de;
        y+=.055*beat(ms,1400,index*2.1);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.17,y,z+.04,.29,.24,.36,0xff21449a);
            cub(a,x+side*.31,y+.42+beat(ms,1600,index+side)*.12,z,.22,.36,.25,blue);
            cub(a,x+side*.34,y+.34+beat(ms,1600,index+side)*.16,z+.06,.22,.18,.23,green);
        }
        cub(a,x,y+.22,z,.63,.51,.43,blue);
        cub(a,x,y+.69,z,.71,.13,.48,collar);
        cub(a,x,y+.80,z,.95,.54,.66,green);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.51,y+.93,z,.22,.22,.24,green);
            cub(a,x+side*.62,y+.97,z,.13,.14,.18,deep);
        }
        for(int j=-1;j<=1;j++){
            cub(a,x+j*.25,y+1.03,z+.34,.20,.19,.055,WHITE);
            cub(a,x+j*.25,y+1.06,z+.372,.09,.10,.025,BLACK);
        }
        cub(a,x,y+.89,z+.35,.33,.07,.06,deep);
        cub(a,x,y+1.33,z,.075,.17,.075,green);
        cub(a,x,y+1.49,z,.17,.17,.17,deep);
        cub(a,x,y+.48,z+.232,.14,.14,.05,GOLD);
    }
    private static void deadpoolVehicle(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,4.55,5.25,0xff601423,0xffc52a42,0xffc5c7d0,ms);
        cub(a,0,1.12,0,3.95,.17,4.57,0xff4a1f2c);
        cub(a,0,1.29,.15,1.83,.19,1.83,0xffbb2e41);
        cub(a,0,1.47,.15,1.69,.09,1.69,SILVER);
        for(int side:new int[]{-1,1}){
            cub(a,side*1.76,1.29,-1.65,.32,2.70,.34,0xff252132);
            cub(a,side*1.76,3.74,-1.65,.53,.35,.49,0xffbd2f42);
            star(a,side*1.60,2.12,-1.38,.58,blend(0xfff15b71,WHITE,beat(ms,2100,side)*.65));
        }
        cub(a,0,1.32,-2.18,3.60,2.00,.26,0xff28212c);
        // A large graphic red-and-black mask, built as an original geometric relief.
        cub(a,0,1.58,-2.018,1.64,1.38,.10,0xffce2f43);
        for(int side:new int[]{-1,1}){
            cub(a,side*.43,1.76,-1.95,.50,.78,.095,BLACK);
            cub(a,side*.43,2.08,-1.89,.29,.13,.035,WHITE);
        }
        for(int j=-2;j<=2;j++)cub(a,j*.70,1.30,2.36,.28,.16,.12,blend(0xfffa4057,WHITE,beat(ms,1600,j)));
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void deadpoolFigure(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,boolean held,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();double y=0;int red=0xffbb2638,redLight=0xffec3d54,black=0xff242330;
        for(int s:new int[]{-1,1}){
            cub(a,s*.20,y,0,.30,.23,.43,black);
            cub(a,s*.20,y+.20,0,.29,.68,.33,red);
            cub(a,s*.20,y+.43,.16,.28,.25,.09,black);
        }
        cub(a,0,y+.85,0,.71,.75,.44,red);
        for(int s:new int[]{-1,1}){
            cub(a,s*.27,y+1.06,.233,.19,.44,.07,black);
            cub(a,s*.44,y+1.20,0,.25,.39,.29,red);
            double wave=held?.16:beat(ms,1500,s)*.12;
            cub(a,s*.52,y+.95+wave,.09,.25,.39,.27,black);
            cub(a,s*.52,y+.82+wave,.16,.25,.20,.24,redLight);
        }
        cub(a,0,y+.85,0,.75,.16,.49,black);
        cub(a,0,y+.88,.27,.18,.10,.04,SILVER);
        cub(a,0,y+1.54,0,.63,.60,.58,redLight);
        for(int s:new int[]{-1,1}){
            cub(a,s*.175,y+1.68,.29,.24,.33,.075,black);
            cub(a,s*.17,y+1.78,.338,.17,.075,.026,WHITE);
        }
        // Crossed display-only toy katanas on the back. No item entity or weapon action.
        for(int side:new int[]{-1,1})for(int i=0;i<12;i++){
            double x=side*(-.39+i*.075),sy=y+.64+i*.095;
            cub(a,x,sy,-.32,.115,.13,.09,i<9?black:SILVER);
        }
        for(int side:new int[]{-1,1}){
            cub(a,side*.41,y+1.74,-.32,.19,.11,.11,GOLD);
            cub(a,side*.46,y+1.85,-.32,.115,.17,.095,black);
        }
        PartyParade.draw(ctx,stack,p,a);
    }
    private static PartyParadeClawMotion.Point point(ParadeTimeline.Pose p){
        return p==null?null:new PartyParadeClawMotion.Point(p.x(),p.y(),p.z(),p.yaw());
    }
    private static ParadeTimeline.Pose pose(PartyParadeClawMotion.Point p){
        return p==null?null:new ParadeTimeline.Pose(p.x(),p.y(),p.z(),p.yaw());
    }
    private static void crane(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose carrier,
                              PartyParadeClawMotion.Transfer transfer,long ms){
        if(carrier==null||transfer==null||transfer.gripper()==null)return;
        ParadeTimeline.Pose grip=pose(transfer.gripper()),pivot=carrier.local(0,5.32,-.20);
        double dx=grip.x()-pivot.x(),dz=grip.z()-pivot.z(),length=Math.hypot(dx,dz);
        double top=Math.max(pivot.y(),grip.y()+.25);
        float yaw=length<.02?carrier.yaw():(float)Math.toDegrees(Math.atan2(-dx,dz));
        if(top>pivot.y()+.02){
            var riser=new ArrayList<PartyParade.Box>();cub(riser,0,0,0,.26,top-pivot.y(),.27,SILVER);
            PartyParade.draw(ctx,stack,pivot,riser);
        }
        ParadeTimeline.Pose beamPose=new ParadeTimeline.Pose(pivot.x(),top,pivot.z(),yaw);
        var beam=new ArrayList<PartyParade.Box>();
        cub(beam,0,-.12,length/2,.26,.25,length+.25,STEEL);
        cub(beam,0,.115,length/2,.14,.075,length+.16,SILVER);
        for(double i=.35;i<length;i+=.72)cub(beam,0,-.13,i,.31,.10,.14,blend(GOLD,WHITE,beat(ms,2000,i)*.45));
        PartyParade.draw(ctx,stack,beamPose,beam);
        var claw=new ArrayList<PartyParade.Box>();
        double cable=Math.max(.08,top-grip.y());
        cub(claw,0,.13,0,.075,Math.max(.075,cable-.13),.075,STEEL);
        cub(claw,0,cable-.12,0,.44,.27,.44,GOLD);
        cub(claw,0,.02,0,.42,.22,.42,SILVER);
        double spread=transfer.gripping()?.31:.50;
        for(int s:new int[]{-1,1}){
            cub(claw,s*spread,.025,0,.18,.17,.18,STEEL);
            cub(claw,s*(spread+.10),-.20,0,.17,.25,.16,SILVER);
            cub(claw,s*(spread+.01),-.28,0,.20,.10,.16,SILVER);
        }
        for(int s:new int[]{-1,1}){
            cub(claw,0,.025,s*spread,.17,.17,.18,STEEL);
            cub(claw,0,-.20,s*(spread+.10),.16,.25,.17,SILVER);
            cub(claw,0,-.28,s*(spread+.01),.16,.10,.20,SILVER);
        }
        PartyParade.draw(ctx,stack,grip,claw);
    }
    private static void wallE(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.34,6.1,0xff785032,0xffc88c39,0xfff3c770,ms);
        cub(a,0,1.12,0,4.80,.18,5.50,0xffb18a61);
        for(int side:new int[]{-1,1}){
            for(int i=0;i<4;i++){
                double zz=-2.34+i*.61;
                cub(a,side*2.03,1.30,zz,.75,.57,.57,i%2==0?0xff805f47:0xff9b7854);
                cub(a,side*2.03,1.86,zz,.58,.07,.49,0xffd0b18b);
                if(i%2==0)cub(a,side*2.08,1.94,zz,.47,.33,.45,0xff99774d);
            }
            star(a,side*1.92,3.14,-2.57,.65,blend(GOLD,WHITE,beat(ms,1800,side)*.55));
        }
        cub(a,0,1.30,-2.51,2.85,.22,.44,STEEL);
        for(int i=-2;i<=2;i++)cub(a,i*.48,1.52,-2.51,.32,1.2+Math.abs(i)*.26,.32,0xff725e52);
        // Rust-yellow little recycler robot with broad treads and binocular eyes.
        wallRobot(a,-.58,1.30,.58,ms);
        eve(a,1.37,1.88,-.53,ms);
        // Green seedling in a worn boot planter at the front.
        cub(a,1.36,1.30,1.93,.56,.21,.79,0xff71492f);
        cub(a,1.36,1.49,1.75,.56,.46,.48,0xff87583c);
        cub(a,1.36,1.94,1.75,.42,.055,.37,0xff594c35);
        cub(a,1.36,1.99,1.75,.075,.40,.075,0xff3a9a49);
        cub(a,1.18,2.22,1.75,.34,.095,.17,0xff64bf67);
        cub(a,1.53,2.37,1.75,.33,.09,.18,0xff8bd06e);
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void wallRobot(List<PartyParade.Box> a,double x,double y,double z,long t){
        int ochre=0xffc88b35,yellow=0xffe5b34e,rust=0xff94623a,dark=0xff3b3e48;
        for(int side:new int[]{-1,1}){
            double tx=x+side*.66;
            cub(a,tx,y,z,.45,.60,1.16,dark);
            cub(a,tx,y+.10,z,.37,.43,.96,STEEL);
            for(int i=0;i<5;i++){
                cub(a,tx,y+.01,z-.48+i*.24,.54,.105,.13,dark);
                cub(a,tx,y+.52,z-.48+i*.24,.54,.105,.13,dark);
            }
            cub(a,tx+side*.23,y+.22,z+.34,.06,.19,.20,SILVER);
        }
        cub(a,x,y+.57,z,1.18,1.04,1.05,ochre);
        cub(a,x,y+.63,z+.55,1.10,.82,.13,yellow);
        cub(a,x,y+.94,z+.625,.67,.27,.055,0xff524737);
        for(int i=-2;i<=2;i++)cub(a,x+i*.11,y+1.02,z+.662,.055,.10,.035,0xffe4c77b);
        cub(a,x,y+.68,z+.63,.94,.13,.055,rust);
        for(int side:new int[]{-1,1}){
            double wave=beat(t,1700,side);
            cub(a,x+side*.62,y+1.01,z,.20,.28,.38,STEEL);
            cub(a,x+side*.81,y+1.00+wave*.16,z+.14,.30,.22,.60,ochre);
            cub(a,x+side*.82,y+1.01+wave*.16,z+.51,.36,.19,.29,SILVER);
            cub(a,x+side*.98,y+1.02+wave*.16,z+.58,.09,.17,.17,dark);
        }
        cub(a,x,y+1.61,z,.22,.38,.26,STEEL);
        cub(a,x,y+1.99,z,.90,.16,.35,yellow);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.34,y+2.00,z+.13,.63,.48,.51,rust);
            cub(a,x+side*.34,y+2.06,z+.39,.50,.36,.10,SILVER);
            cub(a,x+side*.34,y+2.11,z+.454,.35,.25,.055,BLACK);
            cub(a,x+side*.34,y+2.18,z+.484,.18,.13,.026,blend(CYAN,WHITE,beat(t,2300,side)*.40));
        }
    }
    private static void eve(List<PartyParade.Box> a,double x,double y,double z,long t){
        y+=.19*beat(t,2100,1.8);
        cub(a,x,y+.06,z,.61,.47,.60,WHITE);
        cub(a,x,y+.44,z,.77,.79,.76,WHITE);
        cub(a,x,y+1.16,z,.83,.60,.80,WHITE);
        cub(a,x,y+1.27,z+.405,.67,.35,.11,BLACK);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.15,y+1.38,z+.471,.16,.105,.037,CYAN);
            cub(a,x+side*.46,y+.43+.13*beat(t,1800,side),z,.19,.64,.30,0xffe8f3fb);
        }
        cub(a,x,y+.05,z,.25,.12,.30,blend(CYAN,WHITE,beat(t,1700,1)));
    }
    private static void cars(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.58,6.3,0xff382737,0xffd83241,0xffffc449,ms);
        cub(a,0,1.12,0,4.98,.17,5.62,0xff3f414c);
        for(int i=0;i<10;i++)cub(a,0,1.296,-2.50+i*.56,.085,.035,.30,0xffece6d7);
        for(int x=0;x<12;x++)for(int z=0;z<2;z++)cub(a,-2.25+x*.405,1.30,2.41+z*.23,.40,.035,.225,(x+z)%2==0?WHITE:BLACK);
        for(int s:new int[]{-1,1}){
            cub(a,s*2.44,1.29,-2.35,.25,2.38,.25,STEEL);
            for(int j=0;j<3;j++)for(int k=0;k<3;k++)
                cub(a,s*2.44+(j-1)*.24,3.03+k*.23,-2.35,.23,.22,.075,(j+k)%2==0?WHITE:BLACK);
            for(int i=0;i<3;i++){
                double z=-1.24+i*1.20; cub(a,s*2.30,1.30,z,.36,.08,.36,WHITE);
                cub(a,s*2.30,1.38,z,.24,.32,.24,0xffed7b3b);cub(a,s*2.30,1.56,z,.13,.17,.13,WHITE);
            }
        }
        lightning(a,-1.24,1.30,.91,ms);
        mater(a,1.24,1.30,-.76,ms);
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void carWheels(List<PartyParade.Box> a,double x,double y,double z,double w,double d,int rim){
        for(int s:new int[]{-1,1})for(int e:new int[]{-1,1}){
            double xx=x+s*w,zz=z+e*d;
            cub(a,xx,y,zz,.40,.48,.54,BLACK);
            cub(a,xx+s*.212,y+.09,zz,.07,.28,.32,rim);
            cub(a,xx+s*.258,y+.16,zz,.045,.13,.15,SILVER);
        }
    }
    private static void lightning(List<PartyParade.Box> a,double x,double y,double z,long t){
        int red=0xffdc253a,bright=0xfff34d49,gold=0xffffd44f;
        y+=.045*beat(t,1000,.3);
        carWheels(a,x,y,z,.84,.87,red);
        cub(a,x,y+.25,z,1.58,.51,2.56,red);
        cub(a,x,y+.34,z+1.10,1.64,.34,.59,bright);
        cub(a,x,y+.65,z+.72,1.47,.31,.98,bright);
        cub(a,x,y+.72,z-.31,1.19,.60,1.10,red);
        cub(a,x,y+.79,z+.24,1.10,.43,.10,0xffc9eafa);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.26,y+.90,z+.300,.38,.28,.055,WHITE);
            cub(a,x+s*.26,y+.95,z+.335,.16,.17,.026,0xff297ec8);
            cub(a,x+s*.23,y+.99,z+.351,.075,.11,.019,BLACK);
            cub(a,x+s*.80,y+.50,z,.055,.16,1.12,gold);
            for(int i=0;i<4;i++)cub(a,x+s*.828,y+.48-i*.055,z+.23+i*.12,.045,.14,.24,gold);
            cub(a,x+s*.50,y+.51,z+1.413,.26,.14,.05,WHITE);
        }
        cub(a,x,y+.34,z+1.427,.74,.10,.035,0xff393136);
        cub(a,x,y+.41,z+1.448,.43,.055,.022,CREAM);
        cub(a,x,y+.92,z-1.08,1.41,.15,.32,red);
        cub(a,x,y+.72,z-1.10,1.18,.22,.12,bright);
        // Original pixel-style number plate on the hood, evokes the familiar race car livery.
        int[][] nine={{1,1,1},{1,0,1},{1,1,1},{0,0,1},{1,1,1}},five={{1,1,1},{1,0,0},{1,1,1},{0,0,1},{1,1,1}};
        int[][][] ds={nine,five};for(int d=0;d<2;d++)for(int r=0;r<5;r++)for(int c=0;c<3;c++)if(ds[d][r][c]!=0)
            cub(a,x-.37+d*.43+c*.11,y+.966,z+.88-r*.095,.105,.023,.09,gold);
    }
    private static void mater(List<PartyParade.Box> a,double x,double y,double z,long t){
        int brown=0xff95643f,rust=0xff744d37,light=0xffb38759;
        y+=.035*beat(t,1300,1.7);
        carWheels(a,x,y,z,.78,.83,STEEL);
        cub(a,x,y+.23,z,1.49,.57,2.48,brown);
        cub(a,x,y+.37,z+1.11,1.48,.44,.53,rust);
        cub(a,x,y+.68,z+.68,1.21,.36,.74,light);
        cub(a,x,y+.65,z-.08,1.22,.83,.94,brown);
        cub(a,x,y+.92,z+.40,1.09,.47,.11,0xffbbdddb);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.25,y+1.01,z+.464,.37,.27,.055,WHITE);
            cub(a,x+s*.25,y+1.04,z+.496,.15,.17,.032,0xff65ad8b);
            cub(a,x+s*.21,y+1.08,z+.514,.08,.11,.018,BLACK);
            cub(a,x+s*.51,y+.65,z+1.39,.25,.19,.07,SILVER);
        }
        cub(a,x,y+.39,z+1.396,.70,.16,.065,BLACK);
        for(int s:new int[]{-1,1})cub(a,x+s*.13,y+.48,z+1.435,.21,.18,.065,CREAM);
        cub(a,x,y+.79,z-.85,.19,.77,.19,STEEL);
        cub(a,x,y+1.53,z-.60,.22,.17,.70,STEEL);
        cub(a,x,y+1.29,z-.93,.09,.31,.09,SILVER);
        cub(a,x+.08,y+1.23,z-.93,.23,.10,.13,SILVER);
    }
    private static void tech(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms,double progress){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        int circuit=0xff22566c,power=0xffff4d61;
        platform(a,5.54,6.18,0xff222b44,0xff425b91,0xff61e3d4,ms);
        cub(a,0,1.12,0,4.94,.18,5.60,0xff344d63);
        for(int side:new int[]{-1,1}){
            cub(a,side*2.35,1.30,-1.95,.18,2.6,.20,STEEL);
            cub(a,side*2.35,3.88,-1.95,.62,.45,.47,circuit);
            for(int j=0;j<3;j++)cub(a,side*2.35,3.92+j*.10,-1.705,.40,.065,.065,blend(CYAN,WHITE,beat(ms,1800,j+side)*.6));
            for(int j=0;j<7;j++)cub(a,side*(1.56+j*.11),1.303,-2.0+j*.62,.07,.035,.26,blend(CYAN,WHITE,beat(ms,1700,j)*.42));
        }
        cub(a,0,1.30,0,.94,.62,.91,BLACK);cub(a,0,1.91,0,1.14,.16,1.08,STEEL);
        double phase=ParadeTechMotion.phase(progress,PartyParade.mainLength(),PartyParade.speed());
        double press=ParadeTechMotion.press(phase),approach=ParadeTechMotion.approach(phase);
        double pressed=.24-.155*press;
        cub(a,0,2.06,0,.80,pressed,.80,blend(0xffb21e3c,power,beat(ms,1300,0)*.55));
        cub(a,0,2.06+pressed,.0,.64,.055,.64,power);
        double jostle=ParadeTechMotion.jostle(phase);
        phineas(a,-1.28+.16*Math.sin(ms*.007)*jostle,1.30,-.20,ms,jostle);
        ferb(a,1.28+.15*Math.sin(ms*.007+2)*jostle,1.30,-.20,ms,jostle);
        hiro(a,.0,1.30,1.35-.23*approach,ms,approach,press);
        // Rack of little luminous graphic launch points; actual artwork rises individually.
        for(int j=0;j<9;j++)cub(a,-1.60+j*.40,1.31,-2.39,.23,.17,.30,blend(0xff3c8393,CYAN,beat(ms,1900,j)));
        PartyParade.draw(ctx,stack,p,a);
        skyText(ctx,stack,p,ms,phase);
    }
    private static void phineas(List<PartyParade.Box> a,double x,double y,double z,long ms,double jostle){
        int skin=0xfff2b180,shirt=0xffff8a37,pants=0xff4e83b9;
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.17,y,z,.28,.20,.42,BLACK);
            cub(a,x+s*.17,y+.18,z,.26,.44,.30,pants);
        }
        cub(a,x,y+.61,z,.64,.69,.38,shirt);
        for(int i=0;i<3;i++)cub(a,x,y+.69+i*.21,z+.20,.62,.095,.055,0xffffd278);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.40,y+1.04,z,.23,.30,.26,shirt);
            cub(a,x+s*.48,y+.85+.12*beat(ms,1000,s)*jostle,z+.10,.20,.30,.23,skin);
        }
        cub(a,x,y+1.30,z,.66,.55,.52,skin);
        cub(a,x+.23,y+1.43,z+.22,.44,.25,.17,skin);
        cub(a,x+.40,y+1.45,z+.29,.31,.16,.11,skin);
        for(int s:new int[]{-1,1})cub(a,x+s*.14,y+1.58,z+.275,.17,.16,.055,WHITE);
        cub(a,x+.12,y+1.61,z+.307,.075,.09,.033,BLACK);
        cub(a,x-.13,y+1.61,z+.307,.075,.09,.033,BLACK);
        for(int i=0;i<3;i++)cub(a,x-.22+i*.19,y+1.85+i*.045,z-.08,.16,.18,.36,0xffd95b29);
    }
    private static void ferb(List<PartyParade.Box> a,double x,double y,double z,long ms,double jostle){
        int skin=0xffefd1aa,shirt=0xfff3eccd,pants=0xff755aab;
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.16,y,z,.26,.20,.41,BLACK);
            cub(a,x+s*.16,y+.19,z,.27,.69,.29,pants);
        }
        cub(a,x,y+.86,z,.61,.66,.36,shirt);
        cub(a,x,y+.78,z,.61,.16,.40,pants);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.37,y+1.30,z,.21,.27,.23,shirt);
            cub(a,x+s*.40,y+.94+.14*beat(ms,1000,s*2)*jostle,z+.12,.19,.42,.22,skin);
        }
        cub(a,x,y+1.52,z,.48,.77,.44,skin);
        cub(a,x-.13,y+1.82,z+.21,.45,.20,.17,skin);
        cub(a,x-.29,y+1.86,z+.26,.29,.13,.12,skin);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.11,y+2.02,z+.23,.155,.17,.055,WHITE);
            cub(a,x+s*.11,y+2.05,z+.263,.063,.09,.032,BLACK);
        }
        for(int i=0;i<4;i++)cub(a,x-.21+i*.14,y+2.28+(i%2)*.07,z,.15,.22,.45,0xff439d51);
    }
    private static void hiro(List<PartyParade.Box> a,double x,double y,double z,long ms,double reach,double press){
        int skin=0xffe2b18d,hood=0xff394b86,navy=0xff23314d;
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.17,y,z,.29,.21,.44,BLACK);
            cub(a,x+s*.17,y+.18,z,.28,.51,.32,navy);
        }
        cub(a,x,y+.67,z,.68,.73,.42,hood);
        cub(a,x,y+.82,z+.226,.37,.44,.065,0xff6945a4);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.42,y+1.12,z,.23,.32,.28,hood);
            cub(a,x+s*.49,y+.90+.11*beat(ms,1300,s),z+.10,.22,.41,.26,hood);
            cub(a,x+s*.49,y+.82+.11*beat(ms,1300,s),z+.15,.21,.16,.22,skin);
        }
        if(reach>.001){
            // The reaching arm retracts as smoothly as the button rises.
            cub(a,x-.31,y+1.16-.07*press,z-.34*reach,.23,.27,.58*reach,hood);
            cub(a,x-.29,y+1.13-.10*press,z-.67*reach,.21,.19,.32*reach,skin);
        }
        cub(a,x,y+1.39,z,.64,.63,.57,skin);
        cub(a,x,y+1.90,z-.01,.68,.20,.62,0xff252631);
        for(int i=0;i<4;i++)cub(a,x-.26+i*.17,y+1.87+(i%2)*.09,z+.21,.18,.19,.22,0xff252631);
        for(int s:new int[]{-1,1}){
            cub(a,x+s*.14,y+1.73,z+.29,.17,.12,.047,WHITE);
            cub(a,x+s*.14,y+1.75,z+.319,.075,.08,.022,BLACK);
        }
    }
    private static void skyText(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms,double progress){
        var a=new ArrayList<PartyParade.Box>();
        var pixels=PartyParadeSkyText.pixels();double spacing=.42,center=(PartyParadeSkyText.width()-1)/2d;
        // Billboard orientation keeps the completed formation readable from both sidewalks.
        // All lights still depart their actual rack positions and stop at fixed glyph-grid points.
        var camera=ctx.levelState().cameraRenderState.pos;
        double dx=camera.x-p.x(),dz=camera.z-p.z();
        float yaw=Math.hypot(dx,dz)<.01?p.yaw():(float)Math.toDegrees(Math.atan2(-dx,dz));
        var skyPose=new ParadeTimeline.Pose(p.x(),p.y(),p.z(),yaw);
        var worldAxes=new ParadeTimeline.Pose(p.x(),p.y(),p.z(),0);
        for(int i=0;i<pixels.size();i++){
            var arrival=ParadeTechMotion.light(i,pixels.size(),progress);if(arrival==null)continue;
            var pixel=pixels.get(i);double q=arrival.progress();
            var target=skyPose.local((pixel.column()-center)*spacing,8.2+pixel.row()*spacing,.12);
            var launch=p.local(-1.62+(i%9)*.40,1.58,-2.38);
            double x=target.x()-p.x(),y=target.y()-p.y(),z=target.z()-p.z();
            double launchX=launch.x()-p.x(),launchY=launch.y()-p.y(),launchZ=launch.z()-p.z();
            double bx=launchX+(x-launchX)*q,by=launchY+(y-launchY)*q,bz=launchZ+(z-launchZ)*q;
            if(q<.999){
                by+=Math.sin(Math.PI*q)*.62;
                // A few purely decorative light trail beads, no simulated physical device.
                for(int k=1;k<=2;k++){
                    double tq=Math.max(0,Math.min(1,q+(arrival.returning()?1:-1)*k*.035)),tx=launchX+(x-launchX)*tq,ty=launchY+(y-launchY)*tq+Math.sin(Math.PI*tq)*.62,tz=launchZ+(z-launchZ)*tq;
                    double bead=.072*arrival.opacity()/k;
                    if(bead>.001)cub(a,tx,ty,tz,bead,bead,bead,0xff70cce4);
                }
            }
            int glow=blend(0xff48d6f1,WHITE,.48+beat(ms,3200,pixel.letter()*.30)*.30);
            double size=arrival.opacity();
            if(size>.001){cub(a,bx,by,bz,.22*size,.22*size,.22*size,glow);
                cub(a,bx,by+.048*size,bz,.25*size,.12*size,.25*size,WHITE);}

        }
        PartyParade.draw(ctx,stack,worldAxes,a);
    }

    // Pixel-sculpted underwater diorama; all motion is local to the float.
    private static void nemo(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms,double progress){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.7,5.9,0xff0c607c,0xff167d9c,0xff75e7ef,ms);
        cub(a,0,1.12,0,5.48,.21,5.68,0xff77c8bd);
        for(int side:new int[]{-1,1})for(int j=0;j<5;j++){
            if(side==1)continue; // clear the ice runner lane
            double x=side*(2.02+.30*(j%2)),z=-2.19+j*1.10;
            int coral=new int[]{0xffe76596,0xffffb246,0xffa681d8,0xff6de3aa,0xffed846e}[j];
            cub(a,x,1.34,z,.57,.30,.47,0xff997eb2);
            double h=.36+.20*(j%3);
            cub(a,x,1.59,z,.18,h,.19,coral);
            cub(a,x-.23,1.65+h*.45,z,.33,.14,.16,coral);
            cub(a,x-.32,1.72+h*.42,z,.13,.31,.15,coral);
            cub(a,x+.23,1.74+h*.25,z,.33,.14,.16,coral);
            cub(a,x+.33,1.79+h*.20,z,.12,.30,.15,coral);
            // Rising bubble lights, deliberately bounded by the deck footprint.
            double b=(ms/1700d+j*.29+(side+1)*.31)%1;
            cub(a,x-.12,1.9+b*2.15,z+.11,.11,.11,.11,0xffd7fcff);
        }
        // All fish sculptures face front, with painted eyes on both sides.
        reefFish(a,-.92,2.18+.32*beat(ms,2200,0),.88,1.1,0xffff8d36,0xfffcf3d6,true,ms);
        reefFish(a,.92,2.02+.32*beat(ms,2500,2),-1.31,1.0,0xff386cd4,0xffffd546,false,ms);
        reefFish(a,-1.05,1.67+.17*beat(ms,2500,4),-1.65,.60,0xffff7935,0xfffcf3d6,true,ms);
        // Sea grass bends from side to side with a low-amplitude wave.
        for(int j=0;j<11;j++){
            double x=-1.7+j*.34,z=2.43-(j%2)*.30;
            for(int k=0;k<5;k++)
                cub(a,x+Math.sin(ms*.003+j+k*.4)*k*.028,1.34+k*.13,z,.095,.16,.10,0xff3d9c65);
        }
        iceQueen(a,ms,progress);
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void reefFish(List<PartyParade.Box> a,double x,double y,double z,double scale,int body,int band,boolean clown,long t){
        double swim=Math.sin(t*.005+x)*.15*scale;
        double w=.76*scale,h=.92*scale,d=1.56*scale;
        cub(a,x,y+.10*scale,z,w,h,d,body);
        cub(a,x,y+.22*scale,z+.48*scale,w*.94,h*.66,.78*scale,body);
        cub(a,x,y+.23*scale,z-.73*scale,w*.78,h*.65,.42*scale,body);
        cub(a,x+swim,y+.09*scale,z-1.01*scale,.22*scale,1.02*scale,.38*scale,band);
        cub(a,x+swim*.6,y+.09*scale,z-.90*scale,.24*scale,.95*scale,.20*scale,body);
        cub(a,x,y+.92*scale,z-.12*scale,.24*scale,.31*scale,.52*scale,body);
        for(int side:new int[]{-1,1}){
            for(double b:clown?new double[]{-.45,.23}:new double[]{-.11}){
                cub(a,x+side*(w/2+.008),y+.095*scale,z+b*scale,.039*scale,.94*scale,.33*scale,BLACK);
                cub(a,x+side*(w/2+.03),y+.11*scale,z+b*scale,.039*scale,.91*scale,.22*scale,band);
            }
            cub(a,x+side*w*.495,y+.65*scale,z+.56*scale,.052*scale,.25*scale,.23*scale,CREAM);
            cub(a,x+side*w*.53,y+.70*scale,z+.60*scale,.045*scale,.15*scale,.12*scale,BLACK);
            // The little clownfish fin is intentionally asymmetric.
            double fin=clown&&side==1?.14:.34;
            cub(a,x+side*(w*.51+fin*scale*.30),y+.17*scale,z+.10*scale,fin*scale,.23*scale,.39*scale,body);
            if(!clown)cub(a,x+side*w*.53,y+.23*scale,z-.27*scale,.048*scale,.16*scale,.61*scale,BLACK);
        }
        cub(a,x,y+.42*scale,z+d*.51,.22*scale,.044*scale,.045*scale,0xff713d3c);
    }
    private static void up(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.65,5.85,0xff4b925e,0xff7dc577,0xfff5d889,ms);
        cub(a,0,1.12,0,5.4,.23,5.61,0xff87bd70);
        double y=1.78+.11*Math.sin(ms*.0024);
        // The tiny Victorian cottage rides just above a garden platform.
        cub(a,0,y,-.46,3.52,.17,3.36,0xff8d6451);
        cub(a,0,y+.16,-.61,3.35,2.13,2.82,0xfff5cf75);
        for(int j=0;j<8;j++){
            double r=y+.30+j*.23;
            cub(a,-1.68,r,-.61,.055,.045,2.80,0xffdca95f);
            cub(a,1.68,r,-.61,.055,.045,2.80,0xffdca95f);
            cub(a,0,r,.808,3.32,.043,.05,0xffdca95f);
        }
        cub(a,-.03,y+.16,.84,1.00,1.78,.11,0xff6d9369);
        cub(a,-.03,y+.25,.92,.76,1.62,.09,0xff8fb77d);
        cub(a,.22,y+1.04,.99,.10,.1,.04,GOLD);
        for(int side:new int[]{-1,1}){
            cub(a,side*1.06,y+.83,.85,.74,.81,.10,0xfff5f4dd);
            cub(a,side*1.06,y+.93,.91,.58,.61,.07,0xff86b8e7);
            cub(a,side*1.06,y+.93,.96,.06,.61,.04,CREAM);
            cub(a,side*1.06,y+1.20,.96,.58,.055,.04,CREAM);
            cub(a,side*1.69,y+.68,-.55,.10,.84,.82,CREAM);
            cub(a,side*1.75,y+.79,-.55,.065,.62,.62,0xff82b9e8);
            cub(a,side*1.80,y+.78,-.55,.045,.64,.06,CREAM);
            cub(a,side*1.80,y+1.07,-.55,.045,.06,.64,CREAM);
            cub(a,side*1.52,y+.11,1.41,.12,1.82,.12,CREAM);
            cub(a,side*1.52,y+.11,2.38,.12,1.82,.12,CREAM);
            cub(a,side*1.52,y+.58,1.90,.10,.10,.98,CREAM);
            for(int j=0;j<5;j++)cub(a,side*1.52,y+.18,1.49+j*.18,.08,.42,.07,CREAM);
        }
        cub(a,0,y-.01,1.65,3.28,.18,1.81,0xffba8060);
        for(int j=0;j<9;j++)cub(a,0,y+2.00+j*.135,-.61,3.79-j*.39,.17,3.16,0xff7695a3);
        cub(a,0,y+1.90,1.73,3.48,.15,1.73,0xff7c9caa);
        // Chimney, porch flowers and steps supply detail to either sidewalk view.
        cub(a,1.02,y+2.33,-1.52,.45,.91,.44,0xffaa715c);
        cub(a,1.02,y+3.15,-1.52,.56,.15,.55,0xff855447);
        for(int i=0;i<3;i++)cub(a,0,y-.12-i*.12,2.36+i*.15,1.2,.14,.36,0xffc49e83);
        for(int side:new int[]{-1,1}){
            cub(a,side*1.1,y+.15,2.23,.43,.29,.42,0xffae6651);
            for(int j=0;j<3;j++)cub(a,side*1.1+(j-1)*.12,y+.42+(j%2)*.10,2.23,.16,.21,.16,j==1?GOLD:PINK);
        }
        carl(a,.72,y+.18,1.69,ms);
        int[] colors={0xffe94e65,0xffffa43e,0xfff5e55c,0xff74cd5d,0xff45badf,0xff7569d8,0xffe887ce,0xff9be5fa};
        // Layered irregular balloon arrangement, each with a short highlight and converging tether.
        for(int i=0;i<28;i++){
            int layer=i<10?0:i<21?1:2;
            int n=layer==0?10:layer==1?11:7,index=layer==0?i:layer==1?i-10:i-21;
            double angle=2*Math.PI*index/n+layer*.61;
            double radius=layer==0?1.43:layer==1?1.66:1.09;
            double bx=Math.cos(angle)*radius+.075*Math.sin(ms*.0018+i*.5);
            double bz=Math.sin(angle)*radius-.73;
            double by=y+3.40+layer*.75+.13*Math.sin(ms*.0025+i);
            int c=colors[(i*5+layer)%colors.length];
            balloon(a,bx,by,bz,c);
            double ty=y+2.92;
            // Fine stepped cords converge to the roof instead of floating detached.
            for(int j=0;j<12;j++){
                double f=j/12d;
                cub(a,bx*f,ty+(by-.03-ty)*f,-.62+(bz+.62)*f,.033,.17,.033,0xff7c6356);
            }
        }
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void balloon(List<PartyParade.Box> a,double x,double y,double z,int c){
        for(int j=0;j<6;j++){
            double w=new double[]{.27,.47,.60,.62,.51,.31}[j];
            cub(a,x,y+j*.115,z,w,.116,w,c);
        }
        cub(a,x-.16,y+.39,z+.285,.115,.15,.042,blend(c,WHITE,.70));
        cub(a,x,y-.06,z,.10,.085,.10,c);
    }
    private static void carl(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int skin=0xffe7ba99,hair=0xffe4e4e3,suit=0xff694d45;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.125,y,z,.22,.17,.31,0xff322e2b);
            cub(a,x+side*.125,y+.16,z,.20,.33,.24,0xff625957);
        }
        cub(a,x,y+.47,z,.53,.53,.32,suit);
        cub(a,x,y+.65,z+.17,.16,.30,.04,CREAM);
        cub(a,x,y+.76,z+.20,.26,.08,.045,0xff2c2525);
        cub(a,x,y+1.01,z,.46,.44,.44,skin);
        cub(a,x,y+1.41,z,.47,.11,.45,hair);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.21,y+1.29,z,.10,.18,.40,hair);
            cub(a,x+side*.12,y+1.18,z+.235,.21,.16,.035,BLACK);
            cub(a,x+side*.12,y+1.21,z+.26,.151,.105,.035,0xffbcc8d2);
            cub(a,x+side*.11,y+1.24,z+.283,.05,.052,.025,BLACK);
        }
        cub(a,x,y+1.19,z+.245,.10,.045,.04,BLACK);
        cub(a,x,y+1.13,z+.258,.10,.10,.075,skin);
        // His left sleeve hangs low; right hand sweeps above his shoulder.
        cub(a,x-.34,y+.50,z,.18,.44,.22,suit);
        cub(a,x-.34,y+.43,z,.15,.14,.18,skin);
        double wave=Math.sin(ms*.006);
        cub(a,x+.35,y+.75,z,.19,.29,.22,suit);
        for(int j=0;j<5;j++){
            double f=j/4d;
            cub(a,x+.38+wave*.18*f,y+.98+f*.26,z+.025,.16,.095,.18,j==4?skin:suit);
        }
    }


    private static double smooth(double v){v=Math.max(0,Math.min(1,v));return v*v*(3-2*v);}
    private static double phase(double progress,double lo,double hi){return smooth((progress-lo)/(hi-lo));}
    // One theatrical sequence over the whole Nemo route. All ice, motion and snow are visual-only.
    private static void iceQueen(List<PartyParade.Box> a,long ms,double progress){
        double p=Math.max(0,Math.min(1,progress));
        double x=1.90,z=-2.28,y=1.61;
        double run=phase(p,.05,.25),climb=phase(p,.25,.48),surf=phase(p,.48,.68);
        z+=1.32*run+1.88*climb+1.43*surf;
        x-=.52*surf;
        y+=1.23*climb-.98*surf;
        double hop=p>.25&&p<.48?.16*Math.abs(Math.sin((p-.25)/.23*Math.PI*5)):0;
        y+=hop;
        // Stepping path progressively freezes as the runner reaches each section.
        int ice=0xffb1effa,glint=0xffe5fbff;
        for(int i=0;i<9;i++){
            double start=.055+i*.020;
            if(p<start)continue;
            double q=phase(p,start,start+.032);
            double iz=-2.32+i*.165;
            cub(a,1.90,1.345,iz,.79*q,.105,.20,ice);
            cub(a,1.70,1.455,iz,.14*q,.035,.14,glint);
        }
        for(int i=0;i<6;i++){
            double start=.235+i*.032;
            if(p<start)continue;
            double q=phase(p,start,start+.016),iz=-.97+i*.36,top=1.53+i*.23;
            // Each stair grows under the jumper, with clear edges and frosted caps.
            cub(a,1.90,1.35,iz,.78*q,(top-1.35)*q,.39,0xff70cedd);
            cub(a,1.90,1.35+(top-1.35)*q,iz,.83*q,.11,.43,ice);
        }
        if(p>=.48){
            double q=surf;
            for(int i=0;i<8;i++){
                double f=i/7d;if(f>q+.10)continue;
                double iz=.92+1.43*f,ix=1.90-.52*f,iy=2.77-.98*f;
                cub(a,ix,iy-.17,iz,.85,.13,.33,0xff8bdce9);
                cub(a,ix,iy-.04,iz,.76,.055,.34,glint);
            }
            // An unmistakable little ice skate/surf plate carries her to the prow.
            cub(a,x,y-.075,z,.86,.12,.87,0xffb4eff8);
            cub(a,x,y+.045,z+.24,.75,.10,.37,glint);
        }
        queenFigure(a,x,y+.06,z,ms,p);
        if(p>=.68){
            // A star-like harmless magical bloom expands from crossed hands.
            double q=phase(p,.74,.84);
            double fade=1-phase(p,.89,.98);
            if(q>0&&fade>0){
                for(int k=0;k<16;k++){
                    double angle=k*Math.PI/8,reach=q*(.52+(k%3)*.24);
                    double u=x+Math.cos(angle)*reach;
                    double v=z+.28+Math.sin(angle)*reach*.57;
                    double lift=y+1.05+q*(.16+(k%4)*.13);
                    double sz=(.07+(k%3)*.04)*fade;
                    cub(a,u,lift,v,sz,sz,sz,k%3==0?glint:ice);
                    cub(a,u,lift+.07,v,sz*.42,.16*fade,sz*.42,glint);
                }
                cub(a,x,y+1.12,z+.36,.29*fade,.29*fade,.29*fade,glint);
            }
            // Drift snow across the whole float, synchronized from elapsed time, not RNG state.
            double fall=phase(p,.79,.87);
            for(int k=0;k<38;k++){
                double f=(ms*.00020+k*.618033988749895)%1;
                double sx=((k*37)%101/100d-.5)*5.04+.08*Math.sin(ms*.002+k);
                double sz=((k*67)%103/102d-.5)*5.28+.07*Math.cos(ms*.0018+k);
                double sy=1.42+(1-f)*4.55;
                double size=(.032+(k%3)*.021)*fall;
                cub(a,sx,sy,sz,size,size,size,glint);
            }
        }
    }
    private static void queenFigure(List<PartyParade.Box> a,double x,double y,double z,long ms,double p){
        int skin=0xfff3cbb9,blond=0xfff3e6a8,dress=0xff72cde7,light=0xffc4f0ff,cape=0xffa0e5f3;
        double gait=p>.05&&p<.48?Math.sin(ms*.012)*.095:0;
        boolean surfing=p>=.48&&p<.68;
        for(int side:new int[]{-1,1}){
            double foot=z+side*gait;
            cub(a,x+side*.085,y,foot,.13,.095,.22,0xffe5f9ff);
            cub(a,x+side*.085,y+.08,foot,.12,.30,.15,0xff84d7ed);
        }
        cub(a,x,y+.17,z,.49,.24,.38,dress);
        cub(a,x,y+.40,z,.39,.26,.33,dress);
        cub(a,x,y+.67,z,.29,.37,.25,dress);
        cub(a,x,y+.88,z+.14,.25,.12,.055,light);
        cub(a,x,y+1.02,z,.28,.08,.24,skin);
        // Cape follows behind, with pale crystalline decorative hem.
        for(int j=0;j<5;j++){
            double sway=Math.sin(ms*.004+j*.7)*.035*j;
            cub(a,x+sway,y+.79-j*.12,z-.15-j*.062,.35+j*.04,.146,.09,cape);
        }
        cub(a,x,y+1.10,z,.34,.36,.30,skin);
        cub(a,x,y+1.39,z-.014,.37,.10,.32,blond);
        cub(a,x-.13,y+1.24,z-.13,.16,.25,.13,blond);
        for(int j=0;j<6;j++)
            cub(a,x-.12-.025*j,y+1.20-.093*j,z+.09,.125,.11,.13,j%2==0?blond:0xffdfca87);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.074,y+1.28,z+.159,.052,.047,.028,0xff4687c5);
        }
        for(int j=0;j<3;j++)cub(a,x+(j-1)*.09,y+1.49-(j==1?0:.04),z,.054,.060,.061,light);
        for(int side:new int[]{-1,1}){
            double cross=phase(p,.68,.74)*(1-phase(p,.83,.88));
            double open=surfing?.23:.075;
            double handX=x+side*(.21+open)*(1-cross)-side*.09*cross;
            double handY=y+.69+(surfing?.19:0)+.30*cross;
            double handZ=z+.03+.30*cross+side*gait;
            for(int j=0;j<5;j++){
                double f=j/4d;
                cub(a,x+side*.18+(handX-x-side*.18)*f,y+.94+(handY-y-.94)*f,z+(handZ-z)*f,.105,.115,.10,j==4?skin:light);
            }
        }
    }
    // A modular sculptural parade deck: pieces rise into steps and a giant hand.
    private static void heroesSix(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms,double progress){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.75,5.95,0xff262837,0xff42394d,0xffd15f74,ms);
        cub(a,0,1.12,0,5.50,.19,5.73,0xff22273b);
        int dark=0xff282b39,mid=0xff484a57,metal=0xff697183;
        for(int i=0;i<13;i++)for(int j=0;j<11;j++){
            if((i+j)%2==0)continue;
            double bx=-2.45+i*.405,bz=-2.49+j*.49;
            double bob=.04*beat(ms,1300,i*.64+j*.32);
            cub(a,bx,1.25+bob,bz,.29,.12,.31,(i+j)%4==0?metal:mid);
        }
        double r=Math.max(0,Math.min(1,progress));
        double walk=phase(r,.12,.61),wave=phase(r,.64,.73);
        double hiroX=-1.28,hiroZ=-2.05+2.76*walk,hiroY=1.49+1.22*walk;
        // Dark modules settle into the six-step path just ahead of each footfall.
        for(int i=0;i<7;i++){
            double st=.045+i*.060;
            double form=phase(r,st,st+.07);
            if(form<=0)continue;
            double z=-2.12+i*.455,h=1.48+i*.205;
            for(int col=0;col<4;col++)for(int row=0;row<=i;row++){
                double x=hiroX-.40+col*.267;
                double y=1.29+row*.205;
                double q=phase(form,(col+row%2)*.055,.90);
                if(q>.01)cub(a,x+(1-q)*(.33*Math.sin(col+row)),y-(1-q)*.19,z,.245*q,.195*q,.43,(row+col)%3==0?metal:dark);
            }
            cub(a,hiroX,h-.025,z,1.05*form,.08,.44,mid);
        }
        hiroWalker(a,hiroX,hiroY+.06,hiroZ,ms,walk,wave);
        baymax(a,1.32,1.31,.75,ms);
        // The hand is explicitly a decorative sculpture: smaller dark modules make each segment.
        double lift=phase(r,.45,.67);
        if(lift>.001){
            double sway=Math.sin(ms*.0052)*wave;
            double hx=-.28+sway*.12,hy=1.9+lift*.86,hz=-1.89;
            microBrick(a,hx,hy,hz,1.30,.77,.57,metal,.19);
            microBrick(a,hx,hy-.65,hz,.64,.68,.46,dark,.18);
            for(int f=0;f<4;f++){
                double fx=hx-.48+f*.32,fy=hy+.69,fh=(f==0?.77:f==1?1.07:f==2?1.14:.90)*lift;
                for(int j=0;j<6;j++){
                    double t=j/5d;
                    microBrick(a,fx+sway*.23*t,fy+fh*t,hz+.055*t,.25,.20,.38,mid,.20);
                }
            }
            for(int j=0;j<5;j++){
                double t=j/4d;
                microBrick(a,hx-.59-t*.38,hy+.34+t*.36,hz+.06,.27,.21,.38,mid,.20);
            }
        }
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void microBrick(List<PartyParade.Box> a,double x,double y,double z,double w,double h,double d,int c,double size){
        int nx=Math.max(1,(int)Math.ceil(w/size)),ny=Math.max(1,(int)Math.ceil(h/size)),nz=Math.max(1,(int)Math.ceil(d/size));
        // Small gaps and alternating gray tints make the assembled object readable as tiny modules.
        double sx=w/nx,sy=h/ny,sz=d/nz;
        for(int j=0;j<ny;j++)for(int i=0;i<nx;i++)for(int k=0;k<nz;k++){
            int tint=blend(c,0xffa4acb5,((i*3+j*5+k)%4)*.055);
            cub(a,x-w/2+(i+.5)*sx,y+j*sy,z-d/2+(k+.5)*sz,sx*.88,sy*.91,sz*.88,tint);
        }
    }
    private static void hiroWalker(List<PartyParade.Box> a,double x,double y,double z,long ms,double walk,double wave){
        int suit=0xff544782,deep=0xff252638,accent=0xffbb4c62,skin=0xffd7a382;
        double stride=walk>0&&walk<1?Math.sin(ms*.013)*.14:0;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.12,y,z+side*stride,.23,.12,.32,deep);
            cub(a,x+side*.12,y+.11,z+side*stride*.56,.22,.38,.23,suit);
        }
        cub(a,x,y+.45,z,.51,.55,.35,suit);
        cub(a,x,y+.60,z+.18,.31,.30,.05,deep);
        cub(a,x,y+.70,z+.216,.15,.12,.04,accent);
        cub(a,x,y+1.0,z,.38,.40,.35,skin);
        cub(a,x,y+1.32,z-.015,.42,.14,.37,deep);
        cub(a,x-.11,y+1.26,z+.15,.22,.15,.07,deep);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.085,y+1.21,z+.18,.049,.045,.025,deep);
            cub(a,x+side*.29,y+.84,z,.16,.25,.20,suit);
        }
        cub(a,x-.29,y+.54,z,.16,.29,.19,suit);
        cub(a,x-.29,y+.49,z,.14,.12,.16,accent);
        double sway=Math.sin(ms*.0052)*wave;
        for(int j=0;j<5;j++){
            double f=j/4d;
            cub(a,x+.30+sway*.18*f,y+.66+wave*.53*f,z+.04,.15,.12,.18,j==4?accent:suit);
        }
    }
    private static void baymax(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int white=0xfff3f3f7,shadow=0xffd4dbe8,eye=0xff181e2c;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.36,y,z+.12,.56,.37,.68,white);
            cub(a,x+side*.36,y+.28,z,.50,.60,.58,shadow);
        }
        cub(a,x,y+.73,z,1.17,.30,.85,shadow);
        cub(a,x,y+.95,z,1.40,.80,1.03,white);
        cub(a,x,y+1.73,z,1.20,.37,.90,white);
        cub(a,x,y+2.04,z,.91,.18,.76,white);
        cub(a,x,y+2.19,z,.98,.50,.72,white);
        cub(a,x,y+2.64,z,.83,.14,.59,white);
        for(int side:new int[]{-1,1}){
            double arm=.08*beat(ms,1800,side);
            cub(a,x+side*.73,y+1.53,z,.38,.49,.57,white);
            cub(a,x+side*.88,y+.94+arm,z+.035,.49,.76,.51,white);
            cub(a,x+side*.88,y+.83+arm,z+.08,.39,.18,.40,shadow);
            cub(a,x+side*.22,y+2.43,z+.365,.10,.10,.035,eye);
        }
        cub(a,x,y+2.467,z+.38,.44,.025,.026,eye);
        cub(a,x-.23,y+1.72,z+.53,.12,.12,.035,0xffb0b9c6);
    }


    /** Harmless lamp and ball mascots are independent decorative render geometry. */
    private static String luxoSession="";
    private static net.minecraft.world.phys.Vec3 luxoTarget;
    private static long luxoGreetingAt=-1;
    private static void luxo(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        var camera=ctx.levelState().cameraRenderState.pos;
        double yaw=Math.toRadians(p.yaw()),dx=camera.x-p.x(),dz=camera.z-p.z();
        double cameraSide=Math.cos(yaw)*dx+Math.sin(yaw)*dz;
        double cameraAhead=-Math.sin(yaw)*dx+Math.cos(yaw)*dz;
        String sid=PartyParade.sessionId();
        if(!luxoSession.equals(sid)){luxoSession=sid;luxoTarget=null;luxoGreetingAt=-1;}
        if(luxoGreetingAt<0){
            var target=PartyParade.greetingTarget("luxo",p,0,8);
            if(target!=null){
                double tx=target.x-p.x(),tz=target.z-p.z();
                double lateral=Math.cos(yaw)*tx+Math.sin(yaw)*tz,forward=-Math.sin(yaw)*tx+Math.cos(yaw)*tz;
                if(Math.abs(lateral)>=2.9&&Math.abs(lateral)<=8&&forward>=-.6&&forward<=4.8){
                    luxoTarget=target;luxoGreetingAt=ms;
                }
            }
        }
        double cycle=luxoGreetingAt>=0?Math.max(0,Math.min(1,(ms-luxoGreetingAt)/2400d)):0;
        double targetSide=0,targetAhead=0;
        if(luxoTarget!=null){
            double tx=luxoTarget.x-p.x(),tz=luxoTarget.z-p.z();
            targetSide=Math.cos(yaw)*tx+Math.sin(yaw)*tz;
            targetAhead=-Math.sin(yaw)*tx+Math.cos(yaw)*tz;
        }
        double near=smooth(1-Math.abs(targetAhead-.8)/5.6);
        double side=Math.signum(targetSide);
        // One stable, optional gesture per show. The selected target is latched once.
        // The decorative sphere stops short; no collision or server interaction.
        double greet=luxoTarget!=null&&cycle<1?near:0;
        double advance=phase(cycle,.08,.38)*(1-phase(cycle,.52,.88));
        double shift=side*Math.min(2.1,Math.max(0,Math.abs(targetSide)-2.05))*advance*greet;
        double ballX=Math.max(-2.45,Math.min(2.45,.58+shift)),ballZ=.82+.34*Math.sin(ms*.0012);
        if(luxoTarget!=null&&cycle<1&&Math.hypot(targetSide-ballX,targetAhead-ballZ)<1.65){
            ballX=Math.max(-2.45,Math.min(2.45,targetSide-Math.copySign(1.67,targetSide)));
            if(Math.hypot(targetSide-ballX,targetAhead-ballZ)<1.65)ballX=targetSide<=0?2.45:-2.45;
        }
        // Preserve clearance even when a viewer steps into the rolling lane.
        if(Math.hypot(cameraSide-ballX,cameraAhead-ballZ)<1.65){
            double away=Math.signum(ballX-cameraSide);
            if(away==0)away=cameraSide<0?1:-1;
            ballX=Math.max(-2.45,Math.min(2.45,cameraSide+away*1.67));
            if(Math.hypot(cameraSide-ballX,cameraAhead-ballZ)<1.65)
                ballX=cameraSide<=0?2.45:-2.45;
        }
        double hop=.12*Math.abs(Math.sin(ms*.0063))+.55*Math.sin(Math.PI*phase(cycle,.35,.63))*greet;
        double ballY=.92+hop;
        luxoBall(a,ballX,ballY,ballZ,ms*.0033,-shift/.82);
        luxoLamp(a,-1.05,-1.42,ballX,ballZ,ms,greet*advance);
        PartyParade.draw(ctx,stack,p,a);
    }
    private static boolean starPixel(double y,double z){
        double angle=Math.atan2(z,y),radius=Math.hypot(y,z);
        double sector=(angle+Math.PI*2+Math.PI/5)%(Math.PI*2/5)-Math.PI/5;
        // Five-point star silhouette, rendered as colored facets on the toy ball.
        double edge=.22+(.43-.22)*(1-Math.abs(sector)/(Math.PI/5));
        return radius<=edge;
    }
    private static void luxoBall(List<PartyParade.Box> a,double x,double y,double z,double roll,double sidRoll){
        int yellow=0xfff8cc44,blue=0xff3a6aad,red=0xffe2424b;
        double unit=.169,r=.84;
        double cr=Math.cos(roll),sr=Math.sin(roll),cs=Math.cos(sidRoll),ss=Math.sin(sidRoll);
        for(int i=-5;i<=5;i++)for(int j=-5;j<=5;j++)for(int k=-5;k<=5;k++){
            double u=i*unit,v=j*unit,w=k*unit,d=Math.sqrt(u*u+v*v+w*w);
            // Draw only the shell of the chunky rounded toy, reducing per-frame work.
            if(d>r||d<r-unit*1.52)continue;
            int c=Math.abs(w)<.15?blue:yellow;
            if(Math.abs(u)>.66&&starPixel(v,w))c=red;
            // Rotate the colored surface with the roll while maintaining a round shell.
            double vy=v*cr-w*sr,vz=v*sr+w*cr;
            double rx=u*cs-vy*ss,ry=u*ss+vy*cs;
            cub(a,x+rx,y+ry-unit*.54,z+vz,unit*1.06,unit*1.06,unit*1.06,c);
        }
    }
    private static void luxoLamp(List<PartyParade.Box> a,double x,double z,double targetX,double targetZ,long ms,double greet){
        int milk=0xffeeeef4,gray=0xffa5a8b5,dark=0xff6c7483,shine=0xfffff3bf;
        double cycle=(ms%1200)/1200d;
        double lift=.33*Math.sin(Math.PI*phase(cycle,.14,.80));
        double crouch=.20*beat(ms,1200,0);
        double baseY=.08+lift;
        // Rounded desk-lamp base with shadow-colored rim.
        cub(a,x,baseY,z,.78,.13,.62,dark);
        cub(a,x,baseY+.09,z,.85,.16,.58,milk);
        cub(a,x,baseY+.15,z,.61,.12,.73,milk);
        cub(a,x,baseY+.22,z,.27,.21,.28,gray);
        double vx=targetX-x,vz=targetZ-z,n=Math.max(.1,Math.hypot(vx,vz));
        vx/=n;vz/=n;
        double elbowX=x-vx*.34,elbowZ=z-vz*.34,elbowY=baseY+1.02-crouch;
        double headX=x+vx*(.24+.15*greet),headZ=z+vz*(.24+.15*greet),headY=baseY+1.67-crouch*.62;
        luxoStrut(a,x,baseY+.34,z,elbowX,elbowY,elbowZ,milk,.115);
        luxoStrut(a,x+.12,baseY+.34,z,elbowX+.12,elbowY,elbowZ,gray,.083);
        luxoStrut(a,elbowX,elbowY,elbowZ,headX,headY,headZ,milk,.115);
        luxoStrut(a,elbowX+.12,elbowY,elbowZ,headX+.12,headY,headZ,gray,.083);
        cub(a,elbowX,elbowY-.12,elbowZ,.26,.24,.27,dark);
        cub(a,elbowX+.025,elbowY-.085,elbowZ,.22,.18,.22,gray);
        cub(a,headX,headY-.08,headZ,.25,.19,.28,gray);
        // The tilted bell shade flares towards the ball, with a lit inner face.
        double gaze=.30+.14*greet;
        for(int j=0;j<6;j++){
            double f=j/5d,radius=.16+.20*f;
            double cx=headX+vx*f*.53,cy=headY-f*gaze,cz=headZ+vz*f*.53;
            for(int k=0;k<12;k++){
                double angle=k*Math.PI/6;
                double px=cx-vz*Math.cos(angle)*radius;
                double py=cy+Math.sin(angle)*radius*.78;
                double pz=cz+vx*Math.cos(angle)*radius;
                cub(a,px,py-.063,pz,.15,.135,.15,j==5?gray:milk);
            }
        }
        double cx=headX+vx*.535,cy=headY-gaze,cz=headZ+vz*.535;
        cub(a,cx,cy-.15,cz,.28,.29,.28,shine);
        cub(a,cx+vx*.10,cy-.057,cz+vz*.10,.10,.11,.10,WHITE);
    }
    private static void luxoStrut(List<PartyParade.Box> a,double x,double y,double z,double x2,double y2,double z2,int c,double w){
        int pieces=Math.max(2,(int)Math.ceil(Math.sqrt((x2-x)*(x2-x)+(y2-y)*(y2-y)+(z2-z)*(z2-z))/.075));
        for(int j=0;j<=pieces;j++){
            double f=j/(double)pieces;
            cub(a,x+(x2-x)*f,y+(y2-y)*f-w*.5,z+(z2-z)*f,w,w,w,c);
        }
    }


    // Compact walking acts between the larger vehicles. Each group stays in a bounded street footprint.
    private static void pooh(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int fur=0xffe8b94d,lit=0xfff1c660,red=0xffc94242;
        double g=Math.sin(ms*.009)*.12;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.22,y,z+side*g,.37,.22,.47,fur);
            cub(a,x+side*.22,y+.20,z+side*g*.6,.32,.40,.34,fur);
        }
        cub(a,x,y+.51,z,.80,.35,.67,fur);
        cub(a,x,y+.72,z,.91,.41,.75,red);
        cub(a,x,y+1.08,z,.75,.21,.64,red);
        cub(a,x,y+1.27,z,.67,.59,.65,lit);
        cub(a,x,y+1.41,z+.34,.47,.26,.15,fur);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.27,y+1.78,z,.22,.20,.21,fur);
            cub(a,x+side*.11,y+1.61,z+.34,.065,.066,.04,BLACK);
            cub(a,x+side*.49,y+.77+side*g,z+.03,.25,.40,.31,red);
            cub(a,x+side*.49,y+.58+side*g,z+.15,.24,.24,.26,fur);
        }
        cub(a,x,y+1.52,z+.43,.12,.09,.065,BLACK);
        // The small honey crock is held securely rather than dropped into the street.
        cub(a,x+.52,y+.46+g,z+.31,.34,.34,.33,0xff93764c);
        cub(a,x+.52,y+.73+g,z+.31,.31,.09,.30,GOLD);
        cub(a,x+.52,y+.79+g,z+.31,.26,.055,.24,0xfff6d478);
    }
    private static void jiminy(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int green=0xff86ae58,coat=0xff405a87,vest=0xffffc780;
        double g=Math.sin(ms*.012)*.055;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.08,y,z+side*g,.13,.08,.21,0xff3e393d);
            cub(a,x+side*.08,y+.07,z+side*g*.5,.11,.22,.13,0xff687c57);
            cub(a,x+side*.21,y+.33,z,.10,.19,.12,coat);
            cub(a,x+side*.21,y+.27,z+.02,.09,.09,.12,green);
        }
        cub(a,x,y+.27,z,.31,.32,.22,coat);
        cub(a,x,y+.34,z+.115,.13,.18,.045,vest);
        cub(a,x,y+.59,z,.28,.26,.27,green);
        cub(a,x,y+.83,z,.42,.065,.34,coat);
        cub(a,x,y+.89,z,.31,.23,.27,coat);
        cub(a,x,y+.91,z+.005,.32,.045,.28,vest);
        for(int side:new int[]{-1,1})cub(a,x+side*.058,y+.69,z+.14,.033,.045,.025,BLACK);
        cub(a,x+.24,y+.07,z+.08,.034,.50,.035,0xff6d5541);
    }
    private static void mike(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int green=0xffa4c953,dark=0xff6c9c35,eye=0xffdcebd6;
        double g=Math.sin(ms*.011)*.15;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.23,y,z+side*g,.28,.15,.38,dark);
            cub(a,x+side*.22,y+.12,z+side*g*.4,.17,.58,.17,green);
            cub(a,x+side*.43,y+1.70,z,.13,.19,.16,CREAM);
            cub(a,x+side*.66,y+.91+side*g,z,.16,.67,.17,green);
            cub(a,x+side*.66,y+.74+side*g,z+.07,.18,.16,.18,dark);
        }
        cub(a,x,y+.62,z,.81,.23,.73,green);
        cub(a,x,y+.81,z,1.12,.69,.93,green);
        cub(a,x,y+1.46,z,.87,.25,.75,green);
        cub(a,x,y+1.04,z+.49,.72,.60,.10,WHITE);
        cub(a,x,y+1.12,z+.555,.37,.39,.07,0xff6da87e);
        cub(a,x,y+1.21,z+.60,.17,.21,.055,BLACK);
        cub(a,x+.055,y+1.33,z+.635,.055,.055,.025,WHITE);
        cub(a,x,y+.86,z+.48,.44,.085,.07,BLACK);
        for(int j=0;j<4;j++)cub(a,x-.13+j*.087,y+.90,z+.52,.066,.04,.035,eye);
    }
    private static void sully(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int fur=0xff58b5cd,light=0xff93d3dc,spots=0xff7869a8;
        double g=Math.sin(ms*.0084+1)*.15;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.31,y,z+side*g,.51,.20,.61,fur);
            cub(a,x+side*.31,y+.18,z+side*g*.46,.43,.58,.43,fur);
            cub(a,x+side*.75,y+.81+side*g,z,.36,.81,.42,fur);
            cub(a,x+side*.77,y+.71+side*g,z+.07,.38,.25,.41,light);
        }
        cub(a,x,y+.67,z,1.26,.52,.83,fur);
        cub(a,x,y+1.11,z,1.47,.68,.87,fur);
        cub(a,x,y+.97,z+.46,.73,.77,.10,light);
        cub(a,x,y+1.74,z,.91,.65,.66,fur);
        cub(a,x,y+1.78,z+.37,.68,.23,.16,light);
        cub(a,x,y+1.90,z+.47,.18,.12,.06,0xff675b83);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.22,y+2.11,z+.34,.13,.11,.05,WHITE);
            cub(a,x+side*.20,y+2.13,z+.38,.054,.071,.025,BLACK);
            cub(a,x+side*.39,y+2.32,z,.25,.23,.26,CREAM);
            cub(a,x+side*.48,y+2.48,z,.16,.20,.19,CREAM);
            for(int i=0;i<3;i++)
                cub(a,x+side*.55,y+.88+i*.28,z+.445,.17+(i%2)*.11,.19,.045,spots);
        }
        for(int i=0;i<5;i++)
            cub(a,x+.20*Math.sin(i*.8),y+.71-i*.035,z-.47-i*.19,.30-i*.035,.23-i*.02,.23, i%2==0?fur:spots);
    }
    private static void olaf(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int snow=0xfff7fbff,shade=0xffcbdfe8,twig=0xff86623c;
        double g=Math.sin(ms*.010)*.076;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.19,y,z+side*g,.34,.17,.43,snow);
            luxoStrut(a,x+side*.35,y+.75,z,x+side*.64,y+1.03+side*g,z+.11,twig,.075);
            luxoStrut(a,x+side*.64,y+1.03+side*g,z+.11,x+side*.74,y+1.16+side*g,z+.16,twig,.055);
        }
        cub(a,x,y+.12,z,.69,.52,.63,snow);
        cub(a,x,y+.61,z,.55,.44,.52,snow);
        cub(a,x,y+1.02,z,.54,.60,.57,snow);
        cub(a,x,y+1.55,z,.45,.16,.50,snow);
        cub(a,x,y+1.19,z+.29,.37,.12,.06,BLACK);
        cub(a,x,y+1.22,z+.34,.16,.074,.035,WHITE);
        cub(a,x,y+1.39,z+.29,.16,.13,.22,0xffff8b32);
        cub(a,x,y+1.405,z+.43,.085,.085,.12,0xffe57626);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.13,y+1.46,z+.295,.105,.11,.045,shade);
            cub(a,x+side*.13,y+1.48,z+.327,.053,.07,.025,BLACK);
        }
        for(int j=0;j<3;j++){
            cub(a,x,y+.25+j*.27,z+(j==0?.322:.27),.09,.09,.035,BLACK);
            luxoStrut(a,x,y+1.70,z,x+(j-1)*.13,y+1.93-(j%2)*.06,z+.055,twig,.055);
        }
    }
    private static void slinky(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int brown=0xffad7142,light=0xffd8a46d,ear=0xff82512f,coil=0xffabb4bc;
        double g=Math.sin(ms*.011)*.12,stretch=.15*Math.sin(ms*.0034);
        double front=z+.65,rear=z-.57-stretch;
        for(int s:new int[]{-1,1})for(int end:new int[]{-1,1}){
            double zz=end>0?front:rear;
            cub(a,x+s*.22,y,zz+end*s*g,.28,.14,.39,light);
            cub(a,x+s*.22,y+.12,zz+end*s*g*.4,.19,.28,.21,brown);
        }
        cub(a,x,y+.39,front,.72,.52,.79,brown);
        cub(a,x,y+.40,rear,.70,.48,.57,brown);
        for(int ring=0;ring<7;ring++){
            double rz=rear+.25+(front-.35-rear-.25)*ring/6d;
            for(int j=0;j<10;j++){
                double angle=j*Math.PI/5;
                cub(a,x+Math.cos(angle)*.30,y+.48+Math.sin(angle)*.30,rz,.105,.105,.075,coil);
            }
        }
        cub(a,x,y+.83,front+.19,.50,.57,.51,light);
        cub(a,x,y+.94,front+.51,.44,.23,.27,light);
        cub(a,x,y+1.04,front+.67,.19,.12,.10,BLACK);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.26,y+.87,front+.06,.16,.46,.29,ear);
            cub(a,x+side*.13,y+1.20,front+.45,.08,.09,.035,WHITE);
            cub(a,x+side*.13,y+1.22,front+.475,.04,.06,.025,BLACK);
        }
        luxoStrut(a,x,y+.75,rear-.24,x+.23*Math.sin(ms*.009),y+1.08,rear-.70,ear,.10);
    }
    private static void remy(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int gray=0xff7d9aaa,light=0xffb0c7d1,pink=0xffd7a2b3;
        double g=Math.sin(ms*.012)*.09;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.13,y,z+side*g,.21,.10,.31,pink);
            cub(a,x+side*.18,y+.35+side*g,z,.15,.26,.16,gray);
            cub(a,x+side*.18,y+.25+side*g,z+.04,.13,.13,.12,pink);
            cub(a,x+side*.27,y+.77,z,.24,.26,.15,gray);
            cub(a,x+side*.27,y+.81,z+.08,.17,.18,.035,pink);
        }
        cub(a,x,y+.10,z,.44,.45,.38,gray);
        cub(a,x,y+.18,z+.20,.28,.31,.05,light);
        cub(a,x,y+.52,z,.39,.38,.37,gray);
        cub(a,x,y+.59,z+.22,.25,.15,.22,light);
        cub(a,x,y+.65,z+.36,.10,.09,.08,pink);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.085,y+.76,z+.19,.076,.080,.037,WHITE);
            cub(a,x+side*.085,y+.77,z+.223,.037,.055,.024,BLACK);
        }
        // A little chef's toque and curled rat tail.
        cub(a,x,y+.91,z,.38,.12,.34,WHITE);
        cub(a,x,y+1.01,z,.46,.23,.41,WHITE);
        for(int j=0;j<8;j++){
            double t=j/7d;
            cub(a,x+.31*Math.sin(t*2.1),y+.11+t*.27,z-.18-t*.54,.07,.075,.10,pink);
        }
    }
    private static void flik(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int blue=0xff658abf,light=0xff91b4d5,deep=0xff4c6c9b;
        double g=Math.sin(ms*.011)*.09;
        for(int side:new int[]{-1,1}){
            luxoStrut(a,x+side*.10,y+.46,z,x+side*.20,y+.07,z+side*g,deep,.085);
            cub(a,x+side*.20,y,z+side*g,.16,.10,.23,blue);
            luxoStrut(a,x+side*.17,y+.68,z,x+side*.42,y+.77+side*g,z+.04,blue,.08);
            luxoStrut(a,x+side*.16,y+.47,z,x+side*.35,y+.43-side*g,z+.09,blue,.07);
            luxoStrut(a,x+side*.12,y+1.19,z,x+side*.21,y+1.48,z+.05,deep,.065);
            cub(a,x+side*.21,y+1.45,z+.05,.09,.09,.09,blue);
        }
        cub(a,x,y+.38,z-.15,.33,.36,.37,deep);
        cub(a,x,y+.52,z,.28,.39,.27,blue);
        cub(a,x,y+.88,z,.47,.43,.38,light);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.10,y+1.07,z+.20,.13,.14,.049,WHITE);
            cub(a,x+side*.10,y+1.10,z+.235,.06,.085,.025,BLACK);
        }
        cub(a,x,y+.94,z+.20,.15,.035,.04,deep);
    }
    private static void juniorCar(List<PartyParade.Box> a,double x,double z,int paint,int stripe,boolean spoiler){
        cub(a,x,.19,z,.91,.27,1.62,paint);
        cub(a,x,.41,z-.05,.80,.36,.80,paint);
        cub(a,x,.48,z+.35,.73,.24,.07,0xffb8dfea);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.16,.53,z+.395,.105,.12,.035,BLACK);
            for(int end:new int[]{-1,1})cub(a,x+side*.48,.06,z+end*.51,.22,.34,.34,BLACK);
            cub(a,x+side*.28,.29,z+.825,.21,.12,.04,WHITE);
            cub(a,x+side*.47,.35,z,.045,.12,.94,stripe);
        }
        cub(a,x,.29,z+.84,.31,.055,.04,BLACK);
        cub(a,x,.46,z+.57,.25,.035,.37,stripe);
        if(spoiler){
            cub(a,x-.29,.44,z-.66,.09,.23,.145,BLACK);
            cub(a,x+.29,.44,z-.66,.09,.23,.145,BLACK);
            cub(a,x,.66,z-.66,.91,.10,.29,stripe);
        }
    }
    private static void dug(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int gold=0xffd7a454,light=0xfff4cd85,ear=0xffad793e;
        double gait=Math.sin(ms*.010)*.09;
        for(int side:new int[]{-1,1})for(int end:new int[]{-1,1}){
            cub(a,x+side*.23,y,z+end*.35+side*end*gait,.25,.13,.32,light);
            cub(a,x+side*.23,y+.12,z+end*.35+side*end*gait*.4,.18,.33,.21,gold);
        }
        cub(a,x,y+.41,z,.68,.50,.95,gold);
        cub(a,x,y+.66,z+.42,.57,.49,.59,light);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.29,y+.67,z+.35,.18,.41,.35,ear);
            cub(a,x+side*.115,y+.95,z+.725,.075,.081,.035,BLACK);
        }
        cub(a,x,y+.73,z+.77,.39,.20,.23,light);
        cub(a,x,y+.82,z+.91,.15,.11,.085,BLACK);
        cub(a,x,y+.66,z+.58,.59,.10,.08,0xffb94341);
        cub(a,x,y+.57,z+.64,.16,.15,.085,STEEL);
        luxoStrut(a,x,y+.72,z-.41,x+.34*Math.sin(ms*.008),y+.94,z-.90,gold,.13);
    }
    private static void kevin(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int blue=0xff397ca8,purple=0xff6557a5,orange=0xfff2a34a,green=0xff65baa5;
        double gait=Math.sin(ms*.011)*.12;
        for(int side:new int[]{-1,1}){
            luxoStrut(a,x+side*.16,y+.68,z,x+side*.18,y+.10,z+side*gait,orange,.095);
            cub(a,x+side*.18,y,z+side*gait,.19,.11,.38,orange);
            cub(a,x+side*.31,y+.72,z,.17,.48,.71,purple);
            cub(a,x+side*.36,y+.78,z-.13,.12,.31,.52,green);
        }
        cub(a,x,y+.62,z,.63,.69,.89,blue);
        cub(a,x,y+1.15,z+.27,.33,.96,.29,blue);
        cub(a,x,y+2.05,z+.33,.49,.40,.44,purple);
        cub(a,x,y+2.12,z+.59,.27,.20,.40,orange);
        cub(a,x,y+2.11,z+.84,.17,.14,.15,GOLD);
        for(int side:new int[]{-1,1})cub(a,x+side*.23,y+2.25,z+.45,.046,.11,.11,BLACK);
        for(int j=0;j<5;j++){
            luxoStrut(a,x,y+2.43,z+.18,x+(j-2)*.12,y+2.78-(j%2)*.09,z-.08,j%2==0?blue:green,.075);
            luxoStrut(a,x,y+1.03,z-.38,x+(j-2)*.12,y+1.36+(j%2)*.08,z-.84,j%2==0?purple:green,.09);
        }
    }

    private static void arlo(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int green=0xff7da557,light=0xffaccd77,deep=0xff587c3c;
        double g=Math.sin(ms*.009)*.11;
        for(int side:new int[]{-1,1})for(int end:new int[]{-1,1}){
            double zz=z+end*.47;
            cub(a,x+side*.22,y,zz+side*end*g,.21,.16,.31,light);
            cub(a,x+side*.22,y+.13,zz+side*end*g*.5,.18,.56,.22,green);
        }
        cub(a,x,y+.64,z,.68,.64,1.06,green);
        cub(a,x,y+.70,z+.44,.54,.52,.50,light);
        for(int j=0;j<5;j++)
            cub(a,x,y+1.03+j*.22,z+.47+j*.065,.35-j*.028,.27,.32,green);
        cub(a,x,y+2.09,z+.82,.40,.32,.40,green);
        cub(a,x,y+2.12,z+1.05,.39,.19,.23,light);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.201,y+2.25,z+.86,.045,.082,.089,WHITE);
            cub(a,x+side*.235,y+2.26,z+.88,.035,.048,.043,BLACK);
            cub(a,x+side*.12,y+2.22,z+1.16,.045,.045,.035,deep);
        }
        for(int j=0;j<7;j++){
            double f=j/6d;
            cub(a,x+Math.sin(ms*.005+j*.3)*f*.26,y+.80-f*.09,z-.49-f*.73,.33-.25*f,.28-.20*f,.20,green);
        }
    }
    private static void dante(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int fur=0xff826f63,light=0xffb1a28c,ear=0xff5c5554;
        double g=Math.sin(ms*.013)*.16;
        for(int side:new int[]{-1,1})for(int end:new int[]{-1,1}){
            cub(a,x+side*.18,y,z+end*.31+side*end*g,.20,.10,.27,light);
            cub(a,x+side*.18,y+.10,z+end*.31+side*end*g*.5,.12,.29,.15,fur);
        }
        cub(a,x,y+.37,z,.47,.36,.83,fur);
        cub(a,x,y+.52,z+.37,.43,.46,.39,fur);
        cub(a,x,y+.60,z+.66,.31,.17,.32,light);
        cub(a,x,y+.69,z+.83,.15,.10,.075,BLACK);
        cub(a,x,y+.51,z+.73,.12,.13,.18,0xffda8798);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.19,y+.93,z+.33,.14,.28,.18,ear);
            cub(a,x+side*.21,y+.91,z+.40,.075,.17,.045,0xffd0a3a3);
            cub(a,x+side*.10,y+.83,z+.58,.074,.082,.037,WHITE);
            cub(a,x+side*.10,y+.85,z+.605,.035,.05,.025,BLACK);
        }
        luxoStrut(a,x,y+.64,z-.39,x+.21*Math.sin(ms*.008),y+.88,z-.91,fur,.085);
    }
    private static void redPanda(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int red=0xffc57545,deep=0xff9e5037,cream=0xfff0d6a9;
        double g=Math.sin(ms*.010)*.08;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.25,y,z+side*g,.37,.19,.41,deep);
            cub(a,x+side*.24,y+.17,z+side*g*.3,.31,.41,.34,red);
            cub(a,x+side*.51,y+.57+side*g,z,.27,.56,.35,deep);
        }
        cub(a,x,y+.49,z,.95,.69,.62,red);
        cub(a,x,y+.65,z+.33,.57,.46,.08,cream);
        cub(a,x,y+1.14,z,.74,.57,.61,red);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.31,y+1.63,z,.25,.24,.23,red);
            cub(a,x+side*.31,y+1.67,z+.13,.15,.16,.04,cream);
            cub(a,x+side*.21,y+1.29,z+.32,.29,.23,.06,cream);
            cub(a,x+side*.14,y+1.44,z+.355,.075,.081,.035,BLACK);
        }
        cub(a,x,y+1.25,z+.365,.32,.16,.13,cream);
        cub(a,x,y+1.34,z+.43,.11,.07,.06,BLACK);
        for(int j=0;j<9;j++){
            double f=j/8d;
            cub(a,x+.28*Math.sin(ms*.004+f*2.4)*f,y+.72+.22*f,z-.30-f*.82,.35-.12*f,.38-.14*f,.15,j%2==0?red:cream);
        }
    }
    private static void seaKid(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int teal=0xff54ada2,light=0xff97cbbb,fin=0xff4e7fa1,shorts=0xff4e6f9d;
        double g=Math.sin(ms*.010)*.10;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.12,y,z+side*g,.22,.10,.30,teal);
            cub(a,x+side*.12,y+.08,z+side*g*.4,.19,.38,.20,teal);
            cub(a,x+side*.12,y+.40,z,.23,.24,.24,shorts);
            cub(a,x+side*.30,y+.60+side*g,z,.14,.39,.18,teal);
            cub(a,x+side*.31,y+.55+side*g,z+.04,.13,.13,.15,light);
        }
        cub(a,x,y+.62,z,.43,.47,.28,teal);
        cub(a,x,y+.74,z+.15,.24,.24,.04,light);
        cub(a,x,y+1.09,z,.43,.42,.38,teal);
        cub(a,x,y+1.44,z-.03,.48,.19,.39,fin);
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.27,y+1.19,z,.17,.24,.18,fin);
            cub(a,x+side*.09,y+1.28,z+.20,.10,.11,.035,WHITE);
            cub(a,x+side*.09,y+1.30,z+.23,.047,.066,.025,BLACK);
        }
        for(int j=0;j<7;j++){
            double f=j/6d;
            cub(a,x+.16*Math.sin(ms*.007+j*.4)*f,y+.63-f*.23,z-.17-f*.68,.18-.09*f,.18-.07*f,.15,teal);
        }
        cub(a,x,y+.33,z-.92,.30,.17,.18,fin);
    }

    private static void creatureGroups(LevelRenderContext ctx,PoseStack stack,long ms){
        // Group offsets are agreed with the core schedule; compact local silhouettes are separated by lanes.
        creatureGroup(ctx,stack,PartyParade.fillerPoseBetween(ms,16,32,.50),ms,0);
        creatureGroup(ctx,stack,PartyParade.fillerPoseBetween(ms,32,48,.50),ms,1);
        creatureGroup(ctx,stack,PartyParade.fillerPoseBetween(ms,48,64,.50),ms,2);
        creatureGroup(ctx,stack,PartyParade.fillerPoseBetween(ms,82,98,.50),ms,3);
        creatureGroup(ctx,stack,PartyParade.fillerPoseBetween(ms,98,112,.50),ms,4);
        creatureGroup(ctx,stack,PartyParade.fillerPoseBetween(ms,128,144,.50),ms,5);
        creatureGroup(ctx,stack,PartyParade.fillerPoseBetween(ms,144,160,.50),ms,6);
        creatureGroup(ctx,stack,PartyParade.fillerPoseBetween(ms,160,176,.50),ms,7);
    }
    private static void creatureGroup(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms,int group){
        if(p==null)return;
        var a=new ArrayList<PartyParade.Box>();
        switch(group){
            case 0 -> {pooh(a,-1.05,.03,.1,ms);jiminy(a,1.02,.03,-.08,ms);}
            case 1 -> {mike(a,-1.22,.03,0,ms);sully(a,1.15,.03,-.08,ms);}
            case 2 -> {olaf(a,-1.22,.03,.05,ms);slinky(a,1.18,.03,0,ms);}
            case 3 -> {remy(a,-1.0,.03,.06,ms);flik(a,1.0,.03,-.04,ms);}
            case 4 -> {juniorCar(a,-1.02,.08,0xffdfb845,0xffe77056,false);juniorCar(a,1.04,-.08,0xff343c53,0xff73b9e6,true);}
            case 5 -> {dug(a,-1.13,.03,.06,ms);kevin(a,1.13,.03,-.06,ms);}
            case 6 -> {arlo(a,-1.12,.03,0,ms);dante(a,1.15,.03,-.05,ms);}
            case 7 -> {redPanda(a,-1.10,.03,0,ms);seaKid(a,1.11,.03,.08,ms);}
            default -> {}
        }
        PartyParade.draw(ctx,stack,p,a);
    }

    /** An original moving apartment facade, with all props rendered virtually. */
    private static void wreckItRalph(LevelRenderContext ctx,PoseStack stack,ParadeTimeline.Pose p,long ms,double progress){
        if(p==null||!PartyParade.near(p))return;
        double q=ParadeRalphMotion.phase(progress,PartyParade.mainLength(),PartyParade.speed());
        int brick=0xffa85247,mortar=0xffd9ae96,shadow=0xff623939,glass=0xff6ab7de,frame=0xffeee8cd;
        var a=new ArrayList<PartyParade.Box>();
        platform(a,5.5,6.5,0xff7b3440,0xffd16649,GOLD,ms);
        cub(a,0,1.10,-.10,4.50,.25,4.8,shadow);
        // Side and rear walls, visible from both pavements; window openings on the main facade.
        cub(a,-2.05,1.35,-.12,.32,6.10,4.32,brick);cub(a,2.05,1.35,-.12,.32,6.10,4.32,brick);
        cub(a,0,1.35,-2.24,4.16,6.10,.28,shadow);
        cub(a,0,1.34,2.10,4.42,.57,.33,brick);
        for(int floor=0;floor<ParadeRalphMotion.FLOORS;floor++){
            double y=1.90+floor*1.76;
            cub(a,0,y+1.37,2.10,4.42,.39,.37,mortar);
            for(int side:new int[]{-1,0,1}){
                double x=side*1.55;
                cub(a,x,y,2.10,.35,1.36,.31,brick);
            }
            cub(a,-2.13,y,2.10,.31,1.36,.31,shadow);
            cub(a,2.13,y,2.10,.31,1.36,.31,shadow);
            boolean missing=ParadeRalphMotion.brickMissing(q,floor),window=ParadeRalphMotion.windowMissing(q,floor);
            if(!missing){cub(a,-1.28,y+.15,2.24,.71,1.00,.23,brick);
                for(int row=0;row<3;row++)cub(a,-1.28,y+.26+row*.30,2.37,.68,.035,.055,mortar);}
            else cub(a,-1.28,y+.15,2.01,.74,1.0,.12,shadow);
            // Opposite-side single window, with intact panes or broken edge shards.
            cub(a,.89,y+.13,2.02,1.12,1.12,.14,BLACK);
            for(int s:new int[]{-1,1})cub(a,.89+s*.60,y+.14,2.30,.11,1.12,.17,frame);
            cub(a,.89,y+.13,2.30,1.28,.11,.17,frame);cub(a,.89,y+1.16,2.30,1.28,.11,.17,frame);
            if(!window){cub(a,.89,y+.24,2.21,1.04,.89,.15,glass);
                cub(a,.89,y+.23,2.34,.075,.91,.06,frame);cub(a,.89,y+.66,2.34,1.03,.07,.06,frame);
                cub(a,.69,y+.80,2.36,.18,.24,.035,0xffc3e9f9);}
            else{cub(a,.46,y+.24,2.22,.18,.26,.14,glass);cub(a,1.30,y+.96,2.22,.16,.16,.14,glass);}
            double fall=ParadeRalphMotion.debris(q,ParadeRalphMotion.brickBreak(floor));
            if(fall>=0&&fall<1)for(int j=0;j<6;j++){
                double x=-1.28+(j-2.5)*.14*fall,z=2.35+.55*fall+.10*Math.sin(j),by=Math.max(1.24,y+.70-fall*fall*(y-1.1));
                cub(a,x,by,z,.17,.13,.20,j%2==0?brick:mortar);
            }
            double shards=ParadeRalphMotion.debris(q,ParadeRalphMotion.windowBreak(floor));
            if(shards>=0&&shards<1)for(int j=0;j<6;j++){
                double x=.89+(j-2.5)*.16*shards,z=2.36+.45*shards,by=Math.max(1.21,y+.75-shards*shards*(y-.9));
                cub(a,x,by,z,.10,.13,.08,j%2==0?glass:0xffc3e9f9);
            }
            if(ParadeRalphMotion.repairFlash(q,floor))for(int j=0;j<6;j++){
                double angle=j*Math.PI/3+ms*.009;star(a,-.20+Math.cos(angle)*1.45,y+.63+Math.sin(angle)*.60,2.52,.19,GOLD);
            }
            for(int side:new int[]{-1,1})for(int n=0;n<4;n++)cub(a,side*2.225,y+n*.34,-1.85,.04,.055,3.8,mortar);
        }
        cub(a,0,7.39,-.12,4.65,.18,4.80,shadow);cub(a,0,7.53,-.12,4.78,.21,4.90,brick);
        for(int side:new int[]{-1,1})cub(a,side*2.32,7.74,-.12,.18,.39,4.80,mortar);
        cub(a,0,7.74,-2.45,4.58,.39,.18,mortar);
        // Characters climb in a stagger; position stays relative to the moving float.
        double hy=ParadeRalphMotion.hulkY(q),ry=ParadeRalphMotion.ralphY(q),fy=ParadeRalphMotion.felixY(q);
        double hz=ParadeRalphMotion.hulkZ(q),rz=ParadeRalphMotion.ralphZ(q),fz=ParadeRalphMotion.felixZ(q);
        hulk(a,-1.38,hy+.06,hz,ms);
        ralphFigure(a,1.28,ry+.04,rz,ms);
        felixFigure(a,-.05,fy+.04,fz,ms);
        // A bounded rooftop celebration, synchronized with the repair sequence.
        double fx=ParadeRalphMotion.roofEffect(q);
        if(fx>.01){
            for(int j=0;j<18;j++){double angle=j*2.399963+ms*.0035;
                double radius=(.6+j%3*.30)*fx;int[] palette={GOLD,CYAN,PINK,CREAM,WHITE};
                cub(a,Math.cos(angle)*radius,8.0+j%5*.42+Math.sin(angle)*.13,Math.sin(angle)*radius, .08+.12*fx,.08+.12*fx,.08+.12*fx,palette[j%palette.length]);
            }
            for(int j=0;j<5;j++)star(a,-1.8+j*.88,8.10+j%2*.22,-1.8,.30*fx,blend(GOLD,WHITE,beat(ms,800,j)));
        }
        PartyParade.draw(ctx,stack,p,a);
    }
    private static void ralphFigure(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int skin=0xffe9a275,hair=0xff63352b,shirt=0xffd64d31,overalls=0xff884f36;
        for(int side:new int[]{-1,1}){
            cub(a,x+side*.29,y,z,.53,.23,.70,0xff633c31);
            cub(a,x+side*.27,y+.23,z,.49,.62,.53,overalls);
        }
        cub(a,x,y+.78,z,1.14,.92,.67,shirt);cub(a,x,y+.79,z+.17,1.10,.57,.42,overalls);
        for(int i=0;i<3;i++){cub(a,x-.43+i*.41,y+1.35,z+.35,.10,.30,.035,0xfff08b52);}
        for(int side:new int[]{-1,1}){
            double swing=.30*beat(ms,800,side*2.2);
            cub(a,x+side*.70,y+1.37,z,.38,.42,.49,shirt);
            cub(a,x+side*.76,y+.92+swing,z+.22,.48,.54,.55,skin);
        }
        cub(a,x,y+1.68,z,.83,.72,.73,skin);cub(a,x,y+2.33,z,.87,.19,.76,hair);
        cub(a,x,y+2.41,z-.07,.68,.12,.68,hair);
        for(int side:new int[]{-1,1}){cub(a,x+side*.21,y+2.13,z+.38,.18,.11,.035,WHITE);cub(a,x+side*.21,y+2.14,z+.405,.075,.085,.025,BLACK);}
        cub(a,x,y+1.91,z+.38,.30,.09,.045,0xff7c4133);
    }
    private static void felixFigure(List<PartyParade.Box> a,double x,double y,double z,long ms){
        int skin=0xffffcf9f,blue=0xff3d83bd,dark=0xff244f83,khaki=0xffcba776;
        for(int side:new int[]{-1,1}){cub(a,x+side*.17,y,z,.32,.17,.40,dark);cub(a,x+side*.17,y+.17,z,.28,.46,.31,khaki);}
        cub(a,x,y+.60,z,.64,.63,.42,blue);cub(a,x,y+.63,z+.23,.64,.11,.06,dark);
        cub(a,x-.43,y+.67,z,.22,.50,.25,skin);
        double swing=.32*beat(ms,600,.6);cub(a,x+.43,y+.72+swing,z+.12,.24,.46,.28,skin);
        // Oversized gold toy hammer used only as a visual repair prop.
        cub(a,x+.43,y+1.03+swing,z+.18,.075,.40,.075,0xff8a633c);
        cub(a,x+.43,y+1.36+swing,z+.18,.38,.16,.20,GOLD);
        cub(a,x,y+1.22,z,.56,.57,.56,skin);cub(a,x,y+1.74,z,.60,.17,.60,dark);
        cub(a,x,y+1.70,z+.24,.60,.08,.30,blue);
        for(int side:new int[]{-1,1}){cub(a,x+side*.13,y+1.52,z+.291,.13,.09,.03,WHITE);cub(a,x+side*.13,y+1.53,z+.313,.05,.07,.02,BLACK);}
    }

    static void render(LevelRenderContext ctx,PoseStack stack){
        if(!PartyParade.active())return;
        long ms=PartyParade.elapsed();
        luxo(ctx,stack,PartyParade.fillerPoseBetween(ms,0,16,.50),ms);
        creatureGroups(ctx,stack,ms);
        ParadeTimeline.Pose marvelPose=PartyParade.poseAt(ms,MARVEL),stitchPose=PartyParade.poseAt(ms,STITCH);
        ParadeTimeline.Pose clawPose=PartyParade.poseAt(ms,CLAW),deadpoolPose=PartyParade.poseAt(ms,DEADPOOL);
        marvel(ctx,stack,marvelPose,ms);stitch(ctx,stack,stitchPose,ms);
        clawVehicle(ctx,stack,clawPose,ms);deadpoolVehicle(ctx,stack,deadpoolPose,ms);
        wallE(ctx,stack,PartyParade.poseAt(ms,WALLE),ms);cars(ctx,stack,PartyParade.poseAt(ms,CARS),ms);
        tech(ctx,stack,PartyParade.poseAt(ms,TECH),ms,PartyParade.progressAt(ms,TECH));
        nemo(ctx,stack,PartyParade.poseAt(ms,NEMO),ms,PartyParade.progressAt(ms,NEMO));up(ctx,stack,PartyParade.poseAt(ms,UP),ms);
        heroesSix(ctx,stack,PartyParade.poseAt(ms,HEROES_SIX),ms,PartyParade.progressAt(ms,HEROES_SIX));
        wreckItRalph(ctx,stack,PartyParade.fillerPoseBetween(ms,176,192,.5),ms,PartyParade.fillerProgressBetween(ms,176,192,.5));
        PartyParadeDeadpool.render(ctx,stack,deadpoolPose,PartyParade.deadpoolDanceTime(ms));
    }
    // These four float groups use original block-built sculptures, not real entities.
    static void extract(LevelRenderState state){}
}
