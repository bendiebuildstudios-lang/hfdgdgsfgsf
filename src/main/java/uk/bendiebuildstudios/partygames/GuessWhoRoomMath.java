package uk.bendiebuildstudios.partygames;

/** Local board transform. Both seats share one saved world anchor; guest faces 180 degrees away. */
final class GuessWhoRoomMath {
    static final float BOARD_OFFSET=.24f;
    private GuessWhoRoomMath(){}
    static int sideRotation(int saved,boolean opposite){return Math.floorMod(saved+(opposite?2:0),4);}
    static float cx(int i){return (i%6-2.5f)*.94f;}
    static float cy(int i){return 3.18f-i/6*.79f;}
    static double localX(int rot,double x,double z){return switch(Math.floorMod(rot,4)){case 0->x;case 1->-z;case 2->-x;default->z;};}
    static double localZ(int rot,double x,double z){return switch(Math.floorMod(rot,4)){case 0->z;case 1->x;case 2->-z;default->-x;};}
    static boolean assignedSide(int rotation,boolean opposite,double x,double z){return localZ(sideRotation(rotation,opposite),x,z)>.3;}
    static int hit(int rot,boolean opposite,double ex,double ey,double ez,double dx,double dy,double dz){
        int r=sideRotation(rot,opposite);
        double x=localX(r,ex,ez),z=localZ(r,ex,ez),vx=localX(r,dx,dz),vz=localZ(r,dx,dz);
        if(z<.3||vz>=-1e-6)return -1;
        double t=(.40+BOARD_OFFSET-z)/vz;if(t<0||t>6.5)return -1;
        x+=vx*t;double y=ey+dy*t;
        for(int i=0;i<24;i++)if(Math.abs(x-cx(i))<=.43&&Math.abs(y-cy(i))<=.36)return i;
        if(Math.abs(x-3.43)<.48&&Math.abs(y-2.8)<.32)return 24;
        if(Math.abs(x-3.43)<.48&&Math.abs(y-1.95)<.32)return 25;
        return -1;
    }
}
