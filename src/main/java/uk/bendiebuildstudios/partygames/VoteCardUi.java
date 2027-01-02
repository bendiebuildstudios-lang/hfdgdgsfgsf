package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.io.*;
import java.nio.ByteBuffer;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Shared bright map/theme vote cards. Artwork is local, and map plans are computed once, not during rendering. */
final class VoteCardUi {
    static final int BG=0xfff2f5fa,PANEL=0xffffffff,INK=0xff25304a,MUTED=0xff62708b,EDGE=0xffd7deef,BLUE=0xff367be6,GREEN=0xff2f9f72;
    private VoteCardUi(){}
    static void text(GuiGraphicsExtractor g,Font font,String text,int x,int y,int color,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(text,Math.max(1,max))),x,y,color);}
    static void fill(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){if(w>0&&h>0)g.fill(x,y,x+w,y+h,c);}
    static void outline(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){fill(g,x,y,w,1,c);fill(g,x,y+h-1,w,1,c);fill(g,x,y,1,h,c);fill(g,x+w-1,y,1,h,c);}
    static void backdrop(GuiGraphicsExtractor g,int w,int h){g.fill(0,0,w,h,BG);fill(g,0,0,w,31,PANEL);fill(g,0,30,w,2,EDGE);int[] c={0xfff396aa,0xff83cafa,0xffffd378,0xffa4d9a2};for(int i=0;i<4;i++)g.fill(w*i/4,0,w*(i+1)/4,3,c[i]);}
    static void card(GuiGraphicsExtractor g,Font font,VoteCardLayout.Card c,String title,String count,boolean selected,int accent){
        fill(g,c.x()+1,c.y()+2,c.w(),c.h(),0xffdce3ef);fill(g,c.x(),c.y(),c.w(),c.h(),PANEL);outline(g,c.x(),c.y(),c.w(),c.h(),selected?BLUE:EDGE);
        fill(g,c.x()+1,c.y()+1,c.w()-2,3,selected?BLUE:accent);fill(g,c.imageX(),c.imageY(),c.imageSize(),c.imageSize(),0xffe8edf5);
        text(g,font,title,c.x()+c.w()/2,c.titleY(),INK,c.w()-10);text(g,font,count,c.x()+c.w()/2,c.countY(),selected?GREEN:MUTED,c.w()-10);
    }
    static void button(GuiGraphicsExtractor g,Font font,Button b,int mx,int my,boolean selected){
        int x=b.getX(),y=b.getY(),w=b.getWidth(),h=b.getHeight();if(w<2||h<2)return;boolean hover=b.active&&mx>=x&&my>=y&&mx<x+w&&my<y+h;
        int color=selected?GREEN:b.active?(hover?0xff245dc2:BLUE):0xffdbe3f0;fill(g,x,y+1,w,h,0xffc3cce0);fill(g,x,y,w,h,color);
        if(b.active||selected)fill(g,x+2,y+2,w-4,2,0x33ffffff);text(g,font,b.getMessage().getString(),x+w/2,y+(h-8)/2,b.active||selected?0xffffffff:MUTED,w-8);
    }
    static int themeAccent(PartyGamesImageTheme.Theme theme){return switch(theme){case FOOD->0xffe99b5b;case FORTNITE->0xff856de5;case MARVEL->0xffdd636f;case DISNEY->0xff4599e0;case POKEMON->0xffefc55c;case IMAGINEFUN->0xff5db9a9;};}
    private record Picture(int number,Identifier id,int w,int h,boolean valid){}
    static final class ThemeArt {
        private final PartyGamesImageTheme.Theme theme;private final List<Picture> pictures=new ArrayList<>();
        ThemeArt(PartyGamesImageTheme.Theme theme){this.theme=theme;int[] picks=switch(theme){case FOOD->new int[]{6,8,21,39};case FORTNITE->new int[]{1,2,29,33};case MARVEL->new int[]{4,8,29,37};case DISNEY->new int[]{21,25,33,8};case POKEMON->new int[]{26,4,3,8};case IMAGINEFUN->new int[]{1,2,3,4};};
            Set<Integer> used=new HashSet<>();for(int i:picks){Picture pic=picture(theme,i);if(pic.valid()||theme==PartyGamesImageTheme.Theme.IMAGINEFUN){pictures.add(pic);used.add(i);}}
            for(int i=1;i<=theme.imageCount()&&pictures.size()<4;i++)if(!used.contains(i)){Picture pic=picture(theme,i);if(pic.valid()){pictures.add(pic);used.add(i);}}
            for(int i:picks)if(pictures.size()<4&&!used.contains(i)){pictures.add(picture(theme,i));used.add(i);}
        }
        private static Picture picture(PartyGamesImageTheme.Theme theme,int index){
            Identifier id=theme.textureFor(index);try{var res=Minecraft.getInstance().getResourceManager().getResource(id);if(res.isPresent())try(InputStream stream=res.get().open()){byte[] head=stream.readNBytes(24);
                if(head.length==24&&(head[0]&255)==137&&head[1]==80&&head[2]==78&&head[3]==71){int w=ByteBuffer.wrap(head,16,4).getInt(),h=ByteBuffer.wrap(head,20,4).getInt();if(w>0&&h>0)return new Picture(index,id,w,h,true);}}catch(IOException ignored){}
            }catch(RuntimeException ignored){}return new Picture(index,id,1,1,false);
        }
        void draw(GuiGraphicsExtractor g,Font font,int x,int y,int size){
            int accent=themeAccent(theme);fill(g,x,y,size,size,0xffdce6f4);int pad=Math.max(2,size/28),cell=Math.max(1,(size-3*pad)/2);
            for(int i=0;i<pictures.size()&&i<4;i++){Picture p=pictures.get(i);int xx=x+pad+(i%2)*(cell+pad),yy=y+pad+(i/2)*(cell+pad);fill(g,xx,yy,cell,cell,0xffffffff);outline(g,xx,yy,cell,cell,accent);
                int margin=cell>8?2:0,inner=Math.max(1,cell-margin*2);
                if(p.valid()){var f=VoteCardLayout.contain(xx+margin,yy+margin,inner,p.w(),p.h());g.blit(p.id(),f.x(),f.y(),f.x()+f.w(),f.y()+f.h(),0f,1f,0f,1f);}
                else if(theme==PartyGamesImageTheme.Theme.IMAGINEFUN)ParkItems.drawTheme(g,theme,p.number(),xx+margin,yy+margin,xx+margin+inner,yy+margin+inner,0f,1f,0f,1f);
                else text(g,font,theme.imageName(p.number()),xx+cell/2,yy+Math.max(0,cell/2-4),INK,cell-2);
            }
        }
    }
    private record Point(int x,int z,int type){}
    static final class MapArt {
        private final PartyMinigameState.Game game;private final String name;
        private final List<Point> points=new ArrayList<>();private int minX,maxX,minZ,maxZ,nx,nz;private boolean[] cells;private boolean area;
        MapArt(PartyMinigameState.Game game,String name){this.game=game;this.name=name;try{
            String json=game==PartyMinigameState.Game.HUNGER_GAMES?HungerGamesMapManager.exportArenaJson(name):PartyMapEditor.exportMapJson(name);
            if(json==null||json.isBlank()||json.length()>4_000_000)return;
            var obj=JsonParser.parseString(json).getAsJsonObject();
            if(obj.has("area")&&obj.get("area").isJsonArray()){read(obj.getAsJsonArray("area"),0);area=!points.isEmpty();}
            if(game==PartyMinigameState.Game.HUNGER_GAMES&&obj.has("min")&&obj.has("max")){point(obj.getAsJsonArray("min"),4);point(obj.getAsJsonArray("max"),4);area=points.size()>=2;}
            for(String key:List.of("tasks","spawns","chests","rareChests"))if(obj.has(key)&&obj.get(key).isJsonArray())read(obj.getAsJsonArray(key),key.equals("tasks")||key.equals("rareChests")?2:key.equals("spawns")?3:1);
            if(points.isEmpty())return;minX=points.stream().mapToInt(Point::x).min().orElse(0);maxX=points.stream().mapToInt(Point::x).max().orElse(0);minZ=points.stream().mapToInt(Point::z).min().orElse(0);maxZ=points.stream().mapToInt(Point::z).max().orElse(0);
            nx=(int)Math.max(1,Math.min(48,(long)maxX-minX+1));nz=(int)Math.max(1,Math.min(48,(long)maxZ-minZ+1));cells=new boolean[nx*nz];
            if(game==PartyMinigameState.Game.HUNGER_GAMES&&area)Arrays.fill(cells,true);
            else for(Point p:points)if(p.type()==0)cells[grid(p.z(),minZ,maxZ,nz)*nx+grid(p.x(),minX,maxX,nx)]=true;
            points.removeIf(p->p.type()==0||p.type()==4);
        }catch(RuntimeException ignored){cells=null;}}
        private void point(JsonArray a,int type){if(a==null||a.size()<3||points.size()>=100000)return;try{points.add(new Point(a.get(0).getAsInt(),a.get(2).getAsInt(),type));}catch(RuntimeException ignored){}}
        private void read(JsonArray a,int type){int max=Math.min(a.size(),100000),stride=Math.max(1,a.size()/Math.max(1,max));for(int i=0;i<a.size()&&points.size()<100000;i+=stride)if(a.get(i).isJsonArray())point(a.get(i).getAsJsonArray(),type);}
        private static int grid(int n,int min,int max,int bins){return Math.max(0,Math.min(bins-1,(int)(((long)n-min)*bins/Math.max(1,(long)max-min+1))));}
        void draw(GuiGraphicsExtractor g,Font font,int x,int y,int size){
            int accent=mapAccent(game);fill(g,x,y,size,size,0xffdce8f2);if(size<22){fill(g,x+2,y+2,Math.max(1,size-4),Math.max(1,size-4),accent);return;}if(cells==null){illustration(g,font,x,y,size,accent);return;}
            int pad=Math.max(3,size/10),interior=Math.max(1,size-pad*2),spanX=(int)Math.max(1,Math.min(Integer.MAX_VALUE,(long)maxX-minX+1)),spanZ=(int)Math.max(1,Math.min(Integer.MAX_VALUE,(long)maxZ-minZ+1));var fit=VoteCardLayout.contain(x+pad,y+pad,interior,spanX,spanZ);
            fill(g,fit.x()-1,fit.y()-1,fit.w()+2,fit.h()+2,0xffb9cfce);fill(g,fit.x(),fit.y(),fit.w(),fit.h(),0xffc9dce0);
            for(int row=0;row<nz;row++)for(int col=0;col<nx;col++)if(cells[row*nx+col]){
                int xx=fit.x()+col*fit.w()/nx,yy=fit.y()+row*fit.h()/nz;int ww=Math.max(1,fit.x()+(col+1)*fit.w()/nx-xx),hh=Math.max(1,fit.y()+(row+1)*fit.h()/nz-yy);fill(g,xx,yy,ww,hh,(row+col)%2==0?accent:0xff9bbdb2);
            }
            int markers=0;for(Point p:points){if(markers++>128)break;int xx=fit.x()+(int)(((long)p.x()-minX)*Math.max(0,fit.w()-1)/Math.max(1,(long)maxX-minX)),yy=fit.y()+(int)(((long)p.z()-minZ)*Math.max(0,fit.h()-1)/Math.max(1,(long)maxZ-minZ));int r=Math.max(1,size/30),c=p.type()==2?0xffedb334:p.type()==3?0xff367be6:0xff9b63ce;int lx=Math.max(x,xx-r),ly=Math.max(y,yy-r);fill(g,lx,ly,Math.min(x+size,xx+r+1)-lx,Math.min(y+size,yy+r+1)-ly,c);}
            fill(g,x,y+size-13,size,13,0xeeffffff);text(g,font,area?"SAVED MAP PLAN":"SPAWN PLAN",x+size/2,y+size-11,MUTED,size-3);
        }
        private void illustration(GuiGraphicsExtractor g,Font font,int x,int y,int s,int accent){
            // An honest, clearly labelled category illustration; no screenshot is invented.
            fill(g,x,y,s,s,0xffe6edf6);int u=Math.max(1,s/16);for(int i=0;i<16;i+=2)fill(g,x+i*u,y+10*u,u,5*u,0xffcadbd8);
            if(game==PartyMinigameState.Game.HUNGER_GAMES){fill(g,x+u,y+7*u,4*u,8*u,0xff79a899);fill(g,x+2*u,y+5*u,2*u,2*u,0xff79a899);fill(g,x+6*u,y+4*u,4*u,11*u,0xff8fb7b0);fill(g,x+7*u,y+2*u,2*u,2*u,0xff8fb7b0);fill(g,x+11*u,y+8*u,4*u,7*u,accent);fill(g,x+12*u,y+6*u,2*u,2*u,accent);}
            else if(game==PartyMinigameState.Game.AMONG_US){fill(g,x+5*u,y+3*u,7*u,9*u,accent);fill(g,x+4*u,y+6*u,u,5*u,accent);fill(g,x+5*u,y+12*u,3*u,2*u,accent);fill(g,x+9*u,y+12*u,3*u,2*u,accent);fill(g,x+8*u,y+5*u,5*u,3*u,0xffa7dff1);}
            else if(game==PartyMinigameState.Game.HOT_POTATO){fill(g,x+4*u,y+4*u,8*u,8*u,0xffd96a62);fill(g,x+4*u,y+7*u,8*u,3*u,0xfff4e9c6);fill(g,x+8*u,y+2*u,u,2*u,0xff574d55);text(g,font,"TNT",x+s/2,y+7*u,INK,s-4);}
            else {fill(g,x+3*u,y+5*u,10*u,9*u,accent);fill(g,x+4*u,y+3*u,8*u,2*u,0xff718a9c);fill(g,x+7*u,y+9*u,3*u,5*u,0xffe9e4cd);fill(g,x+4*u,y+7*u,2*u,2*u,0xffd8eaf1);fill(g,x+10*u,y+7*u,2*u,2*u,0xffd8eaf1);}
            fill(g,x,y+s-13,s,13,0xeeffffff);text(g,font,"NO SAVED PREVIEW",x+s/2,y+s-11,MUTED,s-3);
        }
    }
    static int mapAccent(PartyMinigameState.Game game){return switch(game){case AMONG_US->0xffe46c72;case MURDER_MYSTERY->0xffab79cc;case HUNGER_GAMES->0xff6ba788;case HOT_POTATO->0xffe49563;default->0xff6eadae;};}
}
