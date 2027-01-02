package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import java.util.ArrayList;
import java.util.List;

/** Original moving block sculptures for the middle nine units of the story parade.
 * Geometry and timing are local to each float; no entities are spawned on the server. */
final class StoryParadeMiddleA {
    private static final int BLACK=0xff22232d,WHITE=0xfff8f2e8,GOLD=0xffffcb49,RED=0xffc83749,
        BLUE=0xff304b9d,SKIN=0xffe9b184,BONE=0xfff0dcc1,PINK=0xffef87bb,PURPLE=0xff75438b,
        CYAN=0xff70dceb,GREEN=0xff65b84f;
    private StoryParadeMiddleA(){}
    private static double clamp(double x){return Math.max(0,Math.min(1,x));}
    private static double ease(double x){x=clamp(x);return x*x*(3-2*x);}
    private static double mix(double a,double b,double q){return a+(b-a)*q;}
    private static double phase(long age,long period){return Math.floorMod(age,period)/(double)period;}
    private static double wave(long age,long period,double offset){return Math.sin((phase(age,period)+offset)*Math.PI*2);}
    private static void cub(List<PartyParade.Box> b,double x,double y,double z,double w,double h,double d,int c){
        if(w<=0||h<=0||d<=0)return;
        PartyParade.add(b,x-w*.5,y,z-d*.5,x+w*.5,y+h,z+d*.5,c);
    }
    private static void rod(List<PartyParade.Box> b,double x,double y,double z,double X,double Y,double Z,double size,int c,int steps){
        for(int i=0;i<=steps;i++){double q=i/(double)steps;cub(b,mix(x,X,q),mix(y,Y,q)-size*.5,mix(z,Z,q),size,size,size,c);}
    }
    private static void platform(List<PartyParade.Box> b,double w,double d,long age,int lower,int upper,int rim){
        cub(b,0,.30,0,w,.55,d,lower);cub(b,0,.87,0,w+.22,.22,d+.22,rim);cub(b,0,1.09,0,w-.12,.47,d-.12,upper);
        for(int s:new int[]{-1,1}){
            for(int z:new int[]{-1,1}){
                cub(b,s*w*.36,.09,z*d*.32,.58,.62,.82,BLACK);cub(b,s*w*.36,.22,z*d*.32,.62,.37,.55,0xff686475);
            }
            for(int i=0;i<9;i++)cub(b,s*(w*.5+.06),.62,(i-4)*d/9,.075,.18,.22,(i+(int)(age/240))%3==0?WHITE:rim);
        }
    }
    static void render(LevelRenderContext ctx,PoseStack stack,int scene,ParadeTimeline.Pose p,long ageMs){
        if(p==null)return;
        var geometry=geometry(scene,ageMs);PartyParade.draw(ctx,stack,p,geometry);
        if(scene==9&&deadpoolPose(ageMs).dancing())PartyParadeDeadpool.render(ctx,stack,p.local(-.88,0,0),ageMs);
    }
    static void extract(LevelRenderState state,int scene,ParadeTimeline.Pose p,long ageMs){
        if(p==null)return;
        if(scene==10)for(int i=0;i<6;i++){
            double side=(i%3-1)*1.48+.18*wave(ageMs,1150,i*.17),z=1.9-i/3*2;
            var pos=p.local(side,.10+Math.abs(wave(ageMs,520,i*.13))*.05,z);
            PartyParade.renderActor(state,"story_middle_dancer_"+i,"marcher_"+(char)('a'+i%3),pos,p.yaw()+(float)(wave(ageMs,2300,i*.14)*22),0,(float)(.36+.25*wave(ageMs,950,i*.13)),"");
        }
        if(scene==11){
            var pos=p.local(0,1.56,2.23+.15*wave(ageMs,2500,0));
            PartyParade.renderActor(state,"story_middle_miguel","miguel",pos,p.yaw(),0,(float)(.36+.30*wave(ageMs,1300,0)),"");
        }
    }
    static List<PartyParade.Box> geometry(int scene,long age){
        var b=new ArrayList<PartyParade.Box>(160);
        switch(scene){
            case 9->deadpoolWolverine(b,age);
            case 10->henchmen(b,age);
            case 11->coco(b,age);
            case 12->kingCandy(b,age);
            case 13->rapunzel(b,age);
            case 14->dumbo(b,age);
            case 15->ironMan(b,age);
            case 16->bruniPascal(b,age);
            case 17->cheshire(b,age);
            default->{}
        }return b;
    }
    record DeadpoolPose(double x,double y,double z,boolean dancing,boolean throwing,boolean climbing){}
    static DeadpoolPose deadpoolPose(long age){
        double t=Math.floorMod(age,14000L)/1000d;
        if(t<6.0)return new DeadpoolPose(-.88,1.56,.15,true,false,false);
        if(t<7.4){double q=ease((t-6)/1.4);double launchX=-.88+ParadeDeadpoolDance.sample(age-(long)((t-6)*1000)).x();return new DeadpoolPose(mix(launchX,-2.9,q),mix(1.56,.08,q)+Math.sin(Math.PI*q)*1.8,mix(.15,-2.6,q),false,true,false);}
        if(t<11.1){double q=ease((t-7.4)/3.7);return new DeadpoolPose(-2.9,.08+Math.abs(wave(age,480,0))*.10,mix(-2.6,-2.0,q)-1.65*Math.sin(Math.PI*q),false,false,false);}
        if(t<13.3){double q=ease((t-11.1)/2.2);double landX=-.88+ParadeDeadpoolDance.sample(age+(long)((13.3-t)*1000)).x();return new DeadpoolPose(mix(-2.9,landX,q),mix(.08,1.56,q),mix(-2,.15,q),false,false,true);}
        return new DeadpoolPose(-.88,1.56,.15,true,false,false);
    }
    private static void deadpoolWolverine(List<PartyParade.Box> b,long t){
        platform(b,4.8,5.3,t,0xff553041,0xff3c2c3b,GOLD);
        for(int s:new int[]{-1,1}){
            cub(b,s*1.97,1.57,-1.85,.22,2.8,.23,BLACK);
            cub(b,s*1.97,4.37,-1.85,.55,.24,.55,GOLD);
            cub(b,s*1.87,1.56,1.85,.20,.82,.20,GOLD);
        }
        cub(b,0,4.15,-1.85,3.94,.28,.28,RED);
        // Split red/yellow backdrop: comic-style insignia, not duplicate actors.
        cub(b,-.85,1.57,-2.02,1.5,2.13,.18,RED);
        cub(b,.85,1.57,-2.02,1.50,2.13,.18,GOLD);
        for(int s:new int[]{-1,1})rod(b,s*.30,2.45,-1.9,s*1.31,3.44,-1.9,.12,BLACK,8);
        DeadpoolPose dp=deadpoolPose(t);double p=phase(t,14000)*14;double throwArm=ease((p-5.8)/.45)*(1-ease((p-7.0)/.40));
        double beat=wave(t,750,0),x=1.03+.15*beat,y=1.56;
        // Wolverine's yellow/blue mask, dark flared ears, gloves and three silver claws per hand.
        cub(b,x,y+.62,.15,.73,.73,.45,GOLD);
        cub(b,x,y+.54,.15,.78,.18,.48,BLUE);cub(b,x,y+.60,.42,.19,.13,.05,RED);
        for(int s:new int[]{-1,1}){
            double stride=.15*wave(t,750,s*.25);
            rod(b,x+s*.19,y+.60,.15,x+s*.24,y+.17,.15+stride,.28,BLUE,3);
            cub(b,x+s*.23,y,.25+stride,.34,.17,.46,BLUE);
            double handX=x+s*(s<0?.49+.55*throwArm:.48),handY=y+1.0+.23*wave(t,750,s*.25)-.04*throwArm;
            rod(b,x+s*.4,y+1.23,.15,handX,handY,.28,.25,GOLD,4);
            cub(b,handX,handY-.14,.28,.26,.27,.28,BLUE);
            for(int k=-1;k<=1;k++)cub(b,handX+k*.075,handY-.02,.50,.042,.055,.42,0xffd9dbe2);
        }
        cub(b,x,y+1.36,.15,.59,.59,.55,GOLD);cub(b,x,y+1.39,.44,.48,.21,.07,SKIN);
        for(int s:new int[]{-1,1}){
            cub(b,x+s*.23,y+1.64,.42,.22,.28,.08,BLUE);cub(b,x+s*.37,y+1.91,.10,.13,.35,.27,BLUE);
            cub(b,x+s*.145,y+1.70,.48,.12,.075,.025,WHITE);
        }
        if(!dp.dancing)deadpoolRun(b,dp,t);
        // Rear ladder is an actual part of the moving float, so reboarding has a clear target.
        for(int s:new int[]{-1,1})cub(b,-2.43,.12,-2.05+s*.34,.09,1.58,.09,GOLD);
        for(int i=0;i<5;i++)cub(b,-2.44,.25+i*.29,-2.05,.09,.08,.76,GOLD);
    }
    private static void deadpoolRun(List<PartyParade.Box> b,DeadpoolPose p,long t){
        double x=p.x,y=p.y,z=p.z,bob=p.throwing?.24*wave(t,700,0):p.climbing?.12*wave(t,450,0):0;
        cub(b,x,y+.75+bob,z,.67,.69,.43,RED);cub(b,x,y+.63+bob,z,.72,.14,.45,BLACK);
        cub(b,x,y+.67+bob,z+.25,.18,.10,.06,0xffb6b8bf);
        for(int s:new int[]{-1,1}){
            double stride=p.throwing?.31*s:.28*wave(t,480,s*.25);
            rod(b,x+s*.18,y+.74,z,x+s*.23,y+.18+Math.abs(stride)*.23,z+stride,.26,RED,3);
            cub(b,x+s*.23,y+.03+Math.abs(stride)*.23,z+stride,.30,.15,.41,BLACK);
            double handY=y+.94+bob+(p.climbing?.43:s*.23*wave(t,480,0));
            rod(b,x+s*.37,y+1.29+bob,z,x+s*.48,handY,z-stride,.24,RED,4);
            cub(b,x+s*.48,handY-.13,z-stride,.24,.21,.24,BLACK);
        }
        cub(b,x,y+1.44+bob,z,.61,.58,.57,0xffe84355);
        for(int s:new int[]{-1,1}){cub(b,x+s*.17,y+1.55+bob,z+.30,.22,.30,.065,BLACK);cub(b,x+s*.17,y+1.69+bob,z+.345,.15,.075,.025,WHITE);}
    }
    private static void henchmen(List<PartyParade.Box> b,long age){
        // Native dancers lead; three mask-wearing original comic goons trail in a staggered line.
        for(int i=0;i<3;i++){
            double x=(i-1)*1.67+.22*wave(age,1100,i*.24),z=-3.8-.32*(i%2);
            double step=wave(age,610,i*.19);
            cub(b,x,.65,z,.69,.78,.44,i==1?PURPLE:0xff436b62);
            cub(b,x,1.42,z,.57,.55,.53,SKIN);cub(b,x,1.63,z+.29,.57,.18,.09,BLACK);
            cub(b,x,1.95,z,.62,.18,.60,BLACK);cub(b,x,2.06,z+.21,.71,.08,.55,BLACK);
            for(int side:new int[]{-1,1}){
                double dz=side*step*.23;
                rod(b,x+side*.19,.65,z,x+side*.23,.15,z+dz,.25,BLACK,3);
                cub(b,x+side*.23,.05,z+dz+.06,.32,.17,.45,BLACK);
                rod(b,x+side*.43,1.34,z,x+side*.52,1.04+side*step*.22,z-dz,.22,i==1?PURPLE:0xff436b62,3);
                cub(b,x+side*.52,.91+side*step*.22,z-dz,.21,.19,.21,SKIN);
            }
        }
    }
    private static void coco(List<PartyParade.Box> b,long age){
        platform(b,5.3,6.1,age,0xff492759,0xff713d72,0xffffac3a);
        // Marigold bridge, paper pennants and a warm altar with picture frames.
        for(int i=0;i<11;i++){
            double z=-2.7+i*.53;
            for(int s:new int[]{-1,1}){cub(b,s*2.25,1.56,z,.41,.25,.46,0xffff9f30);cub(b,s*2.24,1.82,z,.27,.14,.27,GOLD);}
        }
        for(int s:new int[]{-1,1}){
            cub(b,s*2.30,1.56,-2.48,.15,3.8,.15,GOLD);
            cub(b,s*2.30,1.56,2.48,.15,3.8,.15,GOLD);
            for(int i=0;i<7;i++){
                double z=-2.48+i*.79,y=4.90-.24*Math.sin(Math.PI*i/6);
                cub(b,s*2.3,y,z,.09,.40,.55,new int[]{0xffd7487b,0xfff6c04c,0xff45b9ae,0xff9255b0}[i%4]);
            }
        }
        cub(b,0,1.56,-2.45,2.70,1.35,.64,0xffba753d);cub(b,0,2.91,-2.45,2.92,.18,.76,GOLD);
        for(int i=-1;i<=1;i++){cub(b,i*.81,3.09,-2.45,.62,.81,.13,GOLD);cub(b,i*.81,3.18,-2.355,.44,.62,.08,PURPLE);cub(b,i*.81,3.35,-2.30,.23,.30,.06,BONE);}
        for(int i=0;i<5;i++){double x=-1.17+i*.58;cub(b,x,3.09,-2.12,.12,.37,.12,WHITE);cub(b,x,3.46,-2.12,.09,.12,.09,GOLD);}
        skeleton(b,-1.12,1.56,-.64,1.04,0xff9e3a69,true,age,0);
        skeleton(b,1.12,1.56,-.47,1.06,0xff31466d,false,age,1);
        skeleton(b,-.93,1.56,.87,.84,0xff478770,true,age,2);
        skeleton(b,1.24,1.56,.99,.87,0xff7c345a,false,age,3);
        dante(b,1.15,1.56,2.36,age);
    }
    private static void skeleton(List<PartyParade.Box> b,double x,double y,double z,double s,int dress,boolean female,long t,int id){
        double lift=.05*Math.abs(wave(t,800,id*.15));y+=lift;
        cub(b,x,y+.62*s,z,.60*s,.67*s,.39*s,dress);
        if(female){for(int k=0;k<3;k++)cub(b,x,y+k*.20*s,z,(.96-k*.11)*s,.22*s,.59*s,dress);cub(b,x,y+.72*s,z+.22*s,.42*s,.09*s,.06*s,0xffe7b457);}
        else{for(int d:new int[]{-1,1}){rod(b,x+d*.16,y+.65*s,z,x+d*.17,y+.13*s,z+.12*wave(t,800,id*.14+d*.25),.17*s,BONE,3);cub(b,x+d*.17,y,z+.13*s,.26*s,.14*s,.34*s,BLACK);}
            cub(b,x,y+.83*s,z+.22*s,.23*s,.35*s,.05*s,WHITE);cub(b,x,y+1.15*s,z+.26*s,.30*s,.09*s,.05*s,RED);}
        for(int d:new int[]{-1,1})rod(b,x+d*.36*s,y+1.18*s,z,x+d*.51*s,y+(.83+.25*wave(t,900,id*.12+d*.2))*s,z+.11*s,.13*s,BONE,4);
        cub(b,x,y+1.31*s,z,.55*s,.54*s,.49*s,BONE);cub(b,x,y+1.27*s,z+.13*s,.44*s,.17*s,.39*s,BONE);
        for(int d:new int[]{-1,1})cub(b,x+d*.14*s,y+1.56*s,z+.26*s,.15*s,.16*s,.05*s,BLACK);
        cub(b,x,y+1.46*s,z+.27*s,.07*s,.10*s,.04*s,BLACK);
        for(int i=-2;i<=2;i++)cub(b,x+i*.067*s,y+1.32*s,z+.34*s,.027*s,.09*s,.025*s,BLACK);
        if(female){cub(b,x,y+1.80*s,z,.61*s,.16*s,.55*s,BLACK);for(int k=-1;k<=1;k++)cub(b,x+k*.15*s,y+1.89*s,z+.19*s,.16*s,.14*s,.14*s,k==0?GOLD:PINK);}
        else{cub(b,x,y+1.81*s,z,.88*s,.12*s,.77*s,BLACK);cub(b,x,y+1.93*s,z,.50*s,.20*s,.48*s,BLACK);cub(b,x,y+1.96*s,z+.26*s,.52*s,.06*s,.035*s,GOLD);}
    }
    private static void dante(List<PartyParade.Box> b,double x,double y,double z,long age){
        int fur=0xffa16e51,ear=0xff4d3c34;
        cub(b,x,y+.28,z,.46,.42,.82,fur);cub(b,x,y+.49,z+.39,.48,.45,.46,fur);
        cub(b,x,y+.44,z+.67,.35,.22,.31,fur);cub(b,x,y+.55,z+.86,.25,.12,.13,BLACK);
        cub(b,x+.12,y+.38,z+.78,.11,.18,.20,0xffed7798);
        for(int s:new int[]{-1,1}){
            cub(b,x+s*.21,y+.75,z+.38,.14,.36,.19,ear);
            cub(b,x+s*.12,y+.76,z+.64,.09,.08,.035,WHITE);
            cub(b,x+s*.12,y+.77,z+.664,.045,.055,.025,BLACK);
            for(int f:new int[]{-1,1})cub(b,x+s*.14,y+.03,z+f*.24+.08*wave(age,450,s*.20+f*.25),.13,.31,.14,fur);
        }
        rod(b,x,y+.49,z-.39,x+.28*wave(age,480,0),y+.75,z-.82,.13,fur,4);
    }
    private static void kingCandy(List<PartyParade.Box> b,long age){
        platform(b,4.3,4.9,age,0xffd74d8a,0xfff3c3cb,WHITE);
        for(int side:new int[]{-1,1})for(int j=0;j<4;j++){
            double x=side*1.94,z=-1.68+j*1.1;
            cub(b,x,1.56,z,.18,1.02,.18,WHITE);cub(b,x,2.58,z,.44,.38,.33,new int[]{PINK,GREEN,GOLD,BLUE}[j]);
            cub(b,x,2.68,z+.18,.28,.12,.05,WHITE);
        }
        double x=.42*wave(age,1120,0),y=1.56+.16*Math.abs(wave(age,560,0)),z=.3;
        // King Candy: squat purple tailcoat, white cravat, crown, pale cheeks and bulb nose.
        cub(b,x,y+.36,z,.88,.72,.62,0xff9c459e);
        cub(b,x,y+.43,z+.32,.45,.52,.08,WHITE);cub(b,x,y+.83,z+.39,.40,.13,.08,RED);
        cub(b,x,y+1.04,z,.74,.63,.61,SKIN);cub(b,x,y+1.23,z+.40,.29,.25,.22,0xfff5a279);
        cub(b,x,y+1.13,z+.33,.46,.10,.035,0xff5d3541);
        for(int s:new int[]{-1,1}){
            cub(b,x+s*.20,y+1.45,z+.33,.18,.13,.055,WHITE);cub(b,x+s*.20,y+1.48,z+.37,.07,.07,.028,BLACK);
            cub(b,x+s*.40,y+1.30,z,.17,.40,.43,WHITE);
            double handX=x+s*(.53+.12*wave(age,1120,s*.3)),handY=y+1.01+.34*wave(age,1120,s*.22);
            rod(b,x+s*.45,y+.97,z,handX,handY,z+.20,.24,PURPLE,4);cub(b,handX,handY-.14,z+.20,.23,.21,.22,WHITE);
            double dz=.21*wave(age,560,s*.25);
            cub(b,x+s*.20,y+.11,z+dz,.26,.25,.25,0xff8f4b9e);cub(b,x+s*.23,y,z+dz+.08,.36,.16,.43,BLACK);
        }
        cub(b,x,y+1.67,z,.58,.13,.53,GOLD);
        for(int k=-1;k<=1;k++){cub(b,x+k*.19,y+1.80,z+.02,.15,.25+(k==0?.10:0),.20,GOLD);cub(b,x+k*.19,y+2.04+(k==0?.10:0),z+.02,.11,.09,.11,RED);}
    }
    private static void rapunzel(List<PartyParade.Box> b,long age){
        // Walk ahead of the brushing float; a continuous golden braid actually joins the two.
        platform(b,4.2,4.6,age,0xff744285,0xffbd83bd,GOLD);
        for(int s:new int[]{-1,1}){cub(b,s*1.84,1.56,-1.80,.24,2.6,.24,0xff9e7456);cub(b,s*1.84,4.16,-1.80,.58,.40,.58,GOLD);}
        cub(b,0,4.20,-1.80,3.9,.22,.33,0xffd7ad67);
        double x=-.45+.15*wave(age,1400,0),y=.10+.06*Math.abs(wave(age,620,0)),z=5.2;
        for(int i=0;i<4;i++)cub(b,x,y+i*.20,z,1.00-i*.12,.22,.66-i*.05,PURPLE);
        cub(b,x,y+.80,z,.51,.67,.38,0xffb16fc0);cub(b,x,y+.91,z+.20,.26,.43,.06,PINK);
        for(int s:new int[]{-1,1}){
            cub(b,x+s*.34,y+1.18,z,.26,.22,.28,0xffeec3e8);
            rod(b,x+s*.35,y+1.14,z,x+s*.43,y+.88+.14*wave(age,620,s*.25),z+.14,.17,SKIN,3);
        }
        cub(b,x,y+1.46,z,.55,.54,.50,SKIN);
        cub(b,x,y+1.89,z,.66,.23,.58,GOLD);cub(b,x-.28,y+1.49,z-.02,.16,.55,.48,GOLD);
        for(int s:new int[]{-1,1}){cub(b,x+s*.12,y+1.74,z+.273,.12,.10,.035,WHITE);cub(b,x+s*.12,y+1.76,z+.30,.055,.06,.025,GREEN);}
        // Full 8-block continuous braid, woven over shoulders and down to the brush platform.
        double lastX=x,lastY=y+1.73,lastZ=z-.27;
        for(int i=1;i<=42;i++){
            double q=i/42d,xx=mix(x,.22,q)+Math.sin(q*Math.PI*5+age*.002)*q*(1-q)*.52,
                yy=mix(y+1.73,.34,ease(q/.28))+1.68*ease((q-.65)/.35),
                zz=mix(z-.27,-2.1,q);
            rod(b,lastX,lastY,lastZ,xx,yy,zz,.20,GOLD,2);
            cub(b,xx+.09*Math.sin(i*1.6),yy-.08,zz,.12,.16,.23,i%2==0?0xfffce183:0xffdca940);
            if(i%9==0)cub(b,xx,yy+.10,zz,.16,.07,.16,i%2==0?PINK:WHITE);
            lastX=xx;lastY=yy;lastZ=zz;
        }
        // Fairy Godmother at the brush end: pale-blue hood and robe, pink bow, visible moving brush.
        double fx=.55,fy=1.56,fz=-1.28,arm=.25*wave(age,1050,0);
        for(int i=0;i<4;i++)cub(b,fx,fy+i*.19,fz,1.08-i*.10,.22,.83-i*.07,0xff7e9ecf);
        cub(b,fx,fy+.78,fz,.69,.62,.48,0xff91add8);
        cub(b,fx,fy+1.40,fz,.70,.65,.55,0xff91add8);
        cub(b,fx,fy+1.55,fz+.30,.48,.39,.12,SKIN);
        for(int s:new int[]{-1,1}){cub(b,fx+s*.12,fy+1.75,fz+.37,.085,.07,.03,BLACK);cub(b,fx+s*.14,fy+1.28,fz+.27,.25,.18,.075,PINK);}
        rod(b,fx-.36,fy+1.25,fz,fx-.40,fy+.74+arm,fz-.5,.22,0xff91add8,4);
        cub(b,fx-.40,fy+.60+arm,fz-.55,.22,.20,.23,SKIN);
        rod(b,fx-.40,fy+.74+arm,fz-.55,lastX,lastY+.14,lastZ,.08,0xff8a5639,5);
        cub(b,lastX,lastY+.11,lastZ,.34,.13,.35,0xffa56b40);
        for(int i=-2;i<=2;i++)cub(b,lastX+i*.064,lastY+.04,lastZ,.035,.09,.24,BLACK);
    }
    private static void dumbo(List<PartyParade.Box> b,long t){
        double x=1.80*wave(t,6200,0),y=4.0+.70*wave(t,3100,.1),z=.58*wave(t,6200,.25),flap=wave(t,800,0);
        int gray=0xff9aa5b1,light=0xffc1c7ce,inside=0xffdf9eb6;
        cub(b,x,y,z,.84,.81,1.25,gray);cub(b,x,y+.48,z+.55,.79,.71,.66,light);
        cub(b,x,y+.48,z+.94,.26,.32,.37,gray);
        rod(b,x,y+.48,z+1.10,x,y+.15+.15*flap,z+1.38,.22,gray,4);
        cub(b,x,y+.16+.15*flap,z+1.41,.24,.18,.22,light);
        for(int s:new int[]{-1,1}){
            // Segmented broad ears with a pink interior follow a genuine flap.
            for(int i=0;i<6;i++){
                double q=i/5d,xx=x+s*(.35+q*.92),yy=y+.62+q*.45*flap;
                cub(b,xx,yy,z+.50,.22,.71- q*.20,.28,gray);
                cub(b,xx,yy+.09,z+.66,.20,.50-q*.12,.07,inside);
            }
            cub(b,x+s*.19,y+.94,z+.91,.15,.15,.055,WHITE);cub(b,x+s*.18,y+.96,z+.947,.08,.10,.025,BLUE);
            for(int f:new int[]{-1,1})cub(b,x+s*.22,y-.16+.08*wave(t,900,s*.25),z+f*.39,.23,.28,.29,gray);
        }
        cub(b,x,y+.40,z+.53,.94,.14,.59,RED);cub(b,x,y+1.18,z+.53,.43,.10,.39,GOLD);cub(b,x,y+1.28,z+.53,.31,.22,.28,GOLD);
        rod(b,x,y+.43,z-.64,x+.17*flap,y+.18,z-.91,.085,gray,4);
    }
    private static void ironMan(List<PartyParade.Box> b,long age){
        double a=phase(age,7700)*Math.PI*2,x=2.35*Math.sin(a),y=5.1+.80*Math.sin(a*2+.2),z=1.35*Math.cos(a);
        int armor=0xffb52839,trim=0xffe7bc51,bright=0xff9df2ff;
        // Red/gold armor in forward-flight posture, legs tilted backwards.
        cub(b,x,y,z,.70,.75,.45,armor);cub(b,x,y+.22,z+.24,.50,.36,.07,trim);
        cub(b,x,y+.42,z+.292,.20,.20,.04,bright);cub(b,x,y+.47,z+.325,.13,.11,.025,WHITE);
        cub(b,x,y+.75,z+.13,.57,.57,.54,armor);cub(b,x,y+.84,z+.42,.45,.39,.09,trim);
        cub(b,x,y+1.02,z+.48,.32,.08,.025,bright);cub(b,x,y+.87,z+.48,.28,.055,.02,BLACK);
        for(int s:new int[]{-1,1}){
            cub(b,x+s*.39,y+.57,z,.28,.30,.30,armor);
            rod(b,x+s*.42,y+.64,z,x+s*.62,y+.45,z+.36,.25,trim,4);
            cub(b,x+s*.62,y+.33,z+.44,.24,.26,.29,armor);cub(b,x+s*.62,y+.40,z+.604,.13,.12,.036,bright);
            rod(b,x+s*.18,y+.10,z,x+s*.22,y-.37,z-.53,.29,armor,4);
            cub(b,x+s*.22,y-.48,z-.62,.29,.26,.31,trim);
            for(int j=0;j<6;j++){
                double q=(j+phase(age,300))/6;
                double sz=.17*(1-q)+.035;
                cub(b,x+s*.22,y-.42-q*.52,z-.79-q*.87,sz,sz,sz,j<2?WHITE:bright);
            }
        }
    }
    private static void bruniPascal(List<PartyParade.Box> b,long age){
        double x=-.92+.25*wave(age,1300,0),z=.18*wave(age,1300,.25),y=.10+.23*Math.abs(wave(age,650,0));
        int ice=0xff8d8cce,accent=0xffdba8e3;
        cub(b,x,y+.13,z,.52,.38,.72,ice);cub(b,x,y+.39,z+.35,.64,.43,.50,ice);
        cub(b,x,y+.42,z+.64,.48,.20,.17,accent);
        for(int s:new int[]{-1,1}){
            cub(b,x+s*.19,y+.57,z+.60,.18,.19,.07,BLACK);cub(b,x+s*.19,y+.68,z+.648,.055,.065,.025,WHITE);
            cub(b,x+s*.31,y+.07+.12*wave(age,650,s*.25),z+.21,.22,.16,.25,ice);
            cub(b,x+s*.22,y+.03,z-.22,.25,.15,.31,ice);
        }
        rod(b,x,y+.24,z-.33,x+.24*wave(age,650,0),y+.15,z-.85,.15,ice,5);
        for(int i=0;i<4;i++)cub(b,x+.04,y+.52+i*.10,z-.18+i*.13,.13-i*.018,.15,.11,i%2==0?PINK:CYAN);
        double px=.94+.25*wave(age,1300,.5),py=.10+.22*Math.abs(wave(age,650,.5)),pz=.17*wave(age,1300,.75);
        cub(b,px,py+.17,pz,.56,.49,.68,GREEN);cub(b,px,py+.56,pz+.27,.54,.53,.50,GREEN);cub(b,px,py+.49,pz+.59,.45,.26,.19,0xffa3d66d);
        for(int s:new int[]{-1,1}){
            cub(b,px+s*.27,py+.75,pz+.34,.24,.25,.24,0xffa3d66d);
            cub(b,px+s*.27,py+.81,pz+.48,.14,.14,.06,BLACK);cub(b,px+s*.27,py+.89,pz+.52,.045,.045,.022,WHITE);
            rod(b,px+s*.26,py+.44,pz,px+s*.41,py+.26+.12*wave(age,650,s*.25),pz+.18,.13,GREEN,3);
            cub(b,px+s*.23,py+.02,pz-.14,.26,.15,.28,GREEN);
        }
        // Pascal's curled chameleon tail is a real spiral of separate blocks.
        for(int i=0;i<=15;i++){
            double a=i*Math.PI*1.7/15,r=.33*(1-i/18d);
            cub(b,px+.26+Math.cos(a)*r,py+.46+Math.sin(a)*r,pz-.43,.13,.13,.14,GREEN);
        }
    }
    private static void cheshire(List<PartyParade.Box> b,long t){
        double q=phase(t,4500),y=1.35+.15*wave(t,2400,0),x=.45*wave(t,4500,0);
        boolean visible=q>.25&&q<.61||q>.76&&q<.86;
        int pink=0xffdc78b0,purple=0xffa3519e;
        // The smile is always visible. A whole stripped Cheshire cat flashes around it.
        if(visible){
            cub(b,x,y-.47,-.04,1.25,.74,.80,pink);cub(b,x,y+.23,.34,1.06,.88,.69,pink);
            for(int i=0;i<4;i++)cub(b,x,y-.43+i*.19,-.04,1.28,.08,.82,purple);
            for(int s:new int[]{-1,1}){
                cub(b,x+s*.38,y+1.05,.30,.24,.35,.27,purple);
                cub(b,x+s*.38,y+1.18,.47,.15,.19,.08,PINK);
                cub(b,x+s*.29,y+.78,.71,.26,.19,.075,GOLD);cub(b,x+s*.29,y+.82,.76,.10,.12,.03,BLACK);
                cub(b,x+s*.38,y-.56,.23,.35,.25,.38,purple);
            }
            cub(b,x,y+.56,.74,.19,.13,.11,purple);
            for(int i=0;i<11;i++){double a=i*Math.PI*1.6/10;
                cub(b,x+.65+Math.sin(a)*.53,y-.1+(1-Math.cos(a))*.46,-.30,.22,.24,.23,i%2==0?pink:purple);}
        }
        // Arc of individual luminous square teeth, not a plain floating rectangle.
        for(int i=0;i<11;i++){
            double xx=(i-5)*.106,yy=y+.35+Math.pow(xx/.54,2)*.14;
            cub(b,x+xx,yy,.746,.111,.16,.105,BLACK);
            cub(b,x+xx,yy+.025,.815,.090,.114,.07,WHITE);
        }
    }
}
