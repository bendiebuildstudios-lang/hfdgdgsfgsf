package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class AlbumCatalogSmoke {
    public static void main(String[] args){
        var albums=AlbumCatalog.defaults();assert albums.size()==3;
        var dead=albums.get(0);assert dead.tracks().size()==2&&dead.seconds()==20;
        assert dead.tracks().get(0).title().equals("Bye Bye Bye");
        assert AlbumCatalog.choose(dead.tracks(),n->0).equals(AlbumCatalog.choose(dead.tracks(),n->0));
        assert AlbumCatalog.choose(dead.tracks(),n->n-1).slot()==2;
        assert AlbumCatalog.choose(List.of(),n->0)==null;
        assert dead.duration(10).seconds()==10;
        assert dead.track(1,"My Clip").tracks().size()==2;
        assert dead.track(3,"Extra Clip").tracks().size()==3;
        assert AlbumCatalog.resource("pixar",5).equals("albums/pixar/5");
        assert !AlbumCatalog.validId("../song")&&!AlbumCatalog.validSeconds(0);
        System.out.println("AlbumCatalog smoke passed: presets, fixed lengths, uniform replacement and safe asset paths");
    }
}
