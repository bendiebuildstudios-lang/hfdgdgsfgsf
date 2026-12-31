package uk.bendiebuildstudios.partygames;
public final class PopoutGeometrySmoke {
    static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    static void contained(PopoutGeometry.Rect r,PopoutGeometry.Area a){
        check(r.x()>=a.left()&&r.y()>=a.top()&&r.right()<=a.right()&&r.bottom()<=a.bottom()&&r.w()>0&&r.h()>0,"contained");
    }
    public static void main(String[] args){
        var a=new PopoutGeometry.Area(5,6,795,477);
        var r=PopoutGeometry.anchored(a,190,231,86,104,1,1);
        contained(r,a);check(r.right()==a.right()&&r.bottom()==a.bottom(),"bottom-right default");
        check(PopoutGeometry.corner(r,r.x()+1,r.y()+1)==PopoutGeometry.Corner.NW,"NW hit");
        check(PopoutGeometry.corner(r,r.right()-1,r.bottom()-1)==PopoutGeometry.Corner.SE,"SE hit");
        check(PopoutGeometry.corner(r,r.x()+r.w()/2,r.y()+r.h()/2)==null,"board click isn't grip");
        var nw=new PopoutGeometry.Resize(r,PopoutGeometry.Corner.NW,r.x(),r.y());
        var larger=PopoutGeometry.resize(a,nw,r.x()-80,r.y()-40,86,104);
        contained(larger,a);check(larger.w()==r.w()+80&&larger.h()==r.h()+40&&larger.right()==r.right()&&larger.bottom()==r.bottom(),"NW enlarge at right/bottom limit");
        var se=new PopoutGeometry.Resize(r,PopoutGeometry.Corner.SE,r.right(),r.bottom());
        var smaller=PopoutGeometry.resize(a,se,r.right()-1000,r.bottom()-1000,86,104);
        contained(smaller,a);check(smaller.x()==r.x()&&smaller.y()==r.y()&&smaller.w()==86&&smaller.h()==104,"SE shrink to readable minimum");
        var moved=PopoutGeometry.move(a,larger,-10000,-10000);contained(moved,a);check(moved.x()==a.left()&&moved.y()==a.top(),"drag clamps");
        var sq=PopoutGeometry.anchored(a,182,237,182,237,1,1);
        var sqDrag=new PopoutGeometry.Resize(sq,PopoutGeometry.Corner.NW,sq.x(),sq.y());
        var sqLarger=PopoutGeometry.square(a,sqDrag,sq.x()-47,sq.y()-40,6,61,8,5);
        contained(sqLarger,a);check((sqLarger.w()-6)%8==0&&sqLarger.w()-6==sqLarger.h()-61,"8x8 board snaps to equal cells");
        check(sqLarger.right()==sq.right()&&sqLarger.bottom()==sq.bottom(),"square opposite corner anchor");
        var scaleBase=PopoutGeometry.anchored(a,132,171,132,171,1,1);
        var scaled=PopoutGeometry.aspect(a,new PopoutGeometry.Resize(scaleBase,PopoutGeometry.Corner.NW,scaleBase.x(),scaleBase.y()),scaleBase.x()-100,scaleBase.y()-100,132,171,.65f,1.8f);
        contained(scaled.rect(),a);check(scaled.scale()>1&&scaled.scale()<=1.8f&&scaled.rect().right()==scaleBase.right(),"Bingo aspect with fixed corner");
        for(int w:new int[]{160,240,800})for(int h:new int[]{100,120,175,480}){
            var small=new PopoutGeometry.Area(5,4,w-5,h-23);
            var card=PopoutGeometry.anchored(small,228,190,112,100,1,1);contained(card,small);
            int padH=h<150?49:61,cell=PopoutGeometry.maxCell(small,6,padH,8);
            var checkers=PopoutGeometry.anchored(small,cell*8+6,cell*8+padH,cell*8+6,cell*8+padH,1,1);contained(checkers,small);
            check(checkers.w()-6==8*cell&&checkers.h()-padH==8*cell,"small checkers exact square");
            var duel=PopoutGeometry.anchored(small,190,231,86,82,1,1);contained(duel,small);
        }
        System.out.println("Popout geometry and compact screen smoke tests passed");
    }
}
