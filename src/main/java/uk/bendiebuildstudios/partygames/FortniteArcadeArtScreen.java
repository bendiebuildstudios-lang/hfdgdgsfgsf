package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Five independently playable art/colour games, with real rules and persistent picture progress. */
final class FortniteArcadeArtScreen extends Screen {
    private final int id;
    private record Hit(int x,int y,int w,int h,Runnable run){}
    private final List<Hit> hits=new ArrayList<>();
    private static final int WHITE=0xfff7f1e7,INK=0xff2d2638,GOLD=0xffffd66d,BG=0xff292638,PAPER=0xfffcf5e6;
    private final FortniteArcadeArt.Progress progress;
    private int level=-1,page,pigmentA=-1,pigmentB=-1,mixRound,chosen=-1,selectedTube=-1,tubeLevel;
    private FortniteArcadeArt.Picture picture;
    private FortniteArcadeArt.Mix mix=FortniteArcadeArt.mix(0);
    private FortniteArcadeArt.Tubes tubes=new FortniteArcadeArt.Tubes(0);
    private BitSet marks=new BitSet(),botMarks=new BitSet();
    private boolean dirty,allPalette,finished,botWon,mixCorrect;
    private long raceStarted,botStep,saveAt,noticeUntil;
    private String notice="";
    private int wrongCell=-1;private long wrongUntil;
    private int bx,by,cell;
    private static int titleColor(int c){int r=(c>>16)&255,g=(c>>8)&255,b=c&255;return r*299+g*587+b*114>145000?INK:WHITE;}
    private static String title(int id){return switch(id){case 38->"COLOR BY NUMBER";case 55->"COLOR BY NUMBER RACE";case 56->"REALISTIC COLOR BY NUMBER";case 47->"COLOR LAB";case 65->"COLOR TUBE SORT";default->"ART ARCADE";};}
    static void open(int id){if(!Set.of(38,47,55,56,65).contains(id))return;Minecraft.getInstance().gui.setScreen(new FortniteArcadeArtScreen(id));}
    private FortniteArcadeArtScreen(int id){super(Component.literal(title(id)));this.id=id;
        Path path=FabricLoader.getInstance().getConfigDir().resolve("partygames-fortnite-art.properties");progress=new FortniteArcadeArt.Progress(path);}
    private int total(){return id==56?FortniteArcadeArt.REALISTIC:FortniteArcadeArt.GALLERY;}
    private void say(String text){notice=text;noticeUntil=System.currentTimeMillis()+3000;}
    private void play(String cue){FortniteArcadeAudio.play(cue);}
    private void choose(int n){if(n<0||n>=total()||id!=55&&!progress.unlocked(id,n))return;flush();level=n;picture=FortniteArcadeArt.picture(n,id==56);marks=id==55?new BitSet():progress.marks(id,n,picture.pixels().length);finished=marks.cardinality()==picture.pixels().length;botWon=false;chosen=-1;allPalette=false;botMarks.clear();raceStarted=botStep=0;play("click");}
    private void flush(){if(!dirty)return;try{progress.save();dirty=false;}catch(Exception e){say("Could not save progress; retrying.");}saveAt=System.currentTimeMillis()+1000;}
    private void gallery(){flush();picture=null;level=-1;finished=false;botWon=false;}
    private void mark(int n){
        if(picture==null||finished||chosen<0||n<0||n>=picture.pixels().length||marks.get(n))return;
        if(id==55&&raceStarted==0){raceStarted=botStep=System.currentTimeMillis();}
        if(!FortniteArcadeArt.paint(picture,marks,n,chosen)){wrongCell=n;wrongUntil=System.currentTimeMillis()+350;play("bad");return;}
        play("good");if(id!=55){progress.put(id,level,marks);dirty=true;if(saveAt==0)saveAt=System.currentTimeMillis()+600;}
        if(marks.cardinality()==picture.pixels().length){finished=true;if(id!=55)flush();say(id==55?"YOU WON THE RACE!":"PICTURE COMPLETE!");play("win");}
    }
    @Override public void tick(){super.tick();long now=System.currentTimeMillis();if(dirty&&now>=saveAt)flush();
        if(id==55&&picture!=null&&!finished&&raceStarted>0&&now-botStep>=300){botStep=now;
            // Fair bot works through the same numbered cells with independent timing.
            int n=picture.pixels().length,offset=(int)((level*13L+now/300)%n);for(int i=0;i<n;i++){int k=(offset+i)%n;if(!botMarks.get(k)){botMarks.set(k);break;}}
            if(botMarks.cardinality()>=n){finished=true;botWon=true;say("BOT WINS! Try another race.");play("bad");}
        }
    }
    @Override public void removed(){flush();super.removed();}
    @Override public void onClose(){flush();FortniteArcadeHub.open();}
    @Override public boolean isPauseScreen(){return false;}
    private void label(GuiGraphicsExtractor g,String s,int cx,int y,int color,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(s,Math.max(1,max))),cx,y,color);}
    private void smallNumber(GuiGraphicsExtractor g,int n,int x,int y,int size,int color){
        if(size<3)return;String s=Integer.toString(n);float fit=Math.min(1f,Math.min((size-1f)/Math.max(1,font.width(s)),(size-1f)/8f));if(fit<=0)return;
        var p=g.pose();p.pushMatrix();p.translate(x+size/2f,y+size/2f);p.scale(fit,fit);
        g.centeredText(font,Component.literal(s),0,-4,color);p.popMatrix();
    }
    private void hit(int x,int y,int w,int h,Runnable run){if(w>1&&h>1)hits.add(new Hit(x,y,w,h,run));}
    private void button(GuiGraphicsExtractor g,String s,int x,int y,int w,int h,boolean accent,boolean enabled,int mx,int my,Runnable action){
        if(w<4||h<4)return;boolean hover=enabled&&QuickDuelUi.hit(mx,my,x,y,w,h);int color=accent?0xffc98947:hover?0xff76617d:0xff5c4c68;
        g.fill(x,y+2,x+w,y+h+2,0xff201c2e);g.fill(x,y,x+w,y+h,color);
        label(g,s,x+w/2,y+Math.max(0,(h-8)/2),enabled?WHITE:0xffa79ba8,w-4);
        if(enabled)hit(x,y,w,h,action);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        hits.clear();g.fill(0,0,width,height,BG);g.fill(0,0,width,29,0xff423650);g.fill(0,28,width,30,0xffb68d68);
        label(g,title(id),width/2,4,WHITE,width-80);
        button(g,"X",width-25,4,20,19,false,true,mx,my,this::onClose);
        if(id==47){label(g,"Blend two pigments to match the target",width/2,16,GOLD,width-50);drawMix(g,mx,my);}
        else if(id==65){label(g,"Sort each tube into one colour",width/2,16,GOLD,width-50);drawTubes(g,mx,my);}
        else if(picture==null){label(g,id==55?"Choose a mystery picture • race the bot":"Complete a picture to unlock the next",width/2,16,GOLD,width-50);drawGallery(g,mx,my);}
        else{int amount=marks.cardinality(),total=picture.pixels().length;label(g,"Picture "+(level+1)+"   "+amount+"/"+total+(id==55?"   BOT "+botMarks.cardinality()+"/"+total:""),width/2,16,GOLD,width-60);drawPicture(g,mx,my);}
        if(!notice.isBlank()&&System.currentTimeMillis()<noticeUntil){g.fill(5,height-20,width-5,height-3,0xe0312840);label(g,notice,width/2,height-15,GOLD,width-14);}
        super.extractRenderState(g,mx,my,delta);
    }
    private void thumb(GuiGraphicsExtractor g,FortniteArcadeArt.Picture p,int x,int y,int w,int h){int[] pix=p.pixels();for(int r=0;r<p.rows();r++)for(int c=0;c<p.cols();c++){int x0=x+c*w/p.cols(),x1=x+(c+1)*w/p.cols(),y0=y+r*h/p.rows(),y1=y+(r+1)*h/p.rows();if(x1>x0&&y1>y0)g.fill(x0,y0,x1,y1,FortniteArcadeArt.COLORS[pix[r*p.cols()+c]]);}}
    private void drawGallery(GuiGraphicsExtractor g,int mx,int my){
        int count=total(),pages=(count+8)/9;page=Math.max(0,Math.min(page,pages-1));
        int w=Math.min(width-16,440),h=Math.max(45,height-74),cardW=(w-12)/3,cardH=Math.max(15,(h-10)/3),left=(width-w)/2;
        for(int i=0;i<9;i++){int index=page*9+i;if(index>=count)break;int x=left+(i%3)*(cardW+6),y=36+(i/3)*(cardH+5);boolean unlocked=id==55||progress.unlocked(id,index),done=id!=55&&progress.done(id,index);
            g.fill(x,y,x+cardW,y+cardH,unlocked?0xffc1a280:0xff615268);g.fill(x+2,y+2,x+cardW-2,y+cardH-2,unlocked?PAPER:0xff41394e);
            if(done)thumb(g,FortniteArcadeArt.picture(index,id==56),x+4,y+3,cardW-8,Math.max(2,cardH-17));
            else label(g,unlocked?"?":"LOCKED",x+cardW/2,y+Math.max(1,(cardH-17)/2),unlocked?0xff8b5b6b:0xffa69ab2,cardW-8);
            label(g,"#"+(index+1)+(done?" COMPLETE":""),x+cardW/2,y+cardH-12,unlocked?INK:WHITE,cardW-6);
            if(unlocked)hit(x,y,cardW,cardH,()->choose(index));
        }
        int y=height-37;button(g,"< PREV",left,y,Math.max(40,w/3),17,false,page>0,mx,my,()->page--);label(g,(page+1)+" / "+pages,width/2,y+4,WHITE,w/3);
        button(g,"NEXT >",left+w-w/3,y,w/3,17,false,page+1<pages,mx,my,()->page++);
    }
    private void drawPicture(GuiGraphicsExtractor g,int mx,int my){
        int right=Math.min(112,Math.max(72,width/3)),leftArea=width-right-12;
        cell=Math.max(3,Math.min(Math.max(3,(leftArea-8)/picture.cols()),Math.max(3,(height-78)/picture.rows())));
        bx=(leftArea-cell*picture.cols())/2+4;by=36;
        int bw=cell*picture.cols(),bh=cell*picture.rows();g.fill(bx-3,by-3,bx+bw+3,by+bh+3,0xffb58962);
        for(int n=0;n<picture.pixels().length;n++){int x=bx+n%picture.cols()*cell,y=by+n/picture.cols()*cell,pix=picture.pixels()[n];boolean done=marks.get(n);
            int c=done?FortniteArcadeArt.COLORS[pix]:chosen==pix?0xffffead8:0xfff8f4eb;
            if(n==wrongCell&&System.currentTimeMillis()<wrongUntil)c=0xffff9b9e;
            g.fill(x,y,x+cell,y+cell,c);
            if(!done){g.fill(x,y,x+cell,y+1,0xffd2c7b8);g.fill(x,y,x+1,y+cell,0xffd2c7b8);smallNumber(g,pix+1,x,y,cell,INK);}
        }
        hit(bx,by,bw,bh,()->{}); // painted by exact cell coordinates in mouseClicked
        int px=width-right+2,pw=right-7,pTop=35;
        label(g,"PALETTE",px+pw/2,pTop,WHITE,pw);pTop+=12;
        int cols=5,paletteCell=Math.max(4,Math.min(pw/cols,(height-pTop-45)/10));Set<Integer> used=new LinkedHashSet<>();
        for(int i:picture.pixels())used.add(i);List<Integer> colors=allPalette?java.util.stream.IntStream.range(0,50).boxed().toList():used.stream().sorted().toList();
        for(int k=0;k<colors.size();k++){int p=colors.get(k),x=px+k%cols*paletteCell,y=pTop+k/cols*paletteCell,co=FortniteArcadeArt.COLORS[p];
            if(p==chosen)g.fill(x-1,y-1,x+paletteCell+1,y+paletteCell+1,GOLD);
            g.fill(x,y,x+paletteCell-1,y+paletteCell-1,co);smallNumber(g,p+1,x,y,paletteCell,titleColor(co));if(!finished)hit(x,y,paletteCell,paletteCell,()->{chosen=p;play("click");});
        }
        int bottom=height-40;button(g,allPalette?"USED COLORS":"ALL 50",px,bottom,pw,15,false,!finished,mx,my,()->allPalette=!allPalette);
        button(g,"GALLERY",5,height-37,Math.max(52,leftArea/3),17,false,true,mx,my,this::gallery);
        if(finished){String result=id==55?(botWon?"BOT WON":"YOU WON"):"COMPLETED";label(g,result,bx+bw/2,by+bh+5,GOLD,bw);
            int next=level+1;button(g,id==55?"RETRY":"NEXT",Math.max(60,leftArea*2/3),height-37,Math.max(35,leftArea/3-3),17,true,id==55||next<total(),mx,my,()->choose(id==55?level:next));}
        else if(id==55){int barW=Math.max(10,leftArea-12);g.fill(6,by+bh+4,6+barW,by+bh+8,0xff4a435c);g.fill(6,by+bh+4,6+(int)(barW*marks.cardinality()/(double)picture.pixels().length),by+bh+6,0xff72db92);g.fill(6,by+bh+6,6+(int)(barW*botMarks.cardinality()/(double)picture.pixels().length),by+bh+8,0xffe48c99);}
    }
    private void drawMix(GuiGraphicsExtractor g,int mx,int my){
        int w=Math.max(80,Math.min(width-20,400)),x=(width-w)/2,cy=38,sw=Math.max(18,Math.min(58,(height-106)/2));
        label(g,"Experiment "+Math.min(30,mixRound+1)+" / 30",width/2,cy,GOLD,w);cy+=13;
        int cx=width/2;g.fill(cx-sw-13,cy,cx-13,cy+sw,mix.target());label(g,"TARGET",cx-sw/2-13,cy+sw+2,WHITE,sw+10);
        int result=pigmentA<0?0xff5b5161:pigmentB<0?FortniteArcadeArt.PIGMENTS[pigmentA]:FortniteArcadeArt.blend(FortniteArcadeArt.PIGMENTS[pigmentA],FortniteArcadeArt.PIGMENTS[pigmentB]);
        g.fill(cx+13,cy,cx+13+sw,cy+sw,result);label(g,"YOUR MIX",cx+13+sw/2,cy+sw+2,WHITE,sw+10);
        label(g,"+",cx,cy+sw/2-4,GOLD,16);
        int y=cy+sw+15,rowH=Math.max(12,Math.min(31,(height-y-42)/2)),colW=(w-9)/4;
        for(int i=0;i<8;i++){int pigment=mix.pigments()[i],px=x+(i%4)*(colW+3),py=y+(i/4)*(rowH+3),c=FortniteArcadeArt.PIGMENTS[pigment];if(pigment==pigmentA||pigment==pigmentB)g.fill(px-1,py-1,px+colW+1,py+rowH+1,GOLD);g.fill(px,py,px+colW,py+rowH,c);label(g,Integer.toString(i+1),px+colW/2,py+(rowH-8)/2,titleColor(c),colW);if(!mixCorrect)hit(px,py,colW,rowH,()->selectPigment(pigment));}
        button(g,"CLEAR",x,height-37,w/3,17,false,true,mx,my,()->{pigmentA=pigmentB=-1;mixCorrect=false;play("click");});
        button(g,mixRound>=29?"FINISH":"NEXT MIX",x+w-w/3,height-37,w/3,17,true,mixCorrect,mx,my,()->{if(mixRound>=29){say("ALL 30 MIXES COMPLETE");play("win");return;}mixRound++;mix=FortniteArcadeArt.mix(mixRound);pigmentA=pigmentB=-1;mixCorrect=false;});
    }
    private void selectPigment(int p){if(pigmentA<0||pigmentB>=0){pigmentA=p;pigmentB=-1;play("click");return;}if(p==pigmentA){pigmentA=-1;return;}pigmentB=p;mixCorrect=FortniteArcadeArt.blend(FortniteArcadeArt.PIGMENTS[pigmentA],FortniteArcadeArt.PIGMENTS[pigmentB])==mix.target();say(mixCorrect?"PERFECT MIX!":"Try a different pair");play(mixCorrect?"good":"bad");}
    private void drawTubes(GuiGraphicsExtractor g,int mx,int my){
        int n=tubes.rows.length,cols=Math.min(6,n),rows=(n+cols-1)/cols;
        int availW=width-20,availH=height-92,tw=Math.max(12,Math.min(40,availW/cols-9)),th=Math.max(22,Math.min(88,availH/rows-8));
        int gap=9,baseX=(width-cols*(tw+gap)+gap)/2,baseY=38;
        int[] palette={0xffe85f76,0xff56b6e8,0xffe8ca55,0xff76c67b,0xffb18ae5,0xffed9856,0xff39bdba,0xffb86ca6};
        for(int i=0;i<n;i++){int t=i,x=baseX+i%cols*(tw+gap),y=baseY+i/cols*(th+8)-(selectedTube==i?4:0);int edge=selectedTube==i?GOLD:0xffc1c7d3;
            g.fill(x-2,y-2,x+tw+2,y+th+2,edge);g.fill(x,y,x+tw,y+th,0xff3e4056);g.fill(x-3,y-4,x+tw+3,y,edge);
            int segment=Math.max(1,(th-2)/FortniteArcadeArt.Tubes.CAP);
            for(int j=0;j<tubes.size[i];j++){int yy=y+th-1-(j+1)*segment,c=palette[tubes.rows[i][j]];g.fill(x+2,yy,x+tw-2,yy+segment,c);g.fill(x+2,yy,x+tw-2,yy+1,0xfff0ded7);}
            hit(x-3,y-4,tw+6,th+6,()->tubeClick(t));
        }
        label(g,"LEVEL "+(tubeLevel+1)+" • "+(tubes.won()?"SOLVED!":"Choose a tube, then a matching or empty tube"),width/2,height-53,WHITE,width-12);
        int bw=Math.max(35,(width-24)/3);button(g,"UNDO",5,height-37,bw,17,false,!tubes.undo.isEmpty(),mx,my,()->{tubes.undo();selectedTube=-1;play("click");});
        button(g,"RESTART",5+bw+4,height-37,bw,17,false,true,mx,my,()->{tubes=new FortniteArcadeArt.Tubes(tubeLevel);selectedTube=-1;});
        button(g,"NEXT LEVEL",5+2*(bw+4),height-37,bw,17,true,tubes.won(),mx,my,()->{tubeLevel++;tubes=new FortniteArcadeArt.Tubes(tubeLevel);selectedTube=-1;});
    }
    private void tubeClick(int n){if(tubes.won())return;if(selectedTube<0){if(tubes.size[n]>0){selectedTube=n;play("click");}return;}if(selectedTube==n){selectedTube=-1;return;}if(tubes.pour(selectedTube,n)){selectedTube=-1;play(tubes.won()?"win":"good");}else{selectedTube=tubes.size[n]>0?n:-1;play("bad");}}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()==0){if(picture!=null&&e.x()>=bx&&e.x()<bx+cell*picture.cols()&&e.y()>=by&&e.y()<by+cell*picture.rows()){
                mark((int)((e.y()-by)/cell)*picture.cols()+(int)((e.x()-bx)/cell));return true;}
            for(int i=hits.size()-1;i>=0;i--){Hit hit=hits.get(i);if(QuickDuelUi.hit(e.x(),e.y(),hit.x(),hit.y(),hit.w(),hit.h())){hits.clear();hit.run().run();return true;}}}
        return super.mouseClicked(e,doubleClick);
    }
}
