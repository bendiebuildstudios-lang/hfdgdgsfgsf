package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.nio.file.*;

public final class FortniteArcadeArtSmoke {
    static void check(boolean ok,String s){if(!ok)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        for(boolean realistic:new boolean[]{false,true}){Set<String> seen=new HashSet<>();int count=realistic?FortniteArcadeArt.REALISTIC:FortniteArcadeArt.GALLERY;
            for(int i=0;i<count;i++){var p=FortniteArcadeArt.picture(i,realistic);check(p.pixels().length==p.cols()*p.rows(),"picture dimensions");if(realistic)check(p.pixels().length==280,"realistic cell count");
                check(Arrays.stream(p.pixels()).allMatch(x->x>=0&&x<50),"palette bounds");check(Arrays.stream(p.pixels()).distinct().count()>=3,"minimum actual colors");check(seen.add(Arrays.toString(p.pixels())),"duplicate picture "+i);}
        }
        var p=FortniteArcadeArt.picture(0,false);BitSet marks=new BitSet();
        check(!FortniteArcadeArt.paint(p,marks,0,(p.pixels()[0]+1)%50),"wrong color");
        check(FortniteArcadeArt.paint(p,marks,0,p.pixels()[0]),"correct color");
        check(!FortniteArcadeArt.paint(p,marks,0,p.pixels()[0]),"no double count");
        Path dir=Files.createTempDirectory("fortnite-arcade-art");
        try{Path f=dir.resolve("progress.properties");var pr=new FortniteArcadeArt.Progress(f);pr.put(38,0,marks);pr.save();var reload=new FortniteArcadeArt.Progress(f);check(reload.marks(38,0,p.pixels().length).equals(marks),"partial retained");
            check(!reload.unlocked(38,1),"next locked");marks.set(0,p.pixels().length);reload.put(38,0,marks);reload.save();check(new FortniteArcadeArt.Progress(f).unlocked(38,1),"next unlocked after restart");check(!new FortniteArcadeArt.Progress(f).unlocked(56,1),"separate mode");
        }finally{Files.deleteIfExists(dir.resolve("progress.properties"));Files.deleteIfExists(dir);}
        for(int i=0;i<30;i++){var mix=FortniteArcadeArt.mix(i);check(mix.pigments().length==8,"pigments");check(mix.first()!=mix.second(),"distinct");check(FortniteArcadeArt.blend(FortniteArcadeArt.PIGMENTS[mix.first()],FortniteArcadeArt.PIGMENTS[mix.second()])==mix.target(),"target reachable");}
        for(int level=0;level<50;level++){var tubes=new FortniteArcadeArt.Tubes(level);check(!tubes.won(),"scrambled");int[] sizes=tubes.size.clone();int[][] original=Arrays.stream(tubes.rows).map(int[]::clone).toArray(int[][]::new);check(!tubes.pour(0,0),"self pour rejected");check(!tubes.pour(-1,0),"invalid source rejected");
            List<int[]> moves=new ArrayList<>(tubes.solution);check(!moves.isEmpty(),"solvability witness missing");int[] first=moves.getFirst();check(tubes.pour(first[0],first[1]),"legal first");check(tubes.undo(),"undo");check(Arrays.equals(sizes,tubes.size)&&Arrays.deepEquals(original,tubes.rows),"undo exact");
            for(int[] move:moves)check(tubes.pour(move[0],move[1]),"reverse witness move invalid #"+level);check(tubes.won(),"solvability witness failed #"+level);
        }
        System.out.println("Fortnite art arcade: 80 distinct pictures, persistent progress, 30 pigment targets and 50 solvable tube layouts passed.");
    }
}
