package uk.bendiebuildstudios.partygames;

public final class BendieFireworkSmoke {
    private static int checks;
    private static void check(boolean b){checks++;if(!b)throw new AssertionError("case "+checks);}
    private static void near(double a,double b){check(Math.abs(a-b)<1e-7);}
    public static void main(String[] args){
        check(BendieFireworkGeometry.cooldownReady(Long.MIN_VALUE,-50));
        check(!BendieFireworkGeometry.cooldownReady(1000,1899));
        check(BendieFireworkGeometry.cooldownReady(1000,1900));
        near(BendieFireworkGeometry.recoil(0),1);near(BendieFireworkGeometry.recoil(175),.5);near(BendieFireworkGeometry.recoil(350),0);
        check(BendieFireworkGeometry.active(0));check(!BendieFireworkGeometry.active(BendieFireworkGeometry.END_MS));
        check(!BendieFireworkGeometry.burst(BendieFireworkGeometry.RISE_MS-1));
        check(BendieFireworkGeometry.burst(BendieFireworkGeometry.RISE_MS));
        near(BendieFireworkGeometry.fade(BendieFireworkGeometry.FADE_START_MS),1);
        near(BendieFireworkGeometry.fade(BendieFireworkGeometry.END_MS),0);
        var initial=BendieFireworkGeometry.rocket(0);var end=BendieFireworkGeometry.rocket(BendieFireworkGeometry.RISE_MS);
        check(initial.z()<end.z());check(initial.y()<end.y());near(end.z(),BendieFireworkGeometry.FORWARD+.55);
        check(BendieFireworkGeometry.dot(500,0,0,42)==null);
        check(BendieFireworkGeometry.dot(2000,-1,0,42)==null);
        check(BendieFireworkGeometry.dot(2000,0,9,42)==null);
        for(int pixel=0;pixel<64;pixel++){
            var uv=BendieFireworkGeometry.uv(pixel,false);var hat=BendieFireworkGeometry.uv(pixel,true);
            near(uv.u(),(8+pixel%8+.5)/64.0);near(uv.v(),(8+pixel/8+.5)/64.0);
            near(hat.u()-uv.u(),.5);near(hat.v(),uv.v());
            for(int sub=0;sub<9;sub++){
                var p=BendieFireworkGeometry.dot(1800,pixel,sub,1234);
                check(p.equals(BendieFireworkGeometry.dot(1800,pixel,sub,1234)));
                check(Math.abs(p.x())<6&&p.y()>11&&p.y()<24&&Math.abs(p.z()-23.55)<.05);
                check(p.alpha()>0&&p.alpha()<=1&&p.size()>0&&p.size()<.25&&p.size()>.20);
            }
        }
        // At full bloom, each three-by-three skin pixel nearly tiles the next one without a large gap.
        for(int px=0;px<63;px++){if(px%8==7)continue;var a=BendieFireworkGeometry.dot(1800,px,5,1);var b=BendieFireworkGeometry.dot(1800,px+1,3,1);check(Math.abs(a.x()-b.x())-a.size()-b.size()<.05);}
        var topLeft=BendieFireworkGeometry.dot(1800,0,4,2);
        var topRight=BendieFireworkGeometry.dot(1800,7,4,2);
        var lowerLeft=BendieFireworkGeometry.dot(1800,56,4,2);
        check(topLeft.x()>topRight.x());check(topLeft.y()>lowerLeft.y());
        for(int i=0;i<112;i++){
            var g=BendieFireworkGeometry.glitter(2400,i,437);check(g!=null&&g.alpha()>=0&&g.alpha()<=1&&g.size()<=.09);
            check(Math.abs(g.x())<10&&g.y()>7&&g.y()<27);
        }
        for(int i=0;i<42;i++){
            var p=BendieFireworkGeometry.trail(900,i,39);if(p!=null)check(p.alpha()>=0&&p.alpha()<=1&&p.size()<=.1);
        }
        check(BendieFireworkGeometry.glitter(BendieFireworkGeometry.END_MS,0,34)==null);
        check(BendieFireworkGeometry.MAX_SHOTS==4);
        System.out.println("Bendie portrait firework smoke passed: "+checks+" checks.");
    }
}
