package uk.bendiebuildstudios.partygames;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Bounded v1 survey codec and local editable voxel model. Coordinates in this
 * model are relative to the export bounds; edited exports use original coordinates. */
final class TowerSurveyModel {
    static final long MAX_VOLUME=12_582_912L;
    static final int MAX_SIDE=256,LOD_STEP=4;
    static final int MAX_UNDO=4096,MAX_BATCH_VOLUME=262_144,MAX_UNDO_CELLS=524_288;
    record Observer(double x,double y,double z,double yaw,double pitch){}
    record Hit(int x,int y,int z,int index,double distance){}
    record Chunk(int cx,int cy,int cz,int[] cells,int[] lodCells){}
    record Source(String scopeHash,String dimension){Source{if(scopeHash==null||!scopeHash.matches("[0-9a-f]{64}")||dimension==null||dimension.isBlank()||dimension.length()>160||dimension.chars().anyMatch(c->c<32||c==127))throw new IllegalArgumentException("Invalid survey source");}}
    record Snapshot(int minX,int minY,int minZ,int width,int height,int depth,Observer observer,Source source,List<String> palette,int[] blocks,BitSet unknown){}
    private record Edit(int[] indices,int[] materials){}
    final int minX,minY,minZ,width,height,depth;
    final Observer observer;
    final Source source;
    final List<String> palette;
    private final int[] blocks;
    private final byte[] faces;
    private final BitSet unknown;
    private final int chunkWidth,chunkHeight,chunkDepth,lodWidth,lodHeight,lodDepth;
    private final int[] lod;
    private final byte[] lodFaces;
    private final Chunk[] chunks;
    private final ArrayDeque<Edit> undo=new ArrayDeque<>();
    private int solid,erased,undoCells;
    private long revision;
    private TowerSurveyModel(int x,int y,int z,int w,int h,int d,Observer obs,Source source,List<String> material,int[] data,BitSet absent){
        minX=x;minY=y;minZ=z;width=w;height=h;depth=d;observer=obs;this.source=source;palette=List.copyOf(material);blocks=data;unknown=absent;faces=new byte[data.length];
        chunkWidth=(w+15)/16;chunkHeight=(h+15)/16;chunkDepth=(d+15)/16;chunks=new Chunk[chunkWidth*chunkHeight*chunkDepth];
        lodWidth=(w+LOD_STEP-1)/LOD_STEP;lodHeight=(h+LOD_STEP-1)/LOD_STEP;lodDepth=(d+LOD_STEP-1)/LOD_STEP;
        lod=new int[lodWidth*lodHeight*lodDepth];lodFaces=new byte[lod.length];
        for(int i=0;i<data.length;i++)if(data[i]!=0){solid++;faces[i]=computeFaces(i);int li=lodIndex(x(i)/LOD_STEP,y(i)/LOD_STEP,z(i)/LOD_STEP);if(lod[li]==0||faces[i]!=0)lod[li]=data[i];}
        for(int i=0;i<lod.length;i++)if(lod[i]!=0)lodFaces[i]=computeLodFaces(i);
        for(int cx=0;cx<chunkWidth;cx++)for(int cz=0;cz<chunkDepth;cz++)for(int cy=0;cy<chunkHeight;cy++)rebuild(cx,cy,cz);
    }
    int solid(){return solid;}
    int erased(){return erased;}
    int unknownColumns(){return unknown.cardinality();}
    Chunk[] chunks(){return chunks;}
    int x(int i){return (i/height)/depth;}
    int y(int i){return i%height;}
    int z(int i){return (i/height)%depth;}
    private int index(int x,int y,int z){return (x*depth+z)*height+y;}
    boolean inside(int x,int y,int z){return x>=0&&x<width&&y>=0&&y<height&&z>=0&&z<depth;}
    int get(int x,int y,int z){return inside(x,y,z)?blocks[index(x,y,z)]:0;}
    // -1: unknown/outside survey, 0: known air/erased, 1: retained solid.
    int sample(int x,int y,int z){return !inside(x,y,z)||unknown.get(x*depth+z)?-1:get(x,y,z)==0?0:1;}
    record Cell(int x,int y,int z){}
    record Bounds(Cell min,Cell max){}
    Bounds retainedBoundsWithin(int x0,int y0,int z0,int x1,int y1,int z1){
        int a=width,b=height,c=depth,A=-1,B=-1,C=-1;
        for(int x=Math.max(0,x0);x<=Math.min(width-1,x1);x++)for(int z=Math.max(0,z0);z<=Math.min(depth-1,z1);z++)for(int y=Math.max(0,y0);y<=Math.min(height-1,y1);y++)if(get(x,y,z)!=0){a=Math.min(a,x);b=Math.min(b,y);c=Math.min(c,z);A=Math.max(A,x);B=Math.max(B,y);C=Math.max(C,z);}
        return A<0?null:new Bounds(new Cell(a,b,c),new Cell(A,B,C));
    }
    Bounds retainedBounds(){
        if(solid==0)return null;
        int a=width,b=height,c=depth,A=-1,B=-1,C=-1;
        for(int i=0;i<blocks.length;i++)if(blocks[i]!=0){int x=x(i),y=y(i),z=z(i);a=Math.min(a,x);b=Math.min(b,y);c=Math.min(c,z);A=Math.max(A,x);B=Math.max(B,y);C=Math.max(C,z);}
        return new Bounds(new Cell(a,b,c),new Cell(A,B,C));
    }
    long revision(){return revision;}
    /** Captures a translated, read-only view of the imported voxel model.
     * Callers check model/revision/anchor equality before each incremental scan. */
    record WorldView(TowerSurveyModel model,int ox,int oy,int oz,long revision){
        Cell world(Cell p){return new Cell(ox+p.x,oy+p.y,oz+p.z);}
        Cell ray(double x,double y,double z,double dx,double dy,double dz,double reach){
            var hit=model.ray(x-ox,y-oy,z-oz,dx,dy,dz,reach);
            return hit==null?null:world(new Cell(hit.x,hit.y,hit.z));
        }
        int sample(int x,int y,int z){return model.sample(x-ox,y-oy,z-oz);}
        int surfaceSample(int x,int y,int z){
            int q=sample(x,y,z);if(q<=0)return q;
            String id=TowerSurveyStateKey.base(model.palette.get(model.get(x-ox,y-oy,z-oz)));
            return id.endsWith("_leaves")||id.equals("minecraft:water")||id.equals("minecraft:lava")||id.equals("minecraft:kelp")||id.equals("minecraft:kelp_plant")||id.equals("minecraft:seagrass")||id.equals("minecraft:tall_seagrass")?0:1;
        }
        Bounds retainedBounds(){var b=model.retainedBounds();return b==null?null:new Bounds(world(b.min),world(b.max));}
        Bounds retainedBoundsWithin(int x,int y,int z,int X,int Y,int Z){var b=model.retainedBoundsWithin(x-ox,y-oy,z-oz,X-ox,Y-oy,Z-oz);return b==null?null:new Bounds(world(b.min),world(b.max));}
        boolean originalAnchor(){return ox==model.minX&&oy==model.minY&&oz==model.minZ;}
        boolean unchanged(){return model.revision()==revision;}
    }
    WorldView worldView(int x,int y,int z){return new WorldView(this,x,y,z,revision);}

