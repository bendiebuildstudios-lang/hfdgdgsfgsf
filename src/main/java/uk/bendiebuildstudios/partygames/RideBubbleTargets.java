package uk.bendiebuildstudios.partygames;

/** Visual-only rounded bubble skin. The lane centers, hit windows, target AABBs
 * and chart note timing are unchanged. Colors are supplied by the caller,
 * including the simultaneous-note purple tint. */
final class RideBubbleTargets {
    private RideBubbleTargets(){}
    static final String ID="ride_block_bubbles";
    private static int alpha(int c,int a){return (c&0xffffff)|(Math.max(0,Math.min(255,a))<<24);}
    private static int mix(int c,int b,double f,int a){
        int r=(int)(((c>>>16)&255)*(1-f)+((b>>>16)&255)*f),g=(int)(((c>>>8)&255)*(1-f)+((b>>>8)&255)*f),bl=(int)((c&255)*(1-f)+(b&255)*f);
        return (a<<24)|(r<<16)|(g<<8)|bl;
    }
    static void draw2D(RideScenery.Paint p,int cx,int cy,int size,int tint){
        if(size<4){p.rect(cx-size/2,cy-size/2,Math.max(1,size),Math.max(1,size),alpha(tint,225));return;}
        int n=Math.min(12,size),left=cx-size/2,top=cy-size/2;double r=size*.5;
        int rim=mix(tint,0xffffffff,.27,240),fill=mix(tint,0xffffffff,.11,112);
        for(int i=0;i<n;i++){
            int y0=i*size/n,y1=(i+1)*size/n;
            double dy=((y0+y1)*.5-r)/r;
            int w=Math.max(1,(int)Math.round(size*Math.sqrt(Math.max(0,1-dy*dy))));
            int x=left+(size-w)/2,th=Math.max(1,size/11);
            p.rect(x,top+y0,w,y1-y0,fill);
            if(w<=th*2||i==0||i==n-1){p.rect(x,top+y0,w,y1-y0,rim);}
            else{p.rect(x,top+y0,th,y1-y0,rim);p.rect(x+w-th,top+y0,th,y1-y0,rim);}
        }
        int glint=Math.max(1,size/10),gx=left+Math.max(0,size/4),gy=top+Math.max(0,size/5);
        p.rect(gx,gy,Math.max(1,size/5),glint,mix(tint,0xffffffff,.85,245));
        p.rect(gx,gy+glint,glint,Math.max(1,size/6),mix(tint,0xffffffff,.72,225));
        if(size>=10)p.rect(left+size*2/3,top+size*3/4,glint,glint,mix(tint,0xffffffff,.65,205));
    }
    static void draw3D(RideScenery3D.Boxes p,float x,float y,float z,float w,float h,float d,int tint){
        if(w<=0||h<=0||d<=0)return;
        float cx=x+w/2,cy=y+h/2,cz=z+d/2;
        int rim=mix(tint,0xffffffff,.24,235),side=mix(tint,0xffffffff,.22,158),fill=mix(tint,0xffffffff,.10,88);
        // Translucent front ellipsoid pane, then two offset axis rings give depth.
        // All boxes stay within the original visual bounding volume.
        for(int i=0;i<7;i++){
            float y0=y+h*i/7,y1=y+h*(i+1)/7;double dy=2.0*(i+.5)/7-1;
            float bw=(float)(w*Math.sqrt(Math.max(0,1-dy*dy)));
            p.add(cx-bw*.5f,y0,z+.018f*d,bw,y1-y0,d*.025f,fill);
        }
        for(int i=0;i<16;i++){
            double a=i*Math.PI*2/16;
            float bw=w*.19f,bh=h*.19f,bz=d*.055f;
            float bx=cx+(float)Math.cos(a)*(w-bw)*.5f-bw*.5f;
            float by=cy+(float)Math.sin(a)*(h-bh)*.5f-bh*.5f;
            p.add(bx,by,z,bw,bh,bz,rim);
        }
        for(int i=0;i<10;i++){
            double a=i*Math.PI*2/10;
            float bw=w*.07f,bh=h*.11f,bd=d*.13f;
            float by=cy+(float)Math.sin(a)*(h-bh)*.5f-bh*.5f,bz=cz+(float)Math.cos(a)*(d-bd)*.5f-bd*.5f;
            p.add(cx-bw*.5f,by,bz,bw,bh,bd,side);
        }
        p.add(x+w*.24f,y+h*.70f,z,w*.19f,h*.08f,d*.028f,mix(tint,0xffffffff,.82,245));
        p.add(x+w*.24f,y+h*.58f,z,w*.07f,h*.13f,d*.028f,mix(tint,0xffffffff,.73,225));
    }
}
