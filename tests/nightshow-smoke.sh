#!/usr/bin/env bash
set -euo pipefail
D=$(mktemp -d);trap 'rm -rf "$D"' EXIT
cat > "$D/NightShowSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
class NightShowSmoke {
 static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static InputStream chunk(int n,int count,int width,int height,int magic,boolean truncate)throws Exception{
   var bytes=new ByteArrayOutputStream();
   try(var out=new DataOutputStream(new GZIPOutputStream(bytes))){
     out.writeInt(magic);out.writeShort(200);out.writeShort(width);out.writeShort(height);out.writeInt(n);
     if(count<=500&&width<=32&&height<=32&&n<=4)for(int k=0;k<n;k++){
       out.writeShort(count);for(int i=0;i<count;i++){out.writeShort(i*2+k*10);out.writeShort(100+i*2);out.writeByte(220);out.writeByte(100);out.writeByte(80);}
       if(truncate)break;
       for(int i=0;i<width*height;i++){out.writeByte(i);out.writeByte(33);out.writeByte(44);}
       out.writeByte(110);out.writeByte(55);out.writeByte(33);out.writeByte(240);
     }else out.writeShort(count);
   }
   return new ByteArrayInputStream(bytes.toByteArray());
 }
 static void reject(InputStream stream)throws Exception{
   try{NightShowFrames.read(List.of(stream));throw new AssertionError("invalid frame accepted");}catch(IOException expected){}
 }
 public static void main(String[] args)throws Exception{
   var ref=NightShowFrames.read(List.of(chunk(2,500,24,32,NightShowFrames.MAGIC,false),chunk(1,0,24,32,NightShowFrames.MAGIC,false)));
   check(ref.frames().size()==3&&ref.width()==24&&ref.height()==32&&ref.period()==200,"headers/chunks");
   check(ref.frames().get(0).count()==500&&ref.frames().get(1).confidence()==240,"point cap/confidence");
   check(ref.frames().get(2).count()==0&&ref.index(999)==2,"empty excerpt/time clamp");
   check(ref.fraction(100)==.5&&ref.index(200)==1,"timestamp interpolation");
   var pair=NightShowFrames.pair(ref.frames().get(0),ref.frames().get(1));
   check(pair.mapping()[0]>=0,"matching");
   for(int i=0;i<=100;i++)check(NightShowFrames.visibleCount(pair,i/100d)<=500,"point cap");
   var fade=NightShowFrames.pair(ref.frames().get(1),ref.frames().get(2));
   check(NightShowFrames.visibleCount(fade,.4)==500&&NightShowFrames.visibleCount(fade,.6)==0,"fade no duplicate points");
   check(NightShowFrames.blend(0xff0000,0x0000ff,.5)==0x800080,"RGB interpolation");
   check(NightShowFrames.pixel(ref.frames().get(0),1)==0x01212c,"projection sample");
   reject(chunk(1,501,24,32,NightShowFrames.MAGIC,false));
   reject(chunk(1,10,24,32,123,false));
   reject(chunk(1,10,65535,65535,NightShowFrames.MAGIC,false));
   reject(chunk(1,10,24,32,NightShowFrames.MAGIC,true));
   check(NightShowFrames.reconcileStart(1000,3000,2000,false)==1000,"clock stable");
   check(NightShowFrames.reconcileStart(1000,3400,2000,false)==1120,"clock smoothing");
   check(NightShowFrames.reconcileStart(1000,6000,2000,false)==4000,"clock large correction");
   System.out.println("Night show visual parser and clock smoke passed");
 }
}
JAVA
javac -d "$D" src/main/java/uk/bendiebuildstudios/partygames/{NightShowFrames,TowerHulkFinale}.java "$D/NightShowSmoke.java" tests/TowerHulkFinaleSmoke.java
java -cp "$D" uk.bendiebuildstudios.partygames.NightShowSmoke

java -cp "$D" uk.bendiebuildstudios.partygames.TowerHulkFinaleSmoke
