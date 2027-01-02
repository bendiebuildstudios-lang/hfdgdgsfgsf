package uk.bendiebuildstudios.partygames;

import java.nio.file.Path;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Only use for paths explicitly produced by local trusted mod commands. Never auto-link server chat. */
final class LocalFileChat {
    private LocalFileChat(){}
    static MutableComponent path(Path path){
        Path absolute=path.toAbsolutePath().normalize();
        return Component.literal(absolute.toString()).withStyle(s->s.withColor(0x55FFFF).withUnderlined(true).withClickEvent(new ClickEvent.OpenFile(absolute.toString())));
    }
    static MutableComponent saved(String prefix,Path file){
        var message=Component.literal(prefix).append(path(file));
        Path parent=file.toAbsolutePath().normalize().getParent();
        if(parent!=null)message.append(Component.literal("  [Open folder]").withStyle(s->s.withColor(0x55FF55).withUnderlined(true).withClickEvent(new ClickEvent.OpenFile(parent.toString()))));
        return message;
    }
}
