package uk.bendiebuildstudios.partygames;
final class GuessWhoMirroredRoomSmoke {
    private static double[] world(int r,double x,double z){return switch(Math.floorMod(r,4)){case 0->new double[]{x,z};case 1->new double[]{z,-x};case 2->new double[]{-x,-z};default->new double[]{-z,x};};}
    public static void main(String[] args){
        int total=0;
        for(int rotation=0;rotation<4;rotation++)for(boolean opposite:new boolean[]{false,true})for(int i=0;i<26;i++){
            int r=GuessWhoRoomMath.sideRotation(rotation,opposite);double x=i<24?GuessWhoRoomMath.cx(i):3.43,y=i<24?GuessWhoRoomMath.cy(i):i==24?2.8:1.95;
            double[] eye=world(r,x,4),dir=world(r,0,-1);
            if(!GuessWhoRoomMath.assignedSide(rotation,opposite,eye[0],eye[1])||GuessWhoRoomMath.assignedSide(rotation,!opposite,eye[0],eye[1]))throw new AssertionError("Wrong seat");
            if(GuessWhoRoomMath.hit(rotation,opposite,eye[0],y,eye[1],dir[0],0,dir[1])!=i)throw new AssertionError("Mirrored hit "+i);
            if(GuessWhoRoomMath.hit(rotation,!opposite,eye[0],y,eye[1],dir[0],0,dir[1])!=-1)throw new AssertionError("Other side accepted");
            total++;
        }
        System.out.println("Guess Who mirror: "+total+" head/control rays passed");
    }
}
