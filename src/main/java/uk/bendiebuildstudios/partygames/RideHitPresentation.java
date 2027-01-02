package uk.bendiebuildstudios.partygames;

/** Original, client-only hit presentation. It consumes successful-hit snapshots; never judges or moves notes. */
final class RideHitPresentation {
    interface Boxes {void box(float x,float y,float z,float w,float h,float d,int color);}
    interface Rects {void rect(int x,int y,int w,int h,int color);}
    record Strike(RideAimPunch.Point contact,double screenScale,long age){}
    private RideHitPresentation(){}
    private static final int SLEEVE=0xff283746,GLOVE=0xffbabcc9,GRIP=0xff30313b,RIM=0xffbfcbd5,WHITE=0xfff3fbff,WOOD=0xffd2a56d;
    static float contactAmount(long age){
        if(age<0||age>=330)return 0;
        if(age<=65)return 1;
        float t=(age-65)/265f;return 1-t*t*(3-2*t);
    }
    private static RideAimPunch.Point pt(double x,double y,double z){return new RideAimPunch.Point(x,y,z);}
    private static RideAimPunch.Point mix(RideAimPunch.Point a,RideAimPunch.Point b,double t){return pt(a.x()+(b.x()-a.x())*t,a.y()+(b.y()-a.y())*t,a.z()+(b.z()-a.z())*t);}
    private static void cube(Boxes sink,RideAimPunch.Point p,float w,int c){sink.box((float)p.x()-w/2,(float)p.y()-w/2,(float)p.z()-w/2,w,w,w,c);}
    /** Each small prism overlaps its neighbors and joins the exact two endpoints. */
    private static void line(Boxes s,RideAimPunch.Point a,RideAimPunch.Point b,float w,int color){
        double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z();
        int n=Math.max(1,Math.min(32,(int)Math.ceil(Math.sqrt(dx*dx+dy*dy+dz*dz)/.19)));
        for(int i=0;i<n;i++){
            var p=mix(a,b,i/(double)n);var q=mix(a,b,(i+1)/(double)n);
            s.box((float)Math.min(p.x(),q.x())-w/2,(float)Math.min(p.y(),q.y())-w/2,(float)Math.min(p.z(),q.z())-w/2,
                (float)Math.abs(p.x()-q.x())+w,(float)Math.abs(p.y()-q.y())+w,(float)Math.abs(p.z()-q.z())+w,color);
        }
    }
    static RideAimPunch.Point saberTip(int side,Strike hit){
        int sign=side==0?1:-1;
        var idle=pt(sign*.88,-.37,1.34);
        return hit==null||hit.contact()==null?idle:mix(idle,hit.contact(),contactAmount(hit.age()));
    }
    private static void saber(Boxes s,int side,Strike hit,int tint){
        int sign=side==0?1:-1;
        float a=hit==null?0:contactAmount(hit.age());
        var shoulder=pt(sign*.64,-.88,.34);
        var tip=saberTip(side,hit);
        var elbow=mix(pt(sign*.78,-.84,.65),pt(sign*.68,-.63,.88),a);
        // The held virtual grip moves with the arm; its luminous extension ends exactly at the accepted note.
        var grip=mix(pt(sign*.77,-.68,.88),mix(elbow,tip,.27),a);
        line(s,shoulder,elbow,.18f,SLEEVE);line(s,elbow,grip,.14f,GLOVE);cube(s,grip,.20f,GRIP);
        var root=mix(grip,tip,.12);cube(s,root,.16f,RIM);
        line(s,root,tip,.105f,tint);line(s,root,tip,.037f,WHITE);
        if(a>.8f)cube(s,tip,.13f,WHITE);
    }
    static RideAimPunch.Point drumTip(int side,Strike hit){
        int sign=side==0?1:-1;float a=hit==null?0:contactAmount(hit.age());
        return pt(sign*1.01,-.34-.365*a,1.96);
    }
    private static void drum(Boxes s,int side,Strike hit,int tint,boolean custom){
        int sign=side==0?1:-1;float x=sign*1.01f,z=1.96f,a=hit==null?0:contactAmount(hit.age());
        // Paired bevelled drum bodies and inset colour heads, hung beyond the cart.
        s.box(x-.13f,-1.42f,z-.13f,.26f,.44f,.26f,0xff626b78);
        s.box(x-.38f,-1.00f,z-.34f,.76f,.22f,.68f,0xff303641);
        s.box(x-.30f,-1.00f,z-.41f,.60f,.22f,.82f,0xff303641);
        s.box(x-.39f,-.80f,z-.34f,.78f,.075f,.68f,RIM);
        s.box(x-.31f,-.80f,z-.42f,.62f,.075f,.84f,RIM);
        int head=a>.80f?WHITE:tint;
        s.box(x-.30f,-.76f,z-.27f,.60f,.055f,.54f,head);s.box(x-.23f,-.76f,z-.34f,.46f,.055f,.68f,head);
        for(float q:new float[]{-.26f,.26f})s.box(x+q-.025f,-1.03f,z-.34f,.05f,.24f,.07f,tint);
        var shoulder=pt(sign*.64,-.88,.34);
        var tip=drumTip(side,hit);
        var idleGrip=pt(sign*.79,-.53+.10*(1-a),1.10);
        var grip=custom?mix(idleGrip,tip,a):idleGrip;
        line(s,shoulder,grip,.16f,SLEEVE);cube(s,grip,.19f,GLOVE);
        if(!custom){line(s,grip,tip,.065f,WOOD);cube(s,tip,.105f,a>.8f?WHITE:0xffe6c295);}
    }
    static void draw3D(Boxes s,boolean drum,Strike left,Strike right,int c0,int c1,boolean custom0,boolean custom1){
        if(drum){drum(s,0,left,c0,custom0);drum(s,1,right,c1,custom1);}else{saber(s,0,left,c0);saber(s,1,right,c1);}
    }
    private static void line2(Rects s,double ax,double ay,double bx,double by,int width,int color){
        int n=Math.max(1,Math.min(64,(int)Math.ceil(Math.hypot(bx-ax,by-ay)/Math.max(2,width))));
        for(int i=0;i<n;i++){
            double a=i/(double)n,b=(i+1)/(double)n;
            int x=(int)Math.round(ax+(bx-ax)*a),y=(int)Math.round(ay+(by-ay)*a);
            int xx=(int)Math.round(ax+(bx-ax)*b),yy=(int)Math.round(ay+(by-ay)*b);
            s.rect(Math.min(x,xx)-width/2,Math.min(y,yy)-width/2,Math.abs(xx-x)+width,Math.abs(yy-y)+width,color);
        }
    }
    static void draw2D(Rects s,boolean drum,int w,int h,int cx,int hy,int near,double max,Strike left,Strike right,int c0,int c1,boolean custom0,boolean custom1){
        for(int side=0;side<2;side++){
            var hit=side==0?left:right;int tint=side==0?c0:c1,sign=side==0?-1:1;
            float amount=hit==null?0:contactAmount(hit.age());
            int lane=(int)(cx+sign*max*RideNoteVisual.SCREEN_LANE),unit=Math.max(5,Math.min(15,h/22));
            double sx=cx+sign*w*.19,sy=h-2,gx=lane+sign*unit*.9,gy=h-unit*1.6;
            if(drum){
                int py=Math.min(h-unit,near+unit*2),r=unit*2;
                s.rect(lane-r,py-2,r*2,unit,0xff303641);s.rect(lane-r+2,py-4,r*2-4,unit,RIM);
                s.rect(lane-r+5,py-3,r*2-10,Math.max(3,unit-3),amount>.8f?WHITE:tint);
                double tx=lane,ty=py-unit*1.7+(unit*1.7-3)*amount;boolean custom=side==0?custom0:custom1;
                if(custom){gx+=(tx-gx)*amount;gy+=(ty-gy)*amount;}
                line2(s,sx,sy,gx,gy,unit,SLEEVE);s.rect((int)gx-unit/2,(int)gy-unit/2,unit,unit,GLOVE);
                if(!custom){line2(s,gx,gy,tx,ty,Math.max(2,unit/3),WOOD);s.rect((int)tx-2,(int)ty-2,4,4,WHITE);}
            }else{
                double ix=lane+sign*unit*.3,iy=near-unit*.5,k=hit==null?1:hit.screenScale();
                double hx=cx+(int)(sign*max*RideNoteVisual.SCREEN_LANE*k),hy0=hy+(int)((near-hy)*k);
                double tx=ix+(hx-ix)*amount,ty=iy+(hy0-iy)*amount;
                gx+=(tx-gx)*.23*amount;gy+=(ty-gy)*.23*amount;
                line2(s,sx,sy,gx,gy,unit,SLEEVE);s.rect((int)gx-unit/2,(int)gy-unit/2,unit,unit,GLOVE);
                line2(s,gx,gy,tx,ty,Math.max(3,unit/2),tint);line2(s,gx,gy,tx,ty,2,WHITE);
            }
        }
    }
}
