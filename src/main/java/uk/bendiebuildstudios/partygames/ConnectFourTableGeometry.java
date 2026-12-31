package uk.bendiebuildstudios.partygames;

/** Upright Connect Four board-local coordinates and render-independent aiming. */
final class ConnectFourTableGeometry {
    static final int COLS=7,ROWS=6;
    static final double WIDTH=.92,CELL=WIDTH/COLS,HEIGHT=CELL*ROWS;
    static final double BOTTOM=.105,HALF_DEPTH=.047,HOLE_RADIUS=CELL*.405;
    static final double SURFACE_OFFSET=.018;
    record Hit(int column,double distance){}
    private ConnectFourTableGeometry(){}
    private static double localX(int turning,double x,double z){
        return switch(turning){case 0->-x;case 1->-z;case 2->x;case 3->z;default->Double.NaN;};
    }
    private static double localZ(int turning,double x,double z){
        return switch(turning){case 0->-z;case 1->x;case 2->z;case 3->-x;default->Double.NaN;};
    }
    static Hit aim(int tableX,double surface,int tableZ,int turning,
                   double ex,double ey,double ez,double dx,double dy,double dz,double reach){
        if(turning<0||turning>3||!Double.isFinite(surface)||!Double.isFinite(reach)||reach<=0)return null;
        double length=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(!Double.isFinite(length)||length<1e-9)return null;
        dx/=length;dy/=length;dz/=length;
        double x=localX(turning,ex-tableX-.5,ez-tableZ-.5);
        double z=localZ(turning,ex-tableX-.5,ez-tableZ-.5);
        double vx=localX(turning,dx,dz),vz=localZ(turning,dx,dz);
        if(Math.abs(vz)<1e-8)return null;
        Hit best=null;
        for(double face:new double[]{-HALF_DEPTH,HALF_DEPTH}){
            double t=(face-z)/vz;if(!Double.isFinite(t)||t<=1e-6||t>reach)continue;
            double px=x+vx*t,py=ey+dy*t-surface-SURFACE_OFFSET-BOTTOM;
            // Border is clickable by column too, but never behind the model or above its top lip.
            if(!Double.isFinite(px)||!Double.isFinite(py)||px< -WIDTH/2||px>=WIDTH/2||py<0||py>=HEIGHT+.02)continue;
            int col=(int)((px+WIDTH/2)/CELL);if(col<0||col>=COLS)continue;
            if(best==null||t<best.distance())best=new Hit(col,t);
        }
        return best;
    }
    /** Exactly one deterministic contiguous four-piece line for the actual winner. */
    static int[] winningLine(int[] cells,int winnerValue){
        if(cells==null||cells.length!=ROWS*COLS||(winnerValue!=1&&winnerValue!=2))return new int[0];
        int[][] directions={{0,1},{1,0},{1,1},{1,-1}};
        for(int row=0;row<ROWS;row++)for(int col=0;col<COLS;col++){
            if(cells[row*COLS+col]!=winnerValue)continue;
            for(int[] direction:directions){
                int rr=row+3*direction[0],cc=col+3*direction[1];
                if(rr<0||rr>=ROWS||cc<0||cc>=COLS)continue;
                int[] line=new int[4];boolean ok=true;
                for(int i=0;i<4;i++){line[i]=(row+i*direction[0])*COLS+col+i*direction[1];if(cells[line[i]]!=winnerValue){ok=false;break;}}
                if(ok)return line;
            }
        }
        return new int[0];
    }
}
