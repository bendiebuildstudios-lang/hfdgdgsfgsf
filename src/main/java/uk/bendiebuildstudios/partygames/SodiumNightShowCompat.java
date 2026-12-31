package uk.bendiebuildstudios.partygames;

import java.lang.reflect.Method;

/** Optional Sodium scheduling API verified in Minecraft 26.2 stable 0.9.0, .1, .2 and .4. */
final class SodiumNightShowCompat {
    private record Api(Method instance,Method rebuild){}
    private static final class Lazy {
        private static final Api API=find();
        private static Api find(){
            try{
                Class<?> renderer=Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer",false,SodiumNightShowCompat.class.getClassLoader());
                return new Api(renderer.getMethod("instanceNullable"),renderer.getMethod("scheduleRebuildForChunks",int.class,int.class,int.class,int.class,int.class,int.class,boolean.class));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException e){return null;}
        }
    }
    static boolean available(){return Lazy.API!=null;}
    static boolean rebuild(int[] sections){
        Api a=Lazy.API;if(a==null)return false;
        try{
            Object renderer=a.instance().invoke(null);
            if(renderer==null)return false;
            a.rebuild().invoke(renderer,sections[0],sections[1],sections[2],sections[3],sections[4],sections[5],true);
            return true;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException e){return false;}
    }
}
