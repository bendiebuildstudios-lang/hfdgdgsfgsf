package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;

/** Local nighttime stage geometry and facade sampling; no world blocks or server entities are changed. */
public final class PartyNightShowSetup {
    public enum Facing {
        NORTH(0,-1),EAST(1,0),SOUTH(0,1),WEST(-1,0);
        private final int dx,dz;Facing(int dx,int dz){this.dx=dx;this.dz=dz;}
        public int dx(){return dx;}public int dz(){return dz;}
    }
    public record Point(double x,double y,double z){
        public Point{if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||Math.abs(y)>2048)throw new IllegalArgumentException("Invalid point");}
        Point move(int x,int y,int z){return new Point(this.x+x,this.y+y,this.z+z);}
    }
    public record Facade(int x,int y,int z,int u,int v){}
    public record FitCalibration(TowerProjectionFit.Rect rect,double previousScale,double previousShiftX,double previousShiftY,Double previousAngle,boolean previousSmooth){
        public FitCalibration{if(rect==null||!Double.isFinite(previousScale+previousShiftX+previousShiftY)||previousScale<.2||previousScale>2.5||Math.abs(previousShiftX)>64||Math.abs(previousShiftY)>64||(previousAngle!=null&&(!Double.isFinite(previousAngle)||previousAngle< -180||previousAngle>180)))throw new IllegalArgumentException("Invalid autofit calibration");}
    }
    public record Projection(double scale,double shiftX,double shiftY,double depth,Double angle,boolean smooth,Point droneAnchor,double droneSize,double droneSpread,boolean mirrored,double opacity,FitCalibration fit,TowerPerspectiveProjection.Settings perspective,TowerHybridProjection.Settings hybrid,TowerProjectionLight.Lower lowerLight){
        public Projection(double scale,double shiftX,double shiftY,double depth,Double angle,boolean smooth,Point droneAnchor,double droneSize,double droneSpread,boolean mirrored,double opacity,FitCalibration fit,TowerPerspectiveProjection.Settings perspective,TowerHybridProjection.Settings hybrid){this(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,perspective,hybrid,null);}
        public Projection(double scale,double shiftX,double shiftY,double depth,Double angle,boolean smooth,Point droneAnchor,double droneSize,double droneSpread,boolean mirrored,double opacity,FitCalibration fit,TowerPerspectiveProjection.Settings perspective){this(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,perspective,null);}
        public Projection(double scale,double shiftX,double shiftY,double depth,Double angle,boolean smooth,Point droneAnchor,double droneSize,double droneSpread,boolean mirrored,double opacity,FitCalibration fit){this(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,null);}
        public Projection(double scale,double shiftX,double shiftY,double depth,Double angle,boolean smooth,Point droneAnchor,double droneSize,double droneSpread,boolean mirrored,double opacity){this(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,null);}
        public Projection(double scale,double shiftX,double shiftY,double depth,Double angle,boolean smooth,Point droneAnchor,double droneSize,double droneSpread,boolean mirrored){this(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,TowerProjectionLight.DEFAULT_OPACITY);}
        public Projection(double scale,double shiftX,double shiftY,double depth,Double angle,boolean smooth,Point droneAnchor,double droneSize,double droneSpread){this(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,false);}
        public Projection(double scale,double shiftX,double shiftY,double depth){this(scale,shiftX,shiftY,depth,null,false,null,1.35,1.15);}
        public Projection{if(perspective!=null&&hybrid!=null)throw new IllegalArgumentException("Choose perspective or hybrid, not both");if(!Double.isFinite(scale)||!Double.isFinite(shiftX)||!Double.isFinite(shiftY)||!Double.isFinite(depth)||scale<.2||scale>2.5||Math.abs(shiftX)>64||Math.abs(shiftY)>64||depth<.003||depth>4||(angle!=null&&(!Double.isFinite(angle)||angle< -180||angle>180))||!Double.isFinite(droneSize)||droneSize<.25||droneSize>5||!Double.isFinite(droneSpread)||droneSpread<.5||droneSpread>3||!Double.isFinite(opacity)||opacity<.25||opacity>2.5)throw new IllegalArgumentException("Projection settings out of bounds");}
        public static Projection defaults(){return new Projection(1,0,0,.006);}
        Projection size(double value){return new Projection(value,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,perspective,hybrid,lowerLight);}
        Projection shift(double x,double y){return new Projection(scale,x,y,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,perspective,hybrid,lowerLight);}
        Projection depth(double value){return new Projection(scale,shiftX,shiftY,value,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,perspective,hybrid,lowerLight);}
        Projection angle(Double value){return new Projection(scale,shiftX,shiftY,depth,value,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,perspective,hybrid,lowerLight);}
        Projection smooth(boolean value){return new Projection(scale,shiftX,shiftY,depth,angle,value,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,perspective,hybrid,lowerLight);}
        Projection droneAnchor(Point value){return new Projection(scale,shiftX,shiftY,depth,angle,smooth,value,droneSize,droneSpread,mirrored,opacity,fit,perspective,hybrid,lowerLight);}
        Projection droneSize(double value){return new Projection(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,value,droneSpread,mirrored,opacity,fit,perspective,hybrid,lowerLight);}
        Projection droneSpread(double value){return new Projection(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,value,mirrored,opacity,fit,perspective,hybrid,lowerLight);}
        Projection mirror(boolean value){return new Projection(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,value,opacity,fit,perspective,hybrid,lowerLight);}
        Projection opacity(double value){return new Projection(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,value,fit,perspective,hybrid,lowerLight);}
        Projection withPerspective(TowerPerspectiveProjection.Settings value){return new Projection(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,value,null,lowerLight);}
        Projection withHybrid(TowerHybridProjection.Settings value){return new Projection(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,null,value,lowerLight);}
        Projection withLowerLight(TowerProjectionLight.Lower value){return new Projection(scale,shiftX,shiftY,depth,angle,smooth,droneAnchor,droneSize,droneSpread,mirrored,opacity,fit,perspective,hybrid,value);}
        Projection fitted(TowerProjectionFit.Rect rect,double direction){
            var previous=fit==null?new FitCalibration(rect,scale,shiftX,shiftY,angle,smooth):new FitCalibration(rect,fit.previousScale(),fit.previousShiftX(),fit.previousShiftY(),fit.previousAngle(),fit.previousSmooth());
            return new Projection(1,0,0,depth,direction,false,droneAnchor,droneSize,droneSpread,mirrored,opacity,previous);
        }
        Projection clearFit(){return fit==null?this:new Projection(fit.previousScale(),fit.previousShiftX(),fit.previousShiftY(),depth,fit.previousAngle(),fit.previousSmooth(),droneAnchor,droneSize,droneSpread,mirrored,opacity);}
        double droneProjectionScale(){return fit==null?scale:fit.previousScale();}
        double droneProjectionShiftX(){return fit==null?shiftX:fit.previousShiftX();}
        double droneProjectionShiftY(){return fit==null?shiftY:fit.previousShiftY();}
        TowerProjectionFit.Rect fittedRect(){return fit==null?null:fit.rect();}
        Projection resetSurface(){return new Projection(1,0,0,.006,null,false,droneAnchor,droneSize,droneSpread,false,opacity);}
    }
    public record SurveyMapping(int dx,int dy,int dz,String sourceHash,String sourceDimension){
        public SurveyMapping{if(Math.abs((long)dx)>60_000_000||Math.abs((long)dz)>60_000_000||Math.abs((long)dy)>8192||sourceHash==null||sourceDimension==null||(!sourceHash.isEmpty()&&!sourceHash.matches("[0-9a-f]{64}"))||sourceDimension.length()>160)throw new IllegalArgumentException("Invalid survey coordinate mapping");}
        boolean original(){return dx==0&&dy==0&&dz==0;}
        SurveyMapping translated(int x,int y,int z){return new SurveyMapping(dx-x,dy-y,dz-z,sourceHash,sourceDimension);}
        boolean matchesDestination(String hash){return sourceHash.isEmpty()||sourceHash.equals(hash);}
        boolean compatibleAnchor(SurveyMapping other){return other!=null&&dx==other.dx&&dy==other.dy&&dz==other.dz&&(sourceHash.isEmpty()||other.sourceHash.isEmpty()||sourceHash.equals(other.sourceHash));}
        SurveyMapping preferKnown(SurveyMapping other){return compatibleAnchor(other)&&sourceHash.isEmpty()&&!other.sourceHash.isEmpty()?other:this;}
    }
    public record Stage(String name,String worldKey,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ,Facing facing,Point viewer,Point center,String warp,List<Facade> facade,int watchRadius,Projection projection,SurveyMapping mapping,TowerProjectionMarkers.Mask markers,boolean darkFill,boolean preshow,TowerUpperProjectionWarp.Settings upperWarp,Point sideViewer,List<TowerProjectionExclusions.Region> exclusions){
    public Stage(String name,String worldKey,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ,Facing facing,Point viewer,Point center,String warp,List<Facade> facade,int watchRadius,Projection projection,SurveyMapping mapping,TowerProjectionMarkers.Mask markers,boolean darkFill,boolean preshow,TowerUpperProjectionWarp.Settings upperWarp,Point sideViewer){
            this(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,mapping,markers,darkFill,preshow,upperWarp,sideViewer,List.of());
        }
        public Stage(String name,String worldKey,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ,Facing facing,Point viewer,Point center,String warp,List<Facade> facade,int watchRadius,Projection projection,SurveyMapping mapping){this(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,mapping,TowerProjectionMarkers.Mask.empty(),false,false,null,null);}
        public Stage(String name,String worldKey,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ,Facing facing,Point viewer,Point center,String warp,List<Facade> facade,int watchRadius,Projection projection){this(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,null);}
        public Stage(String name,String worldKey,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ,Facing facing,Point viewer,Point center,String warp,List<Facade> facade,int watchRadius){this(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,Projection.defaults());}
        public Stage(String name,String worldKey,String dimension,int minX,int minY,int minZ,int maxX,int maxY,int maxZ,Facing facing,Point viewer,Point center,String warp,List<Facade> facade){this(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,32);}
        public Stage{
            if(projection==null)projection=Projection.defaults();if((projection.perspective()!=null||projection.hybrid()!=null)&&viewer==null)throw new IllegalArgumentException("Audience projection requires a saved viewer");
            if(watchRadius<4||watchRadius>128)throw new IllegalArgumentException("Watch radius must be 4–128 blocks");
            if(!name.matches("[A-Za-z0-9_-]{1,40}")||worldKey==null||dimension==null||dimension.isBlank()||dimension.length()>160||facing==null||warp==null||!warp.matches("[A-Za-z0-9_-]{0,48}"))throw new IllegalArgumentException("Invalid stage");
            int sx=maxX-minX+1,sy=maxY-minY+1,sz=maxZ-minZ+1;
            if(Math.abs((long)minX)>29_999_900||Math.abs((long)maxX)>29_999_900||Math.abs((long)minZ)>29_999_900||Math.abs((long)maxZ)>29_999_900||minY< -2048||maxY>2048||sx<1||sy<1||sz<1)throw new IllegalArgumentException("Invalid stage coordinate bounds.");
            if(sx>256||sy>256||sz>256||(long)sx*sy*sz>TowerSurveyModel.MAX_VOLUME)throw new IllegalArgumentException("Stage is "+sx+"×"+sy+"×"+sz+"; maximum 256 per axis and 12,582,912 positions. Select only the tower using pos1/pos2 or surveybounds crop.");
            if(markers==null)markers=TowerProjectionMarkers.Mask.empty();markers=markers.checked(sx,sy,sz);
            exclusions=TowerProjectionExclusions.checked(exclusions,sx,sy,sz);
            if(center==null)center=new Point(facing==Facing.WEST?minX:facing==Facing.EAST?maxX+1:(minX+maxX+1)/2d,minY,
                facing==Facing.NORTH?minZ:facing==Facing.SOUTH?maxZ+1:(minZ+maxZ+1)/2d);
            if(center.x()<minX-.01||center.x()>maxX+1.01||center.y()<minY-.01||center.y()>maxY+1.01||center.z()<minZ-.01||center.z()>maxZ+1.01)throw new IllegalArgumentException("Center must be inside the stage");
            facade=List.copyOf(facade);if(facade.size()>4096)throw new IllegalArgumentException("Too many facade samples");
            int w=facing.dx()==0?sx:sz;Set<Long> seen=new HashSet<>();
            for(Facade f:facade)if(f.x()<minX||f.x()>maxX||f.y()<minY||f.y()>maxY||f.z()<minZ||f.z()>maxZ||f.u()<0||f.u()>=w||f.v()!=f.y()-minY||f.v()<0||f.v()>=sy||
                f.u()!=(facing==Facing.NORTH?maxX-f.x():facing==Facing.SOUTH?f.x()-minX:facing==Facing.WEST?f.z()-minZ:maxZ-f.z())||!seen.add((long)f.v()*w+f.u()))throw new IllegalArgumentException("Invalid facade point");
        }
        public int width(){return facing.dx()==0?maxX-minX+1:maxZ-minZ+1;}
        public int height(){return maxY-minY+1;}
        public int depth(){return facing.dx()==0?maxZ-minZ+1:maxX-minX+1;}
        public double frontX(){return facing==Facing.WEST?minX:facing==Facing.EAST?maxX+1:(minX+maxX+1)/2d;}
        public double frontZ(){return facing==Facing.NORTH?minZ:facing==Facing.SOUTH?maxZ+1:(minZ+maxZ+1)/2d;}
        /** Coordinates are centers of facade cells, with u left-to-right as seen by the audience. */
        public Point at(int u,int v,int depth){
            if(u<0||u>=width()||v<0||v>=height()||depth<0||depth>=depth())throw new IllegalArgumentException("Cell outside stage");
            int x,z;
            switch(facing){case NORTH->{x=maxX-u;z=minZ+depth;}case SOUTH->{x=minX+u;z=maxZ-depth;}case WEST->{x=minX+depth;z=minZ+u;}case EAST->{x=maxX-depth;z=maxZ-u;}default->throw new IllegalStateException();}
            return new Point(x+.5,minY+v+.5,z+.5);
        }
        Stage geometry(int a,int b,int c,int d,int e,int f,Facing direction,Point anchor){if((markers.hasAny()||!exclusions.isEmpty())&&(a!=minX||b!=minY||c!=minZ||d!=maxX||e!=maxY||f!=maxZ))throw new IllegalArgumentException("Clear saved projection markers/exclusions before changing stage bounds.");return new Stage(name,worldKey,dimension,a,b,c,d,e,f,direction,viewer,anchor,warp,List.of(),watchRadius,projection,mapping,markers,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage copyTo(String newName,String newScope,String newDimension,int dx,int dy,int dz){
            // Translate every world-space component together; UVs, projection
            // scale/rotation, offsets and directional facing remain identical.
            List<Facade> points=facade.stream().map(f->new Facade(f.x()+dx,f.y()+dy,f.z()+dz,f.u(),f.v())).toList();
            Projection p=projection.droneAnchor()==null?projection:projection.droneAnchor(projection.droneAnchor().move(dx,dy,dz));
            return new Stage(newName,newScope,newDimension,minX+dx,minY+dy,minZ+dz,maxX+dx,maxY+dy,maxZ+dz,facing,
                viewer==null?null:viewer.move(dx,dy,dz),center.move(dx,dy,dz),warp,points,watchRadius,p,mapping==null?null:mapping.translated(dx,dy,dz),markers,darkFill,preshow,upperWarp,sideViewer==null?null:sideViewer.move(dx,dy,dz),exclusions);
        }
        Stage withMapping(SurveyMapping value){if((markers.hasAny()||!exclusions.isEmpty())&&mapping!=null&&!mapping.compatibleAnchor(value))throw new IllegalArgumentException("Clear markers/exclusions before changing survey anchor.");return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,value,markers,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage withViewer(Point p){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,p,center,warp,facade,watchRadius,projection,mapping,markers,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage withCenter(Point p){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,p,warp,facade,watchRadius,projection,mapping,markers,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage withWarp(String value){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,value,facade,watchRadius,projection,mapping,markers,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage withWatchRadius(int radius){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,radius,projection,mapping,markers,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage withFacade(List<Facade> samples){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,samples,watchRadius,projection,mapping,markers,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage withProjection(Projection p){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,p,mapping,markers,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage withMarkers(TowerProjectionMarkers.Mask value){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,mapping,value,darkFill,preshow,upperWarp,sideViewer,exclusions);}
        Stage withDarkFill(boolean value){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,mapping,markers,value,preshow,upperWarp,sideViewer,exclusions);}
        Stage withPreshow(boolean value){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,mapping,markers,darkFill,value,upperWarp,sideViewer,exclusions);}
        Stage withUpperWarp(TowerUpperProjectionWarp.Settings value){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,mapping,markers,darkFill,preshow,value,sideViewer,exclusions);}
        Stage withSideViewer(Point value){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,mapping,markers,darkFill,preshow,upperWarp,value,exclusions);}
        Stage withExclusions(List<TowerProjectionExclusions.Region> value){return new Stage(name,worldKey,dimension,minX,minY,minZ,maxX,maxY,maxZ,facing,viewer,center,warp,facade,watchRadius,projection,mapping,markers,darkFill,preshow,upperWarp,sideViewer,value);}
        boolean excluded(int x,int y,int z,int nx,int ny,int nz){return TowerProjectionExclusions.excludes(exclusions,x-minX,y-minY,z-minZ,TowerProjectionExclusions.face(nx,ny,nz))||TowerProjectionMarkers.excludes(markers,maxX-minX+1,height(),maxZ-minZ+1,x-minX,y-minY,z-minZ);}
    }
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-stages.json");
    private static final Path LAST_PLAYED_FILE=FILE.resolveSibling("party-night-show-last-played.json");
    private static Stage lastPlayed;
    private static boolean stageFileUnreadable;
    private static final JsonArray unreadStages=new JsonArray();
    private static final Path EXPORT=FabricLoader.getInstance().getConfigDir().resolve("party-night-show-exports");
    private static final Map<String,Stage> stages=new LinkedHashMap<>();
    private static final Map<String,String> selected=new HashMap<>();
    private static boolean loaded;
    private static String previewName="",silhouetteName="",actualOutlineName="";
    private static Object previewWorld,silhouetteWorld,actualOutlineWorld;
    private static List<PartyNightShow.ScanEdge> actualOutline=List.of();
    private static Scan scan;
    private static MarkerScan markerScan;
    private static List<TowerProjectionMarkers.Seed> markerPreview=List.of(),seaMarkerPreview=List.of();private static Stage markerPreviewStage;private static Object markerPreviewWorld;
    private static String excludePreviewName="";private static Object excludePreviewWorld;
    private record ExclusionSelection(Stage stage,Object level,BlockPos first,BlockPos second,int face){}
    private static ExclusionSelection exclusionSelection;

    private static final int MAX_FACADE=4096;
    private static final class Scan{
        final Stage stage;final Object world;final TowerSurveyModel.WorldView survey;final int stride,cols,rows,total;final ArrayList<Facade> found=new ArrayList<>();
        int cursor,unloaded;
        Scan(Stage s,Object world,TowerSurveyModel.WorldView survey){this.stage=s;this.world=world;this.survey=survey;int step=1;while(((s.width()+step-1)/step)*((s.height()+step-1)/step)>MAX_FACADE)step++;stride=step;cols=(s.width()+step-1)/step;rows=(s.height()+step-1)/step;total=cols*rows;}
    }
    private PartyNightShowSetup(){}
    static String dimension(){var c=Minecraft.getInstance();return c.level==null?"":c.level.dimension().toString();}
    private static Object lastScopeConnection;
    private static String lastRemoteServer="";
    static String scope(){var c=Minecraft.getInstance();String server;
        if(c.getSingleplayerServer()!=null)server="local:"+c.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString();
        else if(c.getCurrentServer()!=null){server=c.getCurrentServer().ip.toLowerCase(Locale.ROOT);if(c.getConnection()!=null){lastScopeConnection=c.getConnection();lastRemoteServer=server;}}
        else if(c.getConnection()!=null&&c.getConnection()==lastScopeConnection&&!lastRemoteServer.isBlank())server=lastRemoteServer;
        else server="local";
        return server+"|"+dimension();
    }
    private static String key(String world,String name){return world+"|"+name.toLowerCase(Locale.ROOT);}
    private static JsonArray point(Point p){var a=new JsonArray();a.add(p.x());a.add(p.y());a.add(p.z());return a;}
    private static Point point(JsonElement value){var a=value.getAsJsonArray();if(a.size()!=3)throw new IllegalArgumentException("Invalid point");return new Point(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());}
    static JsonObject encodeStage(Stage s){
        var j=new JsonObject();j.addProperty("name",s.name());j.addProperty("dimension",s.dimension());j.addProperty("facing",s.facing().name());
        j.add("min",point(new Point(s.minX(),s.minY(),s.minZ())));j.add("max",point(new Point(s.maxX(),s.maxY(),s.maxZ())));
        j.add("center",point(s.center()));if(s.viewer()!=null)j.add("viewer",point(s.viewer()));j.addProperty("warp",s.warp());j.addProperty("watchRadius",s.watchRadius());var alignment=new JsonObject();alignment.addProperty("scale",s.projection().scale());alignment.addProperty("shiftX",s.projection().shiftX());alignment.addProperty("shiftY",s.projection().shiftY());alignment.addProperty("depth",s.projection().depth());if(s.projection().angle()!=null)alignment.addProperty("angle",s.projection().angle());alignment.addProperty("smooth",s.projection().smooth());if(s.projection().droneAnchor()!=null)alignment.add("droneAnchor",point(s.projection().droneAnchor()));alignment.addProperty("droneSize",s.projection().droneSize());alignment.addProperty("droneSpread",s.projection().droneSpread());alignment.addProperty("mirrored",s.projection().mirrored());alignment.addProperty("opacity",s.projection().opacity());if(s.projection().fit()!=null){var f=s.projection().fit();var r=f.rect();var jfit=new JsonObject();jfit.addProperty("left",r.left());jfit.addProperty("bottom",r.bottom());jfit.addProperty("width",r.width());jfit.addProperty("height",r.height());jfit.addProperty("previousScale",f.previousScale());jfit.addProperty("previousShiftX",f.previousShiftX());jfit.addProperty("previousShiftY",f.previousShiftY());if(f.previousAngle()!=null)jfit.addProperty("previousAngle",f.previousAngle());jfit.addProperty("previousSmooth",f.previousSmooth());alignment.add("fit",jfit);}if(s.projection().perspective()!=null){var p=s.projection().perspective();var q=new JsonObject();q.addProperty("yaw",p.yaw());q.addProperty("pitch",p.pitch());q.addProperty("eyeHeight",p.eyeHeight());q.addProperty("left",p.left());q.addProperty("bottom",p.bottom());q.addProperty("width",p.width());q.addProperty("height",p.height());if(p.dronePlane()!=null)q.addProperty("dronePlane",p.dronePlane());var grid=new JsonArray();for(var uv:p.grid()){var a=new JsonArray();a.add(uv.u());a.add(uv.v());grid.add(a);}q.add("grid",grid);alignment.add("perspective",q);}if(s.projection().hybrid()!=null){var h=s.projection().hybrid();var q=new JsonObject();q.addProperty("elevatedEye",h.elevatedEye());q.addProperty("maxExtraCells",h.maxExtraCells());q.addProperty("fillGain",h.fillGain());q.addProperty("partialShapes",h.partialShapes());if(h.dronePlane()!=null)q.addProperty("dronePlane",h.dronePlane());alignment.add("hybrid",q);}if(s.projection().lowerLight()!=null){var l=s.projection().lowerLight();var q=new JsonObject();q.addProperty("start",l.start());q.addProperty("opacityGain",l.opacityGain());q.addProperty("brightnessGain",l.brightnessGain());alignment.add("lowerLight",q);}j.add("projection",alignment);
        StringJoiner packed=new StringJoiner(",");
        for(var f:s.facade()){int d=switch(s.facing()){case NORTH->f.z()-s.minZ();case SOUTH->s.maxZ()-f.z();case WEST->f.x()-s.minX();case EAST->s.maxX()-f.x();};
            packed.add(Integer.toString((d*s.height()+f.v())*s.width()+f.u(),36));}
        j.addProperty("facade",packed.toString());if(!s.exclusions().isEmpty())j.add("projectionExclusions",TowerProjectionExclusions.encode(s.exclusions()));if(s.sideViewer()!=null)j.add("projectionSideViewer",point(s.sideViewer()));if(s.preshow())j.addProperty("preshowLighting",true);if(s.upperWarp()!=null){var u=s.upperWarp();var q=new JsonObject();q.addProperty("amount",u.amount());q.addProperty("startU",u.startU());q.addProperty("peakU",u.peakU());q.addProperty("endU",u.endU());q.addProperty("fullUntil",u.fullUntil());q.addProperty("fadeUntil",u.fadeUntil());j.add("upperWarp",q);}if(s.darkFill())j.addProperty("projectionDarkFill",true);if(s.markers().hasAny()||s.markers().radius()!=4){j.addProperty("projectionMarkersRadius",s.markers().radius());j.addProperty("projectionMarkers",s.markers().packed());j.addProperty("projectionMarkersOnly",s.markers().only());if(!s.markers().outside().isEmpty())j.addProperty("projectionMarkersOutside",TowerProjectionMarkers.encodeSeeds(s.markers().outside()));if(!s.markers().sea().isEmpty())j.addProperty("projectionSeaMarkers",TowerProjectionMarkers.encodeSeeds(s.markers().sea()));}return j;
    }
    /** Local save/export only. Relay stage payloads do not disclose survey provenance. */
    private static JsonObject encodeSavedStage(Stage s){
        var j=encodeStage(s);var m=s.mapping();
        if(m!=null){var x=new JsonObject();x.addProperty("dx",m.dx());x.addProperty("dy",m.dy());x.addProperty("dz",m.dz());x.addProperty("sourceHash",m.sourceHash());x.addProperty("sourceDimension",m.sourceDimension());j.add("surveyMapping",x);}
        return j;
    }
    private static int integral(double n){if(n!=Math.rint(n)||Math.abs(n)>30_000_000)throw new IllegalArgumentException("Nonintegral bound");return (int)n;}
    static Stage decodeStage(JsonObject data){return decode(data,scope());}
    private static Stage decode(JsonObject data,String world){
        Point min=point(data.get("min")),max=point(data.get("max"));Facing facing=Facing.valueOf(data.get("facing").getAsString());
        Stage s=new Stage(data.get("name").getAsString(),world,data.get("dimension").getAsString(),integral(min.x()),integral(min.y()),integral(min.z()),integral(max.x()),integral(max.y()),integral(max.z()),facing,
            data.has("viewer")?point(data.get("viewer")):null,data.has("center")?point(data.get("center")):null,data.has("warp")?data.get("warp").getAsString():"",List.of(),data.has("watchRadius")?data.get("watchRadius").getAsInt():32);
        if(data.has("projection")&&data.get("projection").isJsonObject()){var p=data.getAsJsonObject("projection");s=s.withProjection(new Projection(p.get("scale").getAsDouble(),p.get("shiftX").getAsDouble(),p.get("shiftY").getAsDouble(),p.get("depth").getAsDouble(),p.has("angle")&&!p.get("angle").isJsonNull()?p.get("angle").getAsDouble():null,p.has("smooth")&&p.get("smooth").getAsBoolean(),p.has("droneAnchor")?point(p.get("droneAnchor")):null,p.has("droneSize")?p.get("droneSize").getAsDouble():1.35,p.has("droneSpread")?p.get("droneSpread").getAsDouble():1.15,p.has("mirrored")&&p.get("mirrored").getAsBoolean(),p.has("opacity")?p.get("opacity").getAsDouble():TowerProjectionLight.DEFAULT_OPACITY,readFit(p),readPerspective(p),readHybrid(p),readLowerLight(p)));}
        String packed=data.has("facade")?data.get("facade").getAsString():"";
        if(packed.length()>32768)throw new IllegalArgumentException("Facade data too large");
        ArrayList<Facade> list=new ArrayList<>();if(!packed.isBlank())for(String item:packed.split(",",-1)){
            if(list.size()>=MAX_FACADE||!item.matches("[0-9a-z]{1,6}"))throw new IllegalArgumentException("Invalid facade encoding");
            int code=Integer.parseInt(item,36),u=code%s.width(),v=code/s.width()%s.height(),d=code/s.width()/s.height();Point p=s.at(u,v,d);
            list.add(new Facade((int)Math.floor(p.x()),(int)Math.floor(p.y()),(int)Math.floor(p.z()),u,v));
        }s=s.withFacade(list);
        if(data.has("surveyMapping")&&data.get("surveyMapping").isJsonObject()){var m=data.getAsJsonObject("surveyMapping");s=s.withMapping(new SurveyMapping(m.get("dx").getAsInt(),m.get("dy").getAsInt(),m.get("dz").getAsInt(),m.has("sourceHash")?m.get("sourceHash").getAsString():"",m.has("sourceDimension")?m.get("sourceDimension").getAsString():""));}
        if(data.has("projectionSideViewer"))s=s.withSideViewer(point(data.get("projectionSideViewer")));
        if(data.has("projectionExclusions"))s=s.withExclusions(TowerProjectionExclusions.decode(data.get("projectionExclusions"),s.maxX()-s.minX()+1,s.height(),s.maxZ()-s.minZ()+1));
        if(data.has("upperWarp")){var u=data.getAsJsonObject("upperWarp");s=s.withUpperWarp(new TowerUpperProjectionWarp.Settings(u.get("amount").getAsDouble(),u.get("startU").getAsDouble(),u.get("peakU").getAsDouble(),u.get("endU").getAsDouble(),u.get("fullUntil").getAsDouble(),u.get("fadeUntil").getAsDouble()));}
        if(data.has("preshowLighting"))s=s.withPreshow(data.get("preshowLighting").getAsBoolean());
        if(data.has("projectionDarkFill"))s=s.withDarkFill(data.get("projectionDarkFill").getAsBoolean());
        if(data.has("projectionMarkers")||data.has("projectionMarkersOutside")||data.has("projectionSeaMarkers")){
            int w=s.maxX()-s.minX()+1,h=s.height(),d=s.maxZ()-s.minZ()+1;
            var old=TowerProjectionMarkers.decode(data.has("projectionMarkers")?data.get("projectionMarkers").getAsString():"",data.has("projectionMarkersOnly")&&data.get("projectionMarkersOnly").getAsBoolean(),data.has("projectionMarkersRadius")?data.get("projectionMarkersRadius").getAsInt():4,w,h,d);
            s=s.withMarkers(new TowerProjectionMarkers.Mask(old.positions(),old.only(),old.radius(),TowerProjectionMarkers.decodeSeeds(data.has("projectionMarkersOutside")?data.get("projectionMarkersOutside").getAsString():""),TowerProjectionMarkers.decodeSeeds(data.has("projectionSeaMarkers")?data.get("projectionSeaMarkers").getAsString():"")));
        }
        return s;
    }
    private static void load(){
        if(loaded)return;loaded=true;
        try{if(Files.isRegularFile(FILE)){JsonObject root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            if(root.has("selected"))for(var e:root.getAsJsonObject("selected").entrySet())selected.put(e.getKey(),e.getValue().getAsString());
            for(var element:root.getAsJsonArray("stages")){
                if(stages.size()>=64){unreadStages.add(element.deepCopy());continue;}
                try{var j=element.getAsJsonObject();String world=j.get("world").getAsString();Stage s=decode(j,world);stages.put(key(world,s.name()),s);}
                catch(RuntimeException ignored){unreadStages.add(element.deepCopy());}
            }
        }}catch(Exception ignored){stageFileUnreadable=true;}
        try{if(Files.isRegularFile(LAST_PLAYED_FILE)&&Files.size(LAST_PLAYED_FILE)<2_000_000){var j=JsonParser.parseString(Files.readString(LAST_PLAYED_FILE)).getAsJsonObject();lastPlayed=decode(j,j.get("world").getAsString());}}catch(Exception ignored){}
    }
    static void preserveAfterPlayback(Stage stage){if(stage==null)return;load();String k=key(stage.worldKey(),stage.name());if(!stages.containsKey(k)&&stage.worldKey().equals(scope()))try{commit(stage,false);}catch(Exception ignored){} }
    static void rememberPlayed(Stage stage){
        if(stage==null)return;load();lastPlayed=stage;
        try{JsonObject j=encodeSavedStage(stage);j.addProperty("world",stage.worldKey());Files.createDirectories(LAST_PLAYED_FILE.getParent());Path tmp=LAST_PLAYED_FILE.resolveSibling(LAST_PLAYED_FILE.getFileName()+".tmp");Files.writeString(tmp,j.toString());
            try{Files.move(tmp,LAST_PLAYED_FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,LAST_PLAYED_FILE,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ignored){}
    }
    private static void save() throws Exception{
        if(stageFileUnreadable)throw new IOException("Existing Tower stage file cannot be read; preserved instead of overwriting it.");
        var data=new JsonObject();var choices=new JsonObject();selected.forEach(choices::addProperty);data.add("selected",choices);
        JsonArray all=new JsonArray();for(Stage s:stages.values()){var j=encodeSavedStage(s);j.addProperty("world",s.worldKey());all.add(j);}for(var invalid:unreadStages)all.add(invalid.deepCopy());data.add("stages",all);
        Files.createDirectories(FILE.getParent());Path tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,data.toString());
        try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
    }
    static Stage current(){load();String world=scope();String name=selected.get(world);if(name==null&&lastPlayed!=null&&lastPlayed.worldKey().equals(world))name=lastPlayed.name();return named(name);}
    static Stage named(String name){load();if(name==null)return null;String scope=scope();Stage saved=stages.get(key(scope,name));
        // Restore a missing same-world last-played entry only; never replace deliberate geometry edits.
        if(saved==null&&lastPlayed!=null&&lastPlayed.worldKey().equals(scope)&&lastPlayed.name().equalsIgnoreCase(name)){try{commit(lastPlayed,false);saved=lastPlayed;}catch(Exception ignored){}}
        return saved;
    }
    static List<String> names(){load();return stages.values().stream().filter(s->s.worldKey().equals(scope())).map(Stage::name).toList();}
    static List<String> ashowNames(){
        var names=new ArrayList<>(names());if(lastPlayed!=null&&lastPlayed.worldKey().equals(scope())&&names.stream().noneMatch(n->n.equalsIgnoreCase(lastPlayed.name())))names.add(lastPlayed.name());return List.copyOf(names);
    }
    static List<String> ashowPreviewNames(){
        var out=new LinkedHashSet<String>();var level=Minecraft.getInstance().level;
        if(level!=null&&previewWorld==level&&!previewName.isBlank())out.add(previewName);
        if(level!=null&&silhouetteWorld==level&&!silhouetteName.isBlank())out.add(silhouetteName);
        if(level!=null&&actualOutlineWorld==level&&!actualOutlineName.isBlank()&&!actualOutline.isEmpty())out.add(actualOutlineName);
        return List.copyOf(out);
    }
    static boolean ashowHidePreview(String name){
        boolean stopped=false;var level=Minecraft.getInstance().level;if(level==null)return false;
        if(previewWorld==level&&previewName.equalsIgnoreCase(name)){previewName="";previewWorld=null;stopped=true;}
        if(silhouetteWorld==level&&silhouetteName.equalsIgnoreCase(name)){silhouetteName="";silhouetteWorld=null;stopped=true;}
        if(actualOutlineWorld==level&&actualOutlineName.equalsIgnoreCase(name)){actualOutline=List.of();actualOutlineWorld=null;actualOutlineName="";stopped=true;}
        return stopped;
    }
    private static int say(FabricClientCommandSource src,String text,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+text));return ok?1:0;}
    private static void notice(String msg){var p=Minecraft.getInstance().player;if(p!=null)p.sendSystemMessage(Component.literal("§e[Night Show] "+msg));}
    private static BlockPos looked(){
        var c=Minecraft.getInstance();if(c.player==null)throw new IllegalStateException("Join the world first.");
        if(TowerSurveyEditor.surveyView()!=null){BlockPos hit=TowerSurveyEditor.lookedSurvey();if(hit==null)throw new IllegalArgumentException("Aim at a retained hologram block within 512 blocks, or use /amap show pos1feet / pos2feet.");return hit;}
        if(c.hitResult instanceof BlockHitResult hit&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)return hit.getBlockPos();
        var distant=c.player.pick(256d,1f,false);
        if(distant instanceof BlockHitResult hit&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)return hit.getBlockPos();
        return c.player.blockPosition();
    }
    private static SurveyMapping mappingFor(TowerSurveyModel.WorldView view){
        if(view==null)return null;var model=view.model();var src=model.source;
        return new SurveyMapping(model.minX-view.ox(),model.minY-view.oy(),model.minZ-view.oz(),src==null?"":src.scopeHash(),src==null?"":src.dimension());
    }
    private static boolean insideSurvey(Stage s,TowerSurveyModel.WorldView view){
        var m=view.model();return s.minX()>=view.ox()&&s.minY()>=view.oy()&&s.minZ()>=view.oz()&&s.maxX()<view.ox()+m.width&&s.maxY()<view.oy()+m.height&&s.maxZ()<view.oz()+m.depth;
    }
    private static void ensureMapping(Stage s){
        var view=TowerSurveyEditor.surveyView();if(view!=null&&s.mapping()!=null&&!s.mapping().compatibleAnchor(mappingFor(view)))
            throw new IllegalArgumentException("This stage uses a different survey anchor. Restore that anchor or set pos1/surveybounds again for this visible model.");
    }
    private static String surveyAnchorWarning(){var view=TowerSurveyEditor.surveyView();return view!=null?" Imported survey active; corner selection and facade scan save its original-coordinate mapping. Legacy survey source scope may be unknown.":"";}
    private static Facing inferFacing(){var p=Minecraft.getInstance().player;if(p==null)return Facing.NORTH;return switch(p.getDirection()){case NORTH->Facing.SOUTH;case SOUTH->Facing.NORTH;case EAST->Facing.WEST;case WEST->Facing.EAST;default->Facing.NORTH;};}
    private static Stage require(String name){Stage s=name==null||name.isBlank()?current():named(name);if(s==null)throw new IllegalArgumentException("Select a stage with /amap show use <name> first.");return s;}
    private static void commit(Stage s,boolean outline) throws Exception{
        String k=key(s.worldKey(),s.name());Stage old=stages.put(k,s);String before=selected.put(s.worldKey(),s.name());
        try{save();}catch(Exception e){if(old==null)stages.remove(k);else stages.put(k,old);if(before==null)selected.remove(s.worldKey());else selected.put(s.worldKey(),before);throw e;}
        actualOutline=List.of();actualOutlineWorld=null;actualOutlineName="";
        if(outline&&!silhouetteActive(s)){previewName=s.name();previewWorld=Minecraft.getInstance().level;}
    }
    private static int create(String name,FabricClientCommandSource src){
        try{load();var c=Minecraft.getInstance();if(c.level==null||c.player==null)throw new IllegalStateException("Join the world first.");if(named(name)!=null)throw new IllegalArgumentException("Stage already exists in this world.");if(stages.size()>=64)throw new IllegalArgumentException("Too many saved stages");
            BlockPos p=looked();Stage s=new Stage(name,scope(),dimension(),p.getX(),p.getY(),p.getZ(),p.getX(),p.getY(),p.getZ(),inferFacing(),null,null,"",List.of());
            s=s.withMapping(mappingFor(TowerSurveyEditor.surveyView()));commit(s,true);return say(src,"Created "+name+". Use pos1 and pos2 for opposite corners, then facing."+surveyAnchorWarning(),true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int update(String name,FabricClientCommandSource src,java.util.function.UnaryOperator<Stage> fn){
        try{Stage s=fn.apply(require(name));commit(s,true);return say(src,"Stage "+s.name()+": "+s.width()+" wide × "+s.height()+" high × "+s.depth()+" deep. Facing "+s.facing().name().toLowerCase(Locale.ROOT)+"."+surveyAnchorWarning(),true);}
        catch(Exception e){return say(src,e.getMessage()==null?"Could not save stage.":e.getMessage(),false);}
    }
    private static Stage remapGeometry(Stage old,Stage next,SurveyMapping mapping){
        var prior=old.mapping();
        if(prior!=null&&mapping!=null&&mapping.compatibleAnchor(prior))mapping=mapping.preferKnown(prior);
        if(prior!=null&&mapping!=null&&!prior.compatibleAnchor(mapping)){
            if(!prior.sourceHash().isEmpty()&&prior.sourceHash().equals(mapping.sourceHash())&&prior.sourceDimension().equals(mapping.sourceDimension())){
                int dx=prior.dx()-mapping.dx(),dy=prior.dy()-mapping.dy(),dz=prior.dz()-mapping.dz();
                next=next.withViewer(old.viewer()==null?null:old.viewer().move(dx,dy,dz));
                if(old.projection().droneAnchor()!=null)next=next.withProjection(next.projection().droneAnchor(old.projection().droneAnchor().move(dx,dy,dz)));
            }else next=next.withViewer(null).withProjection(next.projection().droneAnchor(null));
        }
        return next.withMapping(mapping);
    }
    private static Stage corners(Stage s,boolean first,boolean atFeet){
        var player=Minecraft.getInstance().player;if(player==null)throw new IllegalStateException("Join the world first.");
        BlockPos p=atFeet?player.blockPosition():looked();int x=p.getX(),y=p.getY(),z=p.getZ();
        if(first)return remapGeometry(s,s.geometry(x,y,z,x,y,z,s.facing(),null),mappingFor(TowerSurveyEditor.surveyView()));
        ensureMapping(s);Stage next=s.geometry(Math.min(x,s.minX()),Math.min(y,s.minY()),Math.min(z,s.minZ()),Math.max(x,s.minX()),Math.max(y,s.minY()),Math.max(z,s.minZ()),s.facing(),null);
        var view=TowerSurveyEditor.surveyView();return view!=null&&insideSurvey(next,view)?next.withMapping(mappingFor(view).preferKnown(next.mapping())):next;
    }
    private static int surveyBounds(String name,FabricClientCommandSource src){return surveyBounds(name,src,0,0,0);}
    private static int surveyBounds(String name,FabricClientCommandSource src,int width,int height,int depth){
        try{if(PartyNightShow.active())return say(src,"Stop the show before changing stage geometry.",false);
            var view=TowerSurveyEditor.surveyView();if(view==null)return say(src,"Show your imported survey in a private singleplayer world first.",false);
            Stage old=require(name);TowerSurveyModel.Bounds b;
            if(width>0){
                BlockPos hit=TowerSurveyEditor.lookedSurvey();
                if(hit==null)return say(src,"Aim at the middle-height FRONT of the retained tower within 512 blocks first.",false);
                int x=hit.getX(),y=hit.getY()-(height-1)/2,z=hit.getZ(),X=x,Z=z;
                switch(old.facing()){
                    case NORTH->{x-=width/2;X=x+width-1;Z=z+depth-1;}
                    case SOUTH->{x-=width/2;X=x+width-1;z-=depth-1;}
                    case WEST->{z-=width/2;Z=z+width-1;X=x+depth-1;}
                    case EAST->{z-=width/2;Z=z+width-1;x-=depth-1;}
                }
                b=view.retainedBoundsWithin(x,y,z,X,y+height-1,Z);
            }else b=view.retainedBounds();
            if(b==null)return say(src,"No retained solid blocks in the selected survey volume.",false);
            var a=b.min();var z=b.max();
            // Only this deliberate command changes the selected stage; no edits
            // to the survey, world, or any other stage. Existing stage limits apply.
            Stage next=remapGeometry(old,old.geometry(a.x(),a.y(),a.z(),z.x(),z.y(),z.z(),old.facing(),null),mappingFor(view));
            commit(next,true);
            return say(src,"Set "+next.name()+" to retained survey solids: "+next.width()+" × "+next.height()+" × "+next.depth()+". Scan again after changing the bounds. Surrounding hologram blocks are unchanged. For a Tower-only box use /amap show surveybounds "+next.name()+" crop <width> <height> <depth>, or pos1/pos2."+surveyAnchorWarning(),true);
        }catch(Exception e){return say(src,(e.getMessage()==null?"Could not set survey bounds.":e.getMessage())+" Use pos1/pos2 or pos1feet/pos2feet for smaller bounds.",false);}
    }
    private static Stage move(Stage s,String direction,int n){ensureMapping(s);
        int x=0,y=0,z=0;Facing f=s.facing();
        switch(direction){case "forward"->{x=f.dx()*n;z=f.dz()*n;}case "backward"->{x=-f.dx()*n;z=-f.dz()*n;}case "left"->{x=-f.dz()*n;z=f.dx()*n;}case "right"->{x=f.dz()*n;z=-f.dx()*n;}case "up"->y=n;case "down"->y=-n;default->throw new IllegalArgumentException("Unknown direction");}
        return s.geometry(s.minX()+x,s.minY()+y,s.minZ()+z,s.maxX()+x,s.maxY()+y,s.maxZ()+z,f,s.center().move(x,y,z));
    }
    private static Stage expand(Stage s,String axis,int n){ensureMapping(s);
        int x=s.minX(),y=s.minY(),z=s.minZ(),X=s.maxX(),Y=s.maxY(),Z=s.maxZ();Facing f=s.facing();
        switch(axis){
            case "width"->{if(f.dx()==0){x-=n;X+=n;}else{z-=n;Z+=n;}}
            case "height","top"->Y+=n;
            case "bottom"->y-=n;
            case "depth"->{switch(f){case NORTH->Z+=n;case SOUTH->z-=n;case EAST->x-=n;case WEST->X+=n;}}
            default->throw new IllegalArgumentException("Unknown axis");
        }
        return s.geometry(x,y,z,X,Y,Z,f,null);
    }
    private static Stage resize(Stage s,int width,int height,int depth){ensureMapping(s);
        int sx=s.facing().dx()==0?width:depth,sz=s.facing().dx()==0?depth:width;
        int x=(int)Math.floor((s.minX()+s.maxX()+1.0-sx)/2),z=(int)Math.floor((s.minZ()+s.maxZ()+1.0-sz)/2);
        return s.geometry(x,s.minY(),z,x+sx-1,s.minY()+height-1,z+sz-1,s.facing(),null);
    }
    private static boolean silhouetteActive(Stage s){return s!=null&&silhouetteWorld==Minecraft.getInstance().level&&silhouetteName.equalsIgnoreCase(s.name());}
    static void hideAlignmentOutline(){excludePreviewName="";excludePreviewWorld=null;silhouetteName="";silhouetteWorld=null;actualOutline=List.of();actualOutlineWorld=null;actualOutlineName="";}
    private static int silhouette(String name,FabricClientCommandSource src){
        try{if(PartyNightShow.active())return say(src,"Stop the show before calibrating.",false);Stage s=require(name);
            if(silhouetteActive(s)){hideAlignmentOutline();return say(src,"Tower silhouette hidden.",true);}
            if(s.width()<2||s.height()<2)return say(src,"Set a rough box first: /amap show resize <width> <height> <depth> "+s.name(),false);
            hideAlignmentOutline();previewName="";previewWorld=null;silhouetteName=s.name();silhouetteWorld=Minecraft.getInstance().level;
            selected.put(s.worldKey(),s.name());PartyNightShow.hideProjectionPreview();
            return say(src,"Tower-shaped alignment outline enabled. Align from the audience, then move, resize, scale or rotate it. This is a preview only.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int rotateProjection(String name,FabricClientCommandSource src,double degrees){
        try{Stage s=require(name);Double old=s.projection().angle();
            double from=old==null?Math.toDegrees(Math.atan2(s.facing().dx(),-s.facing().dz())):old;
            double angle=NightShowSilhouette.rotate(from,degrees);
            int result=projectionUpdate(s.name(),src,p->p.angle(angle));
            if(result>0&&!silhouetteActive(s))silhouette(s.name(),src);
            return result;
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int preview(String name,FabricClientCommandSource src){
        try{Stage s=require(name);hideAlignmentOutline();selected.put(s.worldKey(),s.name());previewName=s.name();previewWorld=Minecraft.getInstance().level;return say(src,"Stage outline visible for "+s.name()+". /amap show hide to dismiss.",true);}
        catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int use(String name,FabricClientCommandSource src){
        try{Stage s=require(name);commit(s,true);return say(src,"Selected stage "+s.name()+".",true);}catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int clear(String name,FabricClientCommandSource src){
        try{Stage s=require(name);String k=key(s.worldKey(),s.name());stages.remove(k);String before=selected.get(s.worldKey());boolean was=s.name().equalsIgnoreCase(before==null?"":before);if(was)selected.remove(s.worldKey());
            try{save();}catch(Exception e){stages.put(k,s);if(was)selected.put(s.worldKey(),before);throw e;}
            if(lastPlayed!=null&&lastPlayed.worldKey().equals(s.worldKey())&&lastPlayed.name().equalsIgnoreCase(s.name())){lastPlayed=null;try{Files.deleteIfExists(LAST_PLAYED_FILE);}catch(Exception ignored){}}if(previewName.equalsIgnoreCase(s.name()))previewName="";if(silhouetteActive(s))hideAlignmentOutline();PartyNightShowHideArea.forget(s);return say(src,"Removed stage "+s.name()+". World unchanged.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static Point feet(){var p=Minecraft.getInstance().player;if(p==null)throw new IllegalStateException("Join the world first.");return new Point(p.getX(),p.getY(),p.getZ());}
    private static int startScan(String name,FabricClientCommandSource src){
        try{if(scan!=null)throw new IllegalArgumentException("A facade scan is already running.");var c=Minecraft.getInstance();if(c.level==null)throw new IllegalStateException("Join the world first.");Stage s=require(name);ensureMapping(s);var survey=TowerSurveyEditor.surveyView();scan=new Scan(s,c.level,survey);return say(src,"Scanning front facade from "+s.facing().name().toLowerCase(Locale.ROOT)+(survey==null?". Only loaded world blocks will be sampled.":". Using retained imported hologram blocks, NOT terrain."+surveyAnchorWarning()),true);}catch(Exception e){return say(src,e.getMessage(),false);}
    }
    public static void tick(){
        TowerAreaSurvey.tick();TowerSurveyOverlay.tick();PartyNightShowHideArea.tick();var c=Minecraft.getInstance();if(c.level!=previewWorld)previewName="";if(c.level!=silhouetteWorld){silhouetteName="";silhouetteWorld=null;}if(c.level!=actualOutlineWorld){actualOutline=List.of();actualOutlineWorld=null;actualOutlineName="";}
        tickMarkers(c);tickMarkerCleanup(c);tickProjectionPaint(c);if(scan==null)return;Scan active=scan;
        if(c.level==null||c.level!=active.world||named(active.stage.name())!=active.stage||active.survey!=null&&!TowerSurveyEditor.surveyUnchanged(active.survey)){scan=null;notice("Facade scan cancelled because the world, stage or imported survey/anchor changed.");return;}
        Stage s=active.stage;int budget=Math.max(1,Math.min(128,8192/s.depth()));
        while(budget-->0&&active.cursor<active.total){
            int i=active.cursor++,u=Math.min(s.width()-1,(i%active.cols)*active.stride),v=Math.min(s.height()-1,(i/active.cols)*active.stride);
            for(int d=0;d<s.depth();d++){
                Point p=s.at(u,v,d);var pos=BlockPos.containing(p.x(),p.y(),p.z());
                int sample;
                if(active.survey!=null)sample=active.survey.sample(pos.getX(),pos.getY(),pos.getZ());
                else sample=!c.level.hasChunkAt(pos)?-1:c.level.getBlockState(pos).isAir()?0:1;
                if(sample<0){active.unloaded++;break;}
                if(sample>0){active.found.add(new Facade(pos.getX(),pos.getY(),pos.getZ(),u,v));break;}
            }
        }
        if(active.cursor>=active.total){scan=null;try{
            if(active.survey!=null&&active.found.isEmpty()){notice("No retained hologram blocks found inside the selected stage. Existing facade kept; check bounds/anchor/facing.");return;}
            Stage next=s.withFacade(active.found);if(active.survey!=null)next=next.withMapping(mappingFor(active.survey).preferKnown(next.mapping()));commit(next,true);notice("Saved "+active.found.size()+" facade samples"+(active.survey!=null?" from imported hologram":"")+(active.unloaded>0?" • "+active.unloaded+" rays skipped in unknown/unloaded cells":"")+".");
        }catch(Exception e){notice("Could not save facade scan.");}}
    }
    private static int importStage(String filename,String newName,FabricClientCommandSource src){
        try{
            load();var c=Minecraft.getInstance();
            if(c.level==null||c.player==null||PartyNightShow.active())return say(src,"Join the intended world and stop the active show before importing.",false);
            if(!TowerStageImportPolicy.safeFile(filename))return say(src,"Use a plain .json filename in config/party-night-show-exports.",false);
            Path path=EXPORT.resolve(filename);
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>TowerStageImportPolicy.MAX_BYTES)return say(src,"Calibration file missing or too large in config/party-night-show-exports.",false);
            var data=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            if(!data.has("calibrationFormat")||data.get("calibrationFormat").getAsInt()!=1||!data.has("coordinateMode"))return say(src,"This import requires a scoped Tower calibration file (format 1).",false);
            if(newName!=null&&!newName.isBlank())data.addProperty("name",newName);
            Stage stage=decode(data,scope());var m=stage.mapping();
            if(m==null||!TowerStageImportPolicy.knownSource(m.sourceHash())||m.sourceDimension().isBlank())return say(src,"Calibration has no verified original survey identity.",false);
            String mode=data.get("coordinateMode").getAsString();var integrated=c.getSingleplayerServer();boolean privateWorld=integrated!=null&&!integrated.isPublished();
            if(!TowerStageImportPolicy.modeAllowed(mode,privateWorld,integrated==null&&c.getCurrentServer()!=null,m.original()))return say(src,"Wrong world for this calibration: use the local file in private singleplayer or original file on its source server.",false);
            if(!stage.dimension().equals(dimension()))return say(src,"Calibration dimension does not match this world.",false);
            if("local".equals(mode)){
                var view=TowerSurveyEditor.installedView();
                if(view==null||!insideSurvey(stage,view)||!m.compatibleAnchor(mappingFor(view))||!m.sourceHash().equals(mappingFor(view).sourceHash()))return say(src,"Restore the same imported/remembered survey placement in your private Tower world first; local anchor did not match.",false);
            }else if(!m.matchesDestination(TowerSurveyModel.hashScope(scope()))||!m.sourceDimension().equals(dimension()))return say(src,"This calibration belongs to a different original server or dimension.",false);
            if(named(stage.name())!=null)return say(src,"Stage already exists; use /amap show importstage "+filename+" <newname> to keep both.",false);
            if(stages.size()>=64)return say(src,"Stage limit reached; existing stages kept.",false);
            commit(stage,true);hideAlignmentOutline();PartyNightShow.hideProjectionPreview();return say(src,"Imported "+stage.name()+" in this world; original stages and files unchanged. Test /amap show projection frame 130 "+stage.name()+".",true);
        }catch(Exception e){return say(src,"Cannot import calibration: "+(e.getMessage()==null?"invalid file":e.getMessage()),false);}
    }
    private static int export(String name,FabricClientCommandSource src){
        try{Stage s=require(name);Files.createDirectories(EXPORT);Path file=EXPORT.resolve(s.name()+".json");
            var j=encodeSavedStage(s);var mapping=s.mapping();var mc=Minecraft.getInstance();if(mapping!=null&&!mapping.sourceHash().isBlank()&&!mapping.sourceDimension().isBlank()){boolean local=mc.getSingleplayerServer()!=null&&!mc.getSingleplayerServer().isPublished();if(local||mapping.original()&&mc.getCurrentServer()!=null){j.addProperty("calibrationFormat",1);j.addProperty("coordinateMode",local?"local":"original");}}JsonArray coords=new JsonArray();for(Facade f:s.facade()){JsonArray a=new JsonArray();for(int n:new int[]{f.x(),f.y(),f.z(),f.u(),f.v()})a.add(n);coords.add(a);}j.add("facadeCoordinatesXYZUV",coords);Files.writeString(file,new GsonBuilder().setPrettyPrinting().create().toJson(j));
            src.sendFeedback(Component.literal("§e"+s.name()+" ["+s.dimension()+"] • from "+s.minX()+" "+s.minY()+" "+s.minZ()+" to "+s.maxX()+" "+s.maxY()+" "+s.maxZ()+" • facing "+s.facing()));
            src.sendFeedback(Component.literal("§eCenter "+s.center().x()+" "+s.center().y()+" "+s.center().z()+" • viewer "+(s.viewer()==null?"not set":s.viewer().x()+" "+s.viewer().y()+" "+s.viewer().z())));
            src.sendFeedback(LocalFileChat.saved("§aExported "+s.facade().size()+" facade coordinates to ",file));return 1;
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int list(FabricClientCommandSource src){var n=names();if(n.isEmpty())return say(src,"No stages saved in this world. Try /amap show listall or /amap show recover last.",false);for(String name:n){var s=named(name);src.sendFeedback(Component.literal("§e"+name+" • "+s.width()+"×"+s.height()+"×"+s.depth()+" • "+s.facade().size()+" samples • warp "+(s.warp().isBlank()?"not set":s.warp())));}return n.size();}
    private static List<Stage> allSaved(){load();return stages.values().stream().sorted(Comparator.comparing(Stage::name,String.CASE_INSENSITIVE_ORDER).thenComparing(Stage::worldKey)).toList();}
    private static String scopeLabel(Stage s){
        String key=s.worldKey(),where=key;int divider=key.lastIndexOf('|');if(divider>=0)where=key.substring(0,divider);
        String label;
        if(where.startsWith("local:")){
            String folder="saved world";
            try{Path path=Path.of(where.substring(6)).getFileName();if(path!=null)folder=path.toString();}catch(RuntimeException ignored){}
            label="Singleplayer: "+folder;
        }else if(where.equals("local"))label="Local world";
        else label="Server: "+where;
        return label+" / "+s.dimension()+(scope().equals(key)?" (current)":" (other)");
    }
    private static String coordinates(Stage s){return "("+s.minX()+","+s.minY()+","+s.minZ()+") → ("+s.maxX()+","+s.maxY()+","+s.maxZ()+")";}
    private static int listAll(FabricClientCommandSource src){
        var all=allSaved();if(stageFileUnreadable)say(src,"Stage file cannot be read and will not be overwritten.",false);
        for(int i=0;i<all.size();i++){Stage st=all.get(i);src.sendFeedback(Component.literal("§e"+(i+1)+". "+st.name()+" • "+st.width()+"×"+st.height()+"×"+st.depth()+" • "+st.facade().size()+" facade samples • "+scopeLabel(st)+" • "+coordinates(st)+(st.mapping()==null?" • legacy coordinates":st.mapping().original()?" • original coordinates":" • auto-transfer offset "+st.mapping().dx()+","+st.mapping().dy()+","+st.mapping().dz())));}
        if(!all.isEmpty())src.sendFeedback(Component.literal("§bCopy without overwriting: /amap show copyfrom <number> <newname>"));
        if(lastPlayed!=null)src.sendFeedback(Component.literal("§bLast played: "+lastPlayed.name()+" • /amap show recover last"));
        if(unreadStages.size()>0)say(src,unreadStages.size()+" unreadable saved stage record(s) retained.",false);
        if(all.isEmpty()&&lastPlayed==null)return say(src,"No stage records or last-played backup found.",false);
        return all.size()+1;
    }
    private static void checkCopyDestination(String name){
        if(!name.matches("[A-Za-z0-9_-]{1,40}"))throw new IllegalArgumentException("Use a unique stage name (1–40 letters, digits, underscores or hyphens).");
        if(named(name)!=null)throw new IllegalArgumentException("A stage named "+name+" already exists here. Choose a different name; nothing overwritten.");
        if(stages.size()>=64)throw new IllegalArgumentException("Stage limit reached. Existing records kept.");
    }
    private static void selectCopiedStage(Stage copy)throws Exception{
        // A prior preview of another stage should not mask the new outline.
        commit(copy,true);hideAlignmentOutline();PartyNightShow.hideProjectionPreview();
        previewName=copy.name();previewWorld=Minecraft.getInstance().level;
    }
    private static Stage copyForDestination(Stage source,String newName){
        var m=source.mapping();boolean remote=Minecraft.getInstance().getSingleplayerServer()==null;
        int dx=0,dy=0,dz=0;
        if(remote&&m!=null){
            if(!m.matchesDestination(TowerSurveyModel.hashScope(scope())))throw new IllegalArgumentException("This survey came from a different saved server/dimension ("+m.sourceDimension()+"). Join the original destination world before copying.");
            dx=m.dx();dy=m.dy();dz=m.dz();
        }
        return source.copyTo(newName,scope(),dimension(),dx,dy,dz);
    }
    private static String copyMappingNote(Stage source,Stage copy){
        var m=source.mapping();
        if(m==null)return " Legacy stage has no survey-coordinate mapping; copied coordinates unchanged. If it was calibrated at a relative hologram anchor, return to singleplayer, show that survey and use /amap show surveyattach "+source.name()+" first.";
        if(copy.mapping()!=null&&copy.mapping().original())return " Original survey coordinates automatically mapped"+(m.sourceHash().isEmpty()?" (legacy survey: source server unverified)":Minecraft.getInstance().getSingleplayerServer()==null?" (source server/dimension verified)":" (source identity retained)")+".";
        return " Survey coordinate mapping retained for eventual server transfer.";
    }
    private static int surveyAttach(String name,FabricClientCommandSource src){
        try{if(PartyNightShow.active())return say(src,"Stop the show first.",false);Stage s=require(name);var view=TowerSurveyEditor.surveyView();
            if(view==null)return say(src,"Open the same visible edited survey at the anchor used when this stage was calibrated, in private singleplayer.",false);
            if(!insideSurvey(s,view)||s.facade().isEmpty())return say(src,"Stage does not fit this survey or has no facade scan. Check its anchor and scan the selected stage first.",false);
            for(Facade f:s.facade())if(view.sample(f.x(),f.y(),f.z())!=1)return say(src,"Saved facade does not match this edited hologram. Rescan the stage at its current anchor first.",false);
            var m=mappingFor(view);if(s.mapping()!=null&&!s.mapping().compatibleAnchor(m))return say(src,"Stage already has a different saved mapping. Use its original calibration anchor or create a new stage.",false);
            m=m.preferKnown(s.mapping());commit(s.withMapping(m),true);return say(src,"Attached verified survey-coordinate mapping to "+s.name()+": offset "+m.dx()+","+m.dy()+","+m.dz()+". On the server, copyfrom will automatically place it at original coordinates; no world changes.",true);
        }catch(Exception e){return say(src,e.getMessage()==null?"Could not attach survey mapping.":e.getMessage(),false);}
    }
    private static int copyFrom(int index,String newName,FabricClientCommandSource src){
        try{
            load();var c=Minecraft.getInstance();if(c.level==null||c.player==null)return say(src,"Join the destination world first.",false);
            if(PartyNightShow.active())return say(src,"Stop the Tower show before copying a setup.",false);
            var all=allSaved();if(index<1||index>all.size())return say(src,"Use /amap show listall and choose the number of the source stage.",false);
            Stage source=all.get(index-1);checkCopyDestination(newName);
            Stage copy=copyForDestination(source,newName);selectCopiedStage(copy);
            return say(src,"Copied #"+index+" "+source.name()+" ("+source.width()+"×"+source.height()+"×"+source.depth()+") from "+scopeLabel(source)+" to "+copy.name()+". Source and existing stages unchanged; "+copy.facade().size()+" facade samples and projection settings copied. Coordinates "+coordinates(copy)+". Verify the preview before playing."+copyMappingNote(source,copy),true);
        }catch(Exception e){return say(src,e.getMessage()==null?"Could not copy stage.":e.getMessage(),false);}
    }
    private static int transferReady(String name,String newName,FabricClientCommandSource src){
        try{
            load();if(PartyNightShow.active())return say(src,"Stop the show before preparing a transfer.",false);
            var view=TowerSurveyEditor.surveyView();if(view==null)return say(src,"Open the visible imported survey in private singleplayer first.",false);
            Stage source=require(name);checkCopyDestination(newName);ensureMapping(source);
            var model=view.model();
            if(source.minX()<view.ox()||source.minY()<view.oy()||source.minZ()<view.oz()||source.maxX()>=view.ox()+model.width||source.maxY()>=view.oy()+model.height||source.maxZ()>=view.oz()+model.depth)
                return say(src,"The selected stage is not wholly inside this hologram at its current anchor. Do not guess the offset; reanchor original and select the stage again.",false);
            if(source.facade().isEmpty())return say(src,"Scan the selected stage against this visible hologram first (/amap show scan "+source.name()+").",false);
            for(Facade f:source.facade())if(view.sample(f.x(),f.y(),f.z())!=1)
                return say(src,"Saved facade does not match this edited hologram. Rescan it at the CURRENT anchor first.",false);
            int dx=model.minX-view.ox(),dy=model.minY-view.oy(),dz=model.minZ-view.oz();
            Stage copy=source.withMapping(mappingFor(view).preferKnown(source.mapping())).copyTo(newName,scope(),dimension(),dx,dy,dz);
            selectCopiedStage(copy);
            return say(src,"Prepared "+copy.name()+" at ORIGINAL survey coordinates "+coordinates(copy)+". Translation "+dx+","+dy+","+dz+" applied only to the new copy. Existing stage/edited survey unchanged. Use /toweredit anchor original to preview it here, then join the destination server, /amap show listall and /amap show copyfrom <its number> <newname>.",true);
        }catch(Exception e){return say(src,e.getMessage()==null?"Could not prepare stage transfer.":e.getMessage(),false);}
    }
    private static int recover(String name,int index,FabricClientCommandSource src){
        try{
            load();var c=Minecraft.getInstance();if(c.level==null||c.player==null)return say(src,"Join the correct world first.",false);
            if(PartyNightShow.active())return say(src,"Stop the Tower show before recovering its setup.",false);
            Stage chosen;
            if(name.equalsIgnoreCase("last"))chosen=lastPlayed;
            else if(index>0){var all=allSaved();if(index>all.size()||!all.get(index-1).name().equalsIgnoreCase(name))return say(src,"Use /amap show listall and enter the matching stage name and index.",false);chosen=all.get(index-1);}
            else{
                Stage current=named(name);if(current!=null){commit(current,true);return say(src,"Selected existing stage "+name+". Nothing overwritten.",true);}
                var matches=allSaved().stream().filter(stage->stage.name().equalsIgnoreCase(name)).toList();
                if(matches.size()>1)return say(src,"Multiple matching stages; use /amap show listall then /amap show recover <name> <index>.",false);
                chosen=matches.isEmpty()?null:matches.getFirst();
                if(chosen==null&&lastPlayed!=null&&lastPlayed.name().equalsIgnoreCase(name))chosen=lastPlayed;
            }
            if(chosen==null)return say(src,"No matching saved stage or last-played backup found.",false);
            Stage exists=named(chosen.name());if(exists!=null){
                // A recovered scan can be reused only when all geometry coordinates and facing match.
                if(exists.facade().isEmpty()&&!chosen.facade().isEmpty()&&exists.minX()==chosen.minX()&&exists.minY()==chosen.minY()&&exists.minZ()==chosen.minZ()&&exists.maxX()==chosen.maxX()&&exists.maxY()==chosen.maxY()&&exists.maxZ()==chosen.maxZ()&&exists.facing()==chosen.facing()){
                    commit(exists.withFacade(chosen.facade()),true);return say(src,"Restored the matching saved façade; current placement and drone settings kept.",true);
                }
                commit(exists,true);return say(src,"Selected existing stage "+exists.name()+". Nothing overwritten. To import a different same-name stage, use /amap show listall then /amap show copyfrom <number> <newname>.",true);
            }
            if(stages.size()>=64)return say(src,"Stage limit reached. Existing records kept.",false);
            Stage copy=copyForDestination(chosen,chosen.name());
            commit(copy,true);return say(src,"Recovered "+copy.name()+" into this world. Original saved stage is unchanged. Rescan the façade if its blocks differ."+copyMappingNote(chosen,copy),true);
        }catch(Exception e){return say(src,e.getMessage()==null?"Could not recover stage.":e.getMessage(),false);}
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> namedCommand(String name,java.util.function.BiFunction<String,FabricClientCommandSource,Integer> action){
        return ClientCommands.literal(name).executes(c->action.apply("",c.getSource())).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->action.apply(StringArgumentType.getString(c,"name"),c.getSource())));
    }
    static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        var root=ClientCommands.literal("show");
        root.then(ClientCommands.literal("create").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->create(StringArgumentType.getString(c,"name"),c.getSource()))));
        for(String op:List.of("pos1","pos2","pos1feet","pos2feet","surveyattach","viewer","center","use","preview","clear","scan","export"))root.then(namedCommand(op,(name,src)->switch(op){
            case "pos1"->update(name,src,s->corners(s,true,false));case "pos2"->update(name,src,s->corners(s,false,false));case "pos1feet"->update(name,src,s->corners(s,true,true));case "pos2feet"->update(name,src,s->corners(s,false,true));case "surveyattach"->surveyAttach(name,src);case "viewer"->update(name,src,s->{ensureMapping(s);return s.withViewer(feet());});
            case "center"->update(name,src,s->{ensureMapping(s);var p=looked();return s.withCenter(new Point(p.getX()+.5,p.getY()+.5,p.getZ()+.5));});
            case "use"->use(name,src);case "preview"->preview(name,src);case "clear"->clear(name,src);case "scan"->startScan(name,src);default->export(name,src);
        }).requires(s->PartyGamesClient.authorizedDeveloper()));
        root.then(ClientCommands.literal("surveybounds").requires(src->PartyGamesClient.authorizedDeveloper())
            .executes(c->surveyBounds("",c.getSource()))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->surveyBounds(StringArgumentType.getString(c,"name"),c.getSource()))
                .then(ClientCommands.literal("crop").then(ClientCommands.argument("width",IntegerArgumentType.integer(1,256))
                    .then(ClientCommands.argument("height",IntegerArgumentType.integer(1,256)).then(ClientCommands.argument("depth",IntegerArgumentType.integer(1,256))
                        .executes(c->surveyBounds(StringArgumentType.getString(c,"name"),c.getSource(),IntegerArgumentType.getInteger(c,"width"),IntegerArgumentType.getInteger(c,"height"),IntegerArgumentType.getInteger(c,"depth")))))))));
        var face=ClientCommands.literal("facing").requires(s->PartyGamesClient.authorizedDeveloper());
        for(Facing f:Facing.values())face.then(ClientCommands.literal(f.name().toLowerCase(Locale.ROOT))
            .executes(c->update("",c.getSource(),s->s.geometry(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ(),f,null)))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->s.geometry(s.minX(),s.minY(),s.minZ(),s.maxX(),s.maxY(),s.maxZ(),f,null)))));
        root.then(face);
        var move=ClientCommands.literal("move").requires(s->PartyGamesClient.authorizedDeveloper());
        for(String dir:List.of("forward","backward","forwards","backwards","left","right","up","down"))move.then(ClientCommands.literal(dir).then(ClientCommands.argument("blocks",IntegerArgumentType.integer(1,256))
            .executes(c->update("",c.getSource(),s->move(s,dir.equals("forwards")?"forward":dir.equals("backwards")?"backward":dir,IntegerArgumentType.getInteger(c,"blocks"))))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->move(s,dir.equals("forwards")?"forward":dir.equals("backwards")?"backward":dir,IntegerArgumentType.getInteger(c,"blocks")))))));
        root.then(move);
        var expand=ClientCommands.literal("expand").requires(s->PartyGamesClient.authorizedDeveloper());
        for(String axis:List.of("width","height","depth","top","bottom"))expand.then(ClientCommands.literal(axis).then(ClientCommands.argument("blocks",IntegerArgumentType.integer(-128,128))
            .executes(c->update("",c.getSource(),s->expand(s,axis,IntegerArgumentType.getInteger(c,"blocks"))))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->expand(s,axis,IntegerArgumentType.getInteger(c,"blocks")))))));
        root.then(expand);
        var resizeDepth=ClientCommands.argument("depth",IntegerArgumentType.integer(1,256))
            .executes(c->update("",c.getSource(),st->resize(st,IntegerArgumentType.getInteger(c,"width"),IntegerArgumentType.getInteger(c,"height"),IntegerArgumentType.getInteger(c,"depth"))))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
            .executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),st->resize(st,IntegerArgumentType.getInteger(c,"width"),IntegerArgumentType.getInteger(c,"height"),IntegerArgumentType.getInteger(c,"depth")))));
        root.then(ClientCommands.literal("resize").requires(src->PartyGamesClient.authorizedDeveloper())
            .then(ClientCommands.argument("width",IntegerArgumentType.integer(1,256)).then(ClientCommands.argument("height",IntegerArgumentType.integer(1,256)).then(resizeDepth))));
        root.then(ClientCommands.literal("warp").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
            .then(ClientCommands.argument("warp",StringArgumentType.word()).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->s.withWarp(StringArgumentType.getString(c,"warp").equalsIgnoreCase("none")?"":StringArgumentType.getString(c,"warp")))))));
        root.then(ClientCommands.literal("goto").then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->{try{Stage s=require(StringArgumentType.getString(c,"name"));var p=Minecraft.getInstance().player;if(p==null||s.warp().isBlank())return say(c.getSource(),"No arrival warp configured.",false);p.connection.sendCommand("warp "+s.warp());return say(c.getSource(),"Requested /warp "+s.warp(),true);}catch(Exception e){return say(c.getSource(),e.getMessage(),false);}})));
        root.then(ClientCommands.literal("watchradius").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("blocks",IntegerArgumentType.integer(4,128)).executes(c->update("",c.getSource(),s->s.withWatchRadius(IntegerArgumentType.getInteger(c,"blocks")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->update(StringArgumentType.getString(c,"name"),c.getSource(),s->s.withWatchRadius(IntegerArgumentType.getInteger(c,"blocks")))))));
        root.then(ClientCommands.literal("list").executes(c->list(c.getSource())));
        root.then(ClientCommands.literal("listall").requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->listAll(c.getSource())));
        root.then(ClientCommands.literal("importstage").requires(src->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("filename",StringArgumentType.word())
            .executes(c->importStage(StringArgumentType.getString(c,"filename"),"",c.getSource()))
            .then(ClientCommands.argument("newname",StringArgumentType.word()).executes(c->importStage(StringArgumentType.getString(c,"filename"),StringArgumentType.getString(c,"newname"),c.getSource())))));
        root.then(ClientCommands.literal("copyfrom").requires(src->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("index",IntegerArgumentType.integer(1,64))
            .then(ClientCommands.argument("newname",StringArgumentType.word()).executes(c->copyFrom(IntegerArgumentType.getInteger(c,"index"),StringArgumentType.getString(c,"newname"),c.getSource())))));
        root.then(ClientCommands.literal("transferready").requires(src->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
            .then(ClientCommands.argument("newname",StringArgumentType.word()).executes(c->transferReady(StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"newname"),c.getSource())))));
        root.then(ClientCommands.literal("recover").requires(s->PartyGamesClient.authorizedDeveloper()).then(ClientCommands.argument("name",StringArgumentType.word())
            .suggests((c,b)->{var names=new java.util.ArrayList<String>();names.add("last");allSaved().stream().map(Stage::name).distinct().forEach(names::add);return SharedSuggestionProvider.suggest(names,b);})
            .executes(c->recover(StringArgumentType.getString(c,"name"),0,c.getSource()))
            .then(ClientCommands.argument("index",IntegerArgumentType.integer(1,64)).executes(c->recover(StringArgumentType.getString(c,"name"),IntegerArgumentType.getInteger(c,"index"),c.getSource())))));
        root.then(namedCommand("scanvolume",(name,src)->{try{Stage st=require(name);return TowerAreaSurvey.startVolume(st,src);}catch(Exception e){return say(src,e.getMessage(),false);}}));
        var surveyDistance=ClientCommands.argument("distance",IntegerArgumentType.integer(4,256))
            .executes(c->TowerAreaSurvey.startArea(IntegerArgumentType.getInteger(c,"distance"),160,144,c.getSource()))
            .then(ClientCommands.argument("width",IntegerArgumentType.integer(16,256)).then(ClientCommands.argument("height",IntegerArgumentType.integer(16,256))
                .executes(c->TowerAreaSurvey.startArea(IntegerArgumentType.getInteger(c,"distance"),IntegerArgumentType.getInteger(c,"width"),IntegerArgumentType.getInteger(c,"height"),c.getSource()))
                .then(ClientCommands.argument("depth",IntegerArgumentType.integer(16,256)).executes(c->TowerAreaSurvey.startArea(IntegerArgumentType.getInteger(c,"distance"),IntegerArgumentType.getInteger(c,"width"),IntegerArgumentType.getInteger(c,"height"),IntegerArgumentType.getInteger(c,"depth"),c.getSource())))));
        root.then(ClientCommands.literal("scanarea").requires(src->PartyGamesClient.authorizedDeveloper())
            .executes(c->TowerAreaSurvey.startArea(72,160,144,c.getSource())).then(surveyDistance));
        root.then(ClientCommands.literal("scancancel").requires(src->PartyGamesClient.authorizedDeveloper()).executes(c->TowerAreaSurvey.cancel(c.getSource())));
        root.then(TowerSurveyEditor.commands("survey"));root.then(TowerSurveyOverlay.commands());root.then(TowerShowPreparation.commands());
        root.then(PartyNightShowHideArea.commands());
        root.then(projectionCommands());root.then(droneCommands());root.then(markerCommands());root.then(paintCommands());
        var pre=ClientCommands.literal("preshow").requires(src->PartyGamesClient.authorizedDeveloper());
        pre.then(namedCommand("preview",(name,src)->PartyNightShow.preshowPreview(name,src)));
        pre.then(namedCommand("on",(name,src)->preshowSetting(name,true,src)));
        pre.then(namedCommand("off",(name,src)->preshowSetting(name,false,src)));
        pre.then(ClientCommands.literal("stop").executes(c->PartyNightShow.stopPreshowPreview(c.getSource())));root.then(pre);
        for(String op:List.of("hide","done","finish"))root.then(ClientCommands.literal(op).requires(s->PartyGamesClient.authorizedDeveloper()).executes(c->{previewName="";hideAlignmentOutline();PartyNightShowHideArea.hidePreview();PartyNightShow.hideProjectionPreview();return say(c.getSource(),"Tower setup saved; all setup previews dismissed.",true);}));
        return root;
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> markerCommands(){
        var root=ClientCommands.literal("markers").requires(src->PartyGamesClient.authorizedDeveloper());
        for(String mode:List.of("preview","capture","includeall","clear","clearsea","clearglow","only","status","off","cleanup","cleanupconfirm","cleanupundo","cleanupundoconfirm"))root.then(namedCommand(mode,(name,src)->markers(mode,name,src)));
        root.then(ClientCommands.literal("radius").then(ClientCommands.argument("blocks",IntegerArgumentType.integer(1,8)).executes(c->markerRadius("",IntegerArgumentType.getInteger(c,"blocks"),c.getSource())).then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->markerRadius(StringArgumentType.getString(c,"name"),IntegerArgumentType.getInteger(c,"blocks"),c.getSource())))));return root;
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> projectionCommands(){
        var root=ClientCommands.literal("projection").requires(s->PartyGamesClient.authorizedDeveloper());
        root.then(namedCommand("preview",(name,src)->PartyNightShow.projectionPreview(name,src,-1)));
        root.then(namedCommand("outline",(name,src)->silhouette(name,src)));
        root.then(namedCommand("silhouette",(name,src)->silhouette(name,src)));
        var rotation=ClientCommands.argument("degrees",DoubleArgumentType.doubleArg(-180,180))
            .executes(c->rotateProjection("",c.getSource(),DoubleArgumentType.getDouble(c,"degrees")))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
            .executes(c->rotateProjection(StringArgumentType.getString(c,"name"),c.getSource(),DoubleArgumentType.getDouble(c,"degrees"))));
        root.then(ClientCommands.literal("rotate").then(rotation));
        root.then(namedCommand("flip",(name,src)->projectionUpdate(name,src,p->p.mirror(!p.mirrored()))));
        var opacity=ClientCommands.argument("factor",DoubleArgumentType.doubleArg(.25,2.5)).executes(c->projectionUpdate("",c.getSource(),p->p.opacity(DoubleArgumentType.getDouble(c,"factor")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->projectionUpdate(StringArgumentType.getString(c,"name"),c.getSource(),p->p.opacity(DoubleArgumentType.getDouble(c,"factor")))));
        root.then(ClientCommands.literal("opacity").then(opacity));
        var sec=ClientCommands.argument("seconds",IntegerArgumentType.integer(0,582)).executes(c->PartyNightShow.projectionPreview("",c.getSource(),IntegerArgumentType.getInteger(c,"seconds")*1000L)).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->PartyNightShow.projectionPreview(StringArgumentType.getString(c,"name"),c.getSource(),IntegerArgumentType.getInteger(c,"seconds")*1000L)));
        root.then(ClientCommands.literal("frame").then(sec));
        root.then(namedCommand("probe",(name,src)->{try{return PartyNightShow.probeProjection(require(name),exclusionHit(),src);}catch(Exception e){return say(src,e.getMessage()==null?"Aim at the tower first.":e.getMessage(),false);}}));
        root.then(ClientCommands.literal("detail").executes(c->PartyNightShow.detailMode(0,c.getSource())).then(ClientCommands.argument("samples",IntegerArgumentType.integer(1,2)).executes(c->PartyNightShow.detailMode(IntegerArgumentType.getInteger(c,"samples"),c.getSource()))));
        root.then(ClientCommands.literal("budget").executes(c->PartyNightShow.tileBudget(0,c.getSource())).then(ClientCommands.literal("full").executes(c->PartyNightShow.tileBudget(-1,c.getSource()))).then(ClientCommands.literal("unlimited").executes(c->PartyNightShow.tileBudget(-1,c.getSource()))).then(ClientCommands.argument("tiles",IntegerArgumentType.integer(36000,48000)).executes(c->PartyNightShow.tileBudget(IntegerArgumentType.getInteger(c,"tiles"),c.getSource()))));
        root.then(ClientCommands.literal("faceenhance").executes(c->PartyNightShow.faceEnhance(0,c.getSource())).then(ClientCommands.literal("on").executes(c->PartyNightShow.faceEnhance(2,c.getSource()))).then(ClientCommands.literal("off").executes(c->PartyNightShow.faceEnhance(1,c.getSource()))));
        root.then(ClientCommands.literal("hide").executes(c->{PartyNightShow.hideProjectionPreview();hideAlignmentOutline();return say(c.getSource(),"Projection preview hidden.",true);}));
        var size=ClientCommands.argument("factor",DoubleArgumentType.doubleArg(.2,2.5)).executes(c->projectionUpdate("",c.getSource(),p->p.size(DoubleArgumentType.getDouble(c,"factor")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->projectionUpdate(StringArgumentType.getString(c,"name"),c.getSource(),p->p.size(DoubleArgumentType.getDouble(c,"factor")))));
        root.then(ClientCommands.literal("scale").then(size));
        var vertical=ClientCommands.argument("vertical",DoubleArgumentType.doubleArg(-64,64)).executes(c->projectionUpdate("",c.getSource(),p->p.shift(DoubleArgumentType.getDouble(c,"horizontal"),DoubleArgumentType.getDouble(c,"vertical")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->projectionUpdate(StringArgumentType.getString(c,"name"),c.getSource(),p->p.shift(DoubleArgumentType.getDouble(c,"horizontal"),DoubleArgumentType.getDouble(c,"vertical")))));
        root.then(ClientCommands.literal("shift").then(ClientCommands.argument("horizontal",DoubleArgumentType.doubleArg(-64,64)).then(vertical)));
        var depth=ClientCommands.argument("blocks",DoubleArgumentType.doubleArg(.003,4)).executes(c->projectionUpdate("",c.getSource(),p->p.depth(DoubleArgumentType.getDouble(c,"blocks")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->projectionUpdate(StringArgumentType.getString(c,"name"),c.getSource(),p->p.depth(DoubleArgumentType.getDouble(c,"blocks")))));
        root.then(ClientCommands.literal("depth").then(depth));
        root.then(namedCommand("align",(name,src)->alignProjection(name,src)));
        root.then(namedCommand("perspective",(name,src)->perspectiveProjection(name,src)));
        root.then(namedCommand("hybrid",(name,src)->hybridProjection(name,src)));
        root.then(namedCommand("partialshapes",(name,src)->partialShapes(name,src)));
        var upper=namedCommand("upperwarp",(name,src)->upperWarp(name,null,src));
        upper.then(ClientCommands.literal("amount").then(ClientCommands.argument("pixels",DoubleArgumentType.doubleArg(0,17)).executes(c->upperWarp("",DoubleArgumentType.getDouble(c,"pixels"),c.getSource())).then(ClientCommands.argument("name",StringArgumentType.word()).executes(c->upperWarp(StringArgumentType.getString(c,"name"),DoubleArgumentType.getDouble(c,"pixels"),c.getSource())))));root.then(upper);
        var side=ClientCommands.literal("sideview").requires(src->PartyGamesClient.authorizedDeveloper());
        side.then(namedCommand("here",(name,src)->sideView(name,feet(),src)));
        side.then(namedCommand("off",(name,src)->sideView(name,null,src)));
        side.then(namedCommand("status",(name,src)->{try{var s=require(name);return say(src,s.sideViewer()==null?"Supplemental sideview is OFF.":"Supplemental sideview feet: "+s.sideViewer().x()+", "+s.sideViewer().y()+", "+s.sideViewer().z(),true);}catch(Exception e){return say(src,e.getMessage(),false);}}));
        var zz=ClientCommands.argument("z",DoubleArgumentType.doubleArg(-29999900,29999900))
            .executes(c->sideView("",new Point(DoubleArgumentType.getDouble(c,"x"),DoubleArgumentType.getDouble(c,"y"),DoubleArgumentType.getDouble(c,"z")),c.getSource()))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->sideView(StringArgumentType.getString(c,"name"),new Point(DoubleArgumentType.getDouble(c,"x"),DoubleArgumentType.getDouble(c,"y"),DoubleArgumentType.getDouble(c,"z")),c.getSource())));
        side.then(ClientCommands.literal("at").then(ClientCommands.argument("x",DoubleArgumentType.doubleArg(-29999900,29999900)).then(ClientCommands.argument("y",DoubleArgumentType.doubleArg(-2048,2048)).then(zz))));root.then(side);
        var exclude=ClientCommands.literal("exclude");
        for(String mode:List.of("pos1","pos2","pos1feet","pos2feet","preview","apply","applyface","status","undo","clear","hide","cancel"))
            exclude.then(namedCommand(mode,(name,src)->projectionExclude(mode,name,src)));
        var here=namedCommand("here",(name,src)->excludeHere(name,0,src));
        here.then(ClientCommands.argument("radius",IntegerArgumentType.integer(0,32))
            .executes(c->excludeHere("",IntegerArgumentType.getInteger(c,"radius"),c.getSource()))
            .then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b))
            .executes(c->excludeHere(StringArgumentType.getString(c,"name"),IntegerArgumentType.getInteger(c,"radius"),c.getSource()))));
        exclude.then(here);root.then(exclude);
        root.then(namedCommand("darkfill",(name,src)->darkFill(name,src)));root.then(namedCommand("blackout",(name,src)->darkFill(name,src)));
        root.then(markerCommands());root.then(paintCommands());
        root.then(namedCommand("lowerlight",(name,src)->projectionUpdate(name,src,p->p.withLowerLight(p.lowerLight()==null?TowerProjectionLight.Lower.defaults():null))));
        root.then(namedCommand("orthographic",(name,src)->projectionUpdate(name,src,p->p.withPerspective(null))));
        var autofit=namedCommand("autofit",(name,src)->autoFitProjection(name,src));autofit.then(namedCommand("extend",(name,src)->autoExtendProjection(name,src)));root.then(autofit);
        root.then(namedCommand("scanoutline",(name,src)->scanOutline(name,src)));root.then(namedCommand("actualoutline",(name,src)->scanOutline(name,src)));
        root.then(namedCommand("undoextend",(name,src)->undoExtension(name,src)));
        root.then(namedCommand("unfit",(name,src)->projectionUpdate(name,src,p->p.clearFit())));
        var angle=ClientCommands.argument("degrees",DoubleArgumentType.doubleArg(-180,180)).executes(c->projectionUpdate("",c.getSource(),p->p.angle(DoubleArgumentType.getDouble(c,"degrees")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->projectionUpdate(StringArgumentType.getString(c,"name"),c.getSource(),p->p.angle(DoubleArgumentType.getDouble(c,"degrees")))));
        root.then(ClientCommands.literal("angle").then(angle));
        root.then(namedCommand("surface",(name,src)->projectionUpdate(name,src,p->p.angle(null))));
        root.then(namedCommand("smooth",(name,src)->projectionUpdate(name,src,p->p.smooth(true))));
        root.then(namedCommand("wrap",(name,src)->projectionUpdate(name,src,p->p.smooth(false))));
        root.then(namedCommand("reset",(name,src)->projectionUpdate(name,src,p->p.resetSurface())));
        return root;
    }
    private static LiteralArgumentBuilder<FabricClientCommandSource> droneCommands(){
        var root=ClientCommands.literal("drones").requires(s->PartyGamesClient.authorizedDeveloper());
        root.then(namedCommand("anchor",(name,src)->projectionUpdate(name,src,p->p.droneAnchor(feet()))));
        var secs=ClientCommands.argument("seconds",IntegerArgumentType.integer(0,582)).executes(c->PartyNightShow.dronePreview("",c.getSource(),IntegerArgumentType.getInteger(c,"seconds")*1000L)).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->PartyNightShow.dronePreview(StringArgumentType.getString(c,"name"),c.getSource(),IntegerArgumentType.getInteger(c,"seconds")*1000L)));
        root.then(ClientCommands.literal("preview").then(secs));
        root.then(namedCommand("clearanchor",(name,src)->projectionUpdate(name,src,p->p.droneAnchor(null))));
        var size=ClientCommands.argument("factor",DoubleArgumentType.doubleArg(.25,5)).executes(c->projectionUpdate("",c.getSource(),p->p.droneSize(DoubleArgumentType.getDouble(c,"factor")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->projectionUpdate(StringArgumentType.getString(c,"name"),c.getSource(),p->p.droneSize(DoubleArgumentType.getDouble(c,"factor")))));
        root.then(ClientCommands.literal("size").then(size));
        var spread=ClientCommands.argument("factor",DoubleArgumentType.doubleArg(.5,3)).executes(c->projectionUpdate("",c.getSource(),p->p.droneSpread(DoubleArgumentType.getDouble(c,"factor")))).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->projectionUpdate(StringArgumentType.getString(c,"name"),c.getSource(),p->p.droneSpread(DoubleArgumentType.getDouble(c,"factor")))));
        root.then(ClientCommands.literal("spread").then(spread));
        var blocks=ClientCommands.argument("blocks",DoubleArgumentType.doubleArg(.1,128)).executes(c->moveDrones("",StringArgumentType.getString(c,"direction"),DoubleArgumentType.getDouble(c,"blocks"),c.getSource())).then(ClientCommands.argument("name",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(names(),b)).executes(c->moveDrones(StringArgumentType.getString(c,"name"),StringArgumentType.getString(c,"direction"),DoubleArgumentType.getDouble(c,"blocks"),c.getSource())));
        root.then(ClientCommands.literal("move").then(ClientCommands.argument("direction",StringArgumentType.word()).suggests((c,b)->SharedSuggestionProvider.suggest(List.of("back","forward","left","right","up","down"),b)).then(blocks)));
        root.then(namedCommand("reset",(name,src)->projectionUpdate(name,src,p->p.droneAnchor(null).droneSize(1.35).droneSpread(1.15))));
        return root;
    }
    private static int moveDrones(String name,String direction,double distance,FabricClientCommandSource src){
        try{Stage stage=require(name);var p=stage.projection();Point anchor=PartyNightShow.effectiveDroneAnchor(stage);
            double nx=p.angle()==null?stage.facing().dx():Math.sin(Math.toRadians(p.angle())),nz=p.angle()==null?stage.facing().dz():-Math.cos(Math.toRadians(p.angle()));
            double x=0,y=0,z=0;
            switch(direction.toLowerCase(Locale.ROOT)){case "back","backward"->{x=-nx;z=-nz;}case "forward"->{x=nx;z=nz;}case "left"->{x=-nz;z=nx;}case "right"->{x=nz;z=-nx;}case "up"->y=1;case "down"->y=-1;default->{return say(src,"Choose back, forward, left, right, up or down.",false);}}
            Point next=new Point(anchor.x()+x*distance,anchor.y()+y*distance,anchor.z()+z*distance);
            return projectionUpdate(stage.name(),src,a->a.droneAnchor(next));
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static TowerProjectionLight.Lower readLowerLight(JsonObject p){
        if(!p.has("lowerLight")||!p.get("lowerLight").isJsonObject())return null;var q=p.getAsJsonObject("lowerLight");
        return new TowerProjectionLight.Lower(q.has("start")?q.get("start").getAsDouble():.68,q.has("opacityGain")?q.get("opacityGain").getAsDouble():1.85,q.has("brightnessGain")?q.get("brightnessGain").getAsDouble():2);
    }
    private static int sideView(String name,Point point,FabricClientCommandSource src){try{
        if(PartyNightShow.active())return say(src,"Stop the show before changing supplemental sideview.",false);Stage s=require(name);
        if(point!=null){if(s.projection().hybrid()==null||s.projection().angle()==null||s.projection().smooth())return say(src,"Use a calibrated hybrid wrap stage first.",false);
            var center=s.center();double d=Math.sqrt(Math.pow(center.x()-point.x(),2)+Math.pow(center.y()-point.y(),2)+Math.pow(center.z()-point.z(),2));if(d<5||d>320)return say(src,"Choose an auxiliary viewpoint within 5–320 blocks of the stage center.",false);ensureMapping(s);}
        commit(s.withSideViewer(point),false);PartyNightShow.hideProjectionPreview();return say(src,point==null?"Supplemental sideview OFF. Prior projection and markers unchanged.":"Saved supplemental upper sideview at player feet. Main audience viewer, existing projection, and marker mask unchanged. Preview frame 8 or 130.",true);
    }catch(Exception e){return say(src,e.getMessage(),false);}}
    private static int upperWarp(String name,Double pixels,FabricClientCommandSource src){try{
        if(PartyNightShow.active())return say(src,"Stop the show before changing upper UV correction.",false);Stage s=require(name);var old=s.upperWarp();var next=pixels==null?(old==null?TowerUpperProjectionWarp.Settings.defaults():null):(old==null?TowerUpperProjectionWarp.Settings.defaults():old).amount(pixels/144d);
        commit(s.withUpperWarp(next),false);PartyNightShow.hideProjectionPreview();return say(src,"Upper-right UV correction "+(next==null?"OFF.":"ON, "+String.format(Locale.ROOT,"%.1f",next.amount()*144)+" reference pixels. Lower and left regions unchanged.")+" Existing stage and markers retained.",true);
    }catch(Exception e){return say(src,e.getMessage(),false);}}
    private static int preshowSetting(String name,boolean on,FabricClientCommandSource src){try{if(PartyNightShow.active())return say(src,"Stop the show before changing preshow lighting.",false);Stage s=require(name);if(on&&s.viewer()==null)return say(src,"Set the audience viewer first.",false);commit(s.withPreshow(on),false);if(!on)PartyNightShow.stopPreshowPreview(src);return say(src,"Preshow lighting "+(on?"enabled during scheduled countdown and four-second start.":"disabled."),true);}catch(Exception e){return say(src,e.getMessage(),false);}}
    private static void showExclusionOutline(Stage s){excludePreviewName=s.name();excludePreviewWorld=Minecraft.getInstance().level;}
    private static boolean selectionMatches(Stage s){
        return exclusionSelection!=null&&exclusionSelection.stage()==s&&exclusionSelection.level()==Minecraft.getInstance().level;
    }
    private static BlockHitResult exclusionHit(){
        var c=Minecraft.getInstance();if(c.player==null||c.level==null)throw new IllegalStateException("Join the world first.");
        if(TowerSurveyEditor.surveyView()!=null)throw new IllegalArgumentException("Hide the virtual survey and aim at the real tower block, or use pos1feet/pos2feet.");
        if(c.hitResult instanceof BlockHitResult hit&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)return hit;
        var distant=c.player.pick(256d,1f,false);
        if(distant instanceof BlockHitResult hit&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)return hit;
        throw new IllegalArgumentException("Aim at a block of the unwanted projected area first.");
    }
    private static void requireExcludedPoint(Stage s,BlockPos p){
        if(p.getX()<s.minX()||p.getX()>s.maxX()||p.getY()<s.minY()||p.getY()>s.maxY()||p.getZ()<s.minZ()||p.getZ()>s.maxZ())
            throw new IllegalArgumentException("That corner is outside the selected stage. Aim at a block inside the projection bounds.");
    }
    private static TowerProjectionExclusions.Region exclusionRegion(Stage s,BlockPos a,BlockPos b,int face){
        requireExcludedPoint(s,a);requireExcludedPoint(s,b);
        return new TowerProjectionExclusions.Region(Math.min(a.getX(),b.getX())-s.minX(),Math.min(a.getY(),b.getY())-s.minY(),Math.min(a.getZ(),b.getZ())-s.minZ(),
            Math.max(a.getX(),b.getX())-s.minX(),Math.max(a.getY(),b.getY())-s.minY(),Math.max(a.getZ(),b.getZ())-s.minZ(),face);
    }
    private static int saveExclusion(Stage s,TowerProjectionExclusions.Region region,FabricClientCommandSource src) throws Exception{
        var regions=new ArrayList<>(s.exclusions());if(regions.size()>=TowerProjectionExclusions.MAX_REGIONS)return say(src,"Maximum 64 saved exclusions. Undo an unwanted region first.",false);
        if(regions.contains(region))return say(src,"This exclusion is already saved. Nothing changed.",true);
        regions.add(region);Stage next=s.withExclusions(regions);commit(next,false);exclusionSelection=null;PartyNightShow.hideProjectionPreview();showExclusionOutline(next);
        return say(src,"Saved exclusion "+regions.size()+" (no projected light or dark-fill on "+(region.faces()==TowerProjectionExclusions.ALL?"all faces":"the selected face direction")+"). Other calibration preserved. Use projection frame 130 to test, or projection exclude undo to remove the last region.",true);
    }
    private static int excludeHere(String name,int radius,FabricClientCommandSource src){
        try{
            if(PartyNightShow.active())return say(src,"Stop the show before editing exclusions.",false);
            Stage s=require(name);var hit=exclusionHit();var p=hit.getBlockPos();requireExcludedPoint(s,p);
            var side=hit.getDirection();int face=TowerProjectionExclusions.face(side.getStepX(),side.getStepY(),side.getStepZ());
            var a=new BlockPos(Math.max(s.minX(),p.getX()-radius),Math.max(s.minY(),p.getY()-radius),Math.max(s.minZ(),p.getZ()-radius));
            var b=new BlockPos(Math.min(s.maxX(),p.getX()+radius),Math.min(s.maxY(),p.getY()+radius),Math.min(s.maxZ(),p.getZ()+radius));
            return saveExclusion(s,exclusionRegion(s,a,b,face),src);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int projectionExclude(String mode,String name,FabricClientCommandSource src){
        try{
            if(mode.equals("hide")||mode.equals("cancel")){excludePreviewName="";excludePreviewWorld=null;if(mode.equals("cancel"))exclusionSelection=null;return say(src,"Exclusion "+(mode.equals("cancel")?"selection cancelled":"outlines hidden")+"; saved exclusions unchanged.",true);}
            Stage s=require(name);
            if(mode.equals("status"))return say(src,s.name()+": "+s.exclusions().size()+" saved projection exclusion regions. "+(selectionMatches(s)?"A corner selection is active.":""),true);
            if(mode.equals("preview")){showExclusionOutline(s);return say(src,"Red outlines show saved exclusions; yellow is the unsaved selection. Projection unchanged.",true);}
            if(PartyNightShow.active())return say(src,"Stop the show before editing exclusions.",false);
            if(mode.startsWith("pos")){
                var c=Minecraft.getInstance();if(c.player==null||c.level==null)return say(src,"Join the world first.",false);
                BlockHitResult hit=mode.endsWith("feet")?null:exclusionHit();BlockPos p=hit==null?c.player.blockPosition():hit.getBlockPos();requireExcludedPoint(s,p);
                if(mode.startsWith("pos1")){
                    int face=hit==null?TowerProjectionExclusions.ALL:TowerProjectionExclusions.face(hit.getDirection().getStepX(),hit.getDirection().getStepY(),hit.getDirection().getStepZ());
                    exclusionSelection=new ExclusionSelection(s,c.level,p,p,face);showExclusionOutline(s);return say(src,"Exclusion first corner "+(p.getX()+","+p.getY()+","+p.getZ())+". Aim at the opposite corner and use projection exclude pos2.",true);
                }
                if(!selectionMatches(s))return say(src,"Set exclusion pos1 for this stage first.",false);
                exclusionSelection=new ExclusionSelection(s,c.level,exclusionSelection.first(),p,exclusionSelection.face());showExclusionOutline(s);
                return say(src,"Second corner "+(p.getX()+","+p.getY()+","+p.getZ())+". Yellow box is only a preview. Use projection exclude apply (all faces) or applyface (first targeted direction only).",true);
            }
            if(mode.equals("apply")||mode.equals("applyface")){
                if(!selectionMatches(s))return say(src,"Set exclusion pos1 and pos2 first.",false);
                int face=mode.equals("applyface")?exclusionSelection.face():TowerProjectionExclusions.ALL;
                if(mode.equals("applyface")&&face==TowerProjectionExclusions.ALL)return say(src,"Set pos1 by aiming at a real block face (not pos1feet) to use applyface.",false);
                return saveExclusion(s,exclusionRegion(s,exclusionSelection.first(),exclusionSelection.second(),face),src);
            }
            if(mode.equals("clear")||mode.equals("undo")){
                var regions=new ArrayList<>(s.exclusions());if(regions.isEmpty())return say(src,"No saved projection exclusions.",true);
                if(mode.equals("clear"))regions.clear();else regions.removeLast();
                Stage next=s.withExclusions(regions);commit(next,false);exclusionSelection=null;PartyNightShow.hideProjectionPreview();showExclusionOutline(next);
                return say(src,"Projection exclusion "+(mode.equals("clear")?"mask cleared":"last region removed")+". Saved regions: "+regions.size()+". Other settings unchanged; preview a frame again.",true);
            }
            return say(src,"Use projection exclude pos1, pos2, apply, applyface, here, preview, undo, or clear.",false);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int darkFill(String name,FabricClientCommandSource src){try{if(PartyNightShow.active())return say(src,"Stop the show before changing dark coverage.",false);Stage s=require(name);commit(s.withDarkFill(!s.darkFill()),false);PartyNightShow.hideProjectionPreview();return say(src,"Dark/source coverage "+(!s.darkFill()?"ON: actual dark pixels now shade mapped surfaces; unmapped geometry stays unchanged.":"OFF: dark pixels are transparent."),true);}catch(Exception e){return say(src,e.getMessage(),false);}}
    private static int markerRadius(String name,int radius,FabricClientCommandSource src){try{if(PartyNightShow.active())return say(src,"Stop the show first.",false);Stage s=require(name);var mask=s.markers().radius(radius);var expanded=TowerProjectionMarkers.expanded(mask,s.maxX()-s.minX()+1,s.height(),s.maxZ()-s.minZ()+1);if(expanded==null)return say(src,"Radius exceeds the 90,000-candidate limit. Use a smaller radius or fewer seeds.",false);commit(s.withMarkers(mask),false);PartyNightShow.hideProjectionPreview();return say(src,"Marker radius "+radius+" blocks; "+expanded.size()+" deduplicated candidates.",true);}catch(Exception e){return say(src,e.getMessage(),false);}}
    private record CleanupTarget(BlockPos pos,boolean sea){
        TowerMarkerCleanupJournal.Marker marker(){return new TowerMarkerCleanupJournal.Marker(pos.getX(),pos.getY(),pos.getZ(),sea);}
        static CleanupTarget recover(TowerMarkerCleanupJournal.Marker m){return new CleanupTarget(new BlockPos(m.x(),m.y(),m.z()),m.sea());}
    }
    private record CleanupPlan(Stage stage,Object clientWorld,net.minecraft.client.server.IntegratedServer server,net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,UUID player,TowerSurveyModel.WorldView original,List<CleanupTarget> positions,TowerMarkerCleanupJournal journal,boolean restore,long until){}
    private static CleanupPlan cleanupPreview;private static CleanupJob cleanupJob;
    private static final class CleanupJob{final CleanupPlan plan;volatile boolean cancelled;boolean inFlight;int cursor,removed,skipped;String error="";CleanupJob(CleanupPlan p){plan=p;}}
    private static boolean verifiedCleanupAnchor(Stage s,TowerSurveyModel.WorldView original){
        if(original==null||s.mapping()==null||!s.worldKey().equals(scope())||!s.dimension().equals(dimension())||!insideSurvey(s,original))return false;
        SurveyMapping actual=mappingFor(original);return actual!=null&&!actual.sourceHash().isBlank()&&actual.equals(s.mapping());
    }
    private static String cleanupIdentity(Stage s,TowerSurveyModel.WorldView original){
        var j=new JsonObject();j.addProperty("world",s.worldKey());j.addProperty("name",s.name().toLowerCase(Locale.ROOT));j.addProperty("dimension",s.dimension());
        j.add("min",point(new Point(s.minX(),s.minY(),s.minZ())));j.add("max",point(new Point(s.maxX(),s.maxY(),s.maxZ())));
        var m=s.mapping();j.addProperty("mapX",m.dx());j.addProperty("mapY",m.dy());j.addProperty("mapZ",m.dz());j.addProperty("source",m.sourceHash());j.addProperty("sourceDimension",m.sourceDimension());
        var model=original.model();j.addProperty("originX",original.ox());j.addProperty("originY",original.oy());j.addProperty("originZ",original.oz());j.addProperty("sourceX",model.minX);j.addProperty("sourceY",model.minY);j.addProperty("sourceZ",model.minZ);
        j.addProperty("width",model.width);j.addProperty("height",model.height);j.addProperty("depth",model.depth);
        return j.toString();
    }
    private static boolean cleanupContext(CleanupPlan p,Minecraft c){return c.level==p.clientWorld()&&c.getSingleplayerServer()==p.server()&&!p.server().isPublished()&&c.player!=null&&c.player.getUUID().equals(p.player())&&named(p.stage().name())==p.stage()&&Objects.equals(TowerSurveyEditor.installedView(),p.original())&&verifiedCleanupAnchor(p.stage(),p.original())&&!PartyNightShow.active();}
    private static net.minecraft.world.level.block.Block cleanupBlock(CleanupTarget t){return t.sea()?net.minecraft.world.level.block.Blocks.SEA_LANTERN:net.minecraft.world.level.block.Blocks.GLOWSTONE;}
    private static int markerCleanup(Stage s,boolean confirm,boolean restore,FabricClientCommandSource src){
        var c=Minecraft.getInstance();var server=c.getSingleplayerServer();var original=TowerSurveyEditor.installedView();
        if(c.level==null||c.player==null||server==null||server.isPublished()||original==null||TowerSurveyEditor.surveyView()!=null||PartyNightShow.active()||TowerSurveyMaterializer.busy()||cleanupJob!=null||markerScan!=null)return say(src,"Use this only in the private real-block Tower world, with no other operation or show active.",false);
        if(!verifiedCleanupAnchor(s,original))return say(src,"Restore the exact verified original survey and stage anchor before changing any marker blocks.",false);
        if(confirm){
            var plan=cleanupPreview;cleanupPreview=null;
            if(plan==null||plan.stage()!=s||plan.restore()!=restore||System.currentTimeMillis()>plan.until()||!cleanupContext(plan,c))return say(src,"Preview expired or stage changed. Run markers "+(restore?"cleanupundo":"cleanup")+" first.",false);
            if(plan.positions().isEmpty())return say(src,"No verified eligible marker positions to "+(restore?"restore":"remove")+".",false);
            cleanupJob=new CleanupJob(plan);return say(src,restore?"Restoring only journaled removed markers where both the original survey and current block are AIR. No occupied blocks overwritten.":"Removing only confirmed still-matching glowstone/sea-lantern seeds originally in AIR. Each successful removal will be journaled. Other blocks untouched.",true);
        }
        if(!restore&&!s.markers().hasAny())return say(src,"Save your verified dual marker mask first.",false);
        TowerMarkerCleanupJournal journal;try{journal=TowerMarkerCleanupJournal.open(FabricLoader.getInstance().getConfigDir().resolve("tower-marker-cleanups"),cleanupIdentity(s,original));}
        catch(IOException|RuntimeException e){return say(src,"The cleanup journal could not be read safely. No marker blocks changed.",false);}
        int nonAir=0,unavailable=0,glowCount=0,seaCount=0;var positions=new ArrayList<CleanupTarget>();
        if(restore){
            for(var record:journal.confirmed()){
                var target=CleanupTarget.recover(record);var pos=target.pos();
                if(original.sample(pos.getX(),pos.getY(),pos.getZ())!=0){nonAir++;continue;}
                if(!c.level.hasChunkAt(pos)||!c.level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.AIR)){unavailable++;continue;}
                positions.add(target);if(target.sea())seaCount++;else glowCount++;
            }
            if(positions.isEmpty()&&journal.confirmed().isEmpty())return say(src,"No confirmed cleanup journal for this exact private stage anchor. Earlier cleanups were not recorded and cannot be reconstructed safely. "+journal.unverifiedCount()+" interrupted/unverified positions excluded. Saved mask unchanged.",false);
        }else for(boolean sea:new boolean[]{false,true})for(var seed:sea?s.markers().sea():s.markers().glowSeeds()){
            var target=new CleanupTarget(new BlockPos(s.minX()+seed.x(),s.minY()+seed.y(),s.minZ()+seed.z()),sea);var pos=target.pos();
            if(!c.level.hasChunkAt(pos)||!c.level.getBlockState(pos).is(cleanupBlock(target))){unavailable++;continue;}
            if(original.sample(pos.getX(),pos.getY(),pos.getZ())!=0){nonAir++;continue;}
            positions.add(target);if(sea)seaCount++;else glowCount++;
        }
        cleanupPreview=new CleanupPlan(s,c.level,server,c.level.dimension(),c.player.getUUID(),original,List.copyOf(positions),journal,restore,System.currentTimeMillis()+180000);
        return say(src,(restore?"Cleanup undo preview: ":"Cleanup preview: ")+positions.size()+" verified "+(restore?"restorable":"removable")+" positions ("+glowCount+" glowstone, "+seaCount+" sea lantern); "+nonAir+" non-AIR/unknown originals kept; "+unavailable+" occupied/changed/unloaded kept. "+journal.unverifiedCount()+" interrupted/unverified journal entries excluded. Mask stays saved. Run /ashow markers "+(restore?"cleanupundoconfirm":"cleanupconfirm")+" "+s.name()+" within 3 minutes.",true);
    }
    private static void tickMarkerCleanup(Minecraft c){
        var j=cleanupJob;if(j==null||j.inFlight)return;var p=j.plan;String verb=p.restore()?"restored":"removed";
        if(j.cancelled||!cleanupContext(p,c)||TowerSurveyMaterializer.busy()){cleanupJob=null;PartyNightShow.invalidateProjectionGeometry();notice("Marker "+(p.restore()?"restore":"cleanup")+" stopped: "+j.removed+" "+verb+", "+j.skipped+" skipped. "+j.error+" Saved marker mask unchanged.");return;}
        if(j.cursor>=p.positions().size()){cleanupJob=null;PartyNightShow.invalidateProjectionGeometry();notice("Marker "+(p.restore()?"restore":"cleanup")+" finished: "+j.removed+" "+verb+", "+j.skipped+" skipped. "+p.journal().confirmed().size()+" verified removals remain in the journal. Saved marker mask unchanged.");return;}
        j.inFlight=true;p.server().execute(()->{
            var eligible=new ArrayList<CleanupTarget>();var succeeded=new ArrayList<CleanupTarget>();
            try{
                var level=p.server().getLevel(p.dimension());if(level==null||p.server().isPublished()||level.players().stream().noneMatch(pl->pl.getUUID().equals(p.player()))){j.cancelled=true;return;}
                int end=Math.min(j.cursor+128,p.positions().size());
                while(j.cursor<end&&!j.cancelled&&!p.server().isPublished()){
                    var target=p.positions().get(j.cursor++);var pos=target.pos();
                    var expected=p.restore()?net.minecraft.world.level.block.Blocks.AIR:cleanupBlock(target);
                    if(level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)||!level.hasChunkAt(pos)||!level.getBlockState(pos).is(expected)||p.original().sample(pos.getX(),pos.getY(),pos.getZ())!=0||level.players().stream().anyMatch(pl->pl.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)<2.25)){j.skipped++;continue;}
                    eligible.add(target);
                }
                if(eligible.isEmpty()||j.cancelled||p.server().isPublished())return;
                // Record intent durably, but only successfully committed removals enter undo.
                // Interrupted batches are explicitly unverified, never automatically restored.
                if(!p.restore())p.journal().prepare(eligible.stream().map(CleanupTarget::marker).toList());
                try{
                    for(var target:eligible){
                        if(j.cancelled||p.server().isPublished())break;
                        var pos=target.pos();var expected=p.restore()?net.minecraft.world.level.block.Blocks.AIR:cleanupBlock(target);
                        if(!level.hasChunkAt(pos)||!level.getBlockState(pos).is(expected)||p.original().sample(pos.getX(),pos.getY(),pos.getZ())!=0){j.skipped++;continue;}
                        var desired=p.restore()?cleanupBlock(target):net.minecraft.world.level.block.Blocks.AIR;
                        if(level.setBlock(pos,desired.defaultBlockState(),18)&&level.getBlockState(pos).is(desired))succeeded.add(target);else j.skipped++;
                    }
                    var records=succeeded.stream().map(CleanupTarget::marker).toList();
                    if(p.restore())p.journal().completeRestored(records);else p.journal().completeRemoved(records);
                    j.removed+=succeeded.size();
                }catch(IOException|RuntimeException failure){
                    // Journal failure must never silently leave an unrecorded deletion. Undo the
                    // known successful writes in this same server task, but only if unchanged.
                    int rolledBack=0;
                    for(var target:succeeded){
                        if(p.server().isPublished())break;
                        var pos=target.pos();var expected=p.restore()?cleanupBlock(target):net.minecraft.world.level.block.Blocks.AIR;
                        var previous=p.restore()?net.minecraft.world.level.block.Blocks.AIR:cleanupBlock(target);
                        if(level.hasChunkAt(pos)&&level.getBlockState(pos).is(expected)&&p.original().sample(pos.getX(),pos.getY(),pos.getZ())==0){
                            try{if(level.setBlock(pos,previous.defaultBlockState(),18)&&level.getBlockState(pos).is(previous))rolledBack++;}catch(RuntimeException ignored){}
                        }
                    }
                    j.skipped+=rolledBack;j.removed+=succeeded.size()-rolledBack;j.cancelled=true;
                    j.error="Journal/write failure: "+rolledBack+" changes rolled back; "+(succeeded.size()-rolledBack)+" changed positions require manual review. Interrupted removals are not eligible for automatic restore.";
                }
            }catch(IOException|RuntimeException e){j.cancelled=true;j.error="Could not prepare the cleanup journal safely; stopped before another batch.";}finally{c.execute(()->j.inFlight=false);}
        });
    }
    private static final class MarkerScan {
        final Stage stage;final Object world;final TowerSurveyModel.WorldView original;final boolean capture,includeOriginal;
        final List<TowerProjectionMarkers.Seed> glow=new ArrayList<>(),sea=new ArrayList<>();
        final int sx,sy,sz,margin,scanX,scanY,scanZ,total;
        int cursor,unknown,unknownMargin,originalUnknown,originalGlow,originalSea,glowCount,seaCount,outsideCount;
        MarkerScan(Stage s,Object world,TowerSurveyModel.WorldView original,boolean capture,boolean includeOriginal){
            stage=s;this.world=world;this.original=original;this.capture=capture;this.includeOriginal=includeOriginal;
            sx=s.maxX()-s.minX()+1;sy=s.height();sz=s.maxZ()-s.minZ()+1;margin=Math.max(s.markers().radius(),TowerProjectionMarkers.SEA_RADIUS);
            scanX=sx+2*margin;scanY=sy+2*margin;scanZ=sz+2*margin;total=scanX*scanY*scanZ;
        }
    }
    
    private static final class ProjectionPaint {
        final Stage stage; final Object world;
        final LinkedHashSet<TowerProjectionMarkers.Seed> glow,sea;
        String mode; int tick; boolean changed;
        ProjectionPaint(Stage s,Object world,String mode){this.stage=s;this.world=world;this.mode=mode;glow=new LinkedHashSet<>(s.markers().glowSeeds());sea=new LinkedHashSet<>(s.markers().sea());}
    }
    private static ProjectionPaint paint;
    private static LiteralArgumentBuilder<FabricClientCommandSource> paintCommands(){
        var root=ClientCommands.literal("paint").requires(src->PartyGamesClient.authorizedDeveloper());
        for(String mode:List.of("include","exclude","erase","done","cancel","show","hide"))root.then(namedCommand(mode,(name,src)->paintProjection(mode,name,src)));
        return root;
    }
    private static void showPaint(Stage s,Collection<TowerProjectionMarkers.Seed> glow,Collection<TowerProjectionMarkers.Seed> sea){
        markerPreview=TowerProjectionMarkers.evenly(new ArrayList<>(glow),1000);seaMarkerPreview=TowerProjectionMarkers.evenly(new ArrayList<>(sea),1000);
        markerPreviewStage=s;markerPreviewWorld=Minecraft.getInstance().level;
    }
    private static int paintProjection(String mode,String name,FabricClientCommandSource src){
        try{
            if(mode.equals("cancel")){paint=null;clearMarkerPreview();return say(src,"Unsaved projection paint discarded. Saved stage unchanged.",true);}
            if(mode.equals("hide")){if(paint!=null)paint.mode="";clearMarkerPreview();return say(src,"Paint outline hidden and brush paused. Use paint show or paint done.",true);}
            var c=Minecraft.getInstance();if(c.level==null||c.player==null||PartyNightShow.active())return say(src,"Join the tower world and stop the active show first.",false);
            Stage s=require(name);if(markerScan!=null||cleanupJob!=null)return say(src,"Wait for the marker operation to finish first.",false);
            if(paint!=null&&(paint.stage!=s||paint.world!=c.level))return say(src,"Finish or cancel the previous paint session first.",false);
            if(mode.equals("show")){if(paint!=null)showPaint(s,paint.glow,paint.sea);else showPaint(s,s.markers().glowSeeds(),s.markers().sea());return say(src,"Green: wanted projection; red: excluded. Paint hide hides this outline.",true);}
            if(mode.equals("done")){
                if(paint==null)return say(src,"No unsaved paint session.",false);
                var p=paint;int w=s.maxX()-s.minX()+1,h=s.height(),d=s.maxZ()-s.minZ()+1;
                var mask=new TowerProjectionMarkers.Mask(List.of(),s.markers().only(),s.markers().radius()).merge(new ArrayList<>(p.glow),new ArrayList<>(p.sea),w,h,d);
                if(TowerProjectionMarkers.expanded(mask,w,h,d)==null)return say(src,"Paint exceeds the 90,000 candidate limit; erase unwanted brush points before saving.",false);
                if(p.changed)commit(s.withMarkers(mask),false);paint=null;clearMarkerPreview();PartyNightShow.hideProjectionPreview();
                return say(src,"Saved projection paint: "+mask.glowCount()+" wanted seeds and "+mask.sea().size()+" exclusion seeds. No world blocks changed. Re-preview your frame.",true);
            }
            if(s.projection().hybrid()==null||s.viewer()==null||TowerSurveyEditor.surveyView()!=null)return say(src,"Use a real-block calibrated hybrid tower, not the survey hologram.",false);
            if(paint==null)paint=new ProjectionPaint(s,c.level,mode);else paint.mode=mode;
            showPaint(s,paint.glow,paint.sea);
            return say(src,"Projection brush "+mode+" active. Hold LEFT ALT and aim across the tower to paint. Release ALT to pause. /ashow paint done saves; paint cancel discards; paint hide pauses and hides.",true);
        }catch(Exception e){return say(src,e.getMessage()==null?"Paint operation failed.":e.getMessage(),false);}
    }
    private static boolean nearPaint(TowerProjectionMarkers.Seed p,TowerProjectionMarkers.Seed q,int radius){
        int x=p.x()-q.x(),y=p.y()-q.y(),z=p.z()-q.z();return x*x+y*y+z*z<=radius*radius;
    }
    private static void tickProjectionPaint(Minecraft c){
        var p=paint;if(p==null)return;
        if(c.level==null||c.level!=p.world||named(p.stage.name())!=p.stage||PartyNightShow.active()){paint=null;clearMarkerPreview();notice("Projection paint cancelled because the stage/world/show changed.");return;}
        if(p.mode.isBlank()||c.player==null||c.gui.screen()!=null||++p.tick%4!=0)return;
        long handle=org.lwjgl.glfw.GLFW.glfwGetCurrentContext();
        if(handle==0||org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(handle,org.lwjgl.glfw.GLFW.GLFW_FOCUSED)==0||org.lwjgl.glfw.GLFW.glfwGetKey(handle,org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT)!=org.lwjgl.glfw.GLFW.GLFW_PRESS)return;
        try{
            Stage s=p.stage;var hit=exclusionHit();BlockPos pos=hit.getBlockPos();int x=pos.getX()-s.minX(),y=pos.getY()-s.minY(),z=pos.getZ()-s.minZ();int w=s.maxX()-s.minX()+1,h=s.height(),d=s.maxZ()-s.minZ()+1;
            if(x<0||x>=w||y<0||y>=h||z<0||z>=d)return;
            var seed=new TowerProjectionMarkers.Seed(x,y,z);if(p.mode.equals("include")){var normal=hit.getDirection();var outward=new TowerProjectionMarkers.Seed(x+normal.getStepX(),y+normal.getStepY(),z+normal.getStepZ());if(TowerProjectionMarkers.near(outward,w,h,d,s.markers().radius()))seed=outward;}
            final var brushSeed=seed;boolean changed=false;
            if(p.mode.equals("erase"))changed=p.glow.removeIf(q->nearPaint(q,brushSeed,4))|p.sea.removeIf(q->nearPaint(q,brushSeed,4));
            else{
                var points=p.mode.equals("exclude")?p.sea:p.glow;
                if(points.size()<TowerProjectionMarkers.MAX_MARKERS&&points.stream().noneMatch(q->nearPaint(q,brushSeed,2)))changed=points.add(brushSeed);
            }
            if(changed){p.changed=true;showPaint(s,p.glow,p.sea);}
        }catch(IllegalArgumentException ignored){}
    }

    private static void clearMarkerPreview(){markerPreview=List.of();seaMarkerPreview=List.of();markerPreviewStage=null;}
    private static int markers(String mode,String name,FabricClientCommandSource src){
        try{
            if(mode.equals("off")){markerScan=null;cleanupPreview=null;if(cleanupJob!=null)cleanupJob.cancelled=true;clearMarkerPreview();return say(src,"Marker scan/outline stopped; saved masks retained.",true);}
            Stage s=require(name);
            if(paint!=null)return say(src,"Finish or cancel projection paint before scanning markers.",false);
            if(mode.equals("cleanup")||mode.equals("cleanupconfirm")||mode.equals("cleanupundo")||mode.equals("cleanupundoconfirm"))return markerCleanup(s,mode.endsWith("confirm"),mode.startsWith("cleanupundo"),src);
            if(mode.equals("status"))return say(src,s.name()+": "+s.markers().glowCount()+" saved glowstone seeds ("+s.markers().outside().size()+" outside bounds), "+s.markers().sea().size()+" sea lantern exclusion seeds; glow radius "+s.markers().radius()+", sea radius 4; "+TowerProjectionMarkers.excludedCount(s.markers(),s.maxX()-s.minX()+1,s.height(),s.maxZ()-s.minZ()+1)+" excluded in-bounds positions"+(s.markers().only()?" (marker-only rendering)":" (normal hybrid + markers)")+(markerScan==null?"":", scan "+markerScan.cursor+"/"+markerScan.total)+".",true);
            if(PartyNightShow.active())return say(src,"Stop the show first.",false);
            if(mode.equals("clear")||mode.equals("only")||mode.equals("clearsea")||mode.equals("clearglow")){
                if(mode.equals("only")&&!s.markers().hasGlow())return say(src,"Capture glowstone markers first.",false);
                var next=switch(mode){case "clear"->TowerProjectionMarkers.Mask.empty();case "clearsea"->s.markers().clearSea();case "clearglow"->s.markers().clearGlow();default->s.markers().only(!s.markers().only());};
                commit(s.withMarkers(next),false);PartyNightShow.hideProjectionPreview();clearMarkerPreview();
                return say(src,"Saved marker masks updated: "+next.glowCount()+" glowstone seeds, "+next.sea().size()+" sea lantern exclusions. Original stage and blocks unchanged.",true);
            }
            var c=Minecraft.getInstance();var integrated=c.getSingleplayerServer();if(c.level==null||integrated==null||integrated.isPublished())return say(src,"Marker scans are only available in your private singleplayer copy.",false);
            if(s.projection().hybrid()==null||s.projection().angle()==null||s.projection().smooth()||s.viewer()==null)return say(src,"Use the calibrated hybrid wrap stage first.",false);
            if(TowerSurveyEditor.surveyView()!=null)return say(src,"Hide the hologram so real glowstone and sea lantern blocks can be scanned.",false);
            var original=TowerSurveyEditor.installedView();var m=s.mapping();
            if(original==null||m==null||m.sourceHash().isBlank()||!insideSurvey(s,original)||!m.compatibleAnchor(mappingFor(original))||!m.sourceHash().equals(mappingFor(original).sourceHash()))return say(src,"Restore the original verified survey anchor before scanning marked real blocks.",false);
            if(markerScan!=null)return say(src,"A marker scan is running; use markers off to cancel.",false);
            clearMarkerPreview();markerScan=new MarkerScan(s,c.level,original,!mode.equals("preview"),mode.equals("includeall"));
            return say(src,"Scanning glowstone (include) and sea lanterns (exclude) inside "+s.name()+" plus "+markerScan.margin+"-block margin. Existing saved masks will merge, never be replaced. Original sea lanterns and glowstone "+(mode.equals("includeall")?"(explicitly including original glowstone)":"excluded")+". No blocks changed.",true);
        }catch(Exception e){return say(src,e.getMessage()==null?"Marker operation failed.":e.getMessage(),false);}
    }
    private static void tickMarkers(Minecraft c){
        if(c.level!=markerPreviewWorld)clearMarkerPreview();
        var a=markerScan;if(a==null)return;
        if(c.level==null||c.level!=a.world||named(a.stage.name())!=a.stage||c.getSingleplayerServer()==null||c.getSingleplayerServer().isPublished()||!Objects.equals(TowerSurveyEditor.installedView(),a.original)){
            markerScan=null;notice("Marker scan cancelled: world, stage or original anchor changed.");return;
        }
        var s=a.stage;var pos=new BlockPos.MutableBlockPos();int budget=24000;
        while(budget-->0&&a.cursor<a.total){
            int i=a.cursor++,x=i%a.scanX-a.margin,y=i/a.scanX%a.scanY-a.margin,z=i/a.scanX/a.scanY-a.margin;
            boolean inside=x>=0&&y>=0&&z>=0&&x<a.sx&&y<a.sy&&z<a.sz;
            pos.set(s.minX()+x,s.minY()+y,s.minZ()+z);
            if(c.level.isOutsideBuildHeight(pos))continue;
            if(!c.level.hasChunkAt(pos)){if(inside)a.unknown++;else a.unknownMargin++;continue;}
            var state=c.level.getBlockState(pos);boolean sea=state.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN);
            if(!sea&&!state.is(net.minecraft.world.level.block.Blocks.GLOWSTONE))continue;
            var seed=new TowerProjectionMarkers.Seed(x,y,z);int radius=sea?TowerProjectionMarkers.SEA_RADIUS:s.markers().radius();
            if(!TowerProjectionMarkers.near(seed,a.sx,a.sy,a.sz,radius))continue; // no effect on in-bounds projection
            int sample=a.original.sample(pos.getX(),pos.getY(),pos.getZ());
            if(sample<0){a.originalUnknown++;continue;} // cannot identify original block safely
            int id=a.original.model().get(pos.getX()-a.original.ox(),pos.getY()-a.original.oy(),pos.getZ()-a.original.oz());
            String originalId=id>=0&&id<a.original.model().palette.size()?a.original.model().palette.get(id):"";
            if(sea&&"minecraft:sea_lantern".equals(originalId)){a.originalSea++;continue;}
            if(!sea&&!a.includeOriginal&&"minecraft:glowstone".equals(originalId)){a.originalGlow++;continue;}
            if(!inside)a.outsideCount++;
            if(sea){a.seaCount++;if(a.sea.size()<TowerProjectionMarkers.MAX_MARKERS)a.sea.add(seed);}
            else{a.glowCount++;if(a.glow.size()<TowerProjectionMarkers.MAX_MARKERS)a.glow.add(seed);}
        }
        if(a.cursor<a.total)return;
        markerScan=null;markerPreview=TowerProjectionMarkers.evenly(a.glow,1000);seaMarkerPreview=TowerProjectionMarkers.evenly(a.sea,1000);markerPreviewStage=s;markerPreviewWorld=c.level;
        notice("Marker scan: "+a.glowCount+" glowstone, "+a.seaCount+" sea lanterns ("+a.outsideCount+" useful outside-stage seeds); ignored "+a.originalGlow+" original glowstone, "+a.originalSea+" original sea lanterns, "+a.originalUnknown+" markers outside verified original survey. "+a.unknown+" unloaded stage positions, "+a.unknownMargin+" unloaded margin positions. Existing masks retained.");
        if(a.glowCount>TowerProjectionMarkers.MAX_MARKERS||a.seaCount>TowerProjectionMarkers.MAX_MARKERS){notice("Capture not saved: 12,000 marker limit exceeded for one color. Existing masks unchanged.");return;}
        try{
            var mask=s.markers().merge(a.glow,a.sea,a.sx,a.sy,a.sz);var expanded=TowerProjectionMarkers.expanded(mask,a.sx,a.sy,a.sz);
            int newGlow=mask.glowCount()-s.markers().glowCount(),newSea=mask.sea().size()-s.markers().sea().size();
            notice("Merged mask preview: "+mask.glowCount()+" glowstone seeds ("+newGlow+" new), "+mask.sea().size()+" sea lanterns ("+newSea+" new); "+TowerProjectionMarkers.excludedCount(mask,a.sx,a.sy,a.sz)+" excluded in-bounds positions; "+(expanded==null?"over 90,000":expanded.size())+" eligible glowstone candidates after sea exclusions.");
            if(!a.capture)return;
            if(a.unknown>0||expanded==null){notice("Capture not saved: "+(a.unknown>0?"load the entire stage before capture":"90,000 inclusion-candidate limit exceeded; reduce radius")+". Existing masks unchanged.");return;}
            if(newGlow==0&&newSea==0){notice("No new verified markers; saved masks unchanged.");return;}
            commit(s.withMarkers(mask),false);PartyNightShow.hideProjectionPreview();
            notice("Saved merged glowstone/sea lantern masks ("+mask.glowCount()+" glowstone, "+mask.sea().size()+" sea lantern). Exclusion wins on overlap, even for source-black pixels. Copy this stage to the original server; do not transfer marker blocks.");
        }catch(Exception e){notice("Could not save marker mask: "+e.getMessage()+". Existing masks unchanged.");}
    }
    private static int partialShapes(String name,FabricClientCommandSource src){
        try{Stage s=require(name);if(s.projection().hybrid()==null)return say(src,"Enable hybrid projection first.",false);boolean next=!s.projection().hybrid().partialShapes();
            int result=projectionUpdate(s.name(),src,p->p.withHybrid(p.hybrid().shapes(next)));if(result>0&&next&&TowerSurveyEditor.surveyView()!=null)src.sendFeedback(Component.literal("§ePartial shape adjustment needs actual live block states. Hide the survey hologram in a materialized world to use it."));return result;
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static TowerHybridProjection.Settings readHybrid(JsonObject p){
        if(!p.has("hybrid")||!p.get("hybrid").isJsonObject())return null;
        var q=p.getAsJsonObject("hybrid");return new TowerHybridProjection.Settings(q.has("elevatedEye")?q.get("elevatedEye").getAsDouble():24,q.has("maxExtraCells")?q.get("maxExtraCells").getAsInt():8000,q.has("fillGain")?q.get("fillGain").getAsDouble():1,q.has("partialShapes")&&q.get("partialShapes").getAsBoolean(),q.has("dronePlane")?q.get("dronePlane").getAsDouble():null);
    }
    private static int hybridProjection(String name,FabricClientCommandSource src){
        try{if(PartyNightShow.active())return say(src,"Stop the active show first.",false);Stage s=require(name);if(s.viewer()==null||s.projection().angle()==null||s.projection().smooth())return say(src,"Hybrid fill needs a saved viewer and wrapped angled projection first.",false);
            commit(s.withProjection(s.projection().withHybrid(TowerHybridProjection.Settings.defaults())),false);return say(src,"Hybrid fill enabled: unchanged orthographic tiles plus missing viewer-facing block faces. /amap show projection orthographic "+s.name()+" restores the baseline.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static TowerPerspectiveProjection.Settings readPerspective(JsonObject p){
        if(!p.has("perspective")||!p.get("perspective").isJsonObject())return null;
        var q=p.getAsJsonObject("perspective");var grid=new ArrayList<TowerPerspectiveProjection.UV>();
        if(q.has("grid")){var a=q.getAsJsonArray("grid");if(a.size()!=0&&a.size()!=16)throw new IllegalArgumentException("Perspective UV grid must contain 16 points");for(var elem:a){var pair=elem.getAsJsonArray();if(pair.size()!=2)throw new IllegalArgumentException("Invalid perspective UV point");grid.add(new TowerPerspectiveProjection.UV(pair.get(0).getAsDouble(),pair.get(1).getAsDouble()));}}
        return new TowerPerspectiveProjection.Settings(q.get("yaw").getAsDouble(),q.get("pitch").getAsDouble(),q.has("eyeHeight")?q.get("eyeHeight").getAsDouble():1.62,q.get("left").getAsDouble(),q.get("bottom").getAsDouble(),q.get("width").getAsDouble(),q.get("height").getAsDouble(),q.has("dronePlane")?q.get("dronePlane").getAsDouble():null,grid);
    }
    private static int perspectiveProjection(String name,FabricClientCommandSource src){
        try{if(PartyNightShow.active())return say(src,"Stop the active show first.",false);Stage st=require(name);if(st.viewer()==null)return say(src,"Set the audience viewer position before perspective mode.",false);
            var settings=PartyNightShow.defaultPerspective(st);commit(st.withProjection(st.projection().withPerspective(settings)),false);return say(src,"Saved audience-eye perspective mode. All six visible block face directions are eligible. Preview the show; /amap show projection orthographic "+st.name()+" restores the legacy calibration.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static FitCalibration readFit(JsonObject p){
        if(!p.has("fit")||!p.get("fit").isJsonObject())return null;
        var f=p.getAsJsonObject("fit");return new FitCalibration(new TowerProjectionFit.Rect(f.get("left").getAsDouble(),f.get("bottom").getAsDouble(),f.get("width").getAsDouble(),f.get("height").getAsDouble()),f.get("previousScale").getAsDouble(),f.get("previousShiftX").getAsDouble(),f.get("previousShiftY").getAsDouble(),f.has("previousAngle")?f.get("previousAngle").getAsDouble():null,f.get("previousSmooth").getAsBoolean());
    }
    private static double fitAngle(Stage s){
        Double angle=s.projection().angle();if(angle!=null)return angle;
        Point pos=s.viewer()!=null?s.viewer():feet();double dx=pos.x()-(s.minX()+s.maxX()+1)*.5,dz=pos.z()-(s.minZ()+s.maxZ()+1)*.5;
        if(Math.hypot(dx,dz)<2)throw new IllegalArgumentException("Stand outside the Tower at the audience viewing location.");
        return Math.toDegrees(Math.atan2(dx,-dz));
    }
    private static int scanOutline(String name,FabricClientCommandSource src){
        try{if(PartyNightShow.active())return say(src,"Stop the active show first.",false);Stage s=require(name);var edges=PartyNightShow.actualOutline(s,fitAngle(s));
            hideAlignmentOutline();PartyNightShow.hideProjectionPreview();previewName="";previewWorld=null;actualOutline=edges;actualOutlineWorld=Minecraft.getInstance().level;actualOutlineName=s.name();
            return say(src,"Actual scanned facade outline ("+edges.size()+" exterior edges) shown in orange. This is the loaded block silhouette, not the reference template. View from the saved angle; /amap show projection hide to dismiss.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static String extensionBackupName(Stage s){String n=s.name();return n.length()<=27?n+"-beforeextend":n.substring(0,19)+"-beforeextend-"+Integer.toUnsignedString(n.toLowerCase(Locale.ROOT).hashCode(),36);}
    private static int autoExtendProjection(String name,FabricClientCommandSource src){
        try{
            if(PartyNightShow.active())return say(src,"Stop the active show first.",false);
            Stage s=require(name);ensureMapping(s);String backupName=extensionBackupName(s);
            if(stages.size()>=64)return say(src,"Stage limit reached; cannot create a safe extension backup. Nothing changed.",false);
            if(named(backupName)!=null)return say(src,"Backup "+backupName+" already exists. Restore or rename it before another automatic extension; nothing overwritten.",false);
            double angle=fitAngle(s);var expansion=PartyNightShow.autoExtend(s,angle);int n=expansion.blocks();
            var facade=s.facade().stream().map(f->new Facade(f.x(),f.y(),f.z(),f.u(),f.v()+n)).toList();
            if(s.markers().hasAny()||!s.exclusions().isEmpty())return say(src,"Clear saved markers/exclusions before extending stage bounds.",false);
            Stage expanded=new Stage(s.name(),s.worldKey(),s.dimension(),s.minX(),s.minY()-n,s.minZ(),s.maxX(),s.maxY(),s.maxZ(),s.facing(),s.viewer(),s.center(),s.warp(),facade,s.watchRadius(),s.projection(),s.mapping(),TowerProjectionMarkers.Mask.empty(),s.darkFill(),s.preshow(),s.upperWarp(),s.sideViewer());
            var survey=TowerSurveyEditor.surveyView();if(survey!=null)expanded=expanded.withMapping(mappingFor(survey).preferKnown(s.mapping()));
            var fit=PartyNightShow.autoFit(expanded,angle);
            if(fit.score()<.45||fit.score()<expansion.score()-.10)return say(src,"Lower facade fit did not verify reliably; no bounds changed.",false);
            Stage backup=s.copyTo(backupName,s.worldKey(),s.dimension(),0,0,0);
            commit(backup,false);commit(expanded.withProjection(s.projection().fitted(fit.rect(),angle)),false);
            hideAlignmentOutline();
            return say(src,"Extended "+s.name()+" down "+n+" blocks and autofitted ("+Math.round(fit.score()*100)+"% silhouette overlap). Original saved as "+backupName+". /amap show projection undoextend "+s.name()+" restores the exact prior stage. "+(fit.bottomClipped()?"Lower boundary still touches solid facade; inspect before showing.":""),true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int undoExtension(String name,FabricClientCommandSource src){
        try{if(PartyNightShow.active())return say(src,"Stop the active show first.",false);Stage s=require(name),backup=named(extensionBackupName(s));
            if(backup==null||!backup.worldKey().equals(s.worldKey())||!backup.dimension().equals(s.dimension())||backup.minX()!=s.minX()||backup.maxX()!=s.maxX()||backup.minZ()!=s.minZ()||backup.maxZ()!=s.maxZ()||backup.maxY()!=s.maxY()||backup.minY()-s.minY()<3||backup.minY()-s.minY()>32)return say(src,"No matching extension backup in this world.",false);
            commit(backup.copyTo(s.name(),s.worldKey(),s.dimension(),0,0,0),false);hideAlignmentOutline();return say(src,"Restored "+s.name()+" from "+backup.name()+". Backup preserved.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int autoFitProjection(String name,FabricClientCommandSource src){
        try{
            if(PartyNightShow.active())return say(src,"Stop the active show first.",false);
            Stage s=require(name);var p=s.projection();Double angle=p.angle();
            if(angle==null){Point pos=s.viewer()!=null?s.viewer():feet();double dx=pos.x()-(s.minX()+s.maxX()+1)*.5,dz=pos.z()-(s.minZ()+s.maxZ()+1)*.5;if(Math.hypot(dx,dz)<2)return say(src,"Stand outside the Tower at the audience viewing location.",false);angle=Math.toDegrees(Math.atan2(dx,-dz));}
            var result=PartyNightShow.autoFit(s,angle);var next=s.withProjection(p.fitted(result.rect(),angle));commit(next,false);
            return say(src,"Autofitted "+next.name()+" from visible facade ("+Math.round(result.score()*100)+"% silhouette overlap). Previous calibration saved. "+(result.bottomClipped()?"Facade touches the lower stage boundary; if the lower building is missing, use /amap show expand bottom <blocks> "+next.name()+" then autofit again. ":"")+"Preview a frame, or /amap show projection unfit "+next.name()+" to undo.",true);
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int alignProjection(String name,FabricClientCommandSource src){
        try{Stage s=require(name);Point pos=feet();double dx=pos.x()-(s.minX()+s.maxX()+1)*.5,dz=pos.z()-(s.minZ()+s.maxZ()+1)*.5;
            if(Math.hypot(dx,dz)<2)return say(src,"Stand at your intended viewing spot, outside the Tower.",false);
            double angle=Math.toDegrees(Math.atan2(dx,-dz));return projectionUpdate(s.name(),src,p->p.angle(angle).smooth(false));
        }catch(Exception e){return say(src,e.getMessage(),false);}
    }
    private static int projectionUpdate(String name,FabricClientCommandSource src,java.util.function.UnaryOperator<Projection> change){
        try{if(PartyNightShow.active())return say(src,"Stop the active show before adjusting projection alignment.",false);Stage s=require(name);Stage next=s.withProjection(change.apply(s.projection()));if(!Objects.equals(s.projection().droneAnchor(),next.projection().droneAnchor()))ensureMapping(s);commit(next,false);var p=next.projection();return say(src,"Saved projection for "+next.name()+": scale "+p.scale()+", shift "+p.shiftX()+"/"+p.shiftY()+", depth "+p.depth()+", angle "+(p.angle()==null?"cardinal":String.format(Locale.ROOT,"%.1f°",p.angle()))+", "+(p.smooth()?"smooth":"wrap")+(p.mirrored()?", mirrored":"")+(p.fit()!=null?", autofitted":"")+(p.perspective()!=null?", perspective":"")+(p.hybrid()!=null?", hybrid fill"+(p.hybrid().partialShapes()?" (partial shapes)":""):"")+(p.lowerLight()!=null?", lower light boost":"")+", opacity "+p.opacity()+"×, drones "+p.droneSize()+"× "+(p.droneAnchor()==null?"default anchor":"custom anchor")+". Facade scan retained.",true);}catch(Exception e){return say(src,e.getMessage(),false);}
    }
    public static boolean visible(){return markerPreviewStage!=null&&markerPreviewWorld==Minecraft.getInstance().level&&(!markerPreview.isEmpty()||!seaMarkerPreview.isEmpty())||!excludePreviewName.isBlank()&&excludePreviewWorld==Minecraft.getInstance().level||!actualOutline.isEmpty()&&actualOutlineWorld==Minecraft.getInstance().level||TowerSurveyOverlay.visible()||PartyNightShowHideArea.previewVisible()||!previewName.isBlank()&&previewWorld==Minecraft.getInstance().level||!silhouetteName.isBlank()&&silhouetteWorld==Minecraft.getInstance().level;}
    private static void line(VertexConsumer out,PoseStack.Pose pose,double a,double b,double c,double x,double y,double z,int color,float width){
        double dx=x-a,dy=y-b,dz=z-c,len=Math.sqrt(dx*dx+dy*dy+dz*dz);if(len<1e-5)return;
        out.addVertex(pose,(float)a,(float)b,(float)c).setColor((color>>16)&255,(color>>8)&255,color&255,(color>>>24)&255).setNormal(pose,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(width);
        out.addVertex(pose,(float)x,(float)y,(float)z).setColor(color).setNormal(pose,(float)(dx/len),(float)(dy/len),(float)(dz/len)).setLineWidth(width);
    }
    private static void drawExclusionBox(VertexConsumer out,PoseStack.Pose pose,Stage s,TowerProjectionExclusions.Region r,int color){
        double x=s.minX()+r.minX(),y=s.minY()+r.minY(),z=s.minZ()+r.minZ(),x2=s.minX()+r.maxX()+1d,y2=s.minY()+r.maxY()+1d,z2=s.minZ()+r.maxZ()+1d;
        for(double a:new double[]{x,x2})for(double b:new double[]{y,y2})line(out,pose,a,b,z,a,b,z2,color,3);
        for(double a:new double[]{x,x2})for(double b:new double[]{z,z2})line(out,pose,a,y,b,a,y2,b,color,3);
        for(double a:new double[]{y,y2})for(double b:new double[]{z,z2})line(out,pose,x,a,b,x2,a,b,color,3);
    }
    public static void render(LevelRenderContext ctx,PoseStack stack){
        TowerSurveyOverlay.render(ctx,stack);PartyNightShowHideArea.renderPreview(ctx,stack);
        if(!excludePreviewName.isBlank()&&excludePreviewWorld==Minecraft.getInstance().level){
            Stage ex=named(excludePreviewName);if(ex!=null){var regions=ex.exclusions();var selection=selectionMatches(ex)?exclusionRegion(ex,exclusionSelection.first(),exclusionSelection.second(),exclusionSelection.face()):null;
                ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
                    for(var r:regions)drawExclusionBox(out,pose,ex,r,0xffff3030);
                    if(selection!=null)drawExclusionBox(out,pose,ex,selection,0xffffd53d);
                });
            }
        }

        if(markerPreviewStage!=null&&markerPreviewWorld==Minecraft.getInstance().level&&(!markerPreview.isEmpty()||!seaMarkerPreview.isEmpty())){
            var ms=markerPreviewStage;var glow=markerPreview;var sea=seaMarkerPreview;
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
                for(boolean exclusion:new boolean[]{false,true})for(var seed:exclusion?sea:glow){
                    double x=ms.minX()+seed.x(),y=ms.minY()+seed.y(),z=ms.minZ()+seed.z();int color=exclusion?0xffff4050:0xff44ff78;
                    for(int a=0;a<2;a++)for(int b=0;b<2;b++){line(out,pose,x,y+a,z+b,x+1,y+a,z+b,color,2);line(out,pose,x+a,y,z+b,x+a,y+1,z+b,color,2);line(out,pose,x+a,y+b,z,x+a,y+b,z+1,color,2);}
                }
            });
        }
        if(!actualOutline.isEmpty()&&actualOutlineWorld==Minecraft.getInstance().level){var edges=actualOutline;ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{for(var e:edges){var a=e.a();var b=e.b();line(out,pose,a.x(),a.y(),a.z(),b.x(),b.y(),b.z(),0xffff9e36,5);}});return;}
        if(!silhouetteName.isBlank()&&silhouetteWorld==Minecraft.getInstance().level){
            Stage st=named(silhouetteName);
            if(st!=null){var p=st.projection();Point origin=st.center();double angle=p.angle()==null?Math.toDegrees(Math.atan2(st.facing().dx(),-st.facing().dz())):p.angle();
                var outline=NightShowSilhouette.points(st.minX(),st.minY(),st.minZ(),st.maxX()+1d,st.maxY()+1d,st.maxZ()+1d,origin.x(),origin.y(),origin.z(),angle,p.scale(),p.shiftX(),p.shiftY(),p.depth(),p.mirrored(),p.fittedRect());
                ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
                    for(int i=0;i<outline.size();i++){var a=outline.get(i);var b=outline.get((i+1)%outline.size());
                        line(out,pose,a.x(),a.y(),a.z(),b.x(),b.y(),b.z(),0xff43f6ff,6);
                    }
                });
            }
            return;
        }
        if(previewName.isBlank()||previewWorld!=Minecraft.getInstance().level)return;Stage s=named(previewName);if(s==null)return;
        double a=s.minX(),b=s.minY(),c=s.minZ(),x=s.maxX()+1d,y=s.maxY()+1d,z=s.maxZ()+1d;
        ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.lines(),(pose,out)->{
            int green=0xff54ff8c,cyan=0xff52dfff,gold=0xffffd45d;
            for(double yy:new double[]{b,y}){
                line(out,pose,a,yy,c,x,yy,c,green,4);line(out,pose,x,yy,c,x,yy,z,green,4);line(out,pose,x,yy,z,a,yy,z,green,4);line(out,pose,a,yy,z,a,yy,c,green,4);
            }
            for(double xx:new double[]{a,x})for(double zz:new double[]{c,z})line(out,pose,xx,b,zz,xx,y,zz,green,4);
            if(s.facing().dx()==0){double f=s.frontZ();line(out,pose,a,b,f,x,b,f,cyan,6);line(out,pose,a,y,f,x,y,f,cyan,6);line(out,pose,a,b,f,a,y,f,cyan,6);line(out,pose,x,b,f,x,y,f,cyan,6);}
            else{double f=s.frontX();line(out,pose,f,b,c,f,b,z,cyan,6);line(out,pose,f,y,c,f,y,z,cyan,6);line(out,pose,f,b,c,f,y,c,cyan,6);line(out,pose,f,b,z,f,y,z,cyan,6);}
            Point p=s.center();line(out,pose,p.x()-.65,p.y(),p.z(),p.x()+.65,p.y(),p.z(),gold,5);line(out,pose,p.x(),p.y()-.65,p.z(),p.x(),p.y()+.65,p.z(),gold,5);line(out,pose,p.x(),p.y(),p.z()-.65,p.x(),p.y(),p.z()+.65,gold,5);
            if(s.viewer()!=null){Point v=s.viewer();line(out,pose,v.x(),v.y(),v.z(),v.x(),v.y()+2,v.z(),gold,5);line(out,pose,v.x(),v.y()+1.5,v.z(),s.frontX(),(b+y)/2,s.frontZ(),gold,2);for(int i=0;i<64;i++){double aa=i*Math.PI/32,bb=(i+1)*Math.PI/32,rr=s.watchRadius();line(out,pose,v.x()+rr*Math.cos(aa),v.y()+.06,v.z()+rr*Math.sin(aa),v.x()+rr*Math.cos(bb),v.y()+.06,v.z()+rr*Math.sin(bb),0xffffa84a,3);}}
        });
    }
}
