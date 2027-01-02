package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import java.lang.reflect.*;

/** Real vanilla model extracted from an untracked display entity. Never
 * registered with the level, never ticked, never sent to a server. */
final class LavaDragonVisual {
    private LavaDragonVisual(){}
    private static EnderDragon dragon;
    private static Object run;
    private static double sx,sy,sz,yaw;
    private static long last,historyAt;
    private static float previousFlap;
    private static Field flap,oldFlap;
    private static Object history;
    private static Method recordHistory;
    private static boolean warned;
    static void clear(){
        dragon=null;run=null;history=null;recordHistory=null;flap=null;oldFlap=null;last=historyAt=0;warned=false;
    }

    private static Field field(Class<?> type,String name){
        for(Class<?> c=type;c!=null;c=c.getSuperclass())try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}catch(ReflectiveOperationException|RuntimeException ignored){}
        return null;
    }
    private static void prepareHistory(EnderDragon e){
        flap=field(e.getClass(),"flapTime");oldFlap=field(e.getClass(),"oFlapTime");
        // Flight history was separated into its own native holder in newer
        // versions. Resolve the small render-only API once, not per frame.
        for(Method m:e.getClass().getMethods())try{
            if(m.getParameterCount()==0&&m.getReturnType().getSimpleName().contains("FlightHistory")){history=m.invoke(e);if(history!=null)break;}
        }catch(ReflectiveOperationException|RuntimeException ignored){}
        if(history==null)for(Field f:e.getClass().getDeclaredFields())try{
            if(f.getType().getSimpleName().contains("FlightHistory")){f.setAccessible(true);history=f.get(e);if(history!=null)break;}
        }catch(ReflectiveOperationException|RuntimeException ignored){}
        if(history!=null)for(Method m:history.getClass().getMethods()){
            Class<?>[] types=m.getParameterTypes();
            if(m.getName().equals("record")&&types.length==2&&types[0]==double.class&&(types[1]==float.class||types[1]==double.class)){recordHistory=m;break;}
        }
    }
    private static void history(double y,float yaw){
        if(recordHistory==null)return;
        try{
            if(recordHistory.getParameterTypes()[1]==float.class)recordHistory.invoke(history,y,yaw);
            else recordHistory.invoke(history,y,(double)yaw);
        }catch(ReflectiveOperationException|RuntimeException ignored){recordHistory=null;}
    }
    private static void flap(float value){
        try{if(oldFlap!=null)oldFlap.setFloat(dragon,previousFlap);if(flap!=null)flap.setFloat(dragon,value);}catch(ReflectiveOperationException|RuntimeException ignored){}
        previousFlap=value;
    }
    static void extract(LevelRenderState state,Object identity,double x,double y,double z,double playerX,double playerZ){
        Minecraft mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||identity==null){clear();return;}
        if(dragon!=null&&dragon.level()!=mc.level)clear();
        long now=System.nanoTime()/1_000_000;
        try{
            double targetYaw=LavaDragonMotion.yaw(playerX-x,playerZ-z);
            if(dragon==null||run!=identity){
                clear();run=identity;
                var holder=BuiltInRegistries.ENTITY_TYPE.get(Identifier.fromNamespaceAndPath("minecraft","ender_dragon")).orElseThrow().value();
                @SuppressWarnings("unchecked") var type=(EntityType<? extends EnderDragon>)(EntityType<?>)holder;
                dragon=new EnderDragon(type,mc.level);dragon.setId(-398501);
                sx=x;sy=y;sz=z;yaw=targetYaw;last=now;historyAt=now;
                prepareHistory(dragon);
                for(int i=0;i<64;i++)history(sy,(float)yaw);
            }else{
                long dt=Math.max(0,now-last);
                // Respawn/recovery can reset the hazard instantly; never fly
                // through the whole course to catch up with a reset.
                if(Math.hypot(x-sx,z-sz)>6){sx=x;sy=y;sz=z;yaw=targetYaw;for(int i=0;i<64;i++)history(sy,(float)yaw);}
                else{sx=LavaDragonMotion.step(sx,x,dt);sy=LavaDragonMotion.step(sy,y,dt);sz=LavaDragonMotion.step(sz,z,dt);yaw=LavaDragonMotion.approachAngle(yaw,targetYaw,Math.min(1,dt/110d));}
                last=now;
                if(now-historyAt>=40){history(sy,(float)yaw);historyAt=now;}
            }
            dragon.setPos(sx,sy,sz);dragon.setYRot((float)yaw);dragon.setXRot(0);
            dragon.tickCount=(int)(now/50L%1000000);
            flap((float)((now%24000L)/750.0));
            var render=mc.getEntityRenderDispatcher().extractEntity(dragon,1f);
            render.x=sx;render.y=sy;render.z=sz;render.lightCoords=15728880;render.nameTag=null;
            state.entityRenderStates.add(render);
        }catch(RuntimeException ex){if(!warned){warned=true;System.err.println("[PartyGames] Virtual lava dragon model unavailable: "+ex);}}
    }
}
