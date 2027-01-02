package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Saved public-account heads and manual lookup, available without the player nearby. */
final class BendiePortraitPicker extends Screen{
    private EditBox input;
    private Button choose;
    private boolean submitted;
    private String saved="";
    private int page,rows,w,x,y;
    BendiePortraitPicker(){super(Component.literal("Bendie Launcher heads"));}
    private List<String> heads(){return BendieSavedHeads.names();}
    private int pages(){return Math.max(1,(heads().size()+rows-1)/rows);}
    private void pick(String name){
        saved=name;submitted=BendieFireworkLauncher.chooseName(name);
        if(submitted&&!BendieFireworkLauncher.selecting())Minecraft.getInstance().gui.setScreen(null);
    }
    private void rebuild(){if(input!=null)saved=input.getValue();clearWidgets();init();}
    private void add(String name,int bx,int by,int bw,int bh,Runnable run){
        addRenderableWidget(Button.builder(Component.literal(name),b->run.run()).bounds(bx,by,bw,bh).build());
    }
    @Override protected void init(){
        w=Math.min(304,width-20);x=(width-w)/2;y=12;
        rows=Math.max(1,Math.min(8,(height-146)/20));page=Math.max(0,Math.min(page,pages()-1));
        input=new EditBox(font,x+7,y+28,w-14-74,20,Component.literal("Minecraft username"));
        input.setMaxLength(16);input.setValue(saved);addRenderableWidget(input);
        choose=Button.builder(Component.literal("SELECT"),b->pick(input.getValue().trim())).bounds(x+w-77,y+28,70,20).build();addRenderableWidget(choose);
        List<String> list=heads();
        for(int i=0;i<rows;i++){
            int n=page*rows+i;if(n>=list.size())break;
            String name=list.get(n);int py=y+66+i*20;
            add(name,x+27,py,w-59,18,()->pick(name));
            add("×",x+w-30,py,23,18,()->{BendieSavedHeads.forget(name);rebuild();});
        }
        int footer=y+66+rows*20;
        add("◀",x+7,footer,26,18,()->{if(page>0){page--;rebuild();}});
        add("▶",x+w-33,footer,26,18,()->{if(page+1<pages()){page++;rebuild();}});
        int half=(w-19)/2;
        add("SAVE ALL ONLINE",x+7,footer+22,half,20,()->{BendieFireworkLauncher.saveAllHeads();rebuild();});
        add("MY FACE",x+12+half,footer+22,w-19-half,20,()->{BendieFireworkLauncher.resetPortrait();Minecraft.getInstance().gui.setScreen(null);});
        add("CANCEL",x+7,footer+45,w-14,18,this::onClose);
    }
    @Override public void tick(){
        super.tick();if(!BendieFireworkLauncher.equipped()){Minecraft.getInstance().gui.setScreen(null);return;}
        if(input!=null)saved=input.getValue();
        if(choose!=null)choose.active=!BendieFireworkLauncher.selecting()&&BendieFireworkLauncher.validName(saved.trim());
        // Fetch only the displayed page of public skins, through the existing bounded resolver.
        if(!BendieFireworkLauncher.selecting()){
        var listed=heads();
        for(int i=page*rows;i<Math.min((page+1)*rows,listed.size());i++){
            String name=listed.get(i);
            if(BendieSavedHeads.texture(name)==null){
                var resolved=PartyLobbySkins.portrait(name);
                if(resolved.ready())BendieSavedHeads.cache(name,resolved.skin().body().texturePath());
            }
        }
        }
        if(submitted&&!BendieFireworkLauncher.selecting()&&BendieFireworkLauncher.selectionStatus().startsWith("Selected:"))Minecraft.getInstance().gui.setScreen(null);
    }
    @Override public void onClose(){BendieFireworkLauncher.cancelSelection();Minecraft.getInstance().gui.setScreen(null);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int bottom=y+66+rows*20+64;
        g.fill(0,0,width,height,0x991c172c);g.fill(x-2,y-2,x+w+2,bottom+2,0xff9876d5);g.fill(x,y,x+w,bottom,0xff30243f);
        g.centeredText(font,Component.literal("BENDIE LAUNCHER • SAVED HEADS"),width/2,y+6,0xffffd15d);
        String status=BendieFireworkLauncher.selectionStatus();if(status.isBlank())status="Current: "+BendieFireworkLauncher.portraitName();
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(status,w-12)),width/2,y+17,0xfff7f0ff);
        List<String> list=heads();
        g.centeredText(font,Component.literal(list.size()+" saved • choose a head, even if offline"),width/2,y+53,0xffb9a9e9);
        for(int i=0;i<rows;i++){
            int n=page*rows+i;if(n>=list.size())break;int py=y+66+i*20;
            var texture=BendieSavedHeads.texture(list.get(n));
            if(texture==null){g.fill(x+8,py+1,x+24,py+17,0xff5a476f);g.centeredText(font,Component.literal(list.get(n).substring(0,1).toUpperCase(java.util.Locale.ROOT)),x+16,py+5,0xfff7f0ff);}
            else{
                g.blit(texture,x+8,py+1,x+24,py+17,8/64f,16/64f,8/64f,16/64f);
                g.blit(texture,x+8,py+1,x+24,py+17,40/64f,48/64f,8/64f,16/64f);
            }
        }
        g.centeredText(font,Component.literal((page+1)+"/"+pages()),width/2,y+70+rows*20,0xfff7f0ff);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}
