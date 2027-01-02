package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Beat Saber-inspired, preview-first cosmetic store. Local Bingold purchase/equip remains explicit. */
final class PartyRideShopScreen extends Screen {
    private static final int BG=0xff080d1a,PANEL=0xff141f35,EDGE=0xff33496c,WHITE=0xfff4f8ff,MUTED=0xffa7bcd6,CYAN=0xff42cfff,RED=0xffff4367,GOLD=0xffffd771;
    private record Button(int x,int y,int w,int h,boolean enabled,Runnable run){}
    private final List<Button> buttons=new ArrayList<>();
    private final Screen previous;
    private RideShop.Category category=RideShop.Category.SABER;
    private boolean disneySection;
    private RideShop.Product selected;
    private int page,wheelPages=1,wheelLeft,wheelRight;
    private String notice="";
    PartyRideShopScreen(){this(null,null);}
    PartyRideShopScreen(RideShop.Product preview){this(preview,null);}
    PartyRideShopScreen(RideShop.Product preview,Screen previous){super(Component.literal("Rhythm Ride Shop"));this.previous=previous;if(preview!=null){selected=preview;category=preview.category();}}
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int color,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,max))),x,y,color);}
    private void fill(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){RideShop.rect(g,x,y,w,h,c);}
    private void frame(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){if(w<4||h<4)return;fill(g,x,y,w,1,c);fill(g,x,y+h-1,w,1,c);fill(g,x,y,1,h,c);fill(g,x+w-1,y,1,h,c);}
    private boolean hit(int mx,int my,int x,int y,int w,int h){return QuickDuelUi.hit(mx,my,x,y,w,h);}
    private void button(GuiGraphicsExtractor g,String title,int x,int y,int w,int h,boolean active,boolean enabled,int mx,int my,Runnable run){
        if(w<4||h<4)return;boolean hover=enabled&&hit(mx,my,x,y,w,h);
        fill(g,x,y,w,h,active?0xff123b57:hover?0xff243954:PANEL);frame(g,x,y,w,h,active?CYAN:hover?0xff80dffb:EDGE);
        if(active){fill(g,x+2,y+2,2,h-4,CYAN);fill(g,x+w-4,y+2,2,h-4,RED);}
        label(g,title,x+w/2,y+Math.max(1,(h-8)/2),enabled?WHITE:0xff657890,w-8);buttons.add(new Button(x,y,w,h,enabled,run));
    }
    private void neonBackdrop(GuiGraphicsExtractor g){
        g.fill(0,0,width,height,BG);int cx=width/2,hy=height/3;
        // Perspective speed strips and opposing saber colors frame the store, without animated item assets.
        for(int i=0;i<7;i++){int yy=hy+(height-hy)*i*i/36;fill(g,0,yy,width,1,0xff15213b);}
        for(int i=0;i<5;i++){int dx=(i+1)*width/10;fill(g,cx-dx,hy,1,height-hy,0xff1e203a);fill(g,cx+dx,hy,1,height-hy,0xff152b46);}
        fill(g,0,0,width,37,0xff111b30);fill(g,0,35,width/2,2,RED);fill(g,width/2,35,width-width/2,2,CYAN);
        fill(g,0,0,3,height,0xff8f2449);fill(g,width-3,0,3,height,0xff1e7da7);
    }
    private String tabName(RideShop.Category c){return switch(c){case SABER->"SABERS";case BLOCK->"BLOCKS";case ENVIRONMENT->"SCENERY";case SONG->"SONGS";};}
    private boolean owned(RideShop.Product p){return RideShop.owned(p);}
    private boolean filmSong(RideShop.Product p){return p.category()==RideShop.Category.SONG&&PartyRhythmRide.disneyTheme(p.song())!=null;}
    private String status(RideShop.Product p){if(RideShop.registeredDeadpool(p))return "REGISTERED";if(owned(p))return filmSong(p)?"AVAILABLE":p.category()!=RideShop.Category.SONG&&p.id().equals(RideShop.equipped(p.category()))?"EQUIPPED":"OWNED";return RideShop.price(p)+" B";}
    private void selectCategory(RideShop.Category c,boolean disney){category=c;disneySection=disney;selected=null;page=0;notice="";}
    private void preview(GuiGraphicsExtractor g,RideShop.Product p,int x,int y,int w,int h,long t){
        if(w<8||h<8)return;fill(g,x,y,w,h,0xff0a1328);
        // Miniature item previews are identical in the card and the larger selected-item pane.
        if(p.category()==RideShop.Category.SONG){
            var art=RideCoverArt.get(p.song());int sz=Math.max(4,Math.min(w-6,h-4)),xx=x+(w-sz)/2,yy=y+(h-sz)/2;
            if(art!=null){g.blit(art,xx,yy,xx+sz,yy+sz,0f,1f,0f,1f);frame(g,xx,yy,sz,sz,CYAN);}
            else if(p.baseTheme()!=null&&p.baseTheme()!=RideScenery.DEADPOOL)p.baseTheme().draw((a,b,d,e,c)->fill(g,x+a,y+b,d,e,c),w,h,t,.35);
            else {fill(g,x+w/4,y+3,w/2,h-6,0xff1b304c);label(g,"♫",x+w/2,y+h/2-4,WHITE,w-6);}
        }else if(p.baseTheme()==RideScenery.DEADPOOL){
            fill(g,x+w/4,y+3,w/2,h-6,0xff642439);frame(g,x+w/4,y+3,w/2,h-6,RED);label(g,"MYSTERY RIDE",x+w/2,y+h/2-4,WHITE,w-6);
        }else if(p.baseTheme()!=null){
            p.baseTheme().draw((a,b,d,e,c)->fill(g,x+a,y+b,d,e,c),w,h,t,.35);
        }else if(RideShop.registeredDeadpool(p)){
            int size=Math.max(4,Math.min(h-6,w/2-5));
            for(int side=0;side<2;side++){
                int xx=x+w*(side==0?1:3)/4,yy=y+h/2;var stack=PartyRhythmRideCosmetics.deadpoolPreview(side);
                if(!stack.isEmpty()){
                    var pose=g.pose();pose.pushMatrix();try{pose.translate(xx-size/2f,yy-size/2f);pose.scale(size/16f,size/16f);g.item(stack,0,0);}finally{pose.popMatrix();}
                }else{int blade=Math.max(5,h-12);fill(g,xx-1,y+3,3,blade,0xffb8cad8);fill(g,xx-4,y+blade+3,9,2,side==0?RED:CYAN);fill(g,xx-1,y+blade+5,3,Math.max(1,h-blade-7),0xff424350);}
            }
        }else if(p.category()==RideShop.Category.SABER){
            int blade=Math.max(5,h-11),half=Math.max(2,Math.min(6,h/9));for(int side=0;side<2;side++){int xx=x+w*(side==0?1:3)/4,c=side==0?p.red():p.blue();
                fill(g,xx-half-2,y+2,2*half+4,blade,0x40000000|(c&0x00ffffff));fill(g,xx-half,y+3,2*half,blade-1,c);fill(g,xx-1,y+3,2,blade-1,WHITE);fill(g,xx-half,y+blade+2,2*half,Math.max(3,h-blade-4),0xffa5aebc);
            }
        }else if(p.category()==RideShop.Category.BLOCK){
            int size=Math.max(5,Math.min(h-8,w/4));for(int side=0;side<2;side++){int px=x+w*(side==0?1:3)/4-size/2,py=y+(h-size)/2,c=side==0?p.red():p.blue();fill(g,px-2,py-2,size+4,size+4,0x44000000|(c&0x00ffffff));fill(g,px,py,size,size,c);fill(g,px+2,py+2,size-4,2,WHITE);frame(g,px,py,size,size,0xffe6f6ff);}
        }else{
            fill(g,x,y+h/2,w,h/2,0xff202944);fill(g,x+w/2-1,y+2,2,h-4,CYAN);
            label(g,"CLASSIC VIEWS",x+w/2,y+h/2-6,WHITE,w-5);
        }
        frame(g,x,y,w,h,EDGE);
    }
    private void card(GuiGraphicsExtractor g,RideShop.Product p,int x,int y,int w,int h,int mx,int my){
        boolean sel=selected!=null&&selected.id().equals(p.id()),hover=hit(mx,my,x,y,w,h);
        fill(g,x,y,w,h,sel?0xff1c3c59:hover?0xff1a2e46:PANEL);frame(g,x,y,w,h,sel?CYAN:hover?0xff87cced:EDGE);
        if(sel)fill(g,x+2,y+2,w-4,2,RED);
        int artH=Math.max(8,h-26);preview(g,p,x+4,y+4,w-8,artH-3,700);
        label(g,p.name(),x+w/2,y+h-20,WHITE,w-8);
        String status=status(p);label(g,status,x+w/2,y+h-10,owned(p)?CYAN:GOLD,w-8);
        buttons.add(new Button(x,y,w,h,true,()->{selected=p;notice="";}));
    }
    private void multiline(GuiGraphicsExtractor g,String text,int cx,int y,int max,int color,int lines){
        String remaining=text==null?"":text.strip();for(int i=0;i<lines&&!remaining.isBlank();i++){
            String line=font.plainSubstrByWidth(remaining,Math.max(1,max));if(line.isEmpty())break;
            if(line.length()<remaining.length()&&line.contains(" ")){int space=line.lastIndexOf(' ');if(space>0)line=line.substring(0,space);}
            label(g,line,cx,y+i*11,color,max);remaining=remaining.substring(line.length()).strip();
        }
    }
    private void detail(GuiGraphicsExtractor g,RideShop.Product p,int x,int y,int w,int h,boolean split,int mx,int my){
        fill(g,x,y,w,h,PANEL);frame(g,x,y,w,h,EDGE);fill(g,x+1,y+1,w/2,2,RED);fill(g,x+w/2,y+1,w-w/2-1,2,CYAN);
        if(p==null){label(g,"SELECT A PRODUCT",x+w/2,y+h/2-10,CYAN,w-10);label(g,"Preview before you buy",x+w/2,y+h/2+3,MUTED,w-10);return;}
        int cx=x+w/2;label(g,p.name(),cx,y+9,WHITE,w-12);
        boolean isOwned=owned(p),isFilm=filmSong(p);
        if(h>=106){int artH=Math.max(12,Math.min(140,h-88));preview(g,p,x+8,y+22,w-16,artH,System.nanoTime()/1_000_000L);
            int textY=y+26+artH;multiline(g,p.description(),cx,textY,w-13,MUTED,2);label(g,status(p),cx,y+h-43,isOwned?CYAN:GOLD,w-12);
        }else if(h>=60){int artW=Math.max(22,w/3),artH=Math.max(10,h-46);preview(g,p,x+6,y+18,artW,artH,System.nanoTime()/1_000_000L);
            int tx=x+artW+10,tw=w-artW-15;if(h>=83)multiline(g,p.description(),tx+tw/2,y+19,tw,MUTED,1);label(g,status(p),tx+tw/2,y+h-38,isOwned?CYAN:GOLD,tw);
        }
        boolean can=isOwned?(isFilm||p.category()!=RideShop.Category.SONG):CosmeticProfile.bingold()>=RideShop.price(p)||CosmeticProfile.plunderSecondsRemaining()>0;
        String action=isOwned?(isFilm?"OPEN COLLECTION":p.category()==RideShop.Category.SONG?"UNLOCKED":p.id().equals(RideShop.equipped(p.category()))?"EQUIPPED":"EQUIP"):"BUY • "+RideShop.price(p)+" B";
        if(RideShop.registeredDeadpool(p)){can=RideShop.canUseTheme(RideScenery.DEADPOOL);action=can?"USE IN DEADPOOL":"REGISTERED";}
        int bw=split?w-14:(w-18)/2,xx=split?x+7:x+w-bw-6,yy=y+h-27;
        if(!split)button(g,"BACK",x+6,yy,bw,20,false,true,mx,my,()->{selected=null;notice="";});
        button(g,action,xx,yy,bw,20,true,can,mx,my,()->{
            if(isOwned&&isFilm){PartyRhythmRideScreen.openDisneyCollection(p.song());return;}
            if(RideShop.activate(p))notice=RideShop.registeredDeadpool(p)?"Registered katanas ready in Deadpool.":p.category()==RideShop.Category.SONG?"Chart unlocked.":"Equipped "+p.name();else notice="Could not complete purchase/equip.";
        });
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();wheelPages=1;neonBackdrop(g);
        int w=Math.max(90,Math.min(610,width-14)),x=(width-w)/2,cx=width/2;
        label(g,"RHYTHM RIDE SHOP",cx,5,WHITE,w-12);label(g,"BINGOLD  "+CosmeticProfile.bingold(),cx,20,GOLD,w-10);
        int y=42;var cats=RideShop.Category.values();int tab=(w-3*cats.length)/(cats.length+1);
        for(int i=0;i<cats.length;i++){var c=cats[i];button(g,tabName(c),x+i*(tab+3),y,tab,19,category==c&&!disneySection,true,mx,my,()->selectCategory(c,false));}
        button(g,"DISNEY",x+cats.length*(tab+3),y,w-cats.length*(tab+3),19,disneySection,true,mx,my,()->selectCategory(RideShop.Category.SONG,true));
        int top=66,bottom=Math.max(top+46,height-48),area=bottom-top;boolean split=w>=350;int listW=split?(w-7)*57/100:w;
        if(!split&&selected!=null)detail(g,selected,x,top,w,area,false,mx,my);
        else{
            var items=disneySection?RideShop.disneyProducts():RideShop.products(category);
            int cols=listW>=210?2:1,gap=5,cw=(listW-gap*(cols-1))/cols,ch=Math.max(43,Math.min(90,(area-gap)/2)),rows=Math.max(1,(area+gap)/(ch+gap)),limit=Math.max(1,cols*rows);
            int pages=Math.max(1,(items.size()+limit-1)/limit);page=Math.max(0,Math.min(page,pages-1));wheelPages=pages;wheelLeft=x;wheelRight=x+listW;
            for(int i=page*limit;i<items.size()&&i<(page+1)*limit;i++){int j=i-page*limit;card(g,items.get(i),x+(j%cols)*(cw+gap),top+(j/cols)*(ch+gap),cw,ch,mx,my);}
            if(items.isEmpty()){fill(g,x,top,listW,area,PANEL);frame(g,x,top,listW,area,EDGE);label(g,disneySection?"No supplied Disney charts yet":"No authorized products yet",x+listW/2,top+area/2,MUTED,listW-10);}
            if(split)detail(g,selected,x+listW+7,top,w-listW-7,area,true,mx,my);
            int pw=Math.max(22,Math.min(70,listW/3));button(g,"‹ PREV",x,height-42,pw,17,false,page>0,mx,my,()->page--);label(g,(page+1)+" / "+pages,x+listW/2,height-38,MUTED,listW-2*pw-7);
            button(g,"NEXT ›",x+listW-pw,height-42,pw,17,false,page+1<pages,mx,my,()->page++);
        }
        if(!notice.isBlank())label(g,notice,split?x+listW+(w-listW)/2:cx,height-38,GOLD,split?w-listW-10:w-10);
        button(g,"BACK TO RHYTHM RIDE",x,height-21,w,17,true,true,mx,my,this::onClose);
    }
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(previous!=null?previous:new PartyRhythmRideScreen());}
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0&&wheelPages>1&&mx>=wheelLeft&&mx<wheelRight){page=MenuWheel.page(page,wheelPages,sy);buttons.clear();return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){if(event.button()==0)for(int i=buttons.size()-1;i>=0;i--){Button b=buttons.get(i);if(QuickDuelUi.hit(event.x(),event.y(),b.x(),b.y(),b.w(),b.h())){if(b.enabled()){buttons.clear();wheelPages=1;b.run().run();}return true;}}return super.mouseClicked(event,doubleClick);}
    @Override public boolean isPauseScreen(){return false;}
}
