package uk.bendiebuildstudios.partygames;

public final class TableSeatOrientationSmoke {
    private static void check(boolean ok,String hint){if(!ok)throw new AssertionError(hint);}
    public static void main(String[] args){
        int n=0;
        double[][] seats={{0,1},{1,0},{0,-1},{-1,0}};
        double[][] corners={{-1,-1},{-1,1},{1,1},{1,-1}};
        for(int turning=0;turning<4;turning++){
            for(int side=0;side<4;side++){
                double x=seats[side][0],z=seats[side][1];
                double dx=switch(turning){case 0->-x;case 1->z;case 2->x;default->-z;};
                double dz=switch(turning){case 0->-z;case 1->-x;case 2->z;default->x;};
                check(TableSeatOrientation.side(turning,dx,dz)==side,"seat from world coords");n++;
                check(TableSeatOrientation.side(turning,-dx,-dz)==(side+2)%4,"opposite seats");n++;
                for(int corner=0;corner<4;corner++){
                    int uv=TableSeatOrientation.textureCorner(corner,side);
                    double ax=TableSeatOrientation.orientedX(corners[uv][0],corners[uv][1],side);
                    double az=TableSeatOrientation.orientedZ(corners[uv][0],corners[uv][1],side);
                    check(ax==corners[corner][0]&&az==corners[corner][1],"UV and geometry agree");n++;
                    if(uv==1||uv==2){check(ax*x+az*z>0,"art bottom faces seat");n++;}
                }
            }
            check(TableSeatOrientation.side(turning,0,0)==0,"center fallback");n++;
        }
        System.out.println("Table seat orientation smoke passed ("+n+" checks)");
    }
}
