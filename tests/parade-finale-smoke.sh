#!/usr/bin/env bash
set -euo pipefail
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
P="$D/uk/bendiebuildstudios/partygames"
mkdir -p "$P"
cp src/main/java/uk/bendiebuildstudios/partygames/{ParadeFinaleTiming,ParadeArrival}.java "$P/"
cat > "$P/FinaleSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
class FinaleSmoke {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static void close(double a,double b){check(Math.abs(a-b)<.0001,"expected "+a+" == "+b);}
 public static void main(String[] args){
   var t=ParadeFinaleTiming.class;
   check(ParadeFinaleTiming.BURSTS==5,"five cosmetic bursts");
   for(int n=0;n<ParadeFinaleTiming.BURSTS;n++){
     long launch=1000+n*ParadeFinaleTiming.BURST_SPACING;
     check(ParadeFinaleTiming.burstAge(launch,1000,n)==0,"staggered launch");
     check(ParadeFinaleTiming.burstVisible(0)&&!ParadeFinaleTiming.burstVisible(-1)&&!ParadeFinaleTiming.burstVisible(ParadeFinaleTiming.BURST_LIFE),"burst lifetime");
   }
   check(4*ParadeFinaleTiming.BURST_SPACING+ParadeFinaleTiming.BURST_LIFE==8000,"fireworks finish before clubhouse");
   close(ParadeFinaleTiming.drop(ParadeFinaleTiming.DESCENT),12);
   close(ParadeFinaleTiming.drop(ParadeFinaleTiming.LANDED),0);
   check(ParadeFinaleTiming.REVERSE-ParadeFinaleTiming.LANDED==45000,"shortened landed hold still covers intro and roll call");
   close(ParadeFinaleTiming.drop(ParadeFinaleTiming.REVERSE-1),0);
   close(ParadeFinaleTiming.drop(ParadeFinaleTiming.REVERSE),0);
   close(ParadeFinaleTiming.drop((ParadeFinaleTiming.REVERSE+ParadeFinaleTiming.REVERSE_END)/2),6);
   close(ParadeFinaleTiming.drop(ParadeFinaleTiming.REVERSE_END),12);
   check(ParadeFinaleTiming.building(ParadeFinaleTiming.LANDED)&&ParadeFinaleTiming.building(ParadeFinaleTiming.REVERSE_END-1)&&!ParadeFinaleTiming.building(ParadeFinaleTiming.REVERSE_END),"disappears only after reverse descent");
   check(ParadeFinaleTiming.DOOR_HALF_WIDTH*2>=2&&ParadeFinaleTiming.DOOR_HEIGHT-ParadeFinaleTiming.FLOOR_HEIGHT>=2.4,"walk-in doorway");
   close(ParadeFinaleTiming.doorsFly(ParadeFinaleTiming.LANDED),0);
   close(ParadeFinaleTiming.doorsFly(ParadeFinaleTiming.DOORS_GONE),1);
   var airborne=ParadeFinaleTiming.balloonPose(ParadeFinaleTiming.BALLOON_IN);
   var parked=ParadeFinaleTiming.balloonPose(ParadeFinaleTiming.BALLOON_LANDED);
   var gone=ParadeFinaleTiming.balloonPose(ParadeFinaleTiming.BALLOON_GONE);
   check(airborne.y()>0&&parked.y()==0&&gone.y()>15,"balloon lands and leaves upwards");
   close(parked.x(),7.1*ParadeFinaleTiming.CLUB_SCALE);close(parked.z(),5.7*ParadeFinaleTiming.CLUB_SCALE);check(ParadeFinaleTiming.CLUB_SCALE>=2,"clubhouse doubled");
   close(ParadeFinaleTiming.basketDoor(ParadeFinaleTiming.BALLOON_LANDED),0);
   close(ParadeFinaleTiming.basketDoor(ParadeFinaleTiming.CLIMB_START),1);
   close(ParadeFinaleTiming.basketDoor(ParadeFinaleTiming.CLIMB_END),1);
   close(ParadeFinaleTiming.climb(ParadeFinaleTiming.CLIMB_START),0);
   close(ParadeFinaleTiming.climb(ParadeFinaleTiming.CLIMB_END),1);
   close(ParadeFinaleTiming.basketDoor(ParadeFinaleTiming.BASKET_CLOSED),0);
   check(ParadeFinaleTiming.BASKET_CLOSED<ParadeFinaleTiming.BALLOON_DEPART&&!ParadeFinaleTiming.balloon(ParadeFinaleTiming.BALLOON_GONE),"door shuts before takeoff, balloon disappears at exit");
   close(ParadeFinaleTiming.buildProgress(ParadeFinaleTiming.DESCENT),0);
   close(ParadeFinaleTiming.buildProgress(ParadeFinaleTiming.LANDED),1);
   close(ParadeFinaleTiming.buildProgress(ParadeFinaleTiming.REVERSE_END),0);
   for(int j=0;j<6;j++){close(ParadeFinaleTiming.pieceProgress(ParadeFinaleTiming.LANDED,j),1);close(ParadeFinaleTiming.pieceProgress(ParadeFinaleTiming.REVERSE_END,j),0);}
   int[] roll={2,3,4,5,1,0};
   for(int j=0;j<roll.length;j++)check(ParadeFinaleTiming.rollCaller(ParadeFinaleTiming.ROLL_CALL+j*ParadeFinaleTiming.ROLL_STEP)==roll[j],"roll-call order");
   for(long at=ParadeFinaleTiming.SPELL;at<=ParadeFinaleTiming.LANDED;at+=100)check(ParadeFinaleTiming.castVisible(at,0)&&ParadeFinaleTiming.castPose(at,0).z()>=5.4*ParadeFinaleTiming.CLUB_SCALE,"Mickey outside throughout build");
   check(ParadeFinaleTiming.CAST_COUNT==6,"six core gang members");
   java.util.Set<String> seats=new java.util.HashSet<>();
   for(int i=0;i<ParadeFinaleTiming.CAST_COUNT;i++){
     var seat=ParadeFinaleTiming.seat(i);
     check(seats.add(seat.x()+":"+seat.z()),"boarding seats must be distinct");
     check(Math.abs(seat.x())<.84*ParadeFinaleTiming.BASKET_SCALE_X&&Math.abs(seat.z())<.71*ParadeFinaleTiming.BASKET_SCALE_Z,"seat inside basket");
     long start=ParadeFinaleTiming.boardStart(i),end=ParadeFinaleTiming.boardEnd(i);
     if(i>0){
       check(start>ParadeFinaleTiming.boardStart(i-1),"staggered boarding");
       check(!ParadeFinaleTiming.castVisible(ParadeFinaleTiming.gangIn(i)-1,i)&&ParadeFinaleTiming.castVisible(ParadeFinaleTiming.gangIn(i),i),"staggered entrance");
     }
     check(end<=ParadeFinaleTiming.CLIMB_END&&ParadeFinaleTiming.basketDoor(start)==1&&ParadeFinaleTiming.basketDoor(end)==1,"each cast actor boards while gate open");
     var boarded=ParadeFinaleTiming.castPose(end,i);close(boarded.x(),parked.x()+seat.x());close(boarded.z(),parked.z()+seat.z());
     long departing=ParadeFinaleTiming.BALLOON_DEPART+1800;
     var flight=ParadeFinaleTiming.castPose(departing,i);var balloon=ParadeFinaleTiming.balloonPose(departing);
     close(flight.x(),balloon.x()+seat.x());close(flight.z(),balloon.z()+seat.z());close(flight.y(),balloon.y()+ParadeFinaleTiming.BASKET_FLOOR);
     check(ParadeFinaleTiming.castWaving(departing,i)&&!ParadeFinaleTiming.castVisible(ParadeFinaleTiming.BALLOON_GONE,i),"all wave and leave together");
   }
   check(ParadeFinaleTiming.SWITCH_ENTER<ParadeFinaleTiming.SWITCH_PULL&&ParadeFinaleTiming.SWITCH_FLASH<ParadeFinaleTiming.REVERSE,"switch before reverse");
   check(ParadeFinaleTiming.REVERSE_END<ParadeFinaleTiming.CLIMB_START&&ParadeFinaleTiming.CLIMB_START-ParadeFinaleTiming.REVERSE_END<1000,"no long delay before boarding");
   check(ParadeFinaleTiming.SWITCH_ENTER>ParadeFinaleTiming.ROLL_CALL+5*ParadeFinaleTiming.ROLL_STEP,"inside starts after full roll call");
   for(long at=ParadeFinaleTiming.BALLOON_LANDED;at<ParadeFinaleTiming.BALLOON_DEPART;at+=100){
      check(ParadeFinaleTiming.balloon(at),"balloon waits until all leave");
      var parkedAt=ParadeFinaleTiming.balloonPose(at);close(parkedAt.x(),parked.x());close(parkedAt.y(),0);close(parkedAt.z(),parked.z());
      if(at>=ParadeFinaleTiming.ROLL_CALL)for(int i=0;i<6;i++)check(ParadeFinaleTiming.castVisible(at,i),"all stay together");
   }
   var mark=new ParadeArrival(100,64,200,90,8,"castle");
   close(mark.centerX(),92);close(mark.centerZ(),200);
   check(ParadeArrival.parse(mark.encode()).equals(mark),"arrival roundtrip");
   check(ParadeArrival.parse("100,64,200,90,8,castle;op")==null,"reject command injection");
   check(ParadeArrival.parse("100,64,200,90,9999,castle")==null,"reject unbounded distance");
   close(mark.withDistance(12).centerX(),88);
   check(!ParadeArrival.due(false,false,10000,10000),"opt-in required");
   check(!ParadeArrival.due(true,true,10000,10000),"one warp per session");
   check(!ParadeArrival.due(true,false,7999,10000)&&ParadeArrival.due(true,false,8000,10000),"warp at pre-finale cue");
   System.out.println("Parade finale timeline tests passed");
 }
}
JAVA
javac -d "$D" "$P/"*.java
java -cp "$D" uk.bendiebuildstudios.partygames.FinaleSmoke
