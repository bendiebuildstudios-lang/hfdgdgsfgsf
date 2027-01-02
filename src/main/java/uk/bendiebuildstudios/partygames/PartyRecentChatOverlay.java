package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import java.util.Optional;

/** A small read-only copy of delivered chat while a Party Games fullscreen menu covers the HUD. */
public final class PartyRecentChatOverlay {
    private static final RecentPartyChatBuffer BUFFER=new RecentPartyChatBuffer();
    private static final int MAX_MESSAGES=5,MAX_LINES=7,ROW=10;
    private static Object connection;
    private record RenderLine(Component text,double opacity){}
    private PartyRecentChatOverlay(){}
    private static long now(){return System.nanoTime()/1_000_000L;}
    private static synchronized boolean currentWorld(Minecraft mc){
        if(mc==null)return false;Object next=mc.getConnection();
        if(next!=connection){connection=next;BUFFER.clear();}
        return next!=null&&mc.player!=null&&mc.level!=null;
    }
    /** Hook receives only the ChatComponent message already being delivered locally. */
    public static void capture(Component message){
        var mc=Minecraft.getInstance();
        if(message!=null&&currentWorld(mc)){
            var spans=new ArrayList<RecentPartyChatBuffer.Span>();
            message.visit((style,text)->{
                spans.add(new RecentPartyChatBuffer.Span(text,style.getColor()==null?RecentPartyChatBuffer.DEFAULT:style.getColor().getValue()));
                return Optional.empty();
            },Style.EMPTY);
            BUFFER.add(spans,now());
        }
    }
    static boolean owns(Screen screen){
        return screen!=null&&!(screen instanceof ChatScreen)&&screen.getClass().getName().startsWith("uk.bendiebuildstudios.partygames.");
    }
    static void render(Screen screen,GuiGraphicsExtractor graphics){
        var mc=Minecraft.getInstance();
        if(!owns(screen)||!currentWorld(mc)||mc.gui.screen()!=screen)return;
        int w=graphics.guiWidth(),h=graphics.guiHeight();if(w<120||h<75)return;
        int width=Math.min(250,Math.max(90,w*39/100)),bottom=h-30;
        int limit=Math.min(MAX_LINES,Math.max(2,(h-62)/ROW));long now=now();
        var recent=BUFFER.recent(now,MAX_MESSAGES);if(recent.isEmpty())return;
        var groups=new ArrayList<List<RenderLine>>();int lineCount=0,panelWidth=0;
        // Prefer complete recent feedback; fit it from newest to oldest in the compact panel.
        for(int i=recent.size()-1;i>=0&&lineCount<limit;i--){
            var item=recent.get(i);double opacity=RecentPartyChatBuffer.opacity(now,item.at());if(opacity<.055)continue;
            var group=new ArrayList<RenderLine>();String full=item.text(),rest=full;int offset=0,groupLimit=Math.min(3,limit-lineCount);
            while(!rest.isBlank()&&group.size()<groupLimit){
                String part=mc.font.plainSubstrByWidth(rest,width-10);if(part.isEmpty())break;
                if(part.length()<rest.length()){int split=part.lastIndexOf(' ');if(split>0&&split>part.length()/2)part=part.substring(0,split);}
                String remainingRaw=rest.substring(part.length()),remaining=remainingRaw.stripLeading();
                boolean ellipsis=group.size()==groupLimit-1&&!remaining.isBlank();
                String drawn=ellipsis?mc.font.plainSubstrByWidth(part,Math.max(8,width-10-mc.font.width("…"))):part;
                var piece=Component.empty();int last=RecentPartyChatBuffer.DEFAULT;
                for(var span:item.slice(offset,offset+drawn.length())){
                    var segment=Component.literal(span.text());last=span.rgb();
                    if(last!=RecentPartyChatBuffer.DEFAULT){final int color=last;segment.withStyle(style->style.withColor(color));}
                    piece.append(segment);
                }
                if(ellipsis){var marker=Component.literal("…");if(last!=RecentPartyChatBuffer.DEFAULT){final int color=last;marker.withStyle(style->style.withColor(color));}piece.append(marker);}
                group.add(new RenderLine(piece,opacity));panelWidth=Math.max(panelWidth,mc.font.width(drawn+(ellipsis?"…":""))+10);
                offset+=part.length()+remainingRaw.length()-remaining.length();rest=ellipsis?"":remaining;
            }
            if(!group.isEmpty()){lineCount+=group.size();groups.add(group);}
        }
        if(lineCount==0)return;Collections.reverse(groups);int x=6,y=bottom-lineCount*ROW-3;
        // No input widgets, no clickable chat copies, no rendering on vanilla chat/screens.
        for(var group:groups)for(var line:group){
            int bg=(int)(170*line.opacity())<<24|0x101722;
            int fg=(int)(255*line.opacity())<<24|0xf5f6ff;
            graphics.fill(x,y-1,x+Math.min(width,panelWidth),y+ROW-1,bg);
            graphics.text(mc.font,line.text(),x+4,y,fg);y+=ROW;
        }
    }
}
