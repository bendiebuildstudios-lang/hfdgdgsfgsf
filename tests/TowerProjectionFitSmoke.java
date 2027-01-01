package uk.bendiebuildstudios.partygames;
public final class TowerProjectionFitSmoke {
    public static void main(String[] args){
        int c=64,r=64;boolean[] mask=new boolean[c*r];
        var expected=new TowerProjectionFit.Rect(.13,.06,.73,.78);
        for(int y=0;y<r;y++)for(int x=0;x<c;x++)mask[y*c+x]=NightShowSilhouette.contains(((x+.5)/c-expected.left())/expected.width(),1-((y+.5)/r-expected.bottom())/expected.height());
        var fit=TowerProjectionFit.fit(mask,c,r,false);
        if(fit.score()<.88||Math.abs(fit.rect().left()-expected.left())>.05||Math.abs(fit.rect().bottom()-expected.bottom())>.05||Math.abs(fit.rect().width()-expected.width())>.07||Math.abs(fit.rect().height()-expected.height())>.07)throw new AssertionError(fit);
        boolean rejected=false;try{TowerProjectionFit.fit(new boolean[c*r],c,r,false);}catch(IllegalArgumentException e){rejected=true;}
        if(!rejected)throw new AssertionError("Empty data accepted");
        System.out.println("Tower projection fit smoke passed: "+fit);
    }
}
