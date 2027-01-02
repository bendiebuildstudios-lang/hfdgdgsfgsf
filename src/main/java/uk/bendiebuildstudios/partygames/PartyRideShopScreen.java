package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Local Rhythm Ride shop, with explicit confirmation for new Bingold purchases. */
final class PartyRideShopScreen extends Screen {
    private record Button(int x,int y,int w,int h,boolean enabled,Runnable run){}
    private final List<Button> buttons=new ArrayList<>();
    private RideShop.Category category=RideShop.Category.SABER;
    private boolean disneySection;
    private RideShop.Product selected;
    private int page;
    private String notice="";
    PartyRideShopScreen(){this(null);}
    PartyRideShopScreen(RideShop.Product preview){super(Component.literal("Rhythm Ride Shop"));if(preview!=null){selected=preview;category=preview.category();}}
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int color,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,max))),x,y,color);}
    private void button(GuiGraphicsExtractor g,String title,int x,int y,int w,int h,boolean active,boolean enabled,int mx,int my,Runnable run){
        QuickDuelUi.stone(g,font.plainSubstrByWidth(title,w-6),x,y,w,h,active,enabled&&QuickDuelUi.hit(mx,my,x,y,w,h));
        if(!enabled)g.fill(x,y,x+w,y+h,0x88141324);buttons.add(new Button(x,y,w,h,enabled,run));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();g.fill(0,0,width,height,0xff0b1021);g.fill(0,0,width,32,0xff1a2136);
        label(g,"RHYTHM RIDE SHOP",width/2,5,0xffe7f7ff,width-10);
        label(g,"Bingold: "+CosmeticProfile.bingold(),width/2,19,0xffffd76e,width-10);
        int w=Math.max(80,Math.min(420,width-12)),x=(width-w)/2,cx=width/2,y=36;
        if(selected==null){
            var cats=RideShop.Category.values();int tab=(w-3*cats.length)/(cats.length+1);for(int i=0;i<cats.length;i++){
                var c=cats[i];button(g,switch(c){case SABER->"SABERS";case BLOCK->"BLOCKS";case ENVIRONMENT->"VIEWS";case SONG->"SONGS";},x+i*(tab+3),y,tab,17,c==category&&!disneySection,true,mx,my,()->{category=c;disneySection=false;page=0;notice="";});
            }
            button(g,"DISNEY",x+cats.length*(tab+3),y,w-cats.length*(tab+3),17,disneySection,true,mx,my,()->{category=RideShop.Category.SONG;disneySection=true;page=0;notice="";});
            y+=21;var items=disneySection?RideShop.disneyProducts():RideShop.products(category);int row=Math.max(13,Math.min(22,(height-y-46)/5));int limit=Math.max(1,Math.min(5,(height-y-46)/(row+2)));
            int pages=Math.max(1,(items.size()+limit-1)/limit);page=Math.max(0,Math.min(page,pages-1));
            for(int i=page*limit;i<items.size()&&i<(page+1)*limit;i++){
                var item=items.get(i);String status=RideShop.owned(item)?(disneySection?"AVAILABLE":item.id().equals(RideShop.equipped(item.category()))?"EQUIPPED":"OWNED"):RideShop.price(item)+" B";
                button(g,item.name()+" • "+status,x,y,w,row,item.id().equals(RideShop.equipped(item.category())),true,mx,my,()->{selected=item;notice="";});y+=row+2;
            }
            if(items.isEmpty())label(g,disneySection?"No supplied Disney charts yet.":"No authorized premium songs yet.",cx,y+7,0xffaabbd1,w);
            int pw=(w-4)/2;button(g,"< PREV",x,height-42,pw,17,false,page>0,mx,my,()->page--);
            button(g,"NEXT >",x+pw+4,height-42,pw,17,false,page+1<pages,mx,my,()->page++);
        }else{
            var p=selected;
            label(g,p.name(),cx,y,0xffe7f7ff,w);y+=13;
            int ph=Math.max(14,Math.min(65,height-y-77)),px=x+Math.max(4,w/9),pw=w-2*Math.max(4,w/9);
            g.fill(px,y,px+pw,y+ph,0xff181c33);
            final int previewY=y;
            if(p.baseTheme()==RideScenery.DEADPOOL){g.fill(px,previewY,px+pw,previewY+ph,0xff1b1722);g.fill(px+pw/4,previewY+3,px+pw*3/4,previewY+ph-3,0xff661f32);label(g,"MYSTERY PREMIUM RIDE",cx,previewY+ph/2-4,0xffffe8e0,pw);}
            else if(p.baseTheme()!=null)p.baseTheme().draw((a,b,d,e,c)->RideShop.rect(g,px+a,previewY+b,d,e,c),pw,ph,1234,.4);
            else if(p.category()==RideShop.Category.SABER){
                int half=Math.max(3,ph/8),blade=Math.max(8,ph-10);
                for(int s=0;s<2;s++){int pos=px+pw*(s==0?1:3)/4;g.fill(pos-half-1,y+3,pos+half+1,y+blade,s==0?p.red():p.blue());g.fill(pos-1,y+4,pos+2,y+blade,0xfff6f9fc);g.fill(pos-half,y+blade,pos+half,y+ph-2,0xffbba16b);}
            }else if(p.category()==RideShop.Category.BLOCK){int size=Math.max(6,Math.min(ph-4,pw/4));for(int s=0;s<2;s++){int pos=px+pw*(s==0?1:3)/4;g.fill(pos-size/2,y+2,pos+size/2,y+size+2,s==0?p.red():p.blue());g.fill(pos-size/2+1,y+3,pos+size/2-1,y+5,0xffecf5ff);}}
            else label(g,p.category()==RideShop.Category.SONG?"CHART ONLY":"WORLD / BLACK TUNNEL",cx,y+ph/2-4,0xffb5c8e3,pw);
            y+=ph+4;label(g,p.description(),cx,y,0xffb4c8dd,w);y+=12;
            boolean owned=RideShop.owned(p),filmSong=p.category()==RideShop.Category.SONG&&PartyRhythmRide.disneyTheme(p.song())!=null;String text=owned?(filmSong?"OPEN COLLECTION":p.category()==RideShop.Category.SONG?"UNLOCKED":"EQUIP"):"BUY • "+RideShop.price(p)+" BINGOLD";
            boolean can=owned?(filmSong||p.category()!=RideShop.Category.SONG):CosmeticProfile.bingold()>=RideShop.price(p)||CosmeticProfile.plunderSecondsRemaining()>0;
            int bw=(w-4)/2;
            button(g,"CANCEL",x,height-43,bw,18,false,true,mx,my,()->{selected=null;notice="";});
            button(g,text,x+bw+4,height-43,bw,18,true,can,mx,my,()->{if(owned&&filmSong){PartyRhythmRideScreen.openDisneyCollection(p.song());return;}if(RideShop.activate(p)){selected=null;notice=p.category()==RideShop.Category.SONG?"Chart unlocked.":"Equipped "+p.name();}else notice="Could not complete purchase/equip.";});
        }
        if(!notice.isBlank())label(g,notice,cx,height-54,0xffffd56b,w);
        button(g,"BACK TO RHYTHM RIDE",x,height-21,w,17,false,true,mx,my,()->Minecraft.getInstance().gui.setScreen(new PartyRhythmRideScreen()));
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){
        if(event.button()==0)for(int i=buttons.size()-1;i>=0;i--){Button b=buttons.get(i);if(QuickDuelUi.hit(event.x(),event.y(),b.x(),b.y(),b.w(),b.h())){if(b.enabled()){buttons.clear();b.run().run();}return true;}}
        return super.mouseClicked(event,doubleClick);
    }
    @Override public boolean isPauseScreen(){return false;}
}
