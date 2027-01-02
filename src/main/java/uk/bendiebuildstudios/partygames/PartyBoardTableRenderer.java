package uk.bendiebuildstudios.partygames;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Client-only tabletop game geometry; Connect Four stands upright on a small frame. */
final class PartyBoardTableRenderer {
    static final double CARD_SIZE=.92,SURFACE_OFFSET=.018;
    private static final int LIGHT=15728880;
    private static final Identifier WHITE=Identifier.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png");
    private static final Identifier PIECES=Identifier.fromNamespaceAndPath("partygames","textures/gui/checkers/pieces.png");
    private static final Identifier NEW_PIECES=Identifier.fromNamespaceAndPath("partygames","textures/gui/checkers/new-pieces.png");
    private PartyBoardTableRenderer(){}
    static void render(LevelRenderContext ctx){
        var c=Minecraft.getInstance();if(c.level==null||c.player==null)return;
        var views=PartyBoardTables.views();if(views.isEmpty())return;
        var cameraState=ctx.levelState().cameraRenderState;if(cameraState==null||cameraState.pos==null)return;
        var cam=cameraState.pos;var stack=new PoseStack();stack.pushPose();stack.translate(-cam.x,-cam.y,-cam.z);
        for(var v:views){var t=v.table();if(c.player.distanceToSqr(t.x()+.5,t.surface(),t.z()+.5)>1024)continue;
            draw(ctx,stack,v);
        }
        stack.popPose();
    }
    private static void rect(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double xx,double zz,int color){
        uv(out,pose,x,y,z,xx,zz,0,1,0,1,color);
    }
    private static void uv(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double xx,double zz,float u0,float u1,float v0,float v1,int color){
        imageUv(out,pose,x,y,z,xx,zz,u0,u1,v0,v1,color,0);
    }
    // Rotate the printed art only, never the shared cell geometry or hit target.
    private static void imageUv(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double xx,double zz,float u0,float u1,float v0,float v1,int color,int seat){
        int r=(color>>16)&255,g=(color>>8)&255,b=color&255,a=(color>>>24);
        for(int corner=0;corner<4;corner++){
            int uv=TableSeatOrientation.textureCorner(corner,seat);
            out.addVertex(pose,(float)(corner<2?x:xx),(float)y,(float)(corner==0||corner==3?z:zz))
                .setColor(r,g,b,a).setUv(uv<2?u0:u1,uv==0||uv==3?v0:v1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(pose,0,1,0);
        }
    }
    private static void seatRect(VertexConsumer out,PoseStack.Pose pose,double cx,double cz,double x,double y,double z,double xx,double zz,int color,int seat){
        double ax=cx+TableSeatOrientation.orientedX(x-cx,z-cz,seat),az=cz+TableSeatOrientation.orientedZ(x-cx,z-cz,seat);
        double bx=cx+TableSeatOrientation.orientedX(xx-cx,zz-cz,seat),bz=cz+TableSeatOrientation.orientedZ(xx-cx,zz-cz,seat);
        rect(out,pose,Math.min(ax,bx),y,Math.min(az,bz),Math.max(ax,bx),Math.max(az,bz),color);
    }
    private static void circle(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double radius,int color){
        if(radius<=0)return;int steps=14;double dz=2*radius/steps;
        for(int i=0;i<steps;i++){double lo=-radius+i*dz,hi=lo+dz,m=(lo+hi)/2,dx=Math.sqrt(Math.max(0,radius*radius-m*m));rect(out,pose,x-dx,y,z+lo,x+dx,z+hi,color);}
    }
    private static int side(int value){return value==1?0xffe25255:0xffffcf47;}
    private static int boardColor(String style,boolean light){return CheckerCatalog.boardColor(style,light);}
    private static int art(String style){return CheckerCatalog.art(style);}
    private static boolean red(char p){return p=='r'||p=='R';}
    private static String style(PartyBoardTables.View v,char p){return red(p)?v.redPiece():v.blackPiece();}
    private static void checkerClassic(VertexConsumer out,PoseStack.Pose pose,PartyBoardTables.View v,char p,double cx,double cz,double cell){
        if(p=='.'||art(style(v,p))>=0)return;
        double r=cell*.37;int color=red(p)?0xffd44a52:0xff353a48;
        circle(out,pose,cx,.005,cz,r+.003,0xff171921);circle(out,pose,cx,.006,cz,r,color);circle(out,pose,cx,.007,cz,r*.68,red(p)?0xfff07578:0xff616b83);
    }
    private static void checkerIcon(VertexConsumer out,PoseStack.Pose pose,PartyBoardTables.View v,char p,double cx,double cz,double cell,int seat,boolean expanded){
        if(p=='.')return;int icon=art(style(v,p));if(icon<0||CheckerCatalog.newArt(icon)!=expanded)return;
        double r=cell*.43;boolean team=red(p);
        imageUv(out,pose,cx-r,.009,cz-r,cx+r,cz+r,CheckerCatalog.u0(icon),CheckerCatalog.u1(icon),CheckerCatalog.v0(icon,team),CheckerCatalog.v1(icon,team),0xffffffff,seat);
    }
    private static void crown(VertexConsumer out,PoseStack.Pose pose,char p,double cx,double cz,double cell,int seat){
        if(!Character.isUpperCase(p))return;
        double x=cx-cell*.21,z=cz+cell*.04,w=cell*.42,h=cell*.20,t=cell*.065;
        seatRect(out,pose,cx,cz,x-.003,.011,z-.003,x+w+.003,z+h+.003,0xff35272a,seat);
        seatRect(out,pose,cx,cz,x,.012,z+h-t,x+w,z+h,0xffffd752,seat);
        seatRect(out,pose,cx,cz,x,.012,z,x+t,z+h,0xffffd752,seat);seatRect(out,pose,cx,cz,x+w/2-t/2,.012,z,x+w/2+t/2,z+h,0xffffd752,seat);seatRect(out,pose,cx,cz,x+w-t,.012,z,x+w,z+h,0xffffd752,seat);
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
        var t=v.table();var game=t.game();if(game==PartyBoardTables.Game.CONNECT_FOUR){drawConnectFour(ctx,stack,v);return;}int rows=game.rows,cols=game.cols;
        var player=Minecraft.getInstance().player;
        int seat=player==null?0:TableSeatOrientation.side(t.turning(),player.getX()-(t.x()+.5),player.getZ()-(t.z()+.5));
        double cell=CARD_SIZE/Math.max(rows,cols),w=cell*cols,h=cell*rows,left=-w/2,top=-h/2;
        int[] win=game==PartyBoardTables.Game.TIC_TAC_TOE&&!v.sample()?BoardWinningLine.find(v.cells(),rows,cols,3):new int[0];
        var winSegment=BoardWinningLine.segment(win,cols,left,top,cell,cell,cell*.23);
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
            if(winSegment!=null){flatWinLine(out,pose,winSegment,cell*.065,.013,0xff14362e);flatWinLine(out,pose,winSegment,cell*.041,.015,0xffe8ffdf);}
        });
        if(game==PartyBoardTables.Game.CHECKERS){
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(PIECES),(pose,out)->eachPiece(v,left,top,cell,(p,cx,cz)->checkerIcon(out,pose,v,p,cx,cz,cell,seat,false)));
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(NEW_PIECES),(pose,out)->eachPiece(v,left,top,cell,(p,cx,cz)->checkerIcon(out,pose,v,p,cx,cz,cell,seat,true)));
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(WHITE),(pose,out)->eachPiece(v,left,top,cell,(p,cx,cz)->crown(out,pose,p,cx,cz,cell,seat)));
        }
        if(game==PartyBoardTables.Game.MEMORY_MATCH)for(int i=0;i<v.cells().length;i++){
            int encoded=v.cells()[i];if(encoded<0)continue;
            int ord=encoded/1000,n=encoded%1000;var themes=PartyGamesImageTheme.Theme.values();
            if(ord<0||ord>=themes.length||n<1||n>themes[ord].imageCount()||!ParkItems.hasPicture(themes[ord],n))continue;
            double x=left+(i%cols)*cell,z=top+(i/cols)*cell;double margin=cell*.10;
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(themes[ord].textureFor(n)),(pose,out)->
                imageUv(out,pose,x+margin,.009,z+margin,x+cell-margin,z+cell-margin,0,1,0,1,0xffffffff,seat));
        }
        stack.popPose();
    }
    // One opaque draw submission. Each opening is an eight-sided through-hole, not stacked circles.
    private static final int SEGMENTS=8;
    private static final double[] CX={1,0.7071067811865476,0,-0.7071067811865476,-1,-0.7071067811865476,0,0.7071067811865476,1};
    private static final double[] CY={0,0.7071067811865476,1,0.7071067811865476,0,-0.7071067811865476,-1,-0.7071067811865476,0};
    private static void vertex(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,float u,float v,float nx,float ny,float nz,int color){
        out.addVertex(pose,(float)x,(float)y,(float)z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(pose,nx,ny,nz);
    }
    private static void quad(VertexConsumer out,PoseStack.Pose pose,double x,double y,double z,double a,double b,double c,double d,double e,double f,double g,double h,double i,float nx,float ny,float nz,int color){
        vertex(out,pose,x,y,z,0,0,nx,ny,nz,color);vertex(out,pose,a,b,c,1,0,nx,ny,nz,color);vertex(out,pose,d,e,f,1,1,nx,ny,nz,color);vertex(out,pose,g,h,i,0,1,nx,ny,nz,color);
    }
    private static void cuboid(VertexConsumer out,PoseStack.Pose p,double x,double y,double z,double X,double Y,double Z,int color){
        quad(out,p,x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,0,0,1,color);
        quad(out,p,X,y,z,x,y,z,x,Y,z,X,Y,z,0,0,-1,color);
        quad(out,p,x,y,z,x,y,Z,x,Y,Z,x,Y,z,-1,0,0,color);
        quad(out,p,X,y,Z,X,y,z,X,Y,z,X,Y,Z,1,0,0,color);
        quad(out,p,x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,0,1,0,color);
        quad(out,p,x,y,z,X,y,z,X,y,Z,x,y,Z,0,-1,0,color);
    }
    private static void aperture(VertexConsumer out,PoseStack.Pose p,double cx,double cy,double cell,int n,boolean blink){
        double half=cell*.5,r=ConnectFourTableGeometry.HOLE_RADIUS,z=ConnectFourTableGeometry.HALF_DEPTH;
        for(int i=0;i<SEGMENTS;i++){
            double ax=CX[i],ay=CY[i],bx=CX[i+1],by=CY[i+1];
            double as=half/Math.max(Math.abs(ax),Math.abs(ay)),bs=half/Math.max(Math.abs(bx),Math.abs(by));
            double oux=cx+ax*as,ouy=cy+ay*as,ovx=cx+bx*bs,ovy=cy+by*bs;
            double iux=cx+ax*r,iuy=cy+ay*r,ivx=cx+bx*r,ivy=cy+by*r;
            // CCW outside faces. Hole interior has inward normals and a dark recessed blue wall.
            quad(out,p,oux,ouy,z,ovx,ovy,z,ivx,ivy,z,iux,iuy,z,0,0,1,0xff3765ac);
            quad(out,p,ovx,ovy,-z,oux,ouy,-z,iux,iuy,-z,ivx,ivy,-z,0,0,-1,0xff2d5595);
            float nx=(float)(-(ax+bx)*.5),ny=(float)(-(ay+by)*.5);
            quad(out,p,iux,iuy,z,ivx,ivy,z,ivx,ivy,-z,iux,iuy,-z,nx,ny,0,0xff172e56);
        }
        if(n!=1&&n!=2)return;
        // Coin sits inside the tube. Four paired wedges per face, with a raised central disc.
        int base=n==1?0xffe25255:0xffffcf47;
        int center=n==1?0xffbc3948:0xffe9ac37;
        if(blink){base=0xfffff4c4;center=n==1?0xffff8791:0xfffff28f;}
        token(out,p,cx,cy,z-.013,r*.94,base,true);
        token(out,p,cx,cy,z-.011,r*.70,center,true);
        token(out,p,cx,cy,-z+.013,r*.94,base,false);
        token(out,p,cx,cy,-z+.011,r*.70,center,false);
    }
    private static void token(VertexConsumer out,PoseStack.Pose p,double x,double y,double z,double r,int color,boolean front){
        for(int i=0;i<SEGMENTS;i+=2){
            int a=i,b=i+1,c=i+2;
            if(front)quad(out,p,x,y,z,x+CX[a]*r,y+CY[a]*r,z,x+CX[b]*r,y+CY[b]*r,z,x+CX[c]*r,y+CY[c]*r,z,0,0,1,color);
            else quad(out,p,x,y,z,x+CX[c]*r,y+CY[c]*r,z,x+CX[b]*r,y+CY[b]*r,z,x+CX[a]*r,y+CY[a]*r,z,0,0,-1,color);
        }
    }
    private static void flatWinLine(VertexConsumer out,PoseStack.Pose p,BoardWinningLine.Segment line,double half,double y,int color){
        double dx=line.x2()-line.x1(),dz=line.y2()-line.y1(),len=line.length();
        if(len<1e-8)return;double nx=-dz*half/len,nz=dx*half/len;
        // X/Z strip wound upwards, just above the X/O marks: no z-fighting.
        quad(out,p,line.x1()-nx,y,line.y1()-nz,line.x1()+nx,y,line.y1()+nz,
            line.x2()+nx,y,line.y2()+nz,line.x2()-nx,y,line.y2()-nz,0,1,0,color);
    }
    private static void uprightWinLine(VertexConsumer out,PoseStack.Pose p,BoardWinningLine.Segment line,double half,double z,int color){
        double dx=line.x2()-line.x1(),dy=line.y2()-line.y1(),len=line.length();
        if(len<1e-8)return;double nx=-dy*half/len,ny=dx*half/len;
        double ax=line.x1()-nx,ay=line.y1()-ny,bx=line.x2()-nx,by=line.y2()-ny;
        double cx=line.x2()+nx,cy=line.y2()+ny,ex=line.x1()+nx,ey=line.y1()+ny;
        // Each board face sees the same canonical piece line, even from behind.
        if(z>0)quad(out,p,ax,ay,z,bx,by,z,cx,cy,z,ex,ey,z,0,0,1,color);
        else quad(out,p,ex,ey,z,cx,cy,z,bx,by,z,ax,ay,z,0,0,-1,color);
    }
    private static void drawConnectFour(LevelRenderContext ctx,PoseStack stack,PartyBoardTables.View v){
        var t=v.table();double w=ConnectFourTableGeometry.WIDTH,h=ConnectFourTableGeometry.HEIGHT,cell=ConnectFourTableGeometry.CELL;
        double left=-w/2,bottom=ConnectFourTableGeometry.BOTTOM,top=bottom+h,z=ConnectFourTableGeometry.HALF_DEPTH;
        int[] win=v.sample()?new int[0]:BoardWinningLine.find(v.cells(),ConnectFourTableGeometry.ROWS,ConnectFourTableGeometry.COLS,4);
        var winSegment=BoardWinningLine.segment(win,ConnectFourTableGeometry.COLS,left,top,cell,-cell,cell*.23);
        int winner=win.length==4?v.cells()[win[0]]-1:-1;
        boolean[] flash=new boolean[ConnectFourTableGeometry.ROWS*ConnectFourTableGeometry.COLS];
        if((System.currentTimeMillis()/450)%2==0)for(int i:win)flash[i]=true;
        stack.pushPose();stack.translate(t.x()+.5,t.surface()+SURFACE_OFFSET,t.z()+.5);
        stack.mulPose(Axis.YP.rotationDegrees(180f-t.turning()*90f));
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entitySolid(WHITE),(pose,out)->{
            int frame=0xff21477c,foot=0xff18385d;
            // Wide, low feet on the table; board is three-dimensional and viewable from both sides.
            for(int side:new int[]{-1,1}){
                double x=side*w*.34;
                cuboid(out,pose,x-.080,0,-.17,x+.080,.045,.17,foot);
                cuboid(out,pose,x-.045,.045,-.06,x+.045,bottom,.06,frame);
            }
            cuboid(out,pose,left-.025,bottom-.022,-z-.006,left,top+.022,z+.006,frame);
            cuboid(out,pose,left+w,bottom-.022,-z-.006,left+w+.025,top+.022,z+.006,frame);
            cuboid(out,pose,left,bottom-.022,-z-.006,left+w,bottom,z+.006,frame);
            cuboid(out,pose,left,top,-z-.006,left+w,top+.022,z+.006,frame);
            if(!v.sample()){
                int turnColor=v.canAct()?0xff65e28f:0xffecc975;
                if(winner>=0)turnColor=side(winner+1);
                cuboid(out,pose,left+.03,top+.024,-z-.002,left+w-.03,top+.034,z+.002,turnColor);
            }
            for(int row=0;row<ConnectFourTableGeometry.ROWS;row++)for(int col=0;col<ConnectFourTableGeometry.COLS;col++){
                int i=row*ConnectFourTableGeometry.COLS+col;
                double cx=left+(col+.5)*cell,cy=top-(row+.5)*cell;
                aperture(out,pose,cx,cy,cell,v.cells()[i],flash[i]);
            }
            if(winSegment!=null)for(int side:new int[]{-1,1}){
                uprightWinLine(out,pose,winSegment,cell*.105,side*(z+.010),0xff14362e);
                uprightWinLine(out,pose,winSegment,cell*.062,side*(z+.012),0xffe8ffdf);
            }
        });
        stack.popPose();
    }

}