    int material(int i){return blocks[i];}
    String key(int i){return palette.get(blocks[i]);}
    int faceMask(int i){return faces[i]&255;}
    private byte computeFaces(int i){
        if(blocks[i]==0)return 0;int x=x(i),y=y(i),z=z(i),mask=0;
        if(get(x-1,y,z)==0)mask|=1;if(get(x+1,y,z)==0)mask|=2;
        if(get(x,y-1,z)==0)mask|=4;if(get(x,y+1,z)==0)mask|=8;
        if(get(x,y,z-1)==0)mask|=16;if(get(x,y,z+1)==0)mask|=32;
        return (byte)mask;
    }
    static String hashScope(String scope){
        try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(scope.getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private int lodIndex(int x,int y,int z){return (x*lodDepth+z)*lodHeight+y;}
    int lodX(int i){return (i/lodHeight)/lodDepth*LOD_STEP;}
    int lodY(int i){return i%lodHeight*LOD_STEP;}
    int lodZ(int i){return (i/lodHeight)%lodDepth*LOD_STEP;}
    int lodMaterial(int i){return lod[i];}
    int lodMask(int i){return lodFaces[i]&255;}
    private boolean lodInside(int x,int y,int z){return x>=0&&x<lodWidth&&y>=0&&y<lodHeight&&z>=0&&z<lodDepth;}
    private int lodGet(int x,int y,int z){return lodInside(x,y,z)?lod[lodIndex(x,y,z)]:0;}
    private byte computeLodFaces(int i){
        if(lod[i]==0)return 0;int x=lodX(i)/LOD_STEP,y=lodY(i)/LOD_STEP,z=lodZ(i)/LOD_STEP,mask=0;
        if(lodGet(x-1,y,z)==0)mask|=1;if(lodGet(x+1,y,z)==0)mask|=2;
        if(lodGet(x,y-1,z)==0)mask|=4;if(lodGet(x,y+1,z)==0)mask|=8;
        if(lodGet(x,y,z-1)==0)mask|=16;if(lodGet(x,y,z+1)==0)mask|=32;
        return (byte)mask;
    }
    private void refreshLod(int x,int y,int z,Set<Integer> changed){
        int lx=x/LOD_STEP,ly=y/LOD_STEP,lz=z/LOD_STEP,id=lodIndex(lx,ly,lz),material=0;
        for(int xx=lx*LOD_STEP;xx<Math.min(width,(lx+1)*LOD_STEP);xx++)for(int yy=ly*LOD_STEP;yy<Math.min(height,(ly+1)*LOD_STEP);yy++)for(int zz=lz*LOD_STEP;zz<Math.min(depth,(lz+1)*LOD_STEP);zz++){
            int i=index(xx,yy,zz);if(blocks[i]!=0&&(material==0||faces[i]!=0))material=blocks[i];
        }
        lod[id]=material;
        for(int[] p:new int[][]{{lx,ly,lz},{lx-1,ly,lz},{lx+1,ly,lz},{lx,ly-1,lz},{lx,ly+1,lz},{lx,ly,lz-1},{lx,ly,lz+1}}){
            if(!lodInside(p[0],p[1],p[2]))continue;int i=lodIndex(p[0],p[1],p[2]);lodFaces[i]=computeLodFaces(i);
            changed.add(chunkIndex(p[0]*LOD_STEP/16,p[1]*LOD_STEP/16,p[2]*LOD_STEP/16));
        }
    }
    private int chunkIndex(int x,int y,int z){return (x*chunkDepth+z)*chunkHeight+y;}
    private void rebuild(int cx,int cy,int cz){
        int[] data=new int[4096];int n=0;
        for(int x=cx*16;x<Math.min(width,cx*16+16);x++)for(int z=cz*16;z<Math.min(depth,cz*16+16);z++)for(int y=cy*16;y<Math.min(height,cy*16+16);y++){
            int i=index(x,y,z);if(faces[i]!=0)data[n++]=i;
        }
        int[] low=new int[64];int k=0;for(int x=cx*4;x<Math.min(lodWidth,cx*4+4);x++)for(int z=cz*4;z<Math.min(lodDepth,cz*4+4);z++)for(int y=cy*4;y<Math.min(lodHeight,cy*4+4);y++){int i=lodIndex(x,y,z);if(lodFaces[i]!=0)low[k++]=i;}
        chunks[chunkIndex(cx,cy,cz)]=new Chunk(cx,cy,cz,Arrays.copyOf(data,n),Arrays.copyOf(low,k));
    }
    private void refresh(int i){
        int x=x(i),y=y(i),z=z(i);var changed=new LinkedHashSet<Integer>();
        for(int[] p:new int[][]{{x,y,z},{x-1,y,z},{x+1,y,z},{x,y-1,z},{x,y+1,z},{x,y,z-1},{x,y,z+1}}){
            if(!inside(p[0],p[1],p[2]))continue;int j=index(p[0],p[1],p[2]);faces[j]=computeFaces(j);
            changed.add(chunkIndex(p[0]/16,p[1]/16,p[2]/16));
        }
        refreshLod(x,y,z,changed);
        for(int c:changed){int cy=c%chunkHeight,cz=c/chunkHeight%chunkDepth,cx=c/chunkHeight/chunkDepth;rebuild(cx,cy,cz);}
    }
    private void refreshBatch(int[] indices){
        if(indices.length==1){refresh(indices[0]);return;}
        BitSet cells=new BitSet(blocks.length),coarseCells=new BitSet(lod.length),coarseMasks=new BitSet(lod.length),changed=new BitSet(chunks.length);
        for(int i:indices){
            int x=x(i),y=y(i),z=z(i);cells.set(i);
            if(x>0)cells.set(index(x-1,y,z));if(x+1<width)cells.set(index(x+1,y,z));
            if(y>0)cells.set(index(x,y-1,z));if(y+1<height)cells.set(index(x,y+1,z));
            if(z>0)cells.set(index(x,y,z-1));if(z+1<depth)cells.set(index(x,y,z+1));
            coarseCells.set(lodIndex(x/LOD_STEP,y/LOD_STEP,z/LOD_STEP));
        }
        for(int i=cells.nextSetBit(0);i>=0;i=cells.nextSetBit(i+1)){faces[i]=computeFaces(i);changed.set(chunkIndex(x(i)/16,y(i)/16,z(i)/16));}
        // First update all occupancy, then neighbour masks, then rebuild each
        // affected fine/coarse chunk only once. No per-block mesh rebuild storm.
        for(int id=coarseCells.nextSetBit(0);id>=0;id=coarseCells.nextSetBit(id+1)){
            int lx=lodX(id)/LOD_STEP,ly=lodY(id)/LOD_STEP,lz=lodZ(id)/LOD_STEP,material=0;
            for(int xx=lx*LOD_STEP;xx<Math.min(width,(lx+1)*LOD_STEP);xx++)for(int yy=ly*LOD_STEP;yy<Math.min(height,(ly+1)*LOD_STEP);yy++)for(int zz=lz*LOD_STEP;zz<Math.min(depth,(lz+1)*LOD_STEP);zz++){
                int i=index(xx,yy,zz);if(blocks[i]!=0&&(material==0||faces[i]!=0))material=blocks[i];
            }
            lod[id]=material;coarseMasks.set(id);
            if(lx>0)coarseMasks.set(lodIndex(lx-1,ly,lz));if(lx+1<lodWidth)coarseMasks.set(lodIndex(lx+1,ly,lz));
            if(ly>0)coarseMasks.set(lodIndex(lx,ly-1,lz));if(ly+1<lodHeight)coarseMasks.set(lodIndex(lx,ly+1,lz));
            if(lz>0)coarseMasks.set(lodIndex(lx,ly,lz-1));if(lz+1<lodDepth)coarseMasks.set(lodIndex(lx,ly,lz+1));
        }
        for(int i=coarseMasks.nextSetBit(0);i>=0;i=coarseMasks.nextSetBit(i+1)){lodFaces[i]=computeLodFaces(i);changed.set(chunkIndex(lodX(i)/16,lodY(i)/16,lodZ(i)/16));}
        for(int c=changed.nextSetBit(0);c>=0;c=changed.nextSetBit(c+1))rebuild(c/chunkHeight/chunkDepth,c%chunkHeight,c/chunkHeight%chunkDepth);
    }
    private int eraseBatch(int[] indices,int count){
        if(count==0)return 0;int[] chosen=Arrays.copyOf(indices,count),materials=new int[count];
        while(!undo.isEmpty()&&(undo.size()>=MAX_UNDO||undoCells+count>MAX_UNDO_CELLS)){undoCells-=undo.removeFirst().indices().length;}
        for(int j=0;j<count;j++){materials[j]=blocks[chosen[j]];blocks[chosen[j]]=0;}
        undo.addLast(new Edit(chosen,materials));undoCells+=count;solid-=count;erased+=count;revision++;refreshBatch(chosen);return count;
    }
    boolean erase(int i){return i>=0&&i<blocks.length&&blocks[i]!=0&&eraseBatch(new int[]{i},1)>0;}
    int eraseBox(int x,int y,int z,int X,int Y,int Z){
        int a=Math.max(0,Math.min(x,X)),b=Math.max(0,Math.min(y,Y)),c=Math.max(0,Math.min(z,Z));
        int A=Math.min(width-1,Math.max(x,X)),B=Math.min(height-1,Math.max(y,Y)),C=Math.min(depth-1,Math.max(z,Z));
        if(A<a||B<b||C<c)return 0;
        long volume=(long)(A-a+1)*(B-b+1)*(C-c+1);
        if(volume>MAX_BATCH_VOLUME)throw new IllegalArgumentException("Fill-air selection exceeds "+MAX_BATCH_VOLUME+" positions. Split it into smaller sections.");
        int[] chosen=new int[(int)volume];int count=0;
        for(int xx=a;xx<=A;xx++)for(int zz=c;zz<=C;zz++)for(int yy=b;yy<=B;yy++){int i=index(xx,yy,zz);if(blocks[i]!=0)chosen[count++]=i;}
        return eraseBatch(chosen,count);
    }
    int eraseBrush(int x,int y,int z,int size){
        if(size!=1&&size!=3&&size!=5&&size!=9)throw new IllegalArgumentException("Brush size must be 1, 3, 5 or 9 blocks across.");
        int r=size/2;return eraseBox(x-r,y-r,z-r,x+r,y+r,z+r);
    }
    int undoCount(){
        var edit=undo.pollLast();if(edit==null)return 0;int count=edit.indices().length;
        for(int j=0;j<count;j++)blocks[edit.indices()[j]]=edit.materials()[j];
        solid+=count;erased-=count;undoCells-=count;revision++;refreshBatch(edit.indices());return count;
    }
    boolean undo(){return undoCount()>0;}
    Snapshot snapshot(){return new Snapshot(minX,minY,minZ,width,height,depth,observer,source,palette,blocks.clone(),(BitSet)unknown.clone());}

    /** Grid DDA. Enter through the model's bounding box, then hit the first
     * occupied virtual cell; unloaded/erased cells are transparent. */
    Hit ray(double ox,double oy,double oz,double dx,double dy,double dz,double reach){
        if(!Double.isFinite(ox+oy+oz+dx+dy+dz+reach)||reach<=0)return null;
        double magnitude=Math.sqrt(dx*dx+dy*dy+dz*dz);if(magnitude<1e-8)return null;dx/=magnitude;dy/=magnitude;dz/=magnitude;
        double near=0,far=reach;double[] origins={ox,oy,oz},directions={dx,dy,dz},dims={width,height,depth};
        for(int a=0;a<3;a++){
            if(Math.abs(directions[a])<1e-10){if(origins[a]<0||origins[a]>=dims[a])return null;continue;}
            double t1=-origins[a]/directions[a],t2=(dims[a]-origins[a])/directions[a];
            near=Math.max(near,Math.min(t1,t2));far=Math.min(far,Math.max(t1,t2));if(near>far)return null;
        }
        double t=near+1e-7;
        int x=(int)Math.floor(ox+t*dx),y=(int)Math.floor(oy+t*dy),z=(int)Math.floor(oz+t*dz);
        int sx=dx>1e-10?1:dx< -1e-10?-1:0,sy=dy>1e-10?1:dy< -1e-10?-1:0,sz=dz>1e-10?1:dz< -1e-10?-1:0;
        double tx=sx==0?Double.POSITIVE_INFINITY:((sx>0?x+1:x)-ox)/dx;
        double ty=sy==0?Double.POSITIVE_INFINITY:((sy>0?y+1:y)-oy)/dy;
        double tz=sz==0?Double.POSITIVE_INFINITY:((sz>0?z+1:z)-oz)/dz;
        double stepx=sx==0?Double.POSITIVE_INFINITY:Math.abs(1/dx),stepy=sy==0?Double.POSITIVE_INFINITY:Math.abs(1/dy),stepz=sz==0?Double.POSITIVE_INFINITY:Math.abs(1/dz);
        int limit=width+height+depth+12;
        while(limit-->0&&t<=far+1e-7&&inside(x,y,z)){
            int i=index(x,y,z);if(blocks[i]!=0)return new Hit(x,y,z,i,Math.max(0,t));
            double next=Math.min(tx,Math.min(ty,tz));if(!Double.isFinite(next))break;
            t=next;if(tx<=next+1e-9){x+=sx;tx+=stepx;}if(ty<=next+1e-9){y+=sy;ty+=stepy;}if(tz<=next+1e-9){z+=sz;tz+=stepz;}
        }
        return null;
    }

    private static IOException invalid(String reason){return new IOException("Invalid Tower survey: "+reason);}
    private static int number(String value)throws IOException{try{return Integer.parseInt(value);}catch(NumberFormatException e){throw invalid("expected integer coordinate or run length");}}
    private static String boundedLine(BufferedReader in)throws IOException{
        StringBuilder line=new StringBuilder(96);int c;
        while((c=in.read())!=-1){if(c=='\n')break;if(c=='\r')continue;if(line.length()>=512)throw invalid("line is too long");line.append((char)c);}
        return c==-1&&line.isEmpty()?null:line.toString();
    }
    static TowerSurveyModel read(Path file)throws IOException{
        if(Files.size(file)>256_000_000L)throw invalid("compressed input exceeds 256 MB");
        try(var in=new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)),StandardCharsets.UTF_8),32768)){
            String version=boundedLine(in);boolean stateVersion="#TowerBlockSurvey,2".equals(version);if(!stateVersion&&!"#TowerBlockSurvey,1".equals(version))throw invalid("only survey versions 1 and 2 are supported");
            String header=boundedLine(in);if(header==null)throw invalid("missing bounds");
            String[] b=header.split(",",-1);if(b.length!=7||!b[0].equals("#bounds"))throw invalid("missing bounds");
            int x=number(b[1]),y=number(b[2]),z=number(b[3]),X=number(b[4]),Y=number(b[5]),Z=number(b[6]);
            long w=(long)X-x+1,h=(long)Y-y+1,d=(long)Z-z+1;
            if(w<1||h<1||d<1||w>4096||h>4096||d>4096||w*h*d>MAX_VOLUME||(w*h*d>1_600_000L&&(w>MAX_SIDE||h>MAX_SIDE||d>MAX_SIDE))||Math.abs((long)x)>30_000_000||Math.abs((long)X)>30_000_000||Math.abs((long)z)>30_000_000||Math.abs((long)Z)>30_000_000||Math.abs((long)y)>4096||Math.abs((long)Y)>4096)throw invalid("bounds exceed survey limits");
            int width=(int)w,height=(int)h,depth=(int)d;Observer obs=null;Source source=null;
            String row=boundedLine(in);
            if(row!=null&&row.startsWith("#source,")){String[] f=row.split(",",-1);try{if(f.length!=3)throw invalid("source row");source=new Source(f[1],new String(Base64.getUrlDecoder().decode(f[2]),StandardCharsets.UTF_8));}catch(IllegalArgumentException ex){throw invalid("source row");}row=boundedLine(in);}
            if(row!=null&&row.startsWith("#observer,")){
                String[] o=row.split(",",-1);if(o.length!=6)throw invalid("observer row");
                try{obs=new Observer(Double.parseDouble(o[1]),Double.parseDouble(o[2]),Double.parseDouble(o[3]),Double.parseDouble(o[4]),Double.parseDouble(o[5]));if(!Double.isFinite(obs.x()+obs.y()+obs.z()+obs.yaw()+obs.pitch())||Math.abs(obs.x())>30_000_000||Math.abs(obs.z())>30_000_000||Math.abs(obs.y())>4096)throw invalid("observer coordinates");}catch(NumberFormatException ex){throw invalid("observer coordinates");}
                row=boundedLine(in);
            }
            if(!"kind,x,y,z,length,block".equals(row))throw invalid("missing columns");
            int[] blocks=new int[(int)(w*h*d)];var unknown=new BitSet(width*depth);var materials=new ArrayList<String>();materials.add("minecraft:air");var ids=new HashMap<String,Integer>();ids.put("minecraft:air",0);
            long rows=0;while((row=boundedLine(in))!=null){
                if(++rows>MAX_VOLUME+2)throw invalid("too many rows");
                if(row.startsWith("#summary,"))break;
                String[] f=row.split(",",-1);if(f.length!=6||!Set.of("B","U").contains(f[0]))throw invalid("unrecognized block row");
                int xx=number(f[1]),yy=number(f[2]),zz=number(f[3]),length=number(f[4]);
                if(xx<x||xx>X||yy<y||yy>Y||zz<z||zz>Z||length<1||(long)yy+length-1>Y)throw invalid("run outside bounds");
                int col=(xx-x)*depth+zz-z,base=col*height+yy-y;
                if(f[0].equals("U")){
                    if(yy!=y||length!=height||unknown.get(col)||!f[5].equals("unloaded"))throw invalid("invalid unloaded column");
                    for(int i=base;i<base+length;i++)if(blocks[i]!=0)throw invalid("overlapping unloaded column");unknown.set(col);continue;
                }
                String token=TowerSurveyStateKey.normalize(f[5]);
                if(unknown.get(col)||token==null||!stateVersion&&TowerSurveyStateKey.explicit(token)||TowerSurveyStateKey.base(token).equals("minecraft:air"))throw invalid("invalid block key");
                Integer material=ids.get(token);if(material==null){if(materials.size()>=4096)throw invalid("too many block kinds");material=materials.size();ids.put(token,material);materials.add(token);}
                for(int i=base;i<base+length;i++){if(blocks[i]!=0)throw invalid("overlapping block runs");blocks[i]=material;}
            }
            return new TowerSurveyModel(x,y,z,width,height,depth,obs,source,materials,blocks,unknown);
        }
    }
    static void write(Snapshot s,Path target)throws IOException{
        if(Files.exists(target))throw new FileAlreadyExistsException(target.toString());
        Path temp=Files.createTempFile(target.getParent(),"edited-survey-",".tmp");
        try{
            try(var out=new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(temp)),StandardCharsets.UTF_8),32768)){
                int X=s.minX+s.width-1,Y=s.minY+s.height-1,Z=s.minZ+s.depth-1;
                out.write((s.palette.stream().anyMatch(TowerSurveyStateKey::explicit)?"#TowerBlockSurvey,2":"#TowerBlockSurvey,1")+"\n#bounds,"+s.minX+","+s.minY+","+s.minZ+","+X+","+Y+","+Z+"\n");
                if(s.source!=null)out.write("#source,"+s.source.scopeHash()+","+Base64.getUrlEncoder().withoutPadding().encodeToString(s.source.dimension().getBytes(StandardCharsets.UTF_8))+"\n");
                if(s.observer!=null){var o=s.observer;out.write(String.format(Locale.ROOT,"#observer,%.3f,%.3f,%.3f,%.3f,%.3f%n",o.x,o.y,o.z,o.yaw,o.pitch));}
                out.write("kind,x,y,z,length,block\n");long blocks=0;int runs=0;
                for(int x=0;x<s.width;x++)for(int z=0;z<s.depth;z++){
                    int col=x*s.depth+z,base=col*s.height;
                    if(s.unknown.get(col)){out.write("U,"+(s.minX+x)+","+s.minY+","+(s.minZ+z)+","+s.height+",unloaded\n");continue;}
                    for(int y=0;y<s.height;){
                        int material=s.blocks[base+y],start=y++;while(y<s.height&&s.blocks[base+y]==material)y++;
                        if(material!=0){int length=y-start;out.write("B,"+(s.minX+x)+","+(s.minY+start)+","+(s.minZ+z)+","+length+","+s.palette.get(material)+"\n");blocks+=length;runs++;}
                    }
                }
                out.write("#summary,"+blocks+","+runs+","+s.unknown.cardinality()+"\n");
            }
            // Do not overwrite the input or any other existing edited export.
            Files.move(temp,target);
        }finally{Files.deleteIfExists(temp);}
    }
}
