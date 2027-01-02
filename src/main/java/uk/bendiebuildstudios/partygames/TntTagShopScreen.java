package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Preview-first TNT Tag shop and owned-style locker. Purchases only spend Bingold. */
final class TntTagShopScreen extends Screen {
    private static final int BG=0xff121825,PANEL=0xff212b3e,INK=0xff182030,WHITE=0xfff5f5fb,GOLD=0xffffd36b;
    private final Screen previous;
    private boolean locker,confirm;
    private String selected=CosmeticProfile.equippedTntSkin(),message="";
    private int page,quote,wheelPages=1,wheelRight;
    private final List<Click> clicks=new ArrayList<>();
    private record Click(int x,int y,int w,int h,Runnable run){}
    TntTagShopScreen(Screen previous){super(Component.literal("TNT Tag Shop"));this.previous=previous;}
    static void open(){var mc=Minecraft.getInstance();mc.execute(()->mc.gui.setScreen(new TntTagShopScreen(null)));}
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(previous);}
    @Override public boolean isPauseScreen(){return false;}
    private void select(String id){selected=id;confirm=false;message="";}
    private void tab(boolean owned){locker=owned;page=0;select("");}
    private int price(TntTagCatalog.Offer item){return CosmeticProfile.isOwned(item.id())||CosmeticProfile.plunderSecondsRemaining()>0?0:CosmeticProfile.shopPrice(item.id(),item.price());}
    private void centre(GuiGraphicsExtractor g,String s,int cx,int y,int max,int colour){
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(s,Math.max(1,max))),cx,y,colour);
    }
    private void key(GuiGraphicsExtractor g,String name,int x,int y,int w,int h,boolean selected,boolean enabled,int mx,int my,Runnable run){
        if(w<2||h<2)return;
        boolean hover=enabled&&mx>=x&&mx<x+w&&my>=y&&my<y+h;
        g.fill(x,y,x+w,y+h,selected?GOLD:hover?0xff89a9d5:enabled?0xff60718b:0xff414653);
        g.fill(x+1,y+1,x+w-1,y+h-1,enabled?0xff263348:0xff252b35);
        centre(g,name,x+w/2,y+Math.max(1,(h-8)/2),w-4,enabled?WHITE:0xff9da6b8);
        if(enabled)clicks.add(new Click(x,y,w,h,run));
    }
    private void model(GuiGraphicsExtractor g,String id,int cx,int cy,int size){
        if(size<5)return;
        var pose=g.pose();pose.pushMatrix();
        try{pose.translate(cx-size/2f,cy-size/2f);pose.scale(size/16f,size/16f);g.item(TntTagCosmetics.stack(id),0,0);}
        finally{pose.popMatrix();}
    }
    private void equip(TntTagCatalog.Offer item){
        if(CosmeticProfile.buyOrEquipTntSkin(item.id(),0)){confirm=false;message=item.name()+" equipped!";}
        else{confirm=false;message="Could not save selection.";}
    }
    private void confirmBuy(TntTagCatalog.Offer item){
        if(CosmeticProfile.isOwned(item.id())){equip(item);return;}
        int current=price(item);
        if(current!=quote){confirm=false;message="Price changed. Review it first.";return;}
        if(current>CosmeticProfile.bingold()){confirm=false;message="Not enough Bingold.";return;}
        if(CosmeticProfile.buyOrEquipTntSkin(item.id(),quote)){confirm=false;message="Purchased and equipped!";}
        else{confirm=false;message="Purchase not saved.";}
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        clicks.clear();wheelPages=1;g.fill(0,0,width,height,BG);
        if(width<100||height<86){key(g,"BACK",4,4,54,20,false,true,mx,my,this::onClose);return;}
        g.fill(0,0,width,30,INK);g.fill(0,28,width,30,GOLD);
        key(g,"BACK",6,5,49,19,false,true,mx,my,this::onClose);
        int walletW=Math.min(95,Math.max(45,width/4));
        centre(g,"TNT TAG",width/2,8,Math.max(15,width-130),GOLD);
        centre(g,"◆ "+CosmeticProfile.bingold(),width-walletW/2-4,8,walletW,WHITE);
        int tabW=Math.max(38,Math.min(110,(width-18)/2));
        key(g,"SHOP",7,35,tabW,20,!locker,true,mx,my,()->tab(false));
        key(g,"LOCKER",11+tabW,35,tabW,20,locker,true,mx,my,()->tab(true));
        List<TntTagCatalog.Offer> stock=locker?TntTagCatalog.offers().stream().filter(o->CosmeticProfile.isOwned(o.id())).toList():TntTagCatalog.offers();
        int top=61,bottom=height-27,previewW=Math.max(44,(width-18)*46/100),px=width-previewW-6;
        int gx=6,gw=px-gx-5,gh=Math.max(1,bottom-top);
        if(gh<18||gw<18){centre(g,"Increase GUI space for preview",width/2,64,width-10,WHITE);return;}
        int cols=gw>=132?2:1,rows=Math.max(1,gh/63),per=cols*rows;
        int pages=Math.max(1,(stock.size()+per-1)/per);page=Math.max(0,Math.min(page,pages-1));wheelPages=pages;wheelRight=gx+gw;
        if(stock.stream().noneMatch(o->o.id().equals(selected))){select(stock.isEmpty()?"":stock.get(Math.min(stock.size()-1,page*per)).id());}
        int cw=Math.max(3,gw/cols-4),ch=Math.max(3,gh/rows-4);
        for(int n=0;n<per&&page*per+n<stock.size();n++){
            var item=stock.get(page*per+n);int x=gx+(n%cols)*(gw/cols),y=top+(n/cols)*(gh/rows);
            boolean active=item.id().equals(selected),owned=CosmeticProfile.isOwned(item.id()),equipped=item.id().equals(CosmeticProfile.equippedTntSkin());
            g.fill(x,y,x+cw,y+ch,active?GOLD:item.accent());g.fill(x+2,y+2,x+cw-2,y+ch-2,PANEL);
            if(ch>=25){int sz=Math.min(39,Math.min(cw-10,ch-24));model(g,item.id(),x+cw/2,y+Math.max(5,(ch-22)/2),sz);}
            centre(g,item.name(),x+cw/2,y+Math.max(1,ch-19),cw-6,WHITE);
            centre(g,equipped?"EQUIPPED":owned?"OWNED":price(item)==0?"FREE":"◆ "+price(item),x+cw/2,y+Math.max(10,ch-10),cw-4,equipped?0xff86f2b6:GOLD);
            clicks.add(new Click(x,y,cw,ch,()->select(item.id())));
        }
        if(pages>1){key(g,"<",gx,height-23,23,18,false,page>0,mx,my,()->{page--;select("");});
            centre(g,(page+1)+"/"+pages,gx+gw/2,height-18,gw-50,WHITE);
            key(g,">",gx+gw-23,height-23,23,18,false,page+1<pages,mx,my,()->{page++;select("");});}
        var item=TntTagCatalog.offer(selected);int center=px+previewW/2;
        g.fill(px,top,px+previewW,height-6,item==null?GOLD:item.accent());g.fill(px+2,top+2,px+previewW-2,height-8,INK);
        if(item==null)return;
        int buttonY=height-29,artTop=top+20,artBottom=buttonY-28;
        centre(g,item.name().toUpperCase(Locale.ROOT),center,top+7,previewW-9,item.accent());
        int size=Math.max(5,Math.min(76,Math.min(previewW-14,artBottom-artTop-2)));
        if(artBottom>artTop)model(g,item.id(),center,artTop+(artBottom-artTop)/2,size);
        if(artBottom-artTop>53)centre(g,item.description(),center,artBottom-8,previewW-9,WHITE);
        int cost=price(item);boolean owned=CosmeticProfile.isOwned(item.id()),equipped=item.id().equals(CosmeticProfile.equippedTntSkin());
        String detail=!message.isBlank()?message:equipped?"Currently equipped":owned?"Equip at no cost":confirm?"Confirm ◆ "+quote:cost==0?"Plunder • Free":"Preview before buying";
        centre(g,detail,center,buttonY-12,previewW-8,GOLD);
        if(confirm&&!owned){
            int half=Math.max(13,(previewW-13)/2);
            key(g,"BUY",px+5,buttonY,half,18,true,true,mx,my,()->confirmBuy(item));
            key(g,"CANCEL",px+8+half,buttonY,previewW-13-half,18,false,true,mx,my,()->confirm=false);
        }else{
            String action=equipped?"EQUIPPED":owned?"EQUIP":cost==0?"BUY FREE":"BUY ◆ "+cost;
            key(g,action,px+5,buttonY,previewW-10,18,true,!equipped,mx,my,()->{
                if(owned)equip(item);
                else if(price(item)>CosmeticProfile.bingold())message="Not enough Bingold.";
                else{quote=price(item);confirm=true;message="";}
            });
        }
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0&&wheelPages>1&&!confirm&&mx<wheelRight){int next=MenuWheel.page(page,wheelPages,sy);if(next!=page){page=next;select("");clicks.clear();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(e.button()!=0)return super.mouseClicked(e,dbl);
        for(int i=clicks.size()-1;i>=0;i--){var c=clicks.get(i);if(e.x()>=c.x&&e.x()<c.x+c.w&&e.y()>=c.y&&e.y()<c.y+c.h){clicks.clear();c.run.run();return true;}}
        return super.mouseClicked(e,dbl);
    }
}
