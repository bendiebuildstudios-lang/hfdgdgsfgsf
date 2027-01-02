package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;

/** Source-entry integration audit; native render and live server targeting need in-game testing. */
public final class GetModelClipboardSmoke {
    private static String read(String name)throws Exception{return Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/"+name+".java"));}
    private static void need(boolean b,String text){if(!b)throw new AssertionError(text);}
    public static void main(String[] args)throws Exception{
        String clip=read("ModelClipboard"),client=read("PartyGamesClient"),hands=read("mixin/HungerHandMixin");
        for(String mark:new String[]{"ClientCommands.literal(\"getmodel\")","literal(\"clear\")","literal(\"preview\")","Display.ItemDisplay","itemDisplay.itemRenderState()","visible.itemStack()","ItemFrame","ArmorStand","ClipContext.Block.OUTLINE","RideCosmeticSnapshot.capture(chosen.item())","getDamageValue()","DATA","PartyGameLeave.anyGame()","mc.level!=entry.world()"})need(clip.contains(mark),"Missing clipboard path: "+mark);
        need(client.contains("dispatcher.register(ModelClipboard.commands())"),"Client command installed");
        need(hands.contains("if(actual==null)actual=uk.bendiebuildstudios.partygames.ModelClipboard.heldPreview()")&&hands.contains("partyGames$restoreHand"),"Last-priority visual hand restoration");
        for(String name:new String[]{"RidePassingProps","RideCustomSabers","PartyRhythmRideCosmetics","HungerArsenal","HungerBulletCosmetic","PartyCosmeticTransferScreen","HungerGamesMapManager","PartyBingoNpc","GuessWhoThemes","PartyStageShow","PartyMapEditor","PartyAlbum"})need(read(name).contains("ModelClipboard."),"Registration not wired: "+name);
        for(String forbidden:new String[]{"setItemSlot(","setItemStack(","getInventory().set","sendPacket(","sendCommand(","getEntityData(","readAdditionalSaveData("})need(!clip.contains(forbidden),"Unexpected mutation or hidden-data access: "+forbidden);
        need(read("PartyGamesHud").contains("ModelClipboard.hud"),"Clipboard visibility");
        need(read("PartyAlbum").contains("original=mc.player.getMainHandItem().copy()"),"Album use still validates real hand");
        System.out.println("Getmodel command, visible ItemStack, render-only preview and exact registration routes passed source audit.");
    }
}
