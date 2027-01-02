package uk.bendiebuildstudios.partygames;

/** Original, client-only hit presentation. It consumes successful-hit snapshots; never judges or moves notes. */
final class RideHitPresentation {
    interface Boxes {void box(float x,float y,float z,float w,float h,float d,int color);}
    interface Rects {void rect(int x,int y,int w,int h,int color);}
    record Strike(RideAimPunch.Point contact,double screenScale,long age){}
    enum Style {CLASSIC,SABER_STRIKE,SABER_STRIKE_EXTREME,PUNCH_GLOVES,BEAT_SABER,DRUM_PAD,DRUM_HANDS}
    private RideHitPresentation(){}
    private static final int SLEEVE=0xff283746,GLOVE=0xffbabcc9,GRIP=0xff30313b,RIM=0xffbfcbd5,WHITE=0xfff3fbff,HAND=0xffcbb4a5,WOOD=0xffd2a56d;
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
    /** Basic Saber Strike is impact only, with no hand, model, or idle blade. */
    private static void saberTrail(Boxes s,int side,Strike hit,int tint){
        if(hit==null||hit.contact()==null)return;float a=contactAmount(hit.age());if(a<=0)return;
        var tip=saberTip(side,hit);int sign=side==0?1:-1;
        var root=mix(pt(sign*.86,-.48,.94),tip,.36*(1-a));
        line(s,root,tip,.10f*a+.025f,tint);line(s,root,tip,.035f,WHITE);
        if(a>.8f)cube(s,tip,.15f,WHITE);
    }
    private static int blend(int a,int b,float f){return 0xff000000|((int)(((a>>>16)&255)*(1-f)+((b>>>16)&255)*f)<<16)|((int)(((a>>>8)&255)*(1-f)+((b>>>8)&255)*f)<<8)|(int)((a&255)*(1-f)+(b&255)*f);}
    static RideAimPunch.Point punchTip(int side,Strike hit){
        int sign=side==0?1:-1;var idle=pt(sign*.72,-.63,.95);
        return hit==null||hit.contact()==null?idle:mix(idle,hit.contact(),contactAmount(hit.age()));
    }
    private static void punch(Boxes s,int side,Strike hit,int tint){
        int sign=side==0?1:-1;var shoulder=pt(sign*.64,-.88,.34);
        var fist=punchTip(side,hit);var wrist=mix(shoulder,fist,.91);
        line(s,shoulder,wrist,.18f,SLEEVE);cube(s,wrist,.22f,GRIP);cube(s,fist,.30f,tint);
        s.box((float)fist.x()-.13f,(float)fist.y()+.09f,(float)fist.z()-.14f,.26f,.08f,.27f,blend(tint,WHITE,.32f));
        s.box((float)fist.x()+sign*.105f-.055f,(float)fist.y()-.09f,(float)fist.z()-.10f,.11f,.17f,.20f,tint);
    }
    static RideAimPunch.Point chopTip(int side,Strike hit){
        int sign=side==0?1:-1;var idle=pt(sign*1.04,-.39,.99);
        if(hit==null||hit.contact()==null)return idle;
        float a=contactAmount(hit.age());var p=mix(idle,hit.contact(),a);
        double arc=Math.sin(Math.PI*(1-a))*.39;
        return pt(p.x()+sign*arc*.82,p.y()+arc,p.z());
    }
    private static void chop(Boxes s,int side,Strike hit,int tint){
        int sign=side==0?1:-1;var shoulder=pt(sign*.64,-.88,.34);var tip=chopTip(side,hit);
        var elbow=mix(shoulder,tip,.54);var wrist=mix(elbow,tip,.86);
        line(s,shoulder,elbow,.17f,SLEEVE);line(s,elbow,wrist,.145f,HAND);
        // Four fingertips on a thin palm, distinctly different from a closed glove.
        s.box((float)tip.x()-.12f,(float)tip.y()-.09f,(float)tip.z()-.095f,.24f,.18f,.19f,HAND);
        for(int i=0;i<4;i++)s.box((float)tip.x()-.105f+i*.058f,(float)tip.y()-.015f,(float)tip.z()+.055f,.050f,.085f,.15f,i%2==0?HAND:blend(HAND,WHITE,.14f));
        if(hit!=null&&contactAmount(hit.age())>.8f){var end=hit.contact();line(s,pt(end.x()+sign*.30,end.y()+.25,end.z()),end,.045f,tint);}
    }
    static RideAimPunch.Point drumTip(int side,Strike hit){
        int sign=side==0?1:-1;float a=hit==null?0:contactAmount(hit.age());
        return pt(sign*1.01,-.34-.365*a,1.96);
    }
    private static void drum(Boxes s,int side,Strike hit,int tint,boolean custom,boolean hands){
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
        var grip=hands||custom?mix(idleGrip,tip,a):idleGrip;
        line(s,shoulder,grip,.16f,SLEEVE);
        if(hands)s.box((float)grip.x()-.11f,(float)grip.y()-.08f,(float)grip.z()-.115f,.22f,.16f,.23f,HAND);
        else {cube(s,grip,.19f,GLOVE);if(!custom){line(s,grip,tip,.065f,WOOD);cube(s,tip,.105f,a>.8f?WHITE:0xffe6c295);}}
    }
    static void draw3D(Boxes s,Style style,Strike left,Strike right,int c0,int c1,boolean custom0,boolean custom1){
        for(int side=0;side<2;side++){Strike hit=side==0?left:right;int tint=side==0?c0:c1;
            switch(style){
                case SABER_STRIKE->saberTrail(s,side,hit,tint);
                case SABER_STRIKE_EXTREME->saber(s,side,hit,tint);
                case PUNCH_GLOVES->punch(s,side,hit,tint);
                case BEAT_SABER->chop(s,side,hit,tint);
                case DRUM_PAD->drum(s,side,hit,tint,side==0?custom0:custom1,false);
                case DRUM_HANDS->drum(s,side,hit,tint,false,true);
                default->{}
            }
        }
    }
    static void draw3D(Boxes s,boolean drum,Strike left,Strike right,int c0,int c1,boolean custom0,boolean custom1){
        draw3D(s,drum?Style.DRUM_PAD:Style.SABER_STRIKE_EXTREME,left,right,c0,c1,custom0,custom1);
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
    static void draw2D(Rects s,Style style,int w,int h,int cx,int hy,int near,double max,Strike left,Strike right,int c0,int c1,boolean custom0,boolean custom1){
        for(int side=0;side<2;side++){
            var hit=side==0?left:right;int tint=side==0?c0:c1,sign=side==0?-1:1;
            float amount=hit==null?0:contactAmount(hit.age());
            int lane=(int)(cx+sign*max*RideNoteVisual.SCREEN_LANE),unit=Math.max(5,Math.min(15,h/22));
            double sx=cx+sign*w*.19,sy=h-2,gx=lane+sign*unit*.9,gy=h-unit*1.6;
            if(style==Style.DRUM_PAD||style==Style.DRUM_HANDS){
                int py=Math.min(h-unit,near+unit*2),r=unit*2;
                s.rect(lane-r,py-2,r*2,unit,0xff303641);s.rect(lane-r+2,py-4,r*2-4,unit,RIM);
                s.rect(lane-r+5,py-3,r*2-10,Math.max(3,unit-3),amount>.8f?WHITE:tint);
                boolean hands=style==Style.DRUM_HANDS,custom=side==0?custom0:custom1;
                double tx=lane,ty=py-unit*1.7+(unit*1.7-3)*amount;
                if(hands||custom){gx+=(tx-gx)*amount;gy+=(ty-gy)*amount;}
                line2(s,sx,sy,gx,gy,unit,SLEEVE);
                if(hands)s.rect((int)gx-unit/2,(int)gy-unit/3,unit,Math.max(3,unit*2/3),HAND);
                else {s.rect((int)gx-unit/2,(int)gy-unit/2,unit,unit,GLOVE);if(!custom){line2(s,gx,gy,tx,ty,Math.max(2,unit/3),WOOD);s.rect((int)tx-2,(int)ty-2,4,4,WHITE);}}
                continue;
            }
            double k=hit==null?1:hit.screenScale(),hx=cx+(int)(sign*max*RideNoteVisual.SCREEN_LANE*k),hy0=hy+(int)((near-hy)*k);
            double ix=lane+sign*unit*.3,iy=near-unit*.5,tx=ix+(hx-ix)*amount,ty=iy+(hy0-iy)*amount;
            switch(style){
                case SABER_STRIKE->{if(amount>0){line2(s,lane+sign*unit*.7,near+unit*1.2,tx,ty,Math.max(3,unit/2),tint);line2(s,lane+sign*unit*.7,near+unit*1.2,tx,ty,2,WHITE);}}
                case SABER_STRIKE_EXTREME->{gx+=(tx-gx)*.23*amount;gy+=(ty-gy)*.23*amount;line2(s,sx,sy,gx,gy,unit,SLEEVE);s.rect((int)gx-unit/2,(int)gy-unit/2,unit,unit,GLOVE);line2(s,gx,gy,tx,ty,Math.max(3,unit/2),tint);line2(s,gx,gy,tx,ty,2,WHITE);}
                case PUNCH_GLOVES->{gx+=(hx-gx)*amount;gy+=(hy0-gy)*amount;line2(s,sx,sy,gx,gy,unit,SLEEVE);int f=Math.max(6,unit*3/2);s.rect((int)gx-f/2,(int)gy-f/2,f,f,tint);s.rect((int)gx-f/2,(int)gy-f/2,f,Math.max(2,f/4),blend(tint,WHITE,.32f));s.rect((int)gx-f/2,(int)gy+f/2-2,f,3,GRIP);}
                case BEAT_SABER->{double arc=Math.sin(Math.PI*(1-amount))*unit;gx+=(hx-gx)*amount+sign*arc;gy+=(hy0-gy)*amount-arc;line2(s,sx,sy,gx,gy,unit,SLEEVE);int palm=Math.max(5,unit);s.rect((int)gx-palm/2,(int)gy-palm/3,palm,Math.max(3,palm*2/3),HAND);for(int i=0;i<4;i++)s.rect((int)gx-palm/2+i*palm/4,(int)gy-palm/2,Math.max(1,palm/4-1),Math.max(2,palm/3),HAND);if(amount>.8f)line2(s,hx+sign*palm,hy0-palm,hx,hy0,2,tint);}
                default->{}
            }
        }
    }
    static void draw2D(Rects s,boolean drum,int w,int h,int cx,int hy,int near,double max,Strike left,Strike right,int c0,int c1,boolean custom0,boolean custom1){
        draw2D(s,drum?Style.DRUM_PAD:Style.SABER_STRIKE_EXTREME,w,h,cx,hy,near,max,left,right,c0,c1,custom0,custom1);
    }
}
