package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.nio.file.*;
import java.io.*;

/** Original deterministic artwork, coloring progression and tube/pigment rules. No Minecraft dependency. */
final class FortniteArcadeArt {
    static final int[] COLORS={
        0xfffbf2df,0xffd6b78b,0xffab754c,0xff754833,0xff493c37,0xff272632,0xfff8deb8,0xffe39973,0xfff16f78,0xffb73551,
        0xff7d2540,0xffffae66,0xffdf733a,0xffa4482e,0xffffdc72,0xffd5aa40,0xffa38938,0xffcadf77,0xff91bd58,0xff659746,
        0xff3c754d,0xff285444,0xff243942,0xffa6ddd4,0xff57bcb5,0xff368e9a,0xff2d697b,0xffb8deec,0xff79bde0,0xff4a91c8,
        0xff3865a5,0xff313d78,0xff212b57,0xffddd0ee,0xffa493cf,0xff8266ae,0xff604b87,0xffd6a7cc,0xffbe75ad,0xff935d9b,
        0xfff5c7d1,0xffe7e5df,0xffbfc3be,0xff8d9b9a,0xff576c75,0xfffdfbf7,0xff334e57,0xffe9af54,0xffbad6a3,0xff123646
    };
    static final int GALLERY=45,REALISTIC=35;
    record Picture(int cols,int rows,int[] pixels){}
    private FortniteArcadeArt(){}
    private static class Canvas {
        final int w,h;final int[] pix;
        Canvas(int w,int h,int bg){this.w=w;this.h=h;pix=new int[w*h];Arrays.fill(pix,bg);}
        double x(int i){return (i+.5)*100/w;}double y(int i){return (i+.5)*100/h;}
        void rect(double x,double y,double ww,double hh,int c){for(int j=0;j<h;j++)for(int i=0;i<w;i++)if(x(i)>=x&&x(i)<x+ww&&y(j)>=y&&y(j)<y+hh)pix[j*w+i]=c;}
        void oval(double cx,double cy,double rx,double ry,int c){for(int j=0;j<h;j++)for(int i=0;i<w;i++){double dx=(x(i)-cx)/rx,dy=(y(j)-cy)/ry;if(dx*dx+dy*dy<=1)pix[j*w+i]=c;}}
        void poly(int c,double... xy){for(int j=0;j<h;j++)for(int i=0;i<w;i++){double x=x(i),y=y(j);boolean inside=false;int n=xy.length/2;for(int a=0,b=n-1;a<n;b=a++)if((xy[a*2+1]>y)!=(xy[b*2+1]>y)&&x<(xy[b*2]-xy[a*2])*(y-xy[a*2+1])/(xy[b*2+1]-xy[a*2+1])+xy[a*2])inside=!inside;if(inside)pix[j*w+i]=c;}}
        void line(double x,double y,double xx,double yy,double width,int c){for(int j=0;j<h;j++)for(int i=0;i<w;i++){double dx=xx-x,dy=yy-y;double t=Math.max(0,Math.min(1,((x(i)-x)*dx+(y(j)-y)*dy)/Math.max(1,dx*dx+dy*dy)));if(Math.hypot(x(i)-x-t*dx,y(j)-y-t*dy)<=width/2)pix[j*w+i]=c;}}
        void cloud(int x,int y){oval(x,y,16,6,41);oval(x-7,y-3,9,8,45);oval(x+4,y-5,11,9,45);oval(x+11,y+1,10,6,45);}
        void sky(int a,int b){rect(0,0,100,48,a);rect(0,48,100,52,b);cloud(20,15);cloud(80,25);}
        void ground(int c){rect(0,75,100,25,c);}
        void eyes(int x,int y,int gap){oval(x-gap,y,4,5,5);oval(x+gap,y,4,5,5);oval(x-gap-1,y-2,1.5,1.5,45);oval(x+gap-1,y-2,1.5,1.5,45);}
        void plant(int x,int y){line(x,y,x,y-20,4,20);oval(x-6,y-10,7,3,18);oval(x+6,y-15,7,3,19);}
        void mountain(int a,int b){poly(a,0,80,27,20,55,80);poly(b,35,80,70,12,100,80);poly(45,16,44,27,20,39,43,29,37,24,43);poly(41,58,37,70,12,82,37,72,30,67,39);}
        void animalHead(int body,int ear,int cheeks,boolean point){oval(50,57,34,33,body);if(point){poly(ear,19,43,13,11,41,32);poly(ear,59,32,87,11,81,43);poly(cheeks,23,35,18,19,34,31);poly(cheeks,66,31,82,19,77,35);}else{oval(23,26,13,13,ear);oval(77,26,13,13,ear);oval(23,25,7,7,cheeks);oval(77,25,7,7,cheeks);}oval(50,60,30,28,body);eyes(50,50,13);oval(50,65,13,10,cheeks);oval(50,61,5,3,5);line(50,64,44,70,2,5);line(50,64,56,70,2,5);}
        void petals(int x,int y,int col){for(int i=0;i<8;i++){double a=i*Math.PI/4;oval(x+Math.cos(a)*12,y+Math.sin(a)*12,8,8,col);}oval(x,y,7,7,14);oval(x,y,3,3,15);}
    }
    private static final Picture[][] PICTURES={new Picture[GALLERY],new Picture[REALISTIC]};
    static Picture picture(int id,boolean realistic){int mode=realistic?1:0;if(id<0||id>=PICTURES[mode].length)throw new IllegalArgumentException("Picture index");Picture p=PICTURES[mode][id];if(p==null)PICTURES[mode][id]=p=makePicture(id,realistic);return p;}
    private static Picture makePicture(int id,boolean realistic){
        int count=realistic?REALISTIC:GALLERY;if(id<0||id>=count)throw new IllegalArgumentException("Picture index");
        int w=realistic?20:id<15?12:id<30?18:20,h=realistic?14:id<15?12:id<30?14:15;
        // Each of the 45 motifs is individually drawn, not procedural noise; realistic mode
        // uses 35 selected detailed scenes with an alternate palette and foreground composition.
        int motif=realistic?(id*13+9)%45:id;
        int bg=realistic?27:0;Canvas c=new Canvas(w,h,bg);
        int accent=realistic?35:38;
        switch(motif){
            case 0->{c.rect(0,73,100,27,6);c.poly(3,25,48,75,48,65,88,35,88);c.rect(36,52,5,32,2);c.rect(48,52,5,32,2);c.rect(60,52,5,32,2);c.oval(50,47,29,11,8);c.oval(50,36,23,13,40);c.oval(50,23,12,10,37);c.oval(50,13,5,5,9);}
            case 1->{c.animalHead(11,12,6,true);c.line(20,62,37,62,2,3);c.line(17,69,36,67,2,3);c.line(64,62,80,62,2,3);c.line(64,67,83,69,2,3);}
            case 2->{c.sky(27,29);c.oval(47,69,31,20,14);c.oval(67,42,20,20,14);c.oval(68,38,15,15,11);c.oval(73,37,4,4,5);c.poly(12,82,42,98,48,81,55);c.oval(35,68,15,10,15);c.rect(0,87,100,4,28);}
            case 3->{c.sky(28,26);c.line(50,18,50,74,4,3);c.poly(45,48,20,48,70,14,70);c.poly(11,54,25,85,70,54,70);c.poly(3,13,74,88,74,73,88,30,88);c.line(11,93,89,93,3,23);}
            case 4->{c.sky(34,23);c.oval(50,28,20,20,14);c.mountain(44,31);c.ground(20);c.rect(0,87,100,6,19);}
            case 5->{c.sky(28,25);c.poly(43,0,79,70,67,100,89,100,100,0,100);c.poly(45,58,23,76,23,83,75,53,75);for(int i=0;i<3;i++)c.rect(58-i*2,31+i*18,20+i*4,8,9);c.rect(57,14,20,13,5);c.rect(61,17,13,6,14);c.poly(9,53,14,67,4,82,14);c.poly(14,61,21,3,12,3,37);}
            case 6->{c.sky(27,48);c.ground(19);c.rect(20,43,60,45,43);c.rect(19,34,18,54,42);c.rect(63,34,18,54,42);for(int x=20;x<82;x+=12)c.rect(x,27,7,9,44);c.rect(44,65,13,23,4);c.rect(43,45,14,10,31);c.poly(9,18,31,28,14,38,31);c.poly(9,62,31,72,14,82,31);}
            case 7->{c.sky(27,48);c.ground(18);c.rect(45,48,12,43,3);c.oval(50,39,32,29,20);c.oval(35,32,17,17,19);c.oval(62,30,22,19,18);c.oval(74,41,14,17,20);c.oval(32,43,15,13,19);for(int x=30;x<=68;x+=18)c.oval(x,39+(x%13),4,4,9);}
            case 8->{c.ground(48);c.oval(48,78,40,10,19);c.rect(42,44,15,43,1);c.oval(50,77,11,11,6);c.oval(50,43,35,18,9);c.rect(14,42,72,8,9);c.oval(50,33,29,23,8);c.oval(34,30,6,5,45);c.oval(59,24,8,5,45);c.oval(71,39,5,5,45);}
            case 9->{c.rect(0,74,100,26,26);c.oval(50,57,29,24,20);c.oval(50,57,23,18,18);for(int x=28;x<78;x+=14)c.line(x,42,x,71,3,19);c.oval(77,47,13,10,19);c.oval(82,44,3,3,5);c.oval(34,81,9,6,19);c.oval(62,81,9,6,19);c.oval(22,49,7,4,18);}
            case 10->{c.sky(32,31);c.oval(76,17,11,11,14);c.rect(0,84,100,7,3);c.animalHead(3,2,1,false);c.oval(36,52,13,12,6);c.oval(64,52,13,12,6);c.oval(36,52,5,6,5);c.oval(64,52,5,6,5);c.poly(11,44,65,56,65,50,76);}
            case 11->{c.animalHead(12,9,45,true);c.poly(45,19,63,47,68,50,86,25,82);c.poly(45,81,63,53,68,50,86,75,82);c.oval(50,69,5,4,5);}
            case 12->{c.sky(23,48);for(int side:new int[]{-1,1}){int x=50+side*22;c.oval(x,37,23,23,accent);c.oval(x,64,18,22,34);c.oval(x,36,12,10,14);c.oval(x,61,9,8,8);}c.oval(50,53,4,29,4);c.line(49,26,39,14,2,4);c.line(51,26,61,14,2,4);}
            case 13->{c.sky(28,48);c.ground(18);c.rect(23,43,54,45,6);c.poly(9,14,45,50,14,86,45);c.rect(42,63,16,25,3);c.rect(28,54,10,12,28);c.rect(63,54,10,12,28);c.rect(67,23,7,16,2);c.line(25,59,37,59,2,45);c.line(63,59,73,59,2,45);}
            case 14->{c.rect(0,0,100,100,32);for(int i=0;i<6;i++)c.oval((i*27+13)%100,(i*19+7)%80,2,2,45);c.poly(9,34,66,16,78,22,49,36,37);c.poly(9,66,66,84,78,78,49,64,37);c.oval(50,43,20,35,41);c.poly(8,32,26,50,4,68,26);c.oval(50,39,10,10,30);c.oval(50,39,6,6,28);c.poly(14,39,76,61,76,50,99);c.poly(12,44,77,56,77,50,91);}
            case 15->{c.sky(28,48);for(int i=0;i<6;i++){int col=new int[]{9,12,14,18,29,35}[i];c.oval(50,74,44-i*5,58-i*6,col);}c.oval(50,74,14,22,48);c.rect(0,74,100,26,48);c.cloud(8,72);c.cloud(92,72);}
            case 16->{c.rect(0,74,100,26,43);c.rect(26,27,48,36,44);c.rect(33,34,34,19,31);c.rect(45,14,10,13,44);c.oval(50,14,5,5,8);c.oval(39,44,6,6,24);c.oval(61,44,6,6,24);c.rect(30,66,40,23,42);c.rect(19,64,9,20,44);c.rect(72,64,9,20,44);c.rect(38,73,24,8,14);c.rect(32,89,14,8,44);c.rect(54,89,14,8,44);}
            case 17->{c.rect(0,0,100,100,26);for(int i=0;i<4;i++)c.oval(10+i*21,12+(i%2)*10,3,3,23);c.poly(12,25,50,1,23,1,77);c.oval(56,50,35,25,11);c.oval(72,43,5,5,5);c.oval(73,41,2,2,45);for(int i=0;i<3;i++)c.rect(32+i*11,30,4,40,14);c.poly(12,48,30,42,10,65,32);}
            case 18->{c.sky(28,29);c.oval(53,62,38,25,30);c.oval(56,77,28,9,27);c.poly(30,19,58,1,41,3,76);c.oval(77,56,5,5,5);c.line(84,67,94,64,2,31);c.line(54,30,54,17,3,27);c.line(54,19,43,12,3,27);c.line(54,19,65,12,3,27);}
            case 19->{c.rect(0,0,100,100,25);for(int i=0;i<8;i++){int x=15+i*10;c.line(50+(i-4)*4,65,x,91-(i%2)*12,8,38);c.oval(x,91-(i%2)*12,5,5,37);}c.oval(50,43,29,27,38);c.oval(50,42,23,22,37);c.eyes(50,43,11);c.oval(50,57,5,3,10);}
            case 20->{c.sky(28,48);c.rect(0,75,100,25,44);c.rect(0,87,100,3,41);c.poly(9,19,53,35,32,67,32,83,53);c.rect(11,52,78,23,9);c.rect(36,36,30,18,27);c.rect(49,36,3,18,4);c.oval(27,76,12,12,5);c.oval(73,76,12,12,5);c.oval(27,76,5,5,42);c.oval(73,76,5,5,42);c.rect(79,57,9,7,14);}
            case 21->{c.sky(28,48);c.rect(0,78,100,22,3);c.rect(0,80,100,4,42);c.rect(14,40,60,37,9);c.rect(23,27,19,30,31);c.rect(45,40,25,18,27);c.rect(66,32,8,10,4);c.rect(74,52,15,25,12);for(int x=23;x<90;x+=20){c.oval(x,79,9,9,5);c.oval(x,79,4,4,42);}c.cloud(75,14);}
            case 22->{c.sky(28,27);c.ground(45);c.oval(50,77,29,22,41);c.oval(50,49,23,22,45);c.oval(50,23,18,16,45);c.rect(32,8,36,10,5);c.rect(38,0,24,13,5);c.eyes(50,22,7);c.poly(12,49,26,64,29,50,30);c.rect(26,38,49,7,9);c.rect(63,42,7,19,9);c.oval(50,51,3,3,5);c.oval(50,72,3,3,5);}
            case 23->{c.ground(18);c.plant(50,98);c.petals(50,36,8);}
            case 24->{c.rect(0,76,100,24,6);c.oval(50,60,28,32,14);c.oval(50,60,23,26,15);for(int i=24;i<76;i+=12)for(int j=42;j<84;j+=11)c.line(i,j,i+9,j+9,2,2);c.poly(19,35,36,22,5,49,23,51,0,61,22,78,5,65,37);}
            case 25->{c.rect(0,77,100,23,1);c.poly(9,21,36,50,91,79,36);c.oval(50,35,29,21,8);c.oval(50,32,23,15,9);for(int i=0;i<8;i++)c.oval(34+(i*17)%35,31+(i*11)%36,2,2,14);c.poly(20,26,27,44,16,49,3,55,18,74,26,50,33);}
            case 26->{c.rect(0,82,100,18,6);c.oval(50,61,27,32,18);c.oval(50,40,19,27,17);c.oval(44,47,8,22,48);c.line(49,15,53,2,5,3);c.oval(62,13,13,7,20);}
            case 27->{c.rect(0,0,100,100,40);c.poly(2,29,45,50,96,71,45);for(int i=0;i<4;i++)c.line(34+i*8,50,52+i*3,81,2,3);c.oval(50,36,27,23,45);c.oval(50,30,22,19,37);c.oval(45,16,13,11,8);}
            case 28->{c.rect(0,0,100,100,32);for(int i=0;i<12;i++)c.oval((i*31+5)%100,(i*17+8)%100,1.7,1.7,45);c.oval(50,50,29,29,35);c.oval(44,42,20,20,34);c.line(15,68,86,26,7,14);c.line(15,68,86,26,3,47);c.oval(83,78,8,8,29);}
            case 29->{c.sky(27,48);c.ground(20);c.line(6,75,91,60,6,3);c.oval(49,51,19,25,30);c.oval(63,32,14,15,29);c.oval(67,29,4,4,5);c.poly(14,75,32,91,38,75,40);c.oval(42,54,13,15,31);c.poly(29,39,70,23,94,48,74);c.line(49,73,49,78,3,11);c.line(57,72,60,77,3,11);}
            case 30->{c.rect(0,0,100,100,31);c.oval(50,54,41,44,14);c.rect(28,24,44,58,4);c.rect(34,31,32,45,47);c.rect(39,35,22,38,14);c.rect(26,21,48,7,3);c.rect(25,77,50,7,3);c.line(35,21,43,7,4,4);c.line(65,21,57,7,4,4);c.line(43,7,57,7,4,4);}
            case 31->{c.sky(28,27);c.ground(19);c.oval(50,34,29,29,9);c.oval(50,34,19,29,11);c.oval(50,34,8,29,14);c.poly(9,29,52,43,71,57,71,71,52);c.line(43,69,44,81,3,3);c.line(57,69,56,81,3,3);c.rect(40,80,20,13,2);}
            case 32->{c.sky(43,25);c.poly(35,12,45,26,25,50,16,74,25,88,45);c.line(50,17,50,82,4,4);c.line(50,82,61,90,4,4);for(int i=0;i<5;i++)c.line(15+i*17,4+(i%2)*15,12+i*17,16+(i%2)*15,2,27);}
            case 33->{c.rect(0,78,100,22,3);c.rect(14,25,72,55,5);c.rect(18,48,64,28,45);for(int i=1;i<8;i++)c.line(18+i*8,48,18+i*8,76,1,4);for(int i:new int[]{1,2,4,5,6})c.rect(15+i*8,48,5,17,5);c.rect(26,29,48,17,31);c.rect(32,33,36,3,41);}
            case 34->{c.rect(0,79,100,21,4);c.oval(50,70,29,24,9);c.rect(21,43,58,26,12);c.oval(50,44,29,13,41);c.oval(50,44,22,8,1);for(int x=28;x<80;x+=11)c.line(x,56,x+2,73,2,14);c.line(14,18,49,43,4,3);c.line(85,18,54,40,4,3);}
            case 35->{c.sky(27,48);c.oval(35,39,17,20,45);c.oval(65,39,17,20,45);c.oval(50,57,32,20,14);for(int x=30;x<78;x+=18)c.rect(x,40,7,33,5);c.oval(75,52,12,13,11);c.oval(77,48,3,3,5);c.line(75,42,82,27,2,5);c.line(68,42,63,27,2,5);}
            case 36->{c.sky(27,48);c.oval(50,58,29,29,9);c.oval(50,30,15,12,5);c.line(50,30,50,87,4,5);for(int side:new int[]{-1,1}){c.oval(50+side*15,50,6,6,5);c.oval(50+side*12,73,5,5,5);c.line(50+side*22,45,50+side*37,35,3,5);c.line(50+side*24,65,50+side*39,68,3,5);}}
            case 37->{c.ground(18);c.oval(48,66,32,22,3);for(int i=0;i<12;i++){double a=(i*.75+2.5);int x=(int)(48+31*Math.cos(a)),y=(int)(66+24*Math.sin(a));c.poly(2,x,y,x-7,y-12,x+7,y-12);}c.oval(70,71,17,13,6);c.oval(76,67,3,3,5);c.oval(86,74,4,3,5);}
            case 38->{c.sky(27,48);c.ground(18);for(int i=0;i<8;i++)c.oval(50+Math.cos(i)*22,53+Math.sin(i)*19,15,15,41);c.oval(50,54,32,24,45);c.oval(73,48,17,18,4);c.oval(76,44,4,4,45);c.rect(31,72,7,16,4);c.rect(60,72,7,16,4);}
            case 39->{c.sky(27,48);c.ground(18);c.oval(37,27,11,25,41);c.oval(62,27,11,25,41);c.oval(37,25,5,18,40);c.oval(62,25,5,18,40);c.oval(50,60,29,27,45);c.eyes(50,54,12);c.oval(50,65,5,3,8);c.oval(34,69,7,4,40);c.oval(66,69,7,4,40);}
            case 40->{c.animalHead(2,3,6,false);c.oval(50,76,8,10,8);c.rect(45,81,10,5,9);}
            case 41->{c.sky(27,48);c.ground(19);c.plant(50,97);c.petals(50,38,14);c.oval(50,38,10,10,3);c.oval(50,38,5,5,2);}
            case 42->{c.sky(27,19);c.mountain(44,43);c.line(57,27,57,91,12,45);c.line(59,28,59,87,6,28);c.oval(58,91,29,8,25);c.oval(58,89,23,4,27);c.rect(0,93,100,7,26);}
            case 43->{c.sky(28,27);c.ground(45);c.oval(50,56,29,37,31);c.oval(50,65,19,26,45);c.oval(50,33,17,15,5);c.oval(42,31,8,8,45);c.oval(58,31,8,8,45);c.eyes(50,31,8);c.poly(11,44,41,56,41,50,51);c.oval(35,93,12,5,11);c.oval(65,93,12,5,11);}
            case 44->{c.sky(34,48);c.ground(15);c.rect(45,48,10,44,3);c.oval(49,40,29,27,12);c.oval(30,41,17,17,9);c.oval(63,32,19,17,14);c.oval(73,47,14,14,11);for(int i=0;i<5;i++)c.oval(11+i*20,78+(i%2)*9,4,3,i%2==0?9:14);}
            default->throw new IllegalArgumentException();
        }
        return new Picture(w,h,c.pix);
    }
    static int painted(BitSet bits,int size){return bits.get(0,size).cardinality();}
    static boolean paint(Picture p,BitSet bits,int cell,int color){if(cell<0||cell>=p.pixels.length||color!=p.pixels[cell]||bits.get(cell))return false;bits.set(cell);return true;}
    static final class Progress {
        final Path file;final Properties data=new Properties();
        Progress(Path file){this.file=file;try{if(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)&&Files.size(file)<100_000)try(var in=Files.newInputStream(file)){data.load(in);}}catch(IOException|IllegalArgumentException ignored){}}
        private static String key(int game,int level){return game+"."+level;}
        BitSet marks(int game,int level,int cells){try{byte[] b=Base64.getDecoder().decode(data.getProperty(key(game,level),""));BitSet bits=BitSet.valueOf(b);if(bits.length()>cells)bits.clear(cells,bits.length());return bits;}catch(IllegalArgumentException ex){return new BitSet();}}
        void put(int game,int level,BitSet bits){data.setProperty(key(game,level),Base64.getEncoder().encodeToString(bits.toByteArray()));}
        boolean done(int game,int level){Picture p=picture(level,game==56);return painted(marks(game,level,p.pixels.length),p.pixels.length)==p.pixels.length;}
        boolean unlocked(int game,int level){return level==0||done(game,level-1);}
        void save()throws IOException{Files.createDirectories(file.getParent());Path tmp=Files.createTempFile(file.getParent(),"arcade-art-",".tmp");try{try(var out=Files.newOutputStream(tmp)){data.store(out,"Arcade coloring progress");}try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}}
    }
    record Mix(int[] pigments,int first,int second,int target){}
    static final int[] PIGMENTS={0xffe94342,0xffedb92f,0xff3d83cf,0xff24a67b,0xff803cc0,0xffef793a,0xfff8f3e6,0xff343640,0xffe78ab9,0xff7e522e,0xff75cfda,0xff9bb849};
    static int blend(int a,int b){return 0xff000000|((((a>>>16&255)+(b>>>16&255))/2)<<16)|((((a>>>8&255)+(b>>>8&255))/2)<<8)|(((a&255)+(b&255))/2);}
    static Mix mix(int n){Random r=new Random(47_000L+n);List<Integer> all=new ArrayList<>();for(int i=0;i<PIGMENTS.length;i++)all.add(i);Collections.shuffle(all,r);int[] p=all.subList(0,8).stream().mapToInt(Integer::intValue).toArray();int a=r.nextInt(8),b=(a+1+r.nextInt(7))%8;return new Mix(p,p[a],p[b],blend(PIGMENTS[p[a]],PIGMENTS[p[b]]));}
    static final class Tubes {
        static final int CAP=4;final int[][] rows;final int[] size;final Deque<int[][]> undo=new ArrayDeque<>();final Deque<int[]> undoSize=new ArrayDeque<>();final List<int[]> solution=new ArrayList<>();
        Tubes(int level){int colors=3+Math.min(5,level/4);rows=new int[colors+2][CAP];size=new int[rows.length];for(int i=0;i<colors;i++){Arrays.fill(rows[i],i);size[i]=CAP;}
            Random r=new Random(65000L+level);for(int k=0;k<100+level*4;k++){int a=r.nextInt(rows.length),b=r.nextInt(rows.length);if(a==b||size[a]==0||size[b]>=CAP)continue;int col=rows[a][size[a]-1],group=0;for(int i=size[a]-1;i>=0&&rows[a][i]==col;i--)group++;
                if(size[b]>0&&rows[b][size[b]-1]==col)continue;
                int max=Math.min(CAP-size[b],group);if(group<size[a])max=Math.min(max,group-1);if(max<1)continue;
                int amount=1+r.nextInt(max);for(int i=0;i<amount;i++)rows[b][size[b]++]=rows[a][--size[a]];solution.addFirst(new int[]{b,a});
            }
            if(won()){solution.clear();int a=-1,b=-1,empty=-1;for(int i=0;i<rows.length;i++){if(size[i]==0)empty=i;else if(a<0)a=i;else if(b<0)b=i;}rows[empty][size[empty]++]=rows[a][--size[a]];rows[empty][size[empty]++]=rows[b][--size[b]];solution.add(new int[]{empty,b});solution.add(new int[]{empty,a});}
        }
        int top(int i){return size[i]==0?-1:rows[i][size[i]-1];}
        boolean pour(int a,int b){if(a<0||b<0||a>=rows.length||b>=rows.length||a==b||size[a]==0||size[b]>=CAP||size[b]>0&&top(a)!=top(b))return false;
            if(undo.size()>=200){undo.removeLast();undoSize.removeLast();}undo.push(Arrays.stream(rows).map(int[]::clone).toArray(int[][]::new));undoSize.push(size.clone());int c=top(a);while(size[a]>0&&size[b]<CAP&&top(a)==c){size[a]--;rows[b][size[b]++]=c;}return true;}
        boolean undo(){if(undo.isEmpty())return false;int[][] previous=undo.pop();int[] sizes=undoSize.pop();for(int i=0;i<rows.length;i++)System.arraycopy(previous[i],0,rows[i],0,CAP);System.arraycopy(sizes,0,size,0,size.length);return true;}
        boolean won(){for(int i=0;i<rows.length;i++){if(size[i]==0)continue;if(size[i]!=CAP)return false;for(int j=1;j<CAP;j++)if(rows[i][j]!=rows[i][0])return false;}return true;}
    }
}
