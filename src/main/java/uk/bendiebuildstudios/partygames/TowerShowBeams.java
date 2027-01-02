package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Active-show, visual-only atmospheric lights. All positions are local to the
 * saved stage center; fixture positions are resolved once from mapped geometry.
 * Does not alter projection pixels, drone coordinates, pyrotechnics or timing. */
final class TowerShowBeams {
    record Vec(double x,double y,double z){
        Vec add(Vec b){return new Vec(x+b.x,y+b.y,z+b.z);}
        Vec sub(Vec b){return new Vec(x-b.x,y-b.y,z-b.z);}
        Vec mul(double m){return new Vec(x*m,y*m,z*m);}
        double dot(Vec b){return x*b.x+y*b.y+z*b.z;}
        Vec cross(Vec b){return new Vec(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        double len(){return Math.sqrt(dot(this));}
        Vec unit(){double n=len();return n<1e-7?new Vec(0,1,0):mul(1/n);}
    }
    record Plan(List<Vec> roof,List<Vec> corners,Vec normal,Vec right,Vec viewer,double height,double width,double roofY){
        Plan{roof=List.copyOf(roof);corners=List.copyOf(corners);}
    }
    record Ray(Vec start,Vec end,double root,double tip,int rgb,double gain,boolean laser){}
    @FunctionalInterface interface QuadSink{
        void quad(Vec a,Vec b,Vec c,Vec d,Vec normal,int aColor,int bColor,int cColor,int dColor);
    }
    static final int MAX_RAYS=13,MAX_QUADS=400;
    private TowerShowBeams(){}
    private static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
    static Plan plan(List<Vec> surfaces,Vec normal,Vec viewer,double width,double height,double ground,double plane){
        Vec n=new Vec(normal.x,0,normal.z);if(n.len()<.001)n=new Vec(0,0,1);n=n.unit();
        Vec r=new Vec(n.z,0,-n.x);width=clamp(width,2,256);height=clamp(height,2,256);
        double minY=Double.POSITIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
        for(Vec v:surfaces)if(Double.isFinite(v.x+v.y+v.z)){minY=Math.min(minY,v.y);maxY=Math.max(maxY,v.y);}
        if(!Double.isFinite(minY)||!Double.isFinite(maxY)||maxY-minY<height*.25){
            minY=ground;maxY=ground+height;
        }
        double roofMin=Double.POSITIVE_INFINITY,roofMax=Double.NEGATIVE_INFINITY;
        for(Vec v:surfaces)if(v.y>=maxY-Math.max(1.5,height*.04)){double u=v.dot(r);roofMin=Math.min(roofMin,u);roofMax=Math.max(roofMax,u);}
        if(!Double.isFinite(roofMin)||!Double.isFinite(roofMax)){roofMin=-width*.25;roofMax=width*.25;}
        List<Vec> roof=new ArrayList<>(),corners=new ArrayList<>();
        for(int i=0;i<3;i++){
            double u=roofMin+(roofMax-roofMin)*(i+.5)/3;Vec best=null;double score=Double.POSITIVE_INFINITY;
            for(Vec v:surfaces){if(v.y<maxY-Math.max(1.5,height*.04))continue;double s=Math.abs(v.dot(r)-u)+Math.abs(maxY-v.y)*1.7;
                if(s<score){score=s;best=v;}}
            Vec base=best==null?r.mul(u).add(n.mul(plane)).add(new Vec(0,maxY,0)):best;
            // Three independently placed rig points even if the mapped roof
            // has a very narrow pinnacle; exact height follows the roof.
            roof.add(base.add(r.mul((i-1)*.45)).add(n.mul(.85)).add(new Vec(0,Math.max(.55,maxY-base.y+.55),0)));
        }
        for(int sign:new int[]{-1,1}){
            Vec best=null;double extreme=Double.NEGATIVE_INFINITY;
            for(Vec v:surfaces){if(v.y>minY+Math.max(4,height*.23))continue;double u=sign*v.dot(r);
                if(u>extreme){extreme=u;best=v;}}
            Vec base=best==null?r.mul(sign*width*.43).add(n.mul(plane)).add(new Vec(0,minY,0)):best;
            double u=base.dot(r)+sign*Math.max(2.3,Math.min(5,width*.045));
            double d=base.dot(n)+Math.max(3.5,Math.min(8,width*.055));
            corners.add(r.mul(u).add(n.mul(d)).add(new Vec(0,minY+Math.max(.55,Math.min(2.5,height*.025)),0)));
        }
        return new Plan(roof,corners,n,r,viewer,height,width,maxY);
    }
    /** Normalize source hue without turning a dim colored beam into a white
     * washed-out line. Neutral footage remains neutral/cool white. */
    static int saturated(int rgb){
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
        if(max==0)return 0;
        if(max-min<12)return 0xf0f5ff;
        double spread=max-min;int rr=(int)clamp(22+(r-min)/spread*233,0,255),gg=(int)clamp(22+(g-min)/spread*233,0,255),bb=(int)clamp(22+(b-min)/spread*233,0,255);
        return rr<<16|gg<<8|bb;
    }
    private static int whiten(int rgb,double amount){
        int r=(int)((rgb>>16&255)*(1-amount)+255*amount),g=(int)((rgb>>8&255)*(1-amount)+255*amount),b=(int)((rgb&255)*(1-amount)+255*amount);
        return r<<16|g<<8|b;
    }
    static List<Ray> rays(Plan p,int source,int power,int confidence,long ms){
        if(p==null||power<42||confidence<30)return List.of();
        double level=clamp((power-42)/175d,0,1),trust=Math.sqrt(clamp(confidence/255d,0,1));
        double strength=(.26+.74*level)*trust;
        int rgb=saturated(source);
        if(rgb==0)return List.of();
        double seconds=Math.max(0,ms)*.001,rise=clamp(p.height*.65,26,92),fan=clamp(p.width*.32,11,36);
        double reach=clamp(p.height*.72,30,105);
        List<Ray> rays=new ArrayList<>(MAX_RAYS);
        // Six ground fan lamps from actual low outside corners. All widen
        // upward toward the audience-side sky without passing into the tower.
        for(int bank=0;bank<2;bank++){
            int sign=bank==0?-1:1;Vec start=p.corners.get(bank);
            for(int i=0;i<3;i++){
                double sweep=Math.sin(seconds*.71+bank*1.9+i*.64),wave=Math.sin(seconds*.47+bank*.8+i);
                Vec root=start.add(p.right.mul(sign*i*.6));
                double dx=sign*(fan*(.26+i*.38)+sweep*fan*.26);
                double endY=p.roofY+rise*(.55+i*.22+.14*wave);
                Vec end=root.add(p.right.mul(dx)).add(p.normal.mul(reach*(.72+i*.11+.09*sweep))).add(new Vec(0,endY-root.y,0));
                double gain=strength*(.76+.24*(.5+.5*Math.sin(seconds*.91+i*1.3+bank)));
                rays.add(new Ray(root,end,.13,clamp(p.height*.045,2.2,6.5)*(.82+.30*level),rgb,gain,false));
            }
        }
        // Three steep roof atmospheric cones, plus four sharper saturated
        // laser lines. Shared color comes only from the current source frame.
        for(int i=0;i<3;i++){
            Vec start=p.roof.get(i);
            double sweep=Math.sin(seconds*.63+i*1.45),dx=(i-1)*fan*.74+sweep*fan*.37;
            Vec end=start.add(p.right.mul(dx)).add(p.normal.mul(reach*(.50+.10*Math.cos(seconds*.48+i)))).add(new Vec(0,rise*(.88+.13*Math.sin(seconds*.56+i)),0));
            rays.add(new Ray(start,end,.11,clamp(p.height*.031,1.6,4.5)*(.85+.30*level),rgb,strength*.92,false));
        }
        for(int i=0;i<4;i++){
            Vec start=p.roof.get(i%3);double q=(i-1.5),sweep=Math.sin(seconds*.39+i*1.18);
            Vec end=start.add(p.right.mul(q*fan*.70+sweep*fan*.25)).add(p.normal.mul(reach*(.72+.10*Math.sin(seconds*.55+i)))).add(new Vec(0,rise*(1.16+.13*Math.cos(seconds*.52+i)),0));
            rays.add(new Ray(start,end,.045,.105,rgb,strength*(.66+.34*level),true));
        }
        return List.copyOf(rays);
    }
    private static int color(int rgb,double alpha){return ((int)clamp(alpha,0,255)<<24)|rgb;}
    /** Crossed, double-sided tapered ribbons. At high gain the soft cone is
     * bright through the middle, while the far tip dissolves to atmosphere.
     * Narrow laser rays are independent of broad cone width. */
    static void mesh(Plan plan,List<Ray> rays,QuadSink out){
        for(Ray ray:rays){
            Vec direction=ray.end.sub(ray.start).unit(),toViewer=plan.viewer.sub(ray.start);
            Vec a=direction.cross(toViewer);
            if(a.len()<1e-6)a=direction.cross(plan.right);
            if(a.len()<1e-6)a=direction.cross(new Vec(0,1,0));
            a=a.unit();Vec b=direction.cross(a).unit();
            for(Vec axis:List.of(a,b)){
                if(ray.laser){ribbon(ray,axis,1.0,whiten(ray.rgb,.09),218,new double[]{0,.72,1},new double[]{.82,1,.18},out);continue;}
                ribbon(ray,axis,1.0,ray.rgb,92,new double[]{0,.22,.72,1},new double[]{.62,1,.82,0},out);
                ribbon(ray,axis,.48,whiten(ray.rgb,.18),148,new double[]{0,.22,.72,1},new double[]{.80,1,.78,0},out);
                ribbon(ray,axis,.14,whiten(ray.rgb,.57),230,new double[]{0,.22,.72,1},new double[]{1,1,.72,0},out);
            }
        }
    }
    private static void ribbon(Ray ray,Vec axis,double width,int rgb,double brightness,double[] split,double[] fades,QuadSink out){
        Vec step=ray.end.sub(ray.start);
        for(int i=1;i<split.length;i++){
            double f=split[i-1],g=split[i];
            Vec a=ray.start.add(step.mul(f)),b=ray.start.add(step.mul(g));
            double wa=(ray.root+(ray.tip-ray.root)*f)*width,wb=(ray.root+(ray.tip-ray.root)*g)*width;
            Vec p0=a.sub(axis.mul(wa)),p1=a.add(axis.mul(wa)),p2=b.add(axis.mul(wb)),p3=b.sub(axis.mul(wb));
            Vec normal=p1.sub(p0).cross(p3.sub(p0)).unit();
            int c0=color(rgb,brightness*ray.gain*fades[i-1]),c1=color(rgb,brightness*ray.gain*fades[i]);
            if((c0>>>24)==0&&(c1>>>24)==0)continue;
            out.quad(p0,p1,p2,p3,normal,c0,c0,c1,c1);
            out.quad(p1,p0,p3,p2,normal.mul(-1),c0,c0,c1,c1);
        }
    }
}
