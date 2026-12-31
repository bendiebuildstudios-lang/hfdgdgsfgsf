package uk.bendiebuildstudios.partygames;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Local-only display avatars always show the player texture's outer skin layers. */
class PartySkinPlayer extends RemotePlayer {
    PartySkinPlayer(ClientLevel level,GameProfile profile){super(level,profile);}
    @Override public boolean isModelPartShown(PlayerModelPart part){
        return part!=PlayerModelPart.CAPE||super.isModelPartShown(part);
    }
}
