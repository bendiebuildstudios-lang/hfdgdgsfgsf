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
    private boolean lockerOnly;
    private RideShop.Product selected;
    private int page,wheelPages=1,wheelLeft,wheelRight;
    private String notice="",previewSong="";
    private void stopSongPreview(){if(!previewSong.isBlank()){RideLyricCueAudio.stop();previewSong="";}}
    private void previewSong(RideShop.Product product){
        if(product.song().equals(previewSong)){stopSongPreview();return;}
        stopSongPreview();previewSong=product.song();notice="";
        if(!PartyRhythmRide.previewShopSong(product.song(),message->{if(product.song().equals(previewSong))notice=message;})){previewSong="";notice="No supplied local audio for this chart.";}
    }
    PartyRideShopScreen(){this(null,null);}
    PartyRideShopScreen(RideShop.Product preview){this(preview,null);}
    PartyRideShopScreen(RideShop.Product preview,Screen previous){this(preview,previous,false);}
    PartyRideShopScreen(RideShop.Product preview,Screen previous,boolean locker){super(Component.literal(locker?"Rhythm Ride Locker":"Rhythm Ride Shop"));this.previous=previous;lockerOnly=locker;if(preview!=null){selected=preview;category=preview.category();}}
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
    private String tabName(RideShop.Category c){return switch(c){case SABER->"SWING ITEMS";case BLOCK->"BLOCK SKINS";case ENVIRONMENT->"SCENERY";case SOUND->"HIT SOUNDS";case SONG->"SONGS";};}
    private boolean owned(RideShop.Product p){return RideShop.owned(p);}
    private boolean filmSong(RideShop.Product p){return p.category()==RideShop.Category.SONG&&PartyRhythmRide.disneyTheme(p.song())!=null;}
    private String status(RideShop.Product p){if(RideShop.masked(p))return CosmeticProfile.plunderSecondsRemaining()>0?"PLUNDER • FREE":"PLUNDER ONLY";if(RideShop.registeredDeadpool(p))return RideShop.deadpoolKatanasUnlocked()?"CHALLENGE EARNED":"ZERO-MISS CHALLENGE";if(owned(p))return filmSong(p)?"AVAILABLE":p.category()!=RideShop.Category.SONG&&p.id().equals(RideShop.equipped(p.category()))?"EQUIPPED":"OWNED";return RideShop.price(p)+" B";}
    private void selectCategory(RideShop.Category c){stopSongPreview();category=c;selected=null;page=0;notice="";}
    private void preview(GuiGraphicsExtractor g,RideShop.Product p,int x,int y,int w,int h,long t){
        if(w<8||h<8)return;fill(g,x,y,w,h,0xff0a1328);
        // Miniature item previews are identical in the card and the larger selected-item pane.
        if(RideShop.isPack(p)){
            var members=RideShop.members(p);int n=members.size(),sz=Math.max(3,Math.min(h-4,(w-6-(n-1)*2)/Math.max(1,n))),start=x+(w-(sz*n+Math.max(0,n-1)*2))/2,yy=y+(h-sz)/2;
            for(int i=0;i<n;i++){var member=members.get(i);int xx=start+i*(sz+2);var art=RideCoverArt.get(member.song());
                if(art!=null)g.blit(art,xx,yy,xx+sz,yy+sz,0f,1f,0f,1f);else{fill(g,xx,yy,sz,sz,0xff415d83);label(g,"♫",xx+sz/2,yy+sz/2-4,WHITE,sz-2);}
                frame(g,xx,yy,sz,sz,owned(member)?CYAN:GOLD);
            }
        }else if(p.category()==RideShop.Category.SONG){
            var art=RideCoverArt.get(p.song());int sz=Math.max(4,Math.min(w-6,h-4)),xx=x+(w-sz)/2,yy=y+(h-sz)/2;
            if(art!=null){g.blit(art,xx,yy,xx+sz,yy+sz,0f,1f,0f,1f);frame(g,xx,yy,sz,sz,CYAN);}
            else if(p.baseTheme()!=null&&p.baseTheme()!=RideScenery.DEADPOOL)p.baseTheme().draw((a,b,d,e,c)->fill(g,x+a,y+b,d,e,c),w,h,t,.35);
            else {fill(g,x+w/4,y+3,w/2,h-6,0xff1b304c);label(g,"♫",x+w/2,y+h/2-4,WHITE,w-6);}
        }else if(p.baseTheme()==RideScenery.DEADPOOL){
            fill(g,x+w/4,y+3,w/2,h-6,0xff642439);frame(g,x+w/4,y+3,w/2,h-6,RED);label(g,"MYSTERY RIDE",x+w/2,y+h/2-4,WHITE,w-6);
        }else if(p.baseTheme()!=null){
            p.baseTheme().draw((a,b,d,e,c)->fill(g,x+a,y+b,d,e,c),w,h,t,.35);
        }else if(RideShop.registeredDeadpool(p)&&!RideShop.deadpoolKatanasUnlocked()){
            label(g,"LOCKED",x+w/2,y+h/2-5,GOLD,w-8);
        }else if(p.category()==RideShop.Category.SABER){
            int size=Math.max(4,Math.min(h-6,w/2-5));
            for(int side=0;side<2;side++){
                int xx=x+w*(side==0?1:3)/4,yy=y+h/2;
                var stack=RideShop.registeredDeadpool(p)?PartyRhythmRideCosmetics.deadpoolPreview(side):
                    p.id().equals("ride_saber_classic")?PartyRhythmRideCosmetics.generalPreview(side):RideCustomSabers.preview(p,side);
                if(stack!=null&&!stack.isEmpty()){
                    var pose=g.pose();pose.pushMatrix();try{pose.translate(xx-size/2f,yy-size/2f);pose.scale(size/16f,size/16f);g.item(stack,0,0);}finally{pose.popMatrix();}
                }else{
                    label(g,"NO MODEL",xx,yy-4,MUTED,w/2-6);
                }
            }
        }else if(p.category()==RideShop.Category.SOUND){
            int cx=x+w/2,cy=y+h/2,bw=Math.max(1,w/20),gap=Math.max(1,bw/2),start=cx-(9*(bw+gap)-gap)/2;
            for(int i=0;i<9;i++){int wave=1+Math.floorMod(p.id().hashCode()+i*11,5);int bh=Math.max(2,(h-8)*wave/6);fill(g,start+i*(bw+gap),cy-bh/2,bw,bh,i%2==0?p.red():p.blue());}
        }else if(p.category()==RideShop.Category.BLOCK){
            RideShop3DPreviewScreen.blocks(g,p,x,y,w,h,t);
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
        buttons.add(new Button(x,y,w,h,true,()->{if(selected==null||!selected.id().equals(p.id()))stopSongPreview();selected=p;notice="";}));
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
        boolean pack=RideShop.isPack(p),view3D=!pack&&RideShop3DPreviewScreen.available(p),hitSound=p.category()==RideShop.Category.SOUND,audio=hitSound||!pack&&p.category()==RideShop.Category.SONG&&!p.song().isBlank();
        boolean extra=view3D||audio,compact=h<70,masked=RideShop.masked(p),token=CosmeticProfile.plunderSecondsRemaining()>0;
        int reserve=extra&&!compact?22:0,cx=x+w/2;label(g,p.name(),cx,y+(compact?4:9),WHITE,w-12);
        boolean isOwned=owned(p),isFilm=filmSong(p);
        if(pack){
            var members=RideShop.members(p);int count=members.size();
            label(g,count+" SONGS • 20% OFF",cx,y+18,CYAN,w-10);
            int available=Math.max(0,h-27-29),rowH=Math.max(8,Math.min(12,available/Math.max(1,count)));
            for(int i=0;i<count;i++){
                int yy=y+29+i*rowH;if(yy+8>y+h-27)break;
                var m=members.get(i);boolean unlocked=owned(m);
                label(g,(unlocked?"✓ ":"")+m.name(),cx,yy,unlocked?CYAN:WHITE,w-12);
            }
        }else if(h>=106+reserve){int artH=Math.max(12,Math.min(140,h-88-reserve));preview(g,p,x+8,y+22,w-16,artH,System.nanoTime()/1_000_000L);
            int textY=y+26+artH;multiline(g,p.description(),cx,textY,w-13,MUTED,2);label(g,status(p),cx,y+h-43-reserve,isOwned?CYAN:GOLD,w-12);
        }else if(h>=60+reserve){int artW=Math.max(22,w/3),artH=Math.max(10,h-46-reserve);preview(g,p,x+6,y+18,artW,artH,System.nanoTime()/1_000_000L);
            int tx=x+artW+10,tw=w-artW-15;if(h>=83+reserve)multiline(g,p.description(),tx+tw/2,y+19,tw,MUTED,1);label(g,status(p),tx+tw/2,y+h-38-reserve,isOwned?CYAN:GOLD,tw);
        }else if(h>=46)label(g,status(p),cx,y+18,isOwned?CYAN:GOLD,w-12);
        boolean can=isOwned?(isFilm||p.category()!=RideShop.Category.SONG):CosmeticProfile.bingold()>=RideShop.price(p)||token;
        String action=isOwned?(isFilm?"OPEN COLLECTION":p.category()==RideShop.Category.SONG?"UNLOCKED":p.id().equals(RideShop.equipped(p.category()))?"EQUIPPED":"EQUIP"):"BUY • "+RideShop.price(p)+" B";
        if(RideShop.registeredDeadpool(p)){can=RideShop.deadpoolKatanasUnlocked();action=can?"USE IN DEADPOOL":"ZERO-MISS CHALLENGE";}
        if(masked){can=token;action=token?"BUY • 0 B":"PLUNDER ONLY";}
        final int displayedPackCost=token?0:RideShop.price(p);
        if(pack){can=!isOwned&&(!masked||token)&&(token||CosmeticProfile.bingold()>=displayedPackCost);action=isOwned?"PACK OWNED":masked&&!token?"PLUNDER ONLY":"BUY PACK • "+displayedPackCost+" B";}
        final boolean ownedNow=isOwned;
        Runnable buy=()->{
            stopSongPreview();
            if(pack){if(RideShop.activatePack(p,displayedPackCost))notice="Pack unlocked • "+RideShop.members(p).size()+" songs.";else notice="Pack price or availability changed. Review again.";return;}
            if(ownedNow&&isFilm){PartyRhythmRideScreen.openDisneyCollection(p.song());return;}
            if(RideShop.activate(p))notice=RideShop.registeredDeadpool(p)?"Registered katanas ready in Deadpool.":p.category()==RideShop.Category.SONG?"Chart unlocked.":"Equipped "+p.name();else notice="Could not complete purchase/equip.";
        };
        Runnable back=()->{stopSongPreview();selected=null;notice="";};
        Runnable visual=()->{stopSongPreview();RideShop3DPreviewScreen.open(this,p);};
        boolean songPlaying=!hitSound&&audio&&p.song().equals(previewSong);
        String listen=songPlaying?"STOP PREVIEW":"PLAY PREVIEW";
        Runnable listenAction=()->{if(hitSound){stopSongPreview();notice=PartyRhythmRide.previewShopHitSound(p)?"Hit sound preview.":"Hit sound muted or unavailable.";}else previewSong(p);};
        if(extra&&!compact){
            int n=view3D&&audio?2:1,bw=(w-14-(n-1)*4)/n,px=x+7,py=y+h-49;
            if(view3D){button(g,"PREVIEW 3D",px,py,bw,19,false,true,mx,my,visual);px+=bw+4;}
            if(audio)button(g,listen,px,py,bw,19,songPlaying,true,mx,my,listenAction);
        }
        int yy=y+h-27;
        if(extra&&compact){
            int n=(split?1:2)+(view3D?1:0)+(audio?1:0),bw=(w-12-(n-1)*3)/n,xx=x+6;
            if(!split){button(g,"BACK",xx,yy,bw,20,false,true,mx,my,back);xx+=bw+3;}
            if(view3D){button(g,"3D",xx,yy,bw,20,false,true,mx,my,visual);xx+=bw+3;}
            if(audio){button(g,songPlaying?"STOP":"PLAY",xx,yy,bw,20,false,true,mx,my,listenAction);xx+=bw+3;}
            button(g,action,xx,yy,bw,20,true,can,mx,my,buy);
        }else{
            int bw=split?w-14:(w-18)/2,xx=split?x+7:x+w-bw-6;
            if(!split)button(g,"BACK",x+6,yy,bw,20,false,true,mx,my,back);
            button(g,action,xx,yy,bw,20,true,can,mx,my,buy);
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        buttons.clear();wheelPages=1;neonBackdrop(g);
        int w=Math.max(90,Math.min(610,width-14)),x=(width-w)/2,cx=width/2;
        if(lockerOnly&&selected!=null&&!owned(selected)){selected=null;stopSongPreview();}
        label(g,lockerOnly?"RHYTHM RIDE LOCKER":"RHYTHM RIDE SHOP",cx,5,WHITE,w-12);
        int modeW=Math.max(26,Math.min(62,w/4));
        button(g,lockerOnly?"SHOP":"LOCKER",x,16,modeW,17,lockerOnly,true,mx,my,()->{stopSongPreview();lockerOnly=!lockerOnly;selected=null;page=0;notice="";});
        label(g,"BINGOLD "+CosmeticProfile.bingold(),x+modeW+(w-modeW)/2,20,GOLD,w-modeW-6);
        int y=42;var cats=RideShop.Category.values();int tab=(w-3*(cats.length-1))/cats.length;
        for(int i=0;i<cats.length;i++){var c=cats[i];button(g,tabName(c),x+i*(tab+3),y,tab,19,category==c,true,mx,my,()->selectCategory(c));}
        int top=66,bottom=Math.max(top+46,height-48),area=bottom-top;boolean split=w>=350;int listW=split?(w-7)*57/100:w;
        if(!split&&selected!=null)detail(g,selected,x,top,w,area,false,mx,my);
        else{
            var items=RideShop.products(category);if(lockerOnly)items=items.stream().filter(this::owned).toList();
            int cols=listW>=210?2:1,gap=5,cw=(listW-gap*(cols-1))/cols,ch=Math.max(43,Math.min(90,(area-gap)/2)),rows=Math.max(1,(area+gap)/(ch+gap)),limit=Math.max(1,cols*rows);
            int pages=Math.max(1,(items.size()+limit-1)/limit);page=Math.max(0,Math.min(page,pages-1));wheelPages=pages;wheelLeft=x;wheelRight=x+listW;
            for(int i=page*limit;i<items.size()&&i<(page+1)*limit;i++){int j=i-page*limit;card(g,items.get(i),x+(j%cols)*(cw+gap),top+(j/cols)*(ch+gap),cw,ch,mx,my);}
            if(items.isEmpty()){fill(g,x,top,listW,area,PANEL);frame(g,x,top,listW,area,EDGE);label(g,lockerOnly?"Nothing owned in this category":"No authorized products yet",x+listW/2,top+area/2,MUTED,listW-10);}
            if(split)detail(g,selected,x+listW+7,top,w-listW-7,area,true,mx,my);
            int pw=Math.max(22,Math.min(70,listW/3));button(g,"‹ PREV",x,height-42,pw,17,false,page>0,mx,my,()->{stopSongPreview();page--;});label(g,(page+1)+" / "+pages,x+listW/2,height-38,MUTED,listW-2*pw-7);
            button(g,"NEXT ›",x+listW-pw,height-42,pw,17,false,page+1<pages,mx,my,()->{stopSongPreview();page++;});
        }
        if(!notice.isBlank())label(g,notice,split?x+listW+(w-listW)/2:cx,height-38,GOLD,split?w-listW-10:w-10);
        button(g,"BACK TO RHYTHM RIDE",x,height-21,w,17,true,true,mx,my,this::onClose);
    }
    @Override public void removed(){stopSongPreview();super.removed();}
    @Override public void onClose(){stopSongPreview();Minecraft.getInstance().gui.setScreen(previous!=null?previous:new PartyRhythmRideScreen());}
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0&&wheelPages>1&&mx>=wheelLeft&&mx<wheelRight){int n=MenuWheel.page(page,wheelPages,sy);if(n!=page){stopSongPreview();page=n;buttons.clear();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){if(event.button()==0)for(int i=buttons.size()-1;i>=0;i--){Button b=buttons.get(i);if(QuickDuelUi.hit(event.x(),event.y(),b.x(),b.y(),b.w(),b.h())){if(b.enabled()){buttons.clear();wheelPages=1;b.run().run();}return true;}}return super.mouseClicked(event,doubleClick);}
    @Override public boolean isPauseScreen(){return false;}
}
