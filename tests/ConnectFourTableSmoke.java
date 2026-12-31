package uk.bendiebuildstudios.partygames;
import java.util.Arrays;
public final class ConnectFourTableSmoke {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("case "+checks);}
    private static double[] world(int turn,double x,double z){return switch(turn){case 0->new double[]{-x,-z};case 1->new double[]{z,-x};case 2->new double[]{x,z};case 3->new double[]{-z,x};default->throw new IllegalArgumentException();};}
    private static ConnectFourTableGeometry.Hit aim(int turn,int col,int side,double localY,double reach){
        double x=-ConnectFourTableGeometry.WIDTH/2+(col+.5)*ConnectFourTableGeometry.CELL;
        double[] eye=world(turn,x,side*2.0),look=world(turn,0,-side);
        return ConnectFourTableGeometry.aim(120,66.5,-70,turn,120.5+eye[0],66.5+ConnectFourTableGeometry.SURFACE_OFFSET+ConnectFourTableGeometry.BOTTOM+localY,-69.5+eye[1],look[0],0,look[1],reach);
    }
    public static void main(String[] args){
        for(int turn=0;turn<4;turn++)for(int side:new int[]{-1,1})for(int col=0;col<7;col++){
            var h=aim(turn,col,side,.35,4.5);check(h!=null&&h.column()==col);check(Math.abs(h.distance()-1.953)<1e-8);
            check(aim(turn,col,side,.35,1.90)==null); // a real closer occluder
            check(aim(turn,col,side,-.05,4.5)==null); // below board
            check(aim(turn,col,side,ConnectFourTableGeometry.HEIGHT+.04,4.5)==null); // above board
        }
        check(ConnectFourTableGeometry.aim(0,0,0,0,0,1,0,1,0,0,4.5)==null); // parallel ray
        check(ConnectFourTableGeometry.aim(0,0,0,0,0,1,0,0,0,0,4.5)==null); // zero ray
        check(ConnectFourTableGeometry.aim(0,0,0,0,10,1,0,0,0,1,4.5)==null); // out of columns
        int[] board=new int[42];for(int i=0;i<5;i++)board[35+i]=1;
        check(Arrays.equals(ConnectFourTableGeometry.winningLine(board,1),new int[]{35,36,37,38}));
        check(ConnectFourTableGeometry.winningLine(board,2).length==0);
        Arrays.fill(board,0);for(int i=0;i<4;i++)board[6+i*7]=2;
        check(Arrays.equals(ConnectFourTableGeometry.winningLine(board,2),new int[]{6,13,20,27}));
        Arrays.fill(board,0);for(int i=0;i<4;i++)board[i*8]=1;
        check(Arrays.equals(ConnectFourTableGeometry.winningLine(board,1),new int[]{0,8,16,24}));
        Arrays.fill(board,0);for(int i=0;i<4;i++)board[6+i*6]=2;
        check(Arrays.equals(ConnectFourTableGeometry.winningLine(board,2),new int[]{6,12,18,24}));
        board[24]=1;check(ConnectFourTableGeometry.winningLine(board,2).length==0);
        check(ConnectFourTableGeometry.winningLine(new int[41],1).length==0);
        System.out.println("Connect Four upright board smoke passed: "+checks+" checks.");
    }
}
