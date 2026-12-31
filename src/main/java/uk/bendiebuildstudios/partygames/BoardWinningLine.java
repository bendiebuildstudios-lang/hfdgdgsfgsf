package uk.bendiebuildstudios.partygames;

/** Shared exact four/three-in-a-row detection and centerline coordinates for world and GUI boards. */
final class BoardWinningLine {
    private static final int[][] DIRECTIONS={{0,1},{1,0},{1,1},{1,-1}};
    record Segment(double x1,double y1,double x2,double y2){
        double length(){return Math.hypot(x2-x1,y2-y1);}
    }
    private BoardWinningLine(){}
    static int[] find(int[] cells,int rows,int cols,int required,int winnerValue){
        if(cells==null||rows<1||cols<1||rows>64||cols>64||cells.length!=rows*cols||required<2||required>Math.max(rows,cols)||(winnerValue!=1&&winnerValue!=2))return new int[0];
        for(int row=0;row<rows;row++)for(int col=0;col<cols;col++){
            if(cells[row*cols+col]!=winnerValue)continue;
            for(int[] direction:DIRECTIONS){
                int rr=row+(required-1)*direction[0],cc=col+(required-1)*direction[1];
                if(rr<0||rr>=rows||cc<0||cc>=cols)continue;
                int[] line=new int[required];boolean ok=true;
                for(int i=0;i<required;i++){line[i]=(row+i*direction[0])*cols+col+i*direction[1];if(cells[line[i]]!=winnerValue){ok=false;break;}}
                if(ok)return line;
            }
        }
        return new int[0];
    }
    /** Deterministic single line. A legal finished board has only one winning side. */
    static int[] find(int[] cells,int rows,int cols,int required){
        int[] red=find(cells,rows,cols,required,1);
        return red.length==0?find(cells,rows,cols,required,2):red;
    }
    /**
     * Map first and last winning mark centers to a segment. A negative row step is valid for
     * an upright world board (top row to bottom). Extension stays inside the endpoint pieces.
     */
    static Segment segment(int[] line,int cols,double left,double top,double columnStep,double rowStep,double extension){
        if(line==null||line.length<2||cols<1||!Double.isFinite(left)||!Double.isFinite(top)||
           !Double.isFinite(columnStep)||!Double.isFinite(rowStep)||columnStep==0||rowStep==0||!Double.isFinite(extension)||extension<0)return null;
        int a=line[0],b=line[line.length-1];if(a<0||b<0)return null;
        double x1=left+(a%cols+.5)*columnStep,y1=top+(a/cols+.5)*rowStep;
        double x2=left+(b%cols+.5)*columnStep,y2=top+(b/cols+.5)*rowStep;
        double len=Math.hypot(x2-x1,y2-y1);if(!Double.isFinite(len)||len<=1e-9)return null;
        double extra=Math.min(extension,.45*Math.min(Math.abs(columnStep),Math.abs(rowStep)));
        double dx=(x2-x1)/len*extra,dy=(y2-y1)/len*extra;
        return new Segment(x1-dx,y1-dy,x2+dx,y2+dy);
    }
}
