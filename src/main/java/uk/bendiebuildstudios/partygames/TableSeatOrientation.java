package uk.bendiebuildstudios.partygames;

/** View-dependent artwork rotation. Shared table coordinates remain canonical. */
final class TableSeatOrientation {
    private TableSeatOrientation() {}
    // Inverse of the table's fixed Y rotation (180 - turning*90 degrees).
    static int side(int turning,double dx,double dz){
        double x,z;
        switch(Math.floorMod(turning,4)){
            case 0 -> {x=-dx;z=-dz;}
            case 1 -> {x=-dz;z=dx;}
            case 2 -> {x=dx;z=dz;}
            default -> {x=dz;z=-dx;}
        }
        if(Math.max(Math.abs(x),Math.abs(z))<.15)return 0;
        return Math.abs(z)>=Math.abs(x)?(z>=0?0:2):(x>=0?1:3);
    }
    // Corners in geometry order: NW, SW, SE, NE. Rotate the art's bottom toward the seat.
    static int textureCorner(int corner,int seat){return Math.floorMod(corner-seat,4);}
    static double orientedX(double x,double z,int seat){
        return switch(Math.floorMod(seat,4)){case 1->z;case 2->-x;case 3->-z;default->x;};
    }
    static double orientedZ(double x,double z,int seat){
        return switch(Math.floorMod(seat,4)){case 1->-x;case 2->-z;case 3->x;default->z;};
    }
}
