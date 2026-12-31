package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Flat decorative game boards over real blocks; submitted geometry is entirely client-side. */
final class PartyBoardTableRenderer {
    static final double CARD_SIZE=.92,SURFACE_OFFSET=.018;
    private static final int LIGHT=15728880;
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
    private static final Identifier PIECES=Identifier.fromNamespaceAndPath("partygames","textures/gui/checkers/pieces.png");
    private PartyBoardTableRenderer(){}
    static void render(LevelRenderContext ctx){
        var c=Minecraft.getInstance();if(c.level==null||c.player==null)return;
        var views=PartyBoardTables.views();if(views.isEmpty())return;
        var cam=ctx.gameRenderer().mainCamera().position();var stack=new PoseStack();stack.pushPose();stack.translate(-cam.x,-cam.y,-cam.z);
        for(var v:views){var t=v.table();if(c.player.distanceToSqr(t.x()+.5,t.surface(),t.z()+.5)>1024)continue;
            draw(ctx,stack,v);
        }
        stack.popPose();
    }
    private static void rect(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double xx,double zz,int color){
        uv(out,pose,x,y,z,xx,zz,0,1,0,1,color);
    }
    private static void uv(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double xx,double zz,float u0,float u1,float v0,float v1,int color){
        int r=(color>>16)&255,g=(color>>8)&255,b=color&255,a=(color>>>24);
        out.addVertex(pose,(float)x,(float)y,(float)z).setColor(r,g,b,a).setUv(u0,v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(pose,0,1,0);
        out.addVertex(pose,(float)x,(float)y,(float)zz).setColor(r,g,b,a).setUv(u0,v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(pose,0,1,0);
        out.addVertex(pose,(float)xx,(float)y,(float)zz).setColor(r,g,b,a).setUv(u1,v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(pose,0,1,0);
        out.addVertex(pose,(float)xx,(float)y,(float)z).setColor(r,g,b,a).setUv(u1,v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(pose,0,1,0);
    }
    private static void circle(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double radius,int color){
        if(radius<=0)return;int steps=14;double dz=2*radius/steps;
        for(int i=0;i<steps;i++){double lo=-radius+i*dz,hi=lo+dz,m=(lo+hi)/2,dx=Math.sqrt(Math.max(0,radius*radius-m*m));rect(out,pose,x-dx,y,z+lo,x+dx,z+hi,color);}
    }
    private static int side(int value){return value==1?0xffe25255:0xffffcf47;}
    private static int boardColor(String style,boolean light){
        return style.equals("checker_board_candy")?(light?0xffffc6e6:0xff4a6bd9):style.equals("checker_board_royal")?(light?0xffe8d18c:0xff263c72):(light?0xffece9e2:0xff28282b);
    }
    private static int art(String style){return switch(style){
        case "checker_piece_gummy"->0;case "checker_piece_lollipop"->1;case "checker_piece_jellybean"->2;case "checker_piece_star"->3;case "checker_piece_heart"->4;default->-1;
    };}
    private static boolean red(char p){return p=='r'||p=='R';}
    private static String style(PartyBoardTables.View v,char p){return red(p)?v.redPiece():v.blackPiece();}
    private static void checkerClassic(VertexConsumer out,PoseStack.Pose pose,PartyBoardTables.View v,char p,double cx,double cz,double cell){
        if(p=='.'||art(style(v,p))>=0)return;
        double r=cell*.37;int color=red(p)?0xffd44a52:0xff353a48;
        circle(out,pose,cx,.005,cz,r+.003,0xff171921);circle(out,pose,cx,.006,cz,r,color);circle(out,pose,cx,.007,cz,r*.68,red(p)?0xfff07578:0xff616b83);
    }
    private static void checkerIcon(VertexConsumer out,PoseStack.Pose pose,PartyBoardTables.View v,char p,double cx,double cz,double cell){
        if(p=='.')return;int icon=art(style(v,p));if(icon<0)return;
        double r=cell*.43;int team=red(p)?0:1;
        uv(out,pose,cx-r,.009,cz-r,cx+r,cz+r,(icon*96+.5f)/480f,((icon+1)*96-.5f)/480f,(team*96+.5f)/192f,((team+1)*96-.5f)/192f,0xffffffff);
    }
    private static void crown(VertexConsumer out,PoseStack.Pose pose,char p,double cx,double cz,double cell){
        if(!Character.isUpperCase(p))return;
        double x=cx-cell*.21,z=cz+cell*.04,w=cell*.42,h=cell*.20,t=cell*.065;
        rect(out,pose,x-.003,.011,z-.003,x+w+.003,z+h+.003,0xff35272a);
        rect(out,pose,x,.012,z+h-t,x+w,z+h,0xffffd752);
        rect(out,pose,x,.012,z,x+t,z+h,0xffffd752);rect(out,pose,x+w/2-t/2,.012,z,x+w/2+t/2,z+h,0xffffd752);rect(out,pose,x+w-t,.012,z,x+w,z+h,0xffffd752);
    }
    @FunctionalInterface private interface PiecePainter{void draw(char piece,double x,double z);}
    private static void eachPiece(PartyBoardTables.View v,double left,double top,double cell,PiecePainter painter){
        var m=v.motion();
        for(int i=0;i<v.pieces().length;i++){
            if(m!=null&&i==m.from())continue;String p=v.pieces()[i];if(p==null||p.equals("."))continue;
            painter.draw(p.charAt(0),left+(i%8+.5)*cell,top+(i/8+.5)*cell);
        }
        if(m!=null){double f=m.progress();painter.draw(m.piece(),left+(m.from()%8+.5+(m.to()%8-m.from()%8)*f)*cell,top+(m.from()/8+.5+(m.to()/8-m.from()/8)*f)*cell);}
    }
    private static void cross(VertexConsumer out,PoseStack.Pose pose,double cx,double cz,double cell,int color){
        double r=cell*.27,t=cell*.075;
        for(int i=0;i<9;i++){double p=-r+2*r*i/8;rect(out,pose,cx+p-t,.007,cz+p-t,cx+p+t,cz+p+t,color);rect(out,pose,cx+p-t,.007,cz-p-t,cx+p+t,cz-p+t,color);}
    }
    private static void draw(LevelRenderContext ctx,PoseStack stack,PartyBoardTables.View v){
        var t=v.table();var game=t.game();int rows=game.rows,cols=game.cols;
        double cell=CARD_SIZE/Math.max(rows,cols),w=cell*cols,h=cell*rows,left=-w/2,top=-h/2;
        stack.pushPose();stack.translate(t.x()+.5,t.surface()+SURFACE_OFFSET,t.z()+.5);stack.mulPose(Axis.YP.rotationDegrees(180f-t.turning()*90f));
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->{
            rect(out,pose,left-.020,0,top-.020,left+w+.020,top+h+.020,0xffb68a52);
            rect(out,pose,left-.012,.001,top-.012,left+w+.012,top+h+.012,0xff1c2537);
            int turnColor=v.canAct()?0xff65e28f:0xffecc975;
            if(!v.sample())rect(out,pose,left+.003,.002,top-.017,left+w-.003,top-.009,turnColor);
            for(int row=0;row<rows;row++)for(int col=0;col<cols;col++){
                int i=row*cols+col;double x=left+col*cell,z=top+row*cell,cx=x+cell/2,cz=z+cell/2;
                if(game==PartyBoardTables.Game.CHECKERS){
                    int base=boardColor(row>=4?v.redBoard():v.blackBoard(),((row+col)&1)==0);
                    if(v.recent()[i])base=0xffb48b62;
                    if(v.selected()==i||v.chain()==i)base=0xffefbf55;
                    rect(out,pose,x,.003,z,x+cell,z+cell,base);
                }else if(game==PartyBoardTables.Game.CONNECT_FOUR){
                    rect(out,pose,x+.001,.003,z+.001,x+cell-.001,z+cell-.001,0xff355d9d);
                    circle(out,pose,cx,.004,cz,cell*.43,0xff142c52);int n=v.cells()[i];
                    circle(out,pose,cx,.006,cz,cell*.37,n==0?0xff101b2e:side(n));if(n>0)circle(out,pose,cx,.007,cz,cell*.25,n==1?0xffb93b49:0xffe8a936);
                }else if(game==PartyBoardTables.Game.TIC_TAC_TOE){
                    rect(out,pose,x+.004,.003,z+.004,x+cell-.004,z+cell-.004,0xff31475c);
                    int n=v.cells()[i];if(n==1)cross(out,pose,cx,cz,cell,side(1));
                    else if(n==2){circle(out,pose,cx,.007,cz,cell*.34,side(2));circle(out,pose,cx,.008,cz,cell*.22,0xff31475c);}
                }else{
                    int face=v.cells()[i];int border=v.matched()[i]?0xff68ce8e:face>=0?0xffecc975:0xff7869ad;
                    rect(out,pose,x+.002,.003,z+.002,x+cell-.002,z+cell-.002,border);
                    rect(out,pose,x+.008,.004,z+.008,x+cell-.008,z+cell-.008,face>=0?0xff282b3d:0xff493a79);
                    // Decorative card backs; no image is ever obtained for an unrevealed card.
                    if(face<0){double rr=cell*.18;circle(out,pose,cx,.006,cz,rr,0xffb4a4df);circle(out,pose,cx,.007,cz,rr*.70,0xff493a79);}
                }
            }
            if(game==PartyBoardTables.Game.CHECKERS)eachPiece(v,left,top,cell,(p,cx,cz)->checkerClassic(out,pose,v,p,cx,cz,cell));
        });
        if(game==PartyBoardTables.Game.CHECKERS){
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(PIECES),(pose,out)->eachPiece(v,left,top,cell,(p,cx,cz)->checkerIcon(out,pose,v,p,cx,cz,cell)));
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->eachPiece(v,left,top,cell,(p,cx,cz)->crown(out,pose,p,cx,cz,cell)));
        }
        if(game==PartyBoardTables.Game.MEMORY_MATCH)for(int i=0;i<v.cells().length;i++){
            int encoded=v.cells()[i];if(encoded<0)continue;
            int ord=encoded/1000,n=encoded%1000;var themes=PartyGamesImageTheme.Theme.values();
            if(ord<0||ord>=themes.length||n<1||n>themes[ord].imageCount()||!ParkItems.hasPicture(themes[ord],n))continue;
            double x=left+(i%cols)*cell,z=top+(i/cols)*cell;double margin=cell*.10;
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(themes[ord].textureFor(n)),(pose,out)->
                uv(out,pose,x+margin,.009,z+margin,x+cell-margin,z+cell-margin,0,1,0,1,0xffffffff));
        }
        stack.popPose();
    }
}
