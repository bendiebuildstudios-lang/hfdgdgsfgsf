package uk.bendiebuildstudios.partygames;
import java.nio.file.Path;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
/** Only locally generated chat links, targeting paths already supplied by the mod. */
final class PartyLocalPaths {
    private PartyLocalPaths(){}
    static Component link(Path path){
        String file=path.toAbsolutePath().normalize().toString();
        return Component.literal(file).withStyle(style->style.withColor(ChatFormatting.AQUA).withUnderlined(true).withClickEvent(new ClickEvent.OpenFile(file)));
    }
}
