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
        double w=Math.min(f.width,b.width),cx=b.x,z=b.z,trim=Math.max(.018,Math.min(.65,Math.min(w,h)*.016));
        double depth=Math.max(.3,Math.min(f.height,Math.abs(f.z-z)));
        // The actual theatre's proscenium is a wide horseshoe below its tall oval mirror.
        double crown=Math.max(base+h*.56,Math.min(base+h*.75,u.y+u.height*.10));
        double shoulder=base+(crown-base)*.58,rise=crown-shoulder,archR=w*.435;
        // Wide wings with heavy dark-red drapery, tall embossed side columns and feet.
        for(int sign:new int[]{-1,1}){
            double px=cx+sign*archR;
            for(int i=0;i<12;i++){
                double q=(i+.5)/12,foldX=cx+sign*(w*.365+q*w*.125);
                m.box(new V(foldX,base+h*.34,z-trim*(2.4+((i&1)==0?.50:-.50))),w*.006,h*.335,trim*.65,i%2==0?RED_LIGHT:RED);
            }
            m.box(new V(px,(base+shoulder)*.5,z),trim*3.2,(shoulder-base)*.5,trim*1.6,PLUM);
            m.box(new V(px,(base+shoulder)*.5,z+trim*1.45),trim*2.20,(shoulder-base)*.5,trim*.50,GOLD_DARK);
            for(int k=-2;k<=2;k++){
                m.box(new V(px+k*trim*.72,(base+shoulder)*.5,z+trim*1.96),trim*.17,(shoulder-base)*.47,trim*.12,k%2==0?GOLD_LIGHT:GOLD);
                for(int j=0;j<5;j++){
                    double yy=base+(shoulder-base)*(.12+j*.19);
                    m.box(new V(px+k*trim*.72,yy,z+trim*2.12),trim*.23,trim*.40,trim*.10,GOLD);
                }
            }
            for(double yy:new double[]{base+trim,shoulder-trim}){
                m.box(new V(px,yy,z+trim*.4),trim*3.6,trim*.75,trim*2.15,GOLD_DARK);
                m.box(new V(px,yy+trim*.8,z+trim*.4),trim*3.25,trim*.16,trim*2.25,GOLD_LIGHT);
            }
            // Real depth balcony: elevated side deck and a diagonal staircase down/inward.
            double level=Math.max(trim*2.6,Math.min(h*.205,w*.145));
            stairGallery(m,cx,base,z,w,depth,level,sign,trim);
        }
        // Continuous outer marquee rim, gold inner embossing and scalloped red valance.
        V previous=null;int n=72;
        for(int i=0;i<=n;i++){
            double a=Math.PI*i/n;
            V at=new V(cx+archR*Math.cos(a),shoulder+rise*Math.sin(a),z+trim*.15);
            if(previous!=null){
                m.beam(previous,at,trim*2.5,trim*1.65,Z,COAL);
                m.beam(previous.add(Z.mul(trim*1.5)),at.add(Z.mul(trim*1.5)),trim*1.85,trim*.45,Z,GOLD_DARK);
                m.beam(previous.add(Z.mul(trim*1.97)),at.add(Z.mul(trim*1.97)),trim*.34,trim*.15,Z,GOLD_LIGHT);
                double aa=Math.PI*(i-.5)/n,scallop=.5+.5*Math.cos(aa*14);
                V cloth=at.add(new V(-Math.cos(a)*trim*2.5,-Math.sin(a)*trim*2.5,trim*.26));
                V priorCloth=previous.add(new V(-Math.cos(a-Math.PI/n)*trim*2.5,-Math.sin(a-Math.PI/n)*trim*2.5,trim*.26));
                m.beam(priorCloth,cloth,trim*(.85+scallop*1.15),trim*.5,Z,i%4<2?RED:RED_LIGHT);
            }
            m.box(at.add(Z.mul(trim*2.18)),trim*.31,trim*.31,trim*.16,GOLD_DARK);
            m.box(at.add(Z.mul(trim*2.39)),trim*.22,trim*.22,trim*.14,BULB);
            previous=at;
        }
        // Lower centre scenic opening: preserve its mapped image plane and visible actor lane.
        double bw=b.width*BACK_U,bh=b.height*BACK_V,by=b.y+b.height*BACK_Y;
        m.box(new V(b.x,by,b.z-trim*1.6),bw,bh,trim*.28,BLACK);
        frameRectangle(m,new V(b.x,by,b.z-trim*.7),X,Y,Z,bw,bh,trim*.55,false,0);
        // Tall ornate oval at the explicitly mapped upper anchor; custom item remains authoritative.
        double my=mirrorY(u.y,u.height),mw=u.width*MIRROR_U,mh=u.height*MIRROR_V;
        if(!l.customMirror)ovalMirror(m,new V(u.x,my,u.z-trim*.32),mw,mh,trim*.68);
        // Two substantial angled upper portraits plus five distinct tilted wing portraits per side.
        // Explicit offsets rather than identical repeated rows; small depth offsets read as overlapping frames.
        double[][] left={{.255,.80,.070,.12,-14},{.371,.73,.083,.15,8},{.445,.55,.066,.12,-11},{.34,.49,.063,.108,12},{.448,.34,.053,.11,9},{.34,.24,.057,.092,-16}};
        double[][] right={{.258,.79,.079,.13,11},{.373,.72,.070,.13,-12},{.454,.58,.065,.12,13},{.333,.49,.077,.13,-7},{.448,.35,.054,.11,-10},{.342,.24,.059,.095,16}};
        for(int sign:new int[]{-1,1}){
            double[][] layouts=sign<0?left:right;
            for(int i=0;i<layouts.length;i++){
                double[] p=layouts[i];double fw=w*p[2],fh=h*p[3];
                double x=cx+sign*w*p[0],y=base+h*p[1];
                // Portraits on a narrow mapped zone must never cover the central oval.
                if(Math.abs(x-u.x)<mw+fw+trim && Math.abs(y-my)<mh+fh+trim)
                    x=u.x+sign*(mw+fw+trim*1.8);
                double yaw=Math.toRadians(sign*(i%2==0?8:14)),roll=Math.toRadians(p[4]);
                V U=new V(Math.cos(yaw),0,-Math.sin(yaw)),D=U.cross(Y),A=U.mul(Math.cos(roll)).add(Y.mul(Math.sin(roll))),B=Y.mul(Math.cos(roll)).sub(U.mul(Math.sin(roll)));
                double t=Math.max(.008,Math.min(fw,fh)*.105);
                V pos=new V(x,y,z+trim*(.5+(i%3)*.71));
                m.beam(pos.add(B.mul(fh)),pos.add(B.mul(fh+t*2.5)).sub(Z.mul(t*.12)),t*.15,t*.15,D,GOLD_DARK);
                ornatePortrait(m,pos,A,B,D,fw,fh,t,i+(sign<0?0:4));
            }
            // Small leaning portraits at each inner stair foot (not in the central acting corridor).
            for(int i=0;i<2;i++){
                double fw=w*(i==0?.035:.026),fh=Math.min(h*.062,w*.065),roll=Math.toRadians(sign*(i==0?9:-12));
                V U=new V(Math.cos(roll),Math.sin(roll),0);
                V B=new V(-Math.sin(roll)*.98,Math.cos(roll)*.98,-.19);
                V D=U.cross(B).unit();
                V c=new V(cx+sign*w*(.235+i*.072),base+fh*.96,z+depth*(.50+i*.10));
                ornatePortrait(m,c,U,B,D,fw,fh,Math.max(.008,fw*.11),i+(sign<0?2:6));
            }
        }
        return List.copyOf(m.q);
    }
    /** Native fireplace set visible only for the authored Cruella cue. The outer house stays unchanged. */
    static List<Quad> buildCruella(Layout l){
        var m=new Mesh();Section b=l.backdrop,f=l.floor;
        double w=Math.min(b.width,f.width),h=b.height,base=f.y,cx=b.x,z=b.z;
        double t=Math.max(.015,Math.min(.6,Math.min(w,h)*.016));
        double level=Math.max(t*3,Math.min(h*.32,w*.22)),pWidth=w*.103;
        double front=z+t*1.2,deep=Math.max(t*.5,Math.min(f.height*.05,t*1.8));
        // The set is placed directly against the backdrop, not in the actors' central lane.
        for(int sign:new int[]{-1,1}){
            double center=cx+sign*w*.21;
            for(int i=0;i<7;i++){
                double x=center+(i-3)*w*.017;
                m.box(new V(x,base+h*.30,front-t*.25),w*.0085,h*.30,t*.24,i%2==0?0xffe2dcd3:0xff211920);
            }
            m.box(new V(center,base+h*.59,front),w*.066,t*.36,t*.4,GOLD_DARK);
            double curtainX=cx+sign*w*.285;
            for(int i=0;i<9;i++){
                double x=curtainX+sign*(i-4)*w*.005;
                m.box(new V(x,base+h*.30,front+t*(.38+(i%2)*.25)),w*.0031,h*.30,t*.55,i%2==0?RED:RED_LIGHT);
            }
            m.box(new V(curtainX,base+h*.31,front+t*.93),w*.027,t*.32,t*.24,GOLD_LIGHT);
        }
        // Recessed black hearth under a three-tier carved gold mantel.
        m.box(new V(cx,base+level*.40,front),pWidth*.82,level*.40,deep*.55,BLACK);
        for(int side:new int[]{-1,1}){
            double xx=cx+side*pWidth;
            m.box(new V(xx,base+level*.45,front+t*.25),t*1.50,level*.45,deep,GOLD_DARK);
            for(int k=-1;k<=1;k++)m.box(new V(xx+k*t*.68,base+level*.45,front+deep+t*.34),t*.18,level*.40,t*.12,k==0?GOLD_LIGHT:GOLD);
            m.box(new V(xx,base+level*.10,front+deep*.4),t*1.85,t*.35,deep*.9,GOLD);
        }
        m.box(new V(cx,base+level*.90,front),pWidth+t*2,t*.6,deep*1.22,GOLD_DARK);
        m.box(new V(cx,base+level*.90+t*.65,front),pWidth+t*2.4,t*.18,deep*1.28,GOLD_LIGHT);
        for(int i=-3;i<=3;i++)m.box(new V(cx+i*pWidth*.30,base+level*.82,front+deep*.99),t*.26,t*.42,t*.15,GOLD);
        m.box(new V(cx,base+t*.16,front),pWidth+t*1.5,t*.16,deep*1.18,GOLD_DARK);
        for(int i=-2;i<=2;i++){
            m.box(new V(cx+i*pWidth*.24,base+t*.53,front+deep*.53),pWidth*.18,t*.21,t*.31,0xff7f4027);
            if(i%2==0)m.box(new V(cx+i*pWidth*.24,base+t*.95,front+deep*.65),t*.28,t*.49,t*.20,0xffe9a13e);
        }
        // Portrait above the fireplace, framed as an actual object, not a stage-wide rectangle.
        double fw=w*.048,fh=h*.11;
        ornatePortrait(m,new V(cx,base+level+fh*1.28,front),X,Y,Z,fw,fh,t*.55,4);
        return List.copyOf(m.q);
    }
    private static final int IRON=0xff17121e;
    private static void stairGallery(Mesh m,double cx,double y,double z,double w,double depth,double level,int side,double t){
        double deckX=cx+side*w*.422,deckZ=z+depth*.13,deckW=w*.077,deckD=Math.max(t*2,depth*.105);
        double top=y+level,rail=Math.max(t*2,Math.min(level*.47,w*.04));
        m.box(new V(deckX,y+level*.50,deckZ),deckW,level*.50,deckD,PLUM);
        m.box(new V(deckX,top+t*.06,deckZ),deckW+t*.15,t*.06,deckD+t*.12,GOLD_DARK);
        m.box(new V(deckX,top-level*.12,deckZ+deckD),deckW,level*.09,t*.34,GOLD);
        for(int i=-2;i<=2;i++)m.box(new V(deckX+i*deckW*.33,top-level*.35,deckZ+deckD+t*.1),deckW*.10,level*.16,t*.15,GOLD_DARK);
        V outer=new V(deckX+side*deckW,top,deckZ+deckD),inner=new V(deckX-side*deckW,top,deckZ+deckD);
        wroughtRail(m,outer,inner,rail,t,6);
        // Stairs connect the inward balcony edge to the lower stage. Each tread is a full box.
        double startX=deckX-side*deckW, endX=cx+side*w*.180;
        double startZ=deckZ+deckD*.20,endZ=z+depth*.48;
        final int steps=12;
        double stepWidth=Math.abs(endX-startX)/steps,stepDepth=Math.abs(endZ-startZ)/steps;
        double stairD=Math.max(deckD*.55,t*1.5);
        for(int i=0;i<steps;i++){
            double q=(i+.5)/steps,xx=startX+(endX-startX)*q,zz=startZ+(endZ-startZ)*q;
            double stepTop=level*(1-i/(double)steps);
            m.box(new V(xx,y+stepTop*.5,zz),stepWidth*.51,stepTop*.5,stairD,PLUM);
            m.box(new V(xx,y+stepTop+t*.06,zz),stepWidth*.51,t*.06,stairD+t*.06,GOLD_DARK);
            m.box(new V(xx,y+stepTop-t*.17,zz+stairD),stepWidth*.51,t*.12,t*.12,GOLD);
        }
        for(int edge:new int[]{-1,1})
            wroughtRail(m,new V(startX,top,startZ+edge*stairD),new V(endX,y+level/steps,endZ+edge*stairD),rail,t,5);
    }
    private static void wroughtRail(Mesh m,V a,V b,double height,double t,int posts){
        double thin=Math.max(.005,t*.20),depth=Math.max(.005,t*.15);
        m.beam(a.add(Y.mul(height)),b.add(Y.mul(height)),thin*1.7,depth,Y,IRON);
        m.beam(a.add(Y.mul(height*.12)),b.add(Y.mul(height*.12)),thin,depth,Y,IRON);
        V tangent=new V(b.x-a.x,0,b.z-a.z).unit(),normal=tangent.cross(Y).unit();
        double span=Math.hypot(b.x-a.x,b.z-a.z)/posts;
        for(int i=0;i<=posts;i++){
            V p=a.add(b.sub(a).mul(i/(double)posts));
            m.beam(p,p.add(Y.mul(height)),thin*1.25,depth,normal,IRON);
            m.box(p.add(Y.mul(height+thin*.5)),thin*1.7,thin,thin*1.7,GOLD_DARK);
            if(i<posts){
                V c=a.add(b.sub(a).mul((i+.5)/posts)).add(Y.mul(height*.53));
                double r=Math.min(span*.35,height*.23);V last=null;
                for(int k=0;k<=6;k++){
                    double angle=k*Math.PI*2.0/6;
                    V v=c.add(tangent.mul(Math.cos(angle)*r)).add(Y.mul(Math.sin(angle)*height*.25));
                    if(last!=null)m.beam(last,v,thin*.65,depth*.7,normal,IRON);last=v;
                }
            }
        }
    }
    private static void ornatePortrait(Mesh m,V c,V U,V V,V D,double w,double h,double t,int motif){
        frameRectangle(m,c,U,V,D,w,h,t,true,motif);
        // Second black/gold raised moulding and four corner rosettes, not a flat pixel outline.
        V center=c.add(D.mul(t*.90));
        V[] points={center.sub(U.mul(w)).sub(V.mul(h)),center.add(U.mul(w)).sub(V.mul(h)),center.add(U.mul(w)).add(V.mul(h)),center.sub(U.mul(w)).add(V.mul(h))};
        for(int i=0;i<4;i++){
            V a=points[i],b=points[(i+1)%4];m.beam(a,b,t*.14,t*.10,D,IRON);
            for(int k=1;k<3;k++){
                V p=a.add(b.sub(a).mul(k/3d));m.prism(p,U,V,D,t*.23,t*.25,t*.15,GOLD);
            }
            m.prism(a,U,V,D,t*.55,t*.55,t*.23,GOLD_DARK);
            m.prism(a.add(D.mul(t*.23)),U,V,D,t*.32,t*.32,t*.13,GOLD_LIGHT);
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
