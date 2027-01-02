package uk.bendiebuildstudios.partygames;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Validates real perspective depth and bounded GUI extraction without Minecraft. */
public final class RideShopProjectionSmoke {
    private static void expect(boolean v,String message){if(!v)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        int bg=0xff0a1328,red=0xffed7594,blue=0xff83c9ec;
        var canvas=new RideShopProjection.Canvas(80,50,bg,65,.5);
        canvas.box(-1,-1,5,2,2,1,blue);canvas.box(-.5f,-.5f,2,1,1,1,red);
        expect(canvas.colors[25*80+40]==red,"Nearest solid surface wins at center");
        var opposite=new RideShopProjection.Canvas(80,50,bg,65,.5);
        opposite.box(-.5f,-.5f,2,1,1,1,red);opposite.box(-1,-1,5,2,2,1,blue);
        expect(opposite.colors[25*80+40]==red,"Depth independent of box order");
        Set<Integer> hashes=new HashSet<>();
        for(int i=0;i<8;i++){
            var c=new RideShopProjection.Canvas(80,50,bg,62,.5);
            c.modelBox(-.66,-.66,-.725,1.32,1.32,1.45,red,i*Math.PI/4+.13,-.24,0,0,3.5);
            int count=0;Set<Integer> shades=new HashSet<>();for(int p:c.colors)if(p!=bg){count++;shades.add(p);}
            expect(count>50&&count<80*50,"Visible model not screen filling");expect(shades.size()>1,"Multiple shaded faces");
            hashes.add(java.util.Arrays.hashCode(c.colors));
            int[] area={0},spans={0};c.paint((x,y,w,h,color)->{expect(x>=5&&y>=9&&x+w<=165&&y+h<=109&&w>0&&h>0,"Clipped paint");area[0]+=w*h;spans[0]++;},5,9,160,100);
            expect(area[0]==16000&&spans[0]<=4000,"Bounded complete run-length output");
        }
        expect(hashes.size()>=4,"Rotating preview changes actual projected shape");
        var clip=new RideShopProjection.Canvas(160,90,bg,90,.5);clip.box(-1,-1,-.5f,2,2,4,blue);expect(clip.colors[45*160+80]!=bg,"Near clipping keeps geometry");
        String screen=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/RideShop3DPreviewScreen.java"));
        String shop=Files.readString(Path.of("src/main/java/uk/bendiebuildstudios/partygames/PartyRideShopScreen.java"));
        expect(screen.contains("RideScenery3D.draw(theme,sink")&&screen.contains("RideScenery3D.drawExtreme(theme,sink"),"Uses actual scenery");
        expect(!screen.contains("RideShop.activate")&&!screen.contains("PartyRhythmRide.selectTheme(")&&!screen.contains("RideLyricCueAudio"),"Scenery is silent and does not purchase/equip");
        expect(shop.contains("RideShop3DPreviewScreen.blocks")&&shop.contains("PREVIEW 3D")&&shop.contains("RideShop3DPreviewScreen.open(this,p)"),"Explicit preview routes");
        System.out.println("Shop 3D perspective, depth and bounded paint passed.");
    }
}
