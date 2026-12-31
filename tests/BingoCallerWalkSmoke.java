package uk.bendiebuildstudios.partygames;
public final class BingoCallerWalkSmoke {
 public static void main(String[] args){
  for(int a=-180;a<=180;a+=5)for(int b=-180;b<=180;b+=5){
   float last=a;for(int i=0;i<=20;i++){float value=BingoCallerWalk.yaw(a,b,i/20d);if(Math.abs(value-last)>9.01f)throw new AssertionError("yaw jump");last=value;}
   float end=BingoCallerWalk.yaw(a,b,1);if(Math.abs(((end-b+180)%360+360)%360-180)>0.01)throw new AssertionError("wrong final facing");
  }
  if(BingoCallerWalk.lerp(0,4,.25)!=1||BingoCallerWalk.lerp(0,4,2)!=4)throw new AssertionError("position bounds");
  System.out.println("Bingo caller interpolation smoke passed");
 }
}