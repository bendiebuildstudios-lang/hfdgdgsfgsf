package uk.bendiebuildstudios.partygames;
public final class RideBubbleTargetsSmoke {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        for(int size:new int[]{3,4,8,17,31,64,160})for(int tint:new int[]{0xffff355b,0xff31b8ff,0xffad62ff}){
            int cx=180,cy=90,left=cx-size/2,top=cy-size/2;int[] n={0,0,0};
            RideBubbleTargets.draw2D((x,y,w,h,c)->{check(w>0&&h>0&&x>=left&&y>=top&&x+w<=left+size&&y+h<=top+size);n[0]++;if((c>>>24)<150)n[1]++;if((c>>>24)>200)n[2]++;},cx,cy,size,tint);
            check(n[0]>0&&n[0]<=40&&n[2]>0);if(size>=4)check(n[1]>0);
        }
        for(int tint:new int[]{0xffff355b,0xff31b8ff,0xffad62ff}){
            float x=-1.31f,y=-.9f,z=2.1f,w=1.25f,h=1.25f,d=1.4f;int[] n={0,0,0};
            RideBubbleTargets.draw3D((a,b,c,bw,bh,bd,col)->{
                check(bw>0&&bh>0&&bd>0&&a>=x-.00001f&&b>=y-.00001f&&c>=z-.00001f&&a+bw<=x+w+.00001f&&b+bh<=y+h+.00001f&&c+bd<=z+d+.00001f);
                int alpha=col>>>24;check(alpha>0&&alpha<255);n[0]++;if(alpha<120)n[1]++;if(alpha>200)n[2]++;
                if(tint==0xffad62ff)check((col&255)>=((col>>>8)&255)&&((col>>>16)&255)>=((col>>>8)&255));
            },x,y,z,w,h,d,tint);
            check(n[0]==35&&n[1]>0&&n[2]>0);
        }
        System.out.println("Bubble skins: 2D/3D bounds, translucent centers, bright rims, simultaneous color and box budgets passed");
    }
}
