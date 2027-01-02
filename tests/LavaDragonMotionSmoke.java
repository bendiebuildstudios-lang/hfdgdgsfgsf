package uk.bendiebuildstudios.partygames;
public final class LavaDragonMotionSmoke {
 public static void main(String[] args){
  if(LavaDragonMotion.yaw(0,1)!=0||Math.abs(LavaDragonMotion.yaw(1,0)+90)>1e-6)throw new AssertionError("Heading");
  if(Math.abs(LavaDragonMotion.approachAngle(179,-179,.5)-180)>1e-6)throw new AssertionError("Yaw wrap");
  double x=0;for(int i=0;i<50;i++){double next=LavaDragonMotion.step(x,5,16);if(next<x||next>5)throw new AssertionError("Overshoot");x=next;}
  if(x<4.99||LavaDragonMotion.step(x,4,0)!=x)throw new AssertionError("Interpolation");
  System.out.println("Native lava dragon presentation interpolation passed.");
 }
}
