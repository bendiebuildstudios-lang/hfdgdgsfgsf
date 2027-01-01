package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Local movement-vector clipping for virtual Build Battle objects.
 * No world mutation or entity state: all actual movement is still performed by vanilla.
 */
final class BuildBattleCollisionRules {
    private static final double EPS=1.0e-7;
    private BuildBattleCollisionRules(){}
    record Box(double minX,double minY,double minZ,double maxX,double maxY,double maxZ){
        Box move(double x,double y,double z){return new Box(minX+x,minY+y,minZ+z,maxX+x,maxY+y,maxZ+z);}
        double min(int axis){return switch(axis){case 0->minX;case 1->minY;default->minZ;};}
        double max(int axis){return switch(axis){case 0->maxX;case 1->maxY;default->maxZ;};}
        boolean overlap(Box other,int axis){return max(axis)>other.min(axis)+EPS&&min(axis)<other.max(axis)-EPS;}
        boolean overlap(Box other){return overlap(other,0)&&overlap(other,1)&&overlap(other,2);}
        Box sweep(Motion delta){
            return new Box(Math.min(minX,minX+delta.x),Math.min(minY,minY+delta.y),Math.min(minZ,minZ+delta.z),
                Math.max(maxX,maxX+delta.x),Math.max(maxY,maxY+delta.y),Math.max(maxZ,maxZ+delta.z));
        }
    }
    record Motion(double x,double y,double z){
        boolean finite(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z);}
    }
    static Box cell(int n,int width){
        int x=n%width,y=n/(width*width),z=n/width%width;
        return new Box(x,y,z,x+1,y+1,z+1);
    }
    static boolean insideHorizontally(Box b,int width,int height){
        double x=(b.minX+b.maxX)*.5,z=(b.minZ+b.maxZ)*.5;
        return x>=0&&x<=width&&z>=0&&z<=width&&b.maxY>0&&b.minY<height;
    }
    static List<Box> walls(int width,int height){
        return List.of(new Box(-1,0,-1,0,height,width+1),
            new Box(width,0,-1,width+1,height,width+1),
            new Box(-1,0,-1,width+1,height,0),
            new Box(-1,0,width,width+1,height,width+1));
    }
    private static boolean touchesSweep(Box a,Box b){
        return a.maxX>=b.minX-EPS&&a.minX<=b.maxX+EPS&&a.maxY>=b.minY-EPS&&a.minY<=b.maxY+EPS
            &&a.maxZ>=b.minZ-EPS&&a.minZ<=b.maxZ+EPS;
    }
    /** Existing overlap is deliberately ignored, so a newly placed block cannot trap a body. */
    private static List<Box> relevant(Box start,Box sweep,Collection<Box> source){
        var out=new ArrayList<Box>();
        for(Box obstruction:source)if(!start.overlap(obstruction)&&touchesSweep(sweep,obstruction))out.add(obstruction);
        return out;
    }
    private static double axis(Box moving,double amount,int axis,List<Box> obstacles){
        if(Math.abs(amount)<EPS)return amount;
        int side1=(axis+1)%3,side2=(axis+2)%3;
        for(Box obstacle:obstacles){
            if(!moving.overlap(obstacle,side1)||!moving.overlap(obstacle,side2))continue;
            if(amount>0&&moving.max(axis)<=obstacle.min(axis)+EPS){
                amount=Math.min(amount,Math.max(0,obstacle.min(axis)-moving.max(axis)));
            }else if(amount<0&&moving.min(axis)>=obstacle.max(axis)-EPS){
                amount=Math.max(amount,Math.min(0,obstacle.max(axis)-moving.min(axis)));
            }
        }
        return amount;
    }
    static Motion clip(Box start,Motion desired,Collection<Box> blocks,Collection<Box> walls,boolean permittedFlight){
        if(!desired.finite())return desired;
        Box sweep=start.sweep(desired);
        List<Box> cells=relevant(start,sweep,blocks);
        var horizontal=new ArrayList<>(cells);horizontal.addAll(relevant(start,sweep,walls));
        // Vertical virtual support exists only during already-permitted flight. Never fake
        // standing on a block the actual server cannot see, or clip ordinary gravity.
        double y=permittedFlight?axis(start,desired.y,1,cells):desired.y;
        Box moving=start.move(0,y,0);
        double x=desired.x,z=desired.z;
        // Same larger-component-first choice as vanilla collision clipping at corners.
        if(Math.abs(x)<Math.abs(z)){
            z=axis(moving,z,2,horizontal);moving=moving.move(0,0,z);
            x=axis(moving,x,0,horizontal);
        }else{
            x=axis(moving,x,0,horizontal);moving=moving.move(x,0,0);
            z=axis(moving,z,2,horizontal);
        }
        return new Motion(x,y,z);
    }
    static Motion clipPlot(Box start,Motion desired,Set<Integer> occupied,int width,int height,boolean permittedFlight){
        if(!desired.finite())return desired;
        Box sweep=start.sweep(desired);var blocks=new ArrayList<Box>();
        int cells=width*width*height;
        // Only materialize boxes that may actually touch this tick's swept volume.
        for(int cell:occupied){
            if(cell<0||cell>=cells)continue;
            int x=cell%width,y=cell/(width*width),z=cell/width%width;
            if(x+1<sweep.minX-EPS||x>sweep.maxX+EPS||y+1<sweep.minY-EPS||y>sweep.maxY+EPS||z+1<sweep.minZ-EPS||z>sweep.maxZ+EPS)continue;
            blocks.add(new Box(x,y,z,x+1,y+1,z+1));
        }
        // The rendered floor at the bottom of the plot; ordinary walkers rely on real ground.
        if(permittedFlight)blocks.add(new Box(0,-1,0,width,.035,width));
        // Outside/arriving players can walk back into the room; the boundary timer remains
        // the fallback for flying over a wall or escaping a pre-existing overlap.
        var walls=insideHorizontally(start,width,height)?walls(width,height):List.<Box>of();
        return clip(start,desired,blocks,walls,permittedFlight);
    }
}
