package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;

/** A shared client-only FOV lease; each game releases only its own override. */
final class GameViewOverrides {
    private static final GameFovLease FOV=new GameFovLease();
    private GameViewOverrides(){}
    static void acquire(String owner,Minecraft mc){
        int current=mc.options.fov().get();
        int value=FOV.acquire(owner,current);
        if(current!=value)mc.options.fov().set(value);
    }
    static void release(String owner,Minecraft mc){
        FOV.release(owner).ifPresent(value->{if(mc.options.fov().get()!=value)mc.options.fov().set(value);});
    }
}
