package uk.bendiebuildstudios.partygames;

import java.util.Arrays;
import java.util.Random;

/** Independent rules: board cells identify seat, never a color. Row 0 is the bottom. */
final class MemoryFourRules {
    static final int ROWS=6,COLS=7;
    private final int[] board=new int[ROWS*COLS];
    private final int[] colors={-1,-1};
    private final int[] score={0,0};
    private int turn,winner=-1;
    private boolean started;
    int[] board(){return board.clone();} int[] colors(){return colors.clone();} int[] score(){return score.clone();}
    int turn(){return turn;} int winner(){return winner;} boolean started(){return started;}
    boolean select(int side,int color){
        if(side<0||side>1||color<0||color>3||colors[1-side]==color)return false;
        colors[side]=colors[side]==color?-1:color;
        return true;
    }
    boolean start(){if(started||winner>=0||colors[0]<0||colors[1]<0)return false;started=true;return true;}
    int row(int column){if(column<0||column>=COLS)return -1;for(int row=0;row<ROWS;row++)if(board[row*COLS+column]==0)return row;return -1;}
    int drop(int side,int column){
        if(!started||winner>=0||side!=turn||colors[side]<0)return -1;
        int row=row(column);if(row<0)return -1;
        board[row*COLS+column]=side+1;
        if(winAt(board,row,column,side+1)){winner=side;score[side]++;}
        else if(Arrays.stream(board).allMatch(x->x!=0))winner=2;
        else turn=1-turn;
        return row;
    }
    void reset(){Arrays.fill(board,0);turn=1-turn;winner=-1;started=false;}
    static boolean winAt(int[] board,int row,int col,int owner){
        for(int[] dir:new int[][]{{1,0},{0,1},{1,1},{1,-1}}){int count=1;for(int sign:new int[]{-1,1}){int r=row+dir[0]*sign,c=col+dir[1]*sign;while(r>=0&&r<ROWS&&c>=0&&c<COLS&&board[r*COLS+c]==owner){count++;r+=dir[0]*sign;c+=dir[1]*sign;}}if(count>=4)return true;}
        return false;
    }
    int bot(Random rng){
        int[] legal=new int[COLS];int size=0;
        for(int c=0;c<COLS;c++)if(row(c)>=0)legal[size++]=c;
        if(size==0)return -1;
        if(rng.nextDouble()<.72)for(int who:new int[]{2,1})for(int i=0;i<size;i++){int c=legal[i],r=row(c);board[r*COLS+c]=who;boolean wins=winAt(board,r,c,who);board[r*COLS+c]=0;if(wins)return c;}
        if(row(3)>=0&&rng.nextDouble()<.45)return 3;
        return legal[rng.nextInt(size)];
    }
    /** Read-only network snapshots: validate dimensions, gravity, ownership, turn and result before accepting. */
    boolean restore(int[] b,int[] c,int[] s,int t,int w,boolean playing){
        if(b.length!=42||c.length!=2||s.length!=2||t<0||t>1||w< -1||w>2||s[0]<0||s[1]<0||s[0]>100000||s[1]>100000)return false;
        if(c[0]<-1||c[0]>3||c[1]<-1||c[1]>3||c[0]>=0&&c[0]==c[1])return false;
        int[] totals=new int[3];boolean win0=false,win1=false;
        for(int i=0;i<b.length;i++){int v=b[i];if(v<0||v>2||v!=0&&i>=7&&b[i-7]==0)return false;totals[v]++;if(v==1)win0|=winAt(b,i/7,i%7,1);if(v==2)win1|=winAt(b,i/7,i%7,2);}
        if(Math.abs(totals[1]-totals[2])>1||win0&&win1||w==0&&!win0||w==1&&!win1||w==2&&(totals[0]!=0||win0||win1)||w==-1&&(win0||win1||totals[0]==0)||!playing&&totals[0]!=42)return false;
        System.arraycopy(b,0,board,0,42);System.arraycopy(c,0,colors,0,2);System.arraycopy(s,0,score,0,2);turn=t;winner=w;started=playing;return true;
    }
}
