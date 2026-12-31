package uk.bendiebuildstudios.partygames;

/** Deterministic decorative crane choreography. No real entity movement or gameplay action. */
final class PartyParadeClawMotion {
    record Point(double x,double y,double z,float yaw){}
    record Transfer(Point figure,Point gripper,boolean gripping){}
    private PartyParadeClawMotion(){}
    private static double clamp(double t){return Math.min(1,Math.max(0,t));}
    private static double ease(double t){t=clamp(t);return t*t*(3-2*t);}
    private static Point up(Point p,double amount){return new Point(p.x(),p.y()+amount,p.z(),p.yaw());}
    private static Point mix(Point a,Point b,double t){
        t=ease(t);
        float dyaw=(float)(((b.yaw()-a.yaw()+540.0)%360.0)-180.0);
        return new Point(a.x()+(b.x()-a.x())*t,a.y()+(b.y()-a.y())*t,a.z()+(b.z()-a.z())*t,a.yaw()+dyaw*(float)t);
    }
    private static double between(double value,double a,double b){return (value-a)/(b-a);}
    static Transfer at(Point pickup,Point delivery,double progress){
        if(pickup==null&&delivery==null)return null;
        if(pickup==null)return new Transfer(delivery,null,false);
        if(delivery==null)return new Transfer(pickup,up(pickup,3.45),false);
        double p=clamp(progress);
        if(p<.08)return new Transfer(pickup,up(pickup,3.45),false);
        if(p<.20)return new Transfer(pickup,up(pickup,3.45+(2.10-3.45)*ease(between(p,.08,.20))),false);
        if(p<.34){
            var figure=up(pickup,1.52*ease(between(p,.20,.34)));
            return new Transfer(figure,up(figure,2.10),true);
        }
        if(p<.57){
            var figure=mix(up(pickup,1.52),up(delivery,1.52),between(p,.34,.57));
            return new Transfer(figure,up(figure,2.10),true);
        }
        if(p<.71){
            var figure=up(delivery,1.52*(1-ease(between(p,.57,.71))));
            return new Transfer(figure,up(figure,2.10),true);
        }
        if(p<.82)return new Transfer(delivery,up(delivery,2.10+(3.45-2.10)*ease(between(p,.71,.82))),false);
        if(p<.92)return new Transfer(delivery,mix(up(delivery,3.45),up(pickup,3.45),between(p,.82,.92)),false);
        return new Transfer(delivery,up(pickup,3.45),false);
    }
}
