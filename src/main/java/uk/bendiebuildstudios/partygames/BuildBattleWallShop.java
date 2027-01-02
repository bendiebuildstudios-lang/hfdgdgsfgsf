package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Browse and preview the actual wall palettes before buying/equipping with Bingold. */
final class BuildBattleWallShop extends Screen {
    private static final int GOLD=0xffffd66d,TEAL=0xff86f1bf;
    private final Screen previous;
    private int selected,page,rows,left,top,panelW,listW,previewX,bottom;
    private boolean first=true;
    private String message="";
    BuildBattleWallShop(Screen previous){
        super(Component.literal("Build Battle • Wall Shop"));this.previous=previous;
        String equipped=CosmeticProfile.equippedBuildBattleWall();
        for(int i=0;i<BuildBattleWallCatalog.STYLES.size();i++)if(BuildBattleWallCatalog.STYLES.get(i).id().equals(equipped)){selected=i;break;}
    }
    private BuildBattleWallCatalog.Style choice(){return BuildBattleWallCatalog.STYLES.get(selected);}
    private int cost(BuildBattleWallCatalog.Style s){return CosmeticProfile.shopPrice(s.id(),s.price());}
    private String rowLabel(BuildBattleWallCatalog.Style s){
        boolean owned=CosmeticProfile.isOwned(s.id());
        return (CosmeticProfile.isEquipped(s.id())?"✓ ":owned?"• ":"")+s.name()+(owned?"":" • "+cost(s));
    }
    private void rebuild(){clearWidgets();init();}
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0&&mx>=left&&mx<left+listW){int next=MenuWheel.page(page,Math.max(1,(BuildBattleWallCatalog.STYLES.size()+rows-1)/Math.max(1,rows)),sy);if(next!=page){page=next;selected=page*rows;message="";rebuild();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override protected void init(){
        panelW=Math.min(430,width-12);left=(width-panelW)/2;top=44;bottom=height-30;
        listW=Math.max(80,panelW*47/100);previewX=left+listW+8;
        rows=Math.max(1,Math.min(7,(height-105)/22));int pages=Math.max(1,(BuildBattleWallCatalog.STYLES.size()+rows-1)/rows);
        if(first){page=selected/rows;first=false;}page=Math.min(page,pages-1);if(selected<page*rows||selected>=((page+1)*rows))selected=Math.min(BuildBattleWallCatalog.STYLES.size()-1,page*rows);
        for(int i=0;i<rows&&page*rows+i<BuildBattleWallCatalog.STYLES.size();i++){
            int n=page*rows+i;var style=BuildBattleWallCatalog.STYLES.get(n);String label=font.plainSubstrByWidth(rowLabel(style),Math.max(10,listW-8));
            var widget=Button.builder(Component.literal((selected==n?"▶ ":"")+label),b->{selected=n;message="";rebuild();});
            addRenderableWidget(widget.bounds(left,top+i*22,listW,20).build());
        }
        if(pages>1){
            var prev=Button.builder(Component.literal("◀"),b->{page=Math.max(0,page-1);selected=page*rows;message="";rebuild();}).bounds(left,bottom-24,27,19).build();prev.active=page>0;addRenderableWidget(prev);
            var next=Button.builder(Component.literal("▶"),b->{page=Math.min(pages-1,page+1);selected=page*rows;message="";rebuild();}).bounds(left+listW-27,bottom-24,27,19).build();next.active=page+1<pages;addRenderableWidget(next);
        }
        var style=choice();boolean owned=CosmeticProfile.isOwned(style.id()),equipped=CosmeticProfile.isEquipped(style.id()),token=CosmeticProfile.plunderSecondsRemaining()>0;
        int price=cost(style),pw=left+panelW-previewX;String action=equipped?"EQUIPPED":owned?"EQUIP":token?"BORROW FREE":"BUY ◆ "+price;
        var buy=Button.builder(Component.literal(action),b->{if(CosmeticProfile.buyOrEquip(style.id(),price)){message="Equipped "+style.name();BuildBattle.refreshWallStyle();}else message="Could not buy/equip. Check Bingold.";rebuild();}).bounds(previewX,bottom-23,pw,20).build();
        buy.active=!equipped&&(owned||token||CosmeticProfile.bingold()>=price);addRenderableWidget(buy);
        addRenderableWidget(Button.builder(Component.literal("BACK"),b->onClose()).bounds(left,bottom+3,panelW,20).build());
    }
    private void tile(GuiGraphicsExtractor g,String material,int x,int y,int w,int h){
        if(w<=0||h<=0)return;
        var texture=Identifier.fromNamespaceAndPath("minecraft","textures/block/"+BuildBattleWallCatalog.texture(material)+".png");
        g.blit(texture,x,y,x+w,y+h,0,1,0,1);
    }
    private void tiled(GuiGraphicsExtractor g,String material,int x,int y,int w,int h,int size){
        for(int yy=0;yy<h;yy+=size)for(int xx=0;xx<w;xx+=size)tile(g,material,x+xx,y+yy,Math.min(size,w-xx),Math.min(size,h-yy));
    }
    private void wallPreview(GuiGraphicsExtractor g,BuildBattleWallCatalog.Style s,int x,int y,int w,int h){
        int tile=Math.max(8,Math.min(20,w/8)),base=Math.max(tile,h*8/50),trim=Math.max(2,tile/5),post=Math.max(3,tile/3);
        g.fill(x-3,y-3,x+w+3,y+h+3,0xff526077);
        tiled(g,s.upper(),x,y,w,h-base,tile);tiled(g,s.base(),x,y+h-base,w,base,tile);
        tiled(g,s.trim(),x,y+h-base,w,trim,tile);
        for(int k=0;k<4;k++)tiled(g,s.post(),x+(w-post)*k/3,y,post,h,tile);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xf0181628);g.centeredText(font,Component.literal("BUILD BATTLE • WALL SHOP"),width/2,9,GOLD);
        String balance="BINGOLD ◆ "+CosmeticProfile.bingold()+(CosmeticProfile.plunderSecondsRemaining()>0?" • PLUNDER ACTIVE":"");
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(balance,width-12)),width/2,23,TEAL);
        var style=choice();int pw=left+panelW-previewX,cx=previewX+pw/2;
        g.fill(previewX-2,top-3,previewX+pw+2,bottom-28,0xff26213b);
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(style.name(),Math.max(8,pw-8))),cx,top+3,GOLD);
        int y=top+18,h=Math.max(8,Math.min(125,bottom-56-y)),w=Math.max(8,pw-14);
        wallPreview(g,style,previewX+7,y,w,h);
        if(h>=35)g.centeredText(font,Component.literal("27×27 • 50 high"),cx,Math.min(bottom-40,y+h+6),0xffd7d9e4);
        if(!message.isBlank())g.centeredText(font,Component.literal(font.plainSubstrByWidth(message,pw-5)),cx,bottom-36,TEAL);
        int pages=Math.max(1,(BuildBattleWallCatalog.STYLES.size()+rows-1)/rows);
        if(pages>1)g.centeredText(font,Component.literal((page+1)+"/"+pages),left+listW/2,bottom-20,0xffd7d9e4);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(previous);}
    @Override public boolean isPauseScreen(){return false;}
}
