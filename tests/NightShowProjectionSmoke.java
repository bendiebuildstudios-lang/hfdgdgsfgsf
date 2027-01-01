package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.file.*;
import java.util.*;

final class NightShowProjectionSmoke {
    static int checks;
    static void check(boolean pass,String label){if(!pass)throw new AssertionError(label);checks++;}
    public static void main(String[] args)throws Exception{
        for(int w:new int[]{1,2,24,48,63,64,65,128,160})for(int h:new int[]{1,2,32,64,65,129,160}){
            int stride=NightShowProjectionLayout.stride(w,h,4096),cols=(w+stride-1)/stride,rows=(h+stride-1)/stride;
            check(cols*rows<=4096,"sample cap");
            for(double scale:new double[]{.2,.65,1,1.8,2.5})for(double[] shift:new double[][]{{0,0},{1.5,-2},{-7,6},{64,64}}){
                double area=0;
                for(int u=0;u<w;u+=stride)for(int v=0;v<h;v+=stride){
                    var t=NightShowProjectionLayout.tile(w,h,u,v,stride,48,64,scale,shift[0],shift[1]);
                    if(t==null)continue;
                    check(t.halfW()>0&&t.halfH()>0,"positive rectangle");
                    check(t.u()-t.halfW()>=u-.00001&&t.u()+t.halfW()<=Math.min(w,u+stride)+.00001,"no horizontal spill");
                    check(t.v()-t.halfH()>=v-.00001&&t.v()+t.halfH()<=Math.min(h,v+stride)+.00001,"no vertical spill");
                    check(t.pixel()>=0&&t.pixel()<48*64,"valid image pixel");
                    area+=4*t.halfW()*t.halfH();
                }
                double left=(w-w*scale)*.5+shift[0],bottom=(h-h*scale)*.5+shift[1];
                double expected=Math.max(0,Math.min(w,left+w*scale)-Math.max(0,left))*Math.max(0,Math.min(h,bottom+h*scale)-Math.max(0,bottom));
                check(Math.abs(area-expected)<1e-6,"dense tile coverage and clipping");
            }
        }
        var bottom=NightShowProjectionLayout.tile(48,64,0,0,1,48,64,1,0,0);
        var top=NightShowProjectionLayout.tile(48,64,47,63,1,48,64,1,0,0);
        check(bottom.pixel()==63*48&&top.pixel()==47,"source row orientation");
        check(NightShowSilhouette.rotate(170,30)==-160,"rotation wraps");
        for(double angle:new double[]{-170,-90,-34,0,37,90,179}){
            var outline=NightShowSilhouette.points(0,0,0,70,55,32,35,0,16,angle,1,0,0,.006);
            check(outline.size()>16,"whole building silhouette");
            double nx=Math.sin(Math.toRadians(angle)),nz=-Math.cos(Math.toRadians(angle));
            double plane=(outline.getFirst().x()-35)*nx+(outline.getFirst().z()-16)*nz;
            for(var p:outline){
                check(Math.abs((p.x()-35)*nx+(p.z()-16)*nz-plane)<1e-6,"coplanar rotated contour");
                check(p.y()>=0&&p.y()<=55,"height range");
            }
            check(outline.stream().anyMatch(p->p.y()>54),"upper tower");
            check(outline.stream().anyMatch(p->p.y()<1),"lower building");
        }
        var normal=NightShowSilhouette.points(0,0,0,70,55,32,35,0,16,0,1,0,0,.006);
        var mirrored=NightShowSilhouette.points(0,0,0,70,55,32,35,0,16,0,1,0,0,.006,true);
        check(normal.size()==mirrored.size(),"mirror preserves contour");
        for(int i=0;i<normal.size();i++){var a=normal.get(i);var b=mirrored.get(i);check(Math.abs(a.x()+b.x()-70)<1e-6&&a.y()==b.y()&&a.z()==b.z(),"horizontal flip");}
        if(args.length>0){
            Path p=Path.of(args[0]);List<InputStream> files=new ArrayList<>();
            try{
                for(int i=0;i<61;i++)files.add(Files.newInputStream(p.resolve(String.format(Locale.ROOT,"reference-%02d.mpv1.gz",i))));
                var d=NightShowFrames.read(files);
                check(d.width()==144&&d.height()==108&&d.period()==200&&d.frames().size()==2916,"high resolution reference header and exact frame timing");
                int points=0,max=0;
                for(var f:d.frames()){points+=f.count();max=Math.max(max,f.count());check(f.projection().length==144*108*3,"complete RGB panel");}
                check(points==339025&&max==500,"original drone observation counts retained");
            }finally{for(var f:files)try{f.close();}catch(IOException ignored){}}
        }
        System.out.println(checks+" projection layout and reference checks passed");
    }
}
