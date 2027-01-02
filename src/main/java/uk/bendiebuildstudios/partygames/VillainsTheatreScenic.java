package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;

/** Local, solid theatre scenery. All coordinates are relative to a mapped stage, never world writes. */
final class VillainsTheatreScenic {
    static final int MAX_QUADS=12000;
    static final double MIRROR_U=.195,MIRROR_V=.40,MIRROR_Y=.48;
    static final double BACK_U=.30,BACK_V=.33,BACK_Y=.43;
    private static final int COAL=0xff211522,BLACK=0xff130e18,PLUM=0xff3a2037,RED=0xff641b30,
        RED_LIGHT=0xff9c2943,GOLD_DARK=0xff765027,GOLD=0xffc69a52,GOLD_LIGHT=0xffefca78,BULB=0xffffe5aa;
    record V(double x,double y,double z){
        V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
        V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        V mul(double s){return new V(x*s,y*s,z*s);}
        V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        V unit(){double l=Math.sqrt(x*x+y*y+z*z);if(l<1e-8)throw new IllegalArgumentException("Degenerate theatre mesh");return mul(1/l);}
    }
    record Quad(V a,V b,V c,V d,V normal,int color){}
    record Section(double x,double y,double z,double width,double height){
        Section{if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Double.isFinite(width)||!Double.isFinite(height)||width<2||height<2||width>160||height>160)throw new IllegalArgumentException("Invalid theatre section");}
    }
    record Layout(Section floor,Section backdrop,Section upper,boolean customMirror){}
    private static final V X=new V(1,0,0),Y=new V(0,1,0),Z=new V(0,0,1);
    private VillainsTheatreScenic(){}
    static double mirrorY(double bottom,double height){return bottom+height*MIRROR_Y;}
    static boolean oval(double u,double v){double x=(u-.5)*2,y=(v-.5)*2;return x*x+y*y<=1;}
    static double panelU(boolean upper,double u){return .5+(u-.5)*2*(upper?MIRROR_U:BACK_U);}
    /** v is measured upwards from the bottom of the saved zone. */
    static double panelV(boolean upper,double v){return (upper?MIRROR_Y:BACK_Y)+(v-.5)*2*(upper?MIRROR_V:BACK_V);}
    static List<Quad> build(Layout l){
        var m=new Mesh();Section b=l.backdrop,u=l.upper,f=l.floor;
        double base=f.y,top=Math.max(b.y+b.height,u.y+u.height),h=Math.max(2,Math.min(160,top-base));
        double w=Math.min(f.width,b.width);double cx=b.x,z=b.z,trim=Math.max(.045,Math.min(.65,Math.min(w,h)*.022));
        // Behind the proscenium, a shadowed vault and heavy alternating curtain folds.
        double shoulder=base+h*.66,rise=h*.30,archR=w*.46;
        for(int sign:new int[]{-1,1}){
            for(int i=0;i<10;i++){
                double q=(i+.5)/10,px=cx+sign*(w*.31+q*w*.18),d=z-trim*(2.2+((i&1)==0?.45:-.45));
                m.box(new V(px,base+h*.47,d),w*.0095,h*.47,trim*.68,(i&1)==0?RED_LIGHT:RED);
            }
            // Three-dimensional pilasters, stepped bases and capitals.
            double px=cx+sign*archR;
            m.box(new V(px,(base+shoulder)*.5,z),trim*2,(shoulder-base)/2,trim*1.5,PLUM);
            m.box(new V(px,(base+shoulder)*.5,z+trim*1.35),trim*.92,(shoulder-base)/2,trim*.58,GOLD_DARK);
            for(int k=-1;k<=1;k++)m.box(new V(px+k*trim*.5,(base+shoulder)*.5,z+trim*1.92),trim*.11,(shoulder-base)*.47,trim*.12,k==0?GOLD_LIGHT:GOLD);
            for(double py:new double[]{base+trim,shoulder-trim}){
                m.box(new V(px,py,z+trim*.35),trim*2.45,trim*.55,trim*2,GOLD_DARK);
                m.box(new V(px,py+trim*.62,z+trim*.35),trim*2.13,trim*.15,trim*2.08,GOLD_LIGHT);
            }
            // Low curved balconies and flanking stairs (built in depth, leaving the centre acting lane clear).
            balcony(m,cx+sign*w*.34,base,z-trim*.1,w*.115,Math.max(trim*2,Math.min(f.height*.15,w*.068)),h*.16,sign,trim);
        }
        V prev=null;
        int n=40;
        for(int i=0;i<=n;i++){
            double a=Math.PI*i/n;V at=new V(cx+archR*Math.cos(a),shoulder+rise*Math.sin(a),z);
            if(prev!=null){
                m.beam(prev,at,trim*1.65,trim*1.6,Z,PLUM);
                m.beam(prev.add(Z.mul(trim*1.45)),at.add(Z.mul(trim*1.45)),trim*.95,trim*.42,Z,GOLD_DARK);
                m.beam(prev.add(Z.mul(trim*1.88)),at.add(Z.mul(trim*1.88)),trim*.28,trim*.15,Z,GOLD_LIGHT);
            }
            if(i%2==0){m.box(at.add(Z.mul(trim*2.08)),trim*.42,trim*.42,trim*.22,GOLD_DARK);m.box(at.add(Z.mul(trim*2.34)),trim*.28,trim*.28,trim*.19,BULB);}
            prev=at;
        }
        // Gold centre crest and supporting dark red header.
        var crest=new V(cx,shoulder+rise,z+trim*2.1);
        for(int k=-2;k<=2;k++)m.box(crest.add(new V(k*trim*.72,trim*(1.0-Math.abs(k)*.27),0)),trim*.27,trim*.45,trim*.28,k==0?GOLD_LIGHT:GOLD);
        // A sculpted, narrow central back opening; no giant opaque rectangular video walls.
        double bw=b.width*BACK_U,bh=b.height*BACK_V,by=b.y+b.height*BACK_Y;
        // Recessed black scenic portal, behind the optional cue light.
        m.box(new V(b.x,by,b.z-trim*1.4),bw,bh,trim*.28,BLACK);
        frameRectangle(m,new V(b.x,by,b.z-trim*.7),X,Y,Z,bw,bh,trim*.55,false,0);
        // Secondary frame gallery scattered along the upper wings; roll and yaw differ per frame.
        double my=mirrorY(u.y,u.height),mw=u.width*MIRROR_U,mh=u.height*MIRROR_V;
        if(!l.customMirror)ovalMirror(m,new V(u.x,my,u.z-trim*.32),mw,mh,trim*.68);
        for(int sign:new int[]{-1,1})for(int i=0;i<4;i++){
            double px=u.x+sign*u.width*(.265+.065*(i%2)+.055*(i/2));
            double py=u.y+u.height*(.32+.34*(i/2)+.065*(i%2));
            double yaw=Math.toRadians(sign*(9+i*7)),roll=Math.toRadians(sign*(i%2==0?12:-12));
            V U=new V(Math.cos(yaw),0,-Math.sin(yaw)),D=U.cross(Y),A=U.mul(Math.cos(roll)).add(Y.mul(Math.sin(roll))),B=Y.mul(Math.cos(roll)).sub(U.mul(Math.sin(roll)));
            double fw=Math.min(u.width*.051,u.height*.095)*(i==2?1.12:1),fh=u.height*(i==1?.105:.13),t=Math.min(fw,fh)*.15;
            V pos=new V(px,py,u.z+trim*(.25+(i%2)*.6));
            m.beam(pos.add(B.mul(fh)),pos.add(new V(sign*t*.4,fh+t*4,-t*.2)),t*.19,t*.19,D,GOLD_DARK);
            frameRectangle(m,pos,A,B,D,fw,fh,t,true,(i+(sign<0?0:4)));
        }
        return List.copyOf(m.q);
    }
    private static void balcony(Mesh m,double cx,double y,double z,double rw,double rd,double level,int sign,double t){
        // A convex deck made in segments, tall rail posts and two curved handrails.
        double base=y+level;V prev=null;
        int n=14;
        for(int i=0;i<=n;i++){
            double a=Math.PI*i/n;V at=new V(cx+rw*Math.cos(a),base,z+rd*Math.sin(a));
            if(prev!=null){V mid=prev.add(at).mul(.5);m.box(new V(mid.x,base-t*.5,(z+mid.z)*.5),Math.max(t*.2,Math.abs(at.x-prev.x)*.5+t*.04),t*.55,Math.max(t*.4,(mid.z-z)*.5),PLUM);
                m.beam(prev,at,t*.35,t*.38,Y,GOLD_DARK);
                m.beam(prev.add(Y.mul(t*2.5)),at.add(Y.mul(t*2.5)),t*.27,t*.38,Y,GOLD_LIGHT);
            }
            if(i%2==0){m.box(at.add(Y.mul(t*1.2)),t*.22,t*1.2,t*.22,GOLD_DARK);m.box(at.add(Y.mul(t*2.4)),t*.31,t*.18,t*.31,GOLD);}
            prev=at;
        }
        m.box(new V(cx,base-t*.65,z-rd*.12),rw,t*.65,rd*.45,PLUM);
        // Decorative apron panels and carved vertical accents.
        for(int i=-2;i<=2;i++)m.box(new V(cx+i*rw*.33,base-t*1.1,z+rd*.58),rw*.12,t*.6,t*.12,i%2==0?GOLD_DARK:GOLD);
        int steps=8;double stepW=rw*.8/steps,rise=level/steps;
        for(int i=0;i<steps;i++){
            double sx=cx+sign*(rw+stepW*(steps-i-.5));
            m.box(new V(sx,y+rise*(i+1)*.5,z-rd*.25),stepW*.5,rise*(i+1)*.5,rd*.42,PLUM);
            m.box(new V(sx,y+rise*(i+1)+t*.06,z-rd*.25),stepW*.51,t*.06,rd*.43,GOLD_DARK);
        }
    }
    private static void ovalMirror(Mesh m,V center,double w,double h,double t){
        int n=48;V prev=null;
        for(int i=0;i<=n;i++){
            double a=i*Math.PI*2/n;V at=center.add(new V(w*Math.cos(a),h*Math.sin(a),0));
            if(prev!=null){
                m.quad(center,prev,at,center,0xff222a37);
                m.beam(prev,at,t*1.55,t*.62,Z,PLUM);
                m.beam(prev.add(Z.mul(t*.7)),at.add(Z.mul(t*.7)),t*.75,t*.30,Z,GOLD_DARK);
                m.beam(prev.add(Z.mul(t*.99)),at.add(Z.mul(t*.99)),t*.24,t*.14,Z,GOLD_LIGHT);
            }
            if(i<n&&i%4==0)m.box(at.add(Z.mul(t*1.14)),t*.37,t*.37,t*.24,GOLD);
            prev=at;
        }
    }
    private static void frameRectangle(Mesh m,V c,V U,V V,V D,double w,double h,double t,boolean art,int motif){
        if(art){
            m.prism(c,U,V,D,w,h,t*.14,0xff252536);
            // Original, restrained silhouette medallions (not a flat stage-sized screen).
            int[] colors={0xff744a86,0xff933b50,0xff63845f,0xffa36c39,0xff6a647e,0xff804958,0xff547683,0xffb28e4d};
            int color=colors[Math.floorMod(motif,colors.length)];
            V inset=c.add(D.mul(t*.17));m.prism(inset,U,V,D,w*.73,h*.78,t*.06,color);
            V head=inset.add(V.mul(h*.17)).add(D.mul(t*.12));
            m.prism(head,U,V,D,w*.26,h*.23,t*.06,COAL);
            m.prism(inset.sub(V.mul(h*.28)).add(D.mul(t*.12)),U,V,D,w*.43,h*.30,t*.06,COAL);
            // Eight individually designed, intentionally stylised villain emblems.
            switch(Math.floorMod(motif,8)){
                case 0 -> { // horned sorceress
                    for(int sign:new int[]{-1,1}){V crest=head.add(U.mul(sign*w*.22)).add(V.mul(h*.21));
                        m.beam(crest,crest.add(U.mul(sign*w*.15)).add(V.mul(h*.25)),t*.28,t*.13,D,COAL);}
                }
                case 1 -> { // royal crown
                    V crown=head.add(V.mul(h*.26)).add(D.mul(t*.10));m.prism(crown,U,V,D,w*.34,h*.05,t*.10,GOLD);
                    for(int k=-1;k<=1;k++)m.prism(crown.add(U.mul(k*w*.26)).add(V.mul(h*.09)),U,V,D,w*.07,h*(k==0?.16:.09),t*.1,GOLD_LIGHT);
                }
                case 2 -> { // broad witch's hat
                    V brim=head.add(V.mul(h*.24));m.prism(brim,U,V,D,w*.55,h*.055,t*.12,COAL);
                    m.prism(brim.add(V.mul(h*.18)),U,V,D,w*.19,h*.15,t*.12,COAL);
                }
                case 3 -> { // pirate tricorne and curved hook
                    V hat=head.add(V.mul(h*.27));m.prism(hat,U,V,D,w*.39,h*.10,t*.12,COAL);
                    for(int sign:new int[]{-1,1})m.beam(hat.add(U.mul(sign*w*.35)),hat.add(U.mul(sign*w*.50)).sub(V.mul(h*.13)),t*.35,t*.1,D,COAL);
                    V p=inset.add(U.mul(w*.50)).sub(V.mul(h*.32));V q=p.add(V.mul(h*.20));m.beam(p,q,t*.13,t*.1,D,GOLD_LIGHT);m.beam(q,q.sub(U.mul(w*.14)).add(V.mul(h*.08)),t*.13,t*.1,D,GOLD_LIGHT);
                }
                case 4 -> { // split monochrome hair
                    V hair=head.add(V.mul(h*.19));m.prism(hair.sub(U.mul(w*.19)),U,V,D,w*.19,h*.17,t*.1,0xffe7e1dc);m.prism(hair.add(U.mul(w*.19)),U,V,D,w*.19,h*.17,t*.1,COAL);
                }
                case 5 -> { // sea sorceress tentacles
                    for(int sign:new int[]{-1,1})for(int k=0;k<2;k++){V a=inset.add(U.mul(sign*w*(.18+k*.12))).sub(V.mul(h*.4));V b=a.add(U.mul(sign*w*.27)).sub(V.mul(h*.13));V end=b.add(U.mul(sign*w*.10)).add(V.mul(h*.16));m.beam(a,b,t*.20,t*.1,D,COAL);m.beam(b,end,t*.17,t*.1,D,COAL);}
                }
                case 6 -> { // shadowy mask
                    for(int sign:new int[]{-1,1})m.prism(head.add(U.mul(sign*w*.13)).add(D.mul(t*.13)),U,V,D,w*.07,h*.035,t*.03,0xffa2d3d3);
                }
                default -> { // flame plume
                    V a=head.add(V.mul(h*.23));for(int k=-1;k<=1;k++)m.beam(a.add(U.mul(k*w*.16)),a.add(U.mul(k*w*.22)).add(V.mul(h*(k==0?.34:.18))),t*.25,t*.08,D,0xffd5a256);
                }
            }
        }
        V[] p={c.sub(U.mul(w)).sub(V.mul(h)),c.add(U.mul(w)).sub(V.mul(h)),c.add(U.mul(w)).add(V.mul(h)),c.sub(U.mul(w)).add(V.mul(h))};
        for(int i=0;i<4;i++){
            V a=p[i],b=p[(i+1)%4];m.beam(a,b,t,t*.75,D,GOLD_DARK);
            m.beam(a.add(D.mul(t*.74)),b.add(D.mul(t*.74)),t*.34,t*.14,D,GOLD_LIGHT);
            m.prism(a.add(D.mul(t*.89)),U,V,D,t*.82,t*.82,t*.16,GOLD);
        }
    }
    private static final class Mesh{
        final ArrayList<Quad> q=new ArrayList<>();
        void quad(V a,V b,V c,V d,int color){if(q.size()>=MAX_QUADS)throw new IllegalStateException("Theatre mesh budget");V n=b.sub(a).cross(c.sub(a));q.add(new Quad(a,b,c,d,n.unit(),color));}
        void box(V c,double x,double y,double z,int color){prism(c,X,Y,Z,x,y,z,color);}
        void beam(V a,V b,double width,double depth,V normal,int col){V u=b.sub(a).unit(),v=normal.cross(u).unit(),d=u.cross(v).unit();prism(a.add(b).mul(.5),u,v,d,Math.sqrt(Math.pow(b.x-a.x,2)+Math.pow(b.y-a.y,2)+Math.pow(b.z-a.z,2))/2,width,depth,col);}
        void prism(V c,V u,V v,V d,double w,double h,double dep,int col){
            V a=c.sub(u.mul(w)).sub(v.mul(h)),b=c.add(u.mul(w)).sub(v.mul(h)),e=c.add(u.mul(w)).add(v.mul(h)),f=c.sub(u.mul(w)).add(v.mul(h));
            V z=d.mul(dep),A=a.add(z),B=b.add(z),E=e.add(z),F=f.add(z),a0=a.sub(z),b0=b.sub(z),e0=e.sub(z),f0=f.sub(z);
            quad(A,B,E,F,col);quad(b0,a0,f0,e0,shade(col,.65));quad(B,b0,e0,E,shade(col,.80));quad(a0,A,F,f0,shade(col,.80));quad(F,E,e0,f0,shade(col,1.10));quad(a0,b0,B,A,shade(col,.55));
        }
    }
    private static int shade(int c,double f){int r=Math.min(255,(int)((c>>16&255)*f)),g=Math.min(255,(int)((c>>8&255)*f)),b=Math.min(255,(int)((c&255)*f));return 0xff000000|r<<16|g<<8|b;}
}
