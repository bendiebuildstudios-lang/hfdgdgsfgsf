package uk.bendiebuildstudios.partygames;

/** Fit the fixed reference silhouette to occupied, audience-facing cells. No terrain changes. */
final class TowerProjectionFit {
    record Rect(double left,double bottom,double width,double height) {
        Rect {if(!Double.isFinite(left+bottom+width+height)||left<-.5||bottom<-.5||left+width>1.5||bottom+height>1.5||width<.10||height<.10||width>1.5||height>1.5)throw new IllegalArgumentException("Invalid fit rectangle");}
    }
    record Result(Rect rect,double score,boolean bottomClipped){}
    static Result fit(boolean[] mask,int cols,int rows,boolean mirrored){
        if(cols<8||rows<8||mask.length!=cols*rows)throw new IllegalArgumentException("Invalid visible facade");
        int[] countX=new int[cols],countY=new int[rows];int count=0;
        for(int y=0;y<rows;y++)for(int x=0;x<cols;x++)if(mask[y*cols+x]){count++;countX[x]++;countY[y]++;}
        if(count<Math.max(24,cols*rows/40))throw new IllegalArgumentException("Not enough loaded facade. Load the Tower or use its edited survey.");
        int x0=0,x1=cols-1,y0=0,y1=rows-1;
        // Ignore stray one-ray hits but retain narrow side wings.
        while(x0<x1&&countX[x0]<2)x0++;while(x1>x0&&countX[x1]<2)x1--;
        while(y0<y1&&countY[y0]<2)y0++;while(y1>y0&&countY[y1]<2)y1--;
        Rect rect=new Rect(x0/(double)cols,y0/(double)rows,(x1-x0+1d)/cols,(y1-y0+1d)/rows);
        double best=score(mask,cols,rows,rect,mirrored);
        // Independent width and height plus center adjustments preserve the whole wing.
        // Bounded deterministic coordinate search; no unbounded world ray work here.
        for(double step:new double[]{.08,.04,.02,.01})for(int round=0;round<3;round++){
            Rect start=rect;for(int axis=0;axis<4;axis++)for(int dir:new int[]{-1,1}){
                double d=dir*step,l=start.left(),b=start.bottom(),w=start.width(),h=start.height();
                if(axis==0)l+=d;else if(axis==1)b+=d;else if(axis==2){w+=d;l-=d*.5;}else{h+=d;b-=d*.5;}
                // Limit fitting outside the selected region: cannot invent missing facade.
                if(l<-.08||b<-.08||l+w>1.08||b+h>1.08||w<.10||h<.10)continue;
                Rect test=new Rect(l,b,w,h);double s=score(mask,cols,rows,test,mirrored);
                if(s>best+1e-6){best=s;rect=test;}
            }
            if(rect.equals(start))break;
        }
        if(best<.30)throw new IllegalArgumentException("Facade does not match the Tower outline reliably. Tighten the region or remove obstructing scenery.");
        return new Result(rect,best,countY[0]>Math.max(2,cols/8));
    }
    record Edge(int x,int y,int x2,int y2,int owner){}
    /** Only exterior-connected air borders: internal window holes are not part of silhouette. */
    static java.util.List<Edge> outerEdges(boolean[] mask,int cols,int rows){
        int w=cols+2,h=rows+2;boolean[] exterior=new boolean[w*h];int[] queue=new int[w*h];int head=0,tail=0;exterior[0]=true;queue[tail++]=0;
        while(head<tail){int q=queue[head++],x=q%w,y=q/w;for(int[] d:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}){int X=x+d[0],Y=y+d[1];if(X<0||Y<0||X>=w||Y>=h)continue;int i=Y*w+X;if(exterior[i]||(X>0&&X<=cols&&Y>0&&Y<=rows&&mask[(Y-1)*cols+X-1]))continue;exterior[i]=true;queue[tail++]=i;}}
        var out=new java.util.ArrayList<Edge>();
        for(int y=0;y<rows;y++)for(int x=0;x<cols;x++){int owner=y*cols+x;if(!mask[owner])continue;int q=(y+1)*w+x+1;if(exterior[q-1])out.add(new Edge(x,y,x,y+1,owner));if(exterior[q+1])out.add(new Edge(x+1,y,x+1,y+1,owner));if(exterior[q-w])out.add(new Edge(x,y,x+1,y,owner));if(exterior[q+w])out.add(new Edge(x,y+1,x+1,y+1,owner));}
        return java.util.List.copyOf(out);
    }
    /** Check added band connects under actual facade, not an isolated wide ground/road stripe. */
    static boolean credibleExtension(boolean[] mask,int cols,int rows,int oldBottom){
        if(oldBottom<1||oldBottom>=rows-1)return false;
        int connected=0;for(int x=0;x<cols;x++)if(mask[(oldBottom-1)*cols+x]&&mask[oldBottom*cols+x])connected++;
        if(connected<Math.max(3,cols/10))return false;
        int wide=0,occupied=0;
        for(int y=0;y<oldBottom;y++){int n=0;for(int x=0;x<cols;x++)if(mask[y*cols+x])n++;if(n>=cols*.94)wide++;occupied+=n;}
        return occupied>=oldBottom*cols*.15&&(wide<Math.max(1,oldBottom/2)||connected>=cols*.65);
    }
    static double score(boolean[] mask,int cols,int rows,Rect r,boolean mirrored){
        int intersection=0,union=0;
        for(int y=0;y<rows;y++)for(int x=0;x<cols;x++){
            double u=((x+.5)/cols-r.left())/r.width(),v=1-((y+.5)/rows-r.bottom())/r.height();
            boolean reference=NightShowSilhouette.contains(mirrored?1-u:u,v),actual=mask[y*cols+x];
            if(reference&&actual)intersection++;if(reference||actual)union++;
        }
        return union==0?0:intersection/(double)union;
    }
}
