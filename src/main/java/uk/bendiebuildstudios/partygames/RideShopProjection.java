package uk.bendiebuildstudios.partygames;

import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;

/** Tiny depth-buffered perspective renderer for shop previews. No Minecraft
 * world, entities, textures, shaders, input, timing, or inventory is modified. */
final class RideShopProjection {
    private RideShopProjection(){}
    @FunctionalInterface interface Paint {void rect(int x,int y,int w,int h,int color);}
    private record P(double x,double y,double z){P at(P b,double t){return new P(x+(b.x-x)*t,y+(b.y-y)*t,z+(b.z-z)*t);}}
    private record V(double x,double y,double invZ){}
    private static final int[][] FACES={{0,1,2,3},{4,7,6,5},{0,3,7,4},{1,5,6,2},{3,2,6,7},{0,4,5,1}};
    private static final double[] SHADE={1,.76,.79,.90,.94,.61};
    static final class Canvas{
        private static final double NEAR=.14;
        final int w,h; final int[] colors;private final double[] depth;
        private final double f,cx,cy;
        Canvas(int w,int h,int background,double fov,double centerY){
            this.w=Math.max(1,Math.min(180,w));this.h=Math.max(1,Math.min(110,h));colors=new int[this.w*this.h];depth=new double[colors.length];
            Arrays.fill(colors,background);f=this.w*.5/Math.tan(Math.toRadians(fov)*.5);cx=this.w*.5;cy=this.h*centerY;
        }
        void box(float x,float y,float z,float w,float h,float d,int c){modelBox(x,y,z,w,h,d,c,0,0,0,0,0);}
        /** Rotate model-local points around their center, then translate in
         * camera coordinates. Native scenery boxes use zero rotation. */
        void modelBox(double x,double y,double z,double w,double h,double d,int c,double yaw,double pitch,double tx,double ty,double tz){
            if(w<=0||h<=0||d<=0||!Double.isFinite(x+y+z+w+h+d)||(c>>>24)==0)return;
            double sy=Math.sin(yaw),co=Math.cos(yaw),sp=Math.sin(pitch),cp=Math.cos(pitch);
            double[][] a={{x,y,z},{x+w,y,z},{x+w,y+h,z},{x,y+h,z},{x,y,z+d},{x+w,y,z+d},{x+w,y+h,z+d},{x,y+h,z+d}};
            P[] points=new P[8];for(int i=0;i<8;i++){
                double qx=a[i][0]*co+a[i][2]*sy,qz=-a[i][0]*sy+a[i][2]*co;
                points[i]=new P(qx+tx,a[i][1]*cp-qz*sp+ty,a[i][1]*sp+qz*cp+tz);
            }
            for(int j=0;j<FACES.length;j++){int[] face=FACES[j];polygon(new P[]{points[face[0]],points[face[1]],points[face[2]],points[face[3]]},tint(c,SHADE[j]));}
        }
        private int tint(int c,double s){return (c&0xff000000)|((int)(((c>>>16)&255)*s)<<16)|((int)(((c>>>8)&255)*s)<<8)|(int)((c&255)*s);}
        private V project(P p){double iz=1.0/p.z;return new V(cx+p.x*f*iz,cy-p.y*f*iz,iz);}
        private void polygon(P[] vertices,int color){
            List<P> clipped=new ArrayList<>(6);P a=vertices[vertices.length-1];boolean ain=a.z>=NEAR;
            for(P b:vertices){boolean bin=b.z>=NEAR;if(ain!=bin){double t=(NEAR-a.z)/(b.z-a.z);clipped.add(a.at(b,t));}if(bin)clipped.add(b);a=b;ain=bin;}
            if(clipped.size()<3)return;
            V first=project(clipped.get(0)),last=project(clipped.get(1));for(int i=2;i<clipped.size();i++){V next=project(clipped.get(i));triangle(first,last,next,color);last=next;}
        }
        private static double edge(V a,V b,double x,double y){return (b.x-a.x)*(y-a.y)-(b.y-a.y)*(x-a.x);}
        private void triangle(V a,V b,V c,int color){
            double area=edge(a,b,c.x,c.y);if(Math.abs(area)<1e-8)return;
            int x0=Math.max(0,(int)Math.floor(Math.min(a.x,Math.min(b.x,c.x)))),x1=Math.min(w-1,(int)Math.ceil(Math.max(a.x,Math.max(b.x,c.x))));
            int y0=Math.max(0,(int)Math.floor(Math.min(a.y,Math.min(b.y,c.y)))),y1=Math.min(h-1,(int)Math.ceil(Math.max(a.y,Math.max(b.y,c.y))));
            if(x0>x1||y0>y1)return;double inv=1/area;int alpha=color>>>24;
            for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){
                double px=x+.5,py=y+.5,u=edge(b,c,px,py)*inv,v=edge(c,a,px,py)*inv,q=1-u-v;
                if(u<-.000001||v<-.000001||q<-.000001)continue;
                double z=u*a.invZ+v*b.invZ+q*c.invZ;int i=y*w+x;
                if(z>depth[i]+1e-8){if(alpha==255)colors[i]=color;else colors[i]=blend(colors[i],color,alpha);depth[i]=z;}
            }
        }
        private static int blend(int a,int b,int alpha){int inv=255-alpha;return 0xff000000|(((((a>>>16)&255)*inv+((b>>>16)&255)*alpha)/255)<<16)|(((((a>>>8)&255)*inv+((b>>>8)&255)*alpha)/255)<<8)|(((a&255)*inv+(b&255)*alpha)/255);}
        /** Run-length output; no more than one rectangle per raster cell and
         * adjacent equal colors share a single extraction node. */
        void paint(Paint p,int x,int y,int width,int height){
            if(width<1||height<1)return;for(int row=0;row<h;row++){int py=y+row*height/h,ph=y+(row+1)*height/h-py;if(ph<1)continue;int start=0,c=colors[row*w];
                for(int col=1;col<=w;col++)if(col==w||colors[row*w+col]!=c){int xx=x+start*width/w,ww=x+col*width/w-xx;if(ww>0)p.rect(xx,py,ww,ph,c);if(col<w){start=col;c=colors[row*w+col];}}
            }
        }
    }
}
