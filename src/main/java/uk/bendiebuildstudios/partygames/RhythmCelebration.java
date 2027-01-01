package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import java.util.Random;

/** Local, colourful festival bursts with native rocket launch and burst sound cues. */
final class RhythmCelebration {
    private static final int[] COLORS={0xff416c,0x37dcff,0xb667ff,0xffdd44,0x58fa91,0xff8b35};
    private static Object world;private static int ticks=-1;
    private RhythmCelebration(){}
    static void start(){var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;world=mc.level;ticks=0;}
    static void tick(Minecraft mc){
        if(ticks<0)return;if(mc.player==null||mc.level==null||world!=mc.level){ticks=-1;return;}
        int age=ticks++;if(age>=78){ticks=-1;return;}
        int wave=age/22,phase=age%22;if(wave>=3)return;
        if(phase==0)PartyGamesAudio.playMinecraftSound("entity.firework_rocket.launch",1f);
        if(phase==7)PartyGamesAudio.playMinecraftSound("entity.firework_rocket.blast",1f);
        if(phase==15)PartyGamesAudio.playMinecraftSound("entity.firework_rocket.twinkle",1.12f);
        var forward=mc.player.getLookAngle();var right=new net.minecraft.world.phys.Vec3(-forward.z,0,forward.x).normalize();
        double offset=(wave-1)*2.8,px=mc.player.getX()+forward.x*5+right.x*offset,py=mc.player.getY()+3.8,pz=mc.player.getZ()+forward.z*5+right.z*offset;
        if(phase<7){mc.level.addParticle(ParticleTypes.FIREWORK,px,py-2+phase*.28,pz,0,.12,0);return;}
        if(phase>18||phase%2==0)return;
        double radius=Math.min(2.4,(phase-6)*.22);int col=COLORS[wave*2%COLORS.length],alt=COLORS[(wave*2+1)%COLORS.length];
        Random rand=new Random(190+wave);
        for(int i=0;i<28;i++){
            double z=rand.nextDouble()*2-1,angle=rand.nextDouble()*Math.PI*2,flat=Math.sqrt(1-z*z);
            double x=Math.cos(angle)*flat,y=Math.sin(angle)*flat;
            mc.level.addParticle(new DustParticleOptions(i%3==0?alt:col,1.05f),px+x*radius,py+y*radius-.018*phase*phase*.08,pz+z*radius,x*.035,y*.035,z*.035);
        }
    }
    static void hud(GuiGraphicsExtractor g,long ms){
        if(ms<0||ms>3400)return;int w=g.guiWidth(),h=g.guiHeight();
        for(int wave=0;wave<3;wave++){
            double age=(ms-wave*430-250)/1000d;if(age<0||age>2.1)continue;double fade=Math.min(1,(2.1-age)*1.2);
            int cx=(int)(w*(wave==0?.23:wave==1?.77:.5)),cy=(int)(h*(wave==2?.24:.33));
            for(int i=0;i<32;i++){
                double angle=(i*2*Math.PI/32)+wave*.4,radius=Math.min(w,h)*.19*(1-Math.exp(-age*3));double x=cx+Math.cos(angle)*radius,y=cy+Math.sin(angle)*radius+age*age*5;
                int color=(int)(255*fade)<<24|COLORS[(i+wave*2)%COLORS.length],size=i%5==0?3:2;
                g.fill((int)x-size,(int)y-size,(int)x+size,(int)y+size,color);
            }
        }
    }
}
