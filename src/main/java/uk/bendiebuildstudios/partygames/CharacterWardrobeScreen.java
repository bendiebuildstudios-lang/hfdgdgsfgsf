package uk.bendiebuildstudios.partygames;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Live, private skin editing across all supported character roles. */
public final class CharacterWardrobeScreen extends Screen{
    private int category,page;
    private CharacterWardrobe.Entry selected;
    private PartyNpcPet avatar;
    private EditBox link;
    private String notice="";
    CharacterWardrobeScreen(){super(Component.literal("Character Wardrobe"));}
    private Button button(String label,int x,int y,int w,int h,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,Math.max(1,w),Math.max(1,h)).build());
    }
    private void refresh(){clearWidgets();init();}
    private void select(CharacterWardrobe.Entry entry){selected=entry;avatar=null;notice="";CharacterWardrobe.clearPreview();refresh();}
    private void group(int change){category=Math.floorMod(category+change,CharacterWardrobe.GROUPS.size());page=0;selected=null;avatar=null;notice="";CharacterWardrobe.clearPreview();refresh();}
    private String group(){return CharacterWardrobe.GROUPS.get(category);}
    @Override protected void init(){
        var entries=CharacterWardrobe.entries(group());if(selected==null||!entries.contains(selected))selected=entries.isEmpty()?null:entries.getFirst();
        int left=8,split=width/2,listW=Math.max(36,split-15),right=split+5;
        button("<",left,28,20,18,()->group(-1));button(">",width-28,28,20,18,()->group(1));
        int rows=Math.max(1,Math.min(9,(height-125)/19)),pages=Math.max(1,(entries.size()+rows-1)/rows);
        page=Math.min(Math.max(0,page),pages-1);
        for(int i=0;i<rows&&page*rows+i<entries.size();i++){var entry=entries.get(page*rows+i);
            String name=(entry.equals(selected)?"> ":"")+entry.name();
            button(font.plainSubstrByWidth(name,listW-8),left,51+i*19,listW,17,()->select(entry));
        }
        int nav=51+rows*19;button("<",left,nav,22,16,()->{page=Math.max(0,page-1);refresh();});
        button(">",left+listW-22,nav,22,16,()->{page=Math.min(pages-1,page+1);refresh();});
        if(selected!=null&&selected.editable()){
            int y=height-63;
            link=new EditBox(font,8,y,width-16,19,Component.literal("Direct HTTPS Minecraft skin URL"));
            link.setHint(Component.literal("Paste a direct 64×64 skin PNG URL"));link.setMaxLength(2048);link.setValue(CharacterWardrobe.skin(selected.id()));addRenderableWidget(link);
            int w=(width-24)/3;
            button("PREVIEW",8,y+23,w,19,()->{String url=link.getValue().strip();if(!CharacterWardrobe.validUrl(url)){notice="Enter a direct HTTPS Minecraft skin URL.";return;}CharacterWardrobe.preview(selected.id(),url);avatar=null;notice="Loading preview; save to apply.";});
            button("SAVE",12+w,y+23,w,19,()->{String url=link.getValue().strip();if(!CharacterWardrobe.validUrl(url)){notice="Enter a valid HTTPS skin URL.";return;}if(CharacterWardrobe.save(selected.id(),url)){avatar=null;notice="Saved for this character.";}else notice="Could not save; previous skin unchanged.";});
            button("RESET",16+2*w,y+23,w,19,()->{if(CharacterWardrobe.save(selected.id(),"")){link.setValue("");avatar=null;notice="Original skin restored.";}else notice="Could not reset the skin.";});
        }else link=null;
        button("CLOSE",width-62,height-19,54,16,this::onClose);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff121522);g.fill(0,0,width,25,0xff232b40);
        g.centeredText(font,Component.literal("CHARACTER WARDROBE"),width/2,8,0xffffd56b);
        g.centeredText(font,Component.literal(group()),width/2,33,0xffb8dcff);
        int split=width/2,right=split+6,top=50,bottom=height-78;
        if(selected!=null&&bottom>top+24){
            g.fill(right,top,width-8,bottom,0xff1b2539);
            g.centeredText(font,Component.literal(font.plainSubstrByWidth(selected.name(),width-right-14)),(right+width-8)/2,top+4,0xffffdf92);
            var mc=Minecraft.getInstance();
            if(selected.editable()&&mc.level!=null){
                if(avatar==null||avatar.level()!=mc.level)avatar=new PartyNpcPet(mc.level,"wardrobe_preview_"+selected.id());
                int modelSize=Math.max(10,Math.min((bottom-top-27)/2,(width-right-16)/2));
                PartyGamesGameScreen.drawPlayerPreviewSafe(g,right+2,top+17,width-10,bottom-2,modelSize,mx,my,avatar);
            }else{
                g.centeredText(font,Component.literal("Uses its original mob model"),(right+width-8)/2,top+22,0xffffd56b);
                g.centeredText(font,Component.literal("Player skins do not fit this animal."),(right+width-8)/2,top+35,0xffd9dbe3);
            }
        }
        if(!notice.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(notice,width-12)),width/2,height-76,0xffffd56b);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public void onClose(){CharacterWardrobe.clearPreview();super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
}
