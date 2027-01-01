package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.BlockHitResult;

/** Real placed levers may be used as input locations for the host-owned virtual circuit.
 * Never call use, setBlock, or send a block interaction packet. */
final class AmongLightsLevers {
    private AmongLightsLevers(){}
    static List<BlockPos> linked(Minecraft mc,PartyMapEditor.Point panel){
        if(mc.level==null||panel==null)return List.of();
        List<BlockPos> found=new ArrayList<>();
        for(int x=-2;x<=2;x++)for(int y=-2;y<=2;y++)for(int z=-2;z<=2;z++){
            BlockPos p=new BlockPos(panel.x()+x,panel.y()+y,panel.z()+z);
            if(mc.level.getBlockState(p).getBlock() instanceof LeverBlock)found.add(p);
        }
        found.sort(Comparator.comparingInt((BlockPos p)->p.getX()).thenComparingInt(p->p.getY()).thenComparingInt(p->p.getZ()));
        // A partial or missing panel remains fully usable through the virtual GUI.
        return found.size()<AmongLightsCircuit.SWITCH_COUNT?List.of():List.copyOf(found.subList(0,AmongLightsCircuit.SWITCH_COUNT));
    }
    static int clicked(Minecraft mc,PartyMapEditor.Point panel){
        if(!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK)return -1;
        return linked(mc,panel).indexOf(hit.getBlockPos());
    }
    private static long lastClick;
    static boolean debounce(){long now=System.currentTimeMillis();if(now-lastClick<250)return false;lastClick=now;return true;}
}
