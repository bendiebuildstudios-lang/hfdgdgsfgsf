package uk.bendiebuildstudios.partygames;
import java.util.Arrays;
public final class BoardWinningLineSmoke {
    private static int checks;
    private static void check(boolean b){checks++;if(!b)throw new AssertionError("case "+checks);}
    private static void near(double a,double b){check(Math.abs(a-b)<1e-8);}
    public static void main(String[] args){
        int[][] lines={{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
        for(int value:new int[]{1,2})for(int[] expected:lines){
            int[] b=new int[9];for(int i:expected)b[i]=value;
            check(Arrays.equals(BoardWinningLine.find(b,3,3,3,value),expected));
            check(Arrays.equals(BoardWinningLine.find(b,3,3,3),expected));
            check(BoardWinningLine.find(b,3,3,3,3-value).length==0);
            var flat=BoardWinningLine.segment(expected,3,10,20,30,30,0);
            near(flat.x1(),10+(expected[0]%3+.5)*30);
            near(flat.y1(),20+(expected[0]/3+.5)*30);
            near(flat.x2(),10+(expected[2]%3+.5)*30);
            near(flat.y2(),20+(expected[2]/3+.5)*30);
            var extended=BoardWinningLine.segment(expected,3,10,20,30,30,6);
            near(extended.length(),flat.length()+12);
            // Actual marks remain on the shared line, not an unrelated row.
            for(int i:expected){double x=10+(i%3+.5)*30,y=20+(i/3+.5)*30;
                near((x-extended.x1())*(extended.y2()-extended.y1())-(y-extended.y1())*(extended.x2()-extended.x1()),0);}
        }
        int[] c4=new int[42];for(int i=0;i<5;i++)c4[35+i]=2;
        check(Arrays.equals(BoardWinningLine.find(c4,6,7,4),new int[]{35,36,37,38}));
        check(Arrays.equals(ConnectFourTableGeometry.winningLine(c4,2),new int[]{35,36,37,38}));
        var upright=BoardWinningLine.segment(new int[]{0,8,16,24},7,-.46,.90,.13,-.13,0);
        near(upright.x1(),-.395);near(upright.y1(),.835);near(upright.x2(),-.005);near(upright.y2(),.445);
        var flat=BoardWinningLine.segment(new int[]{2,4,6},3,-.45,-.45,.3,.3,.99);
        near(flat.length(),Math.hypot(.6,.6)+.27); // cap extension to within endpoint marks
        check(BoardWinningLine.find(new int[9],3,3,3).length==0);
        check(BoardWinningLine.find(new int[42],3,3,3).length==0);
        check(BoardWinningLine.find(c4,6,7,4,0).length==0);
        check(BoardWinningLine.segment(new int[0],7,0,0,1,1,0)==null);
        check(BoardWinningLine.segment(new int[]{4,4},3,0,0,1,1,0)==null);
        System.out.println("Board winning-line smoke passed: "+checks+" checks.");
    }
}
