package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.util.function.IntUnaryOperator;

/** Pure album metadata. This class contains no song notes, audio or reconstructed music. */
final class AlbumCatalog {
    static final int DEFAULT_SECONDS=20,MAX_TRACKS=12,MAX_ALBUMS=32;
    record Track(int slot,String title) {
        Track {if(slot<1||slot>MAX_TRACKS||!validTitle(title))throw new IllegalArgumentException("Invalid track");}
    }
    record Album(String id,String title,int seconds,List<Track> tracks,String boundModel) {
        Album {
            if(!validId(id)||!validTitle(title)||!validSeconds(seconds)||tracks==null||tracks.size()>MAX_TRACKS)throw new IllegalArgumentException("Invalid album");
            tracks=List.copyOf(tracks);boundModel=boundModel==null?"":boundModel;
            if(boundModel.length()>32768||tracks.stream().map(Track::slot).distinct().count()!=tracks.size())throw new IllegalArgumentException("Invalid album data");
        }
        Album duration(int n){return new Album(id,title,n,tracks,boundModel);}
        Album model(String model){return new Album(id,title,seconds,tracks,model);}
        Album track(int slot,String title){
            var copy=new ArrayList<>(tracks);copy.removeIf(t->t.slot()==slot);copy.add(new Track(slot,title));
            copy.sort(Comparator.comparingInt(Track::slot));return new Album(id,this.title,seconds,copy,boundModel);
        }
    }
    private AlbumCatalog(){}
    static boolean validId(String s){return s!=null&&s.matches("[a-z0-9_-]{1,32}");}
    static boolean validTitle(String s){return s!=null&&!s.isBlank()&&s.length()<=80&&s.codePoints().noneMatch(Character::isISOControl);}
    static boolean validSeconds(int seconds){return seconds>=1&&seconds<=60;}
    static String resource(String id,int slot){if(!validId(id)||slot<1||slot>MAX_TRACKS)throw new IllegalArgumentException();return "albums/"+id+"/"+slot;}
    static String cover(String id){return Set.of("deadpool3","pixar","nickelodeon").contains(id)?id:"custom";}
    static Track choose(List<Track> installed,IntUnaryOperator random){
        if(installed.isEmpty())return null;return installed.get(random.applyAsInt(installed.size()));
    }
    static List<Album> defaults(){
        return List.of(preset("deadpool3","Deadpool 3","Bye Bye Bye","Like a Prayer"),
            preset("pixar","Pixar","Toy Story","Ratatouille","Up","Life Is a Highway","Finding Nemo"),
            preset("nickelodeon","Nickelodeon","Theme 1","Theme 2","Theme 3","Theme 4","Theme 5"));
    }
    private static Album preset(String id,String title,String... titles){
        var tracks=new ArrayList<Track>();for(int i=0;i<titles.length;i++)tracks.add(new Track(i+1,titles[i]));
        return new Album(id,title,DEFAULT_SECONDS,tracks,"");
    }
}
