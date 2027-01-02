package uk.bendiebuildstudios.partygames;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;

/** Standalone regression smoke: run with assertions enabled or ordinary java main. */
public final class TowerMarkerCleanupJournalSmoke {
    private static void require(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args)throws IOException{
        Path dir=Files.createTempDirectory("tower-journal-smoke-");
        try{
            var a=new TowerMarkerCleanupJournal.Marker(1,2,3,false);
            var b=new TowerMarkerCleanupJournal.Marker(2,2,3,true);
            var c=new TowerMarkerCleanupJournal.Marker(3,2,3,false);
            var j=TowerMarkerCleanupJournal.open(dir,"scope1|original-anchor");
            j.prepare(List.of(a,b));require(j.confirmed().isEmpty(),"Prepared is not confirmed");
            j.completeRemoved(List.of(a));j=TowerMarkerCleanupJournal.open(dir,"scope1|original-anchor");
            require(j.confirmed().equals(List.of(a))&&j.unverifiedCount()==0,"Persist only successful removal");
            require(TowerMarkerCleanupJournal.open(dir,"scope2|original-anchor").confirmed().isEmpty(),"Scope isolation");
            require(TowerMarkerCleanupJournal.open(dir,"scope1|other-anchor").confirmed().isEmpty(),"Anchor isolation");
            j.prepare(List.of(b,c));j=TowerMarkerCleanupJournal.open(dir,"scope1|original-anchor");
            require(j.confirmed().size()==1&&j.unverifiedCount()==2,"Interrupted preparation excluded");
            j.prepare(List.of(b));j.completeRemoved(List.of(b));j=TowerMarkerCleanupJournal.open(dir,"scope1|original-anchor");
            require(j.confirmed().equals(List.of(a,b))&&j.unverifiedCount()==1,"Next batch preserves type and removes uncertainty only on confirmed success");
            j.completeRestored(List.of(a));j=TowerMarkerCleanupJournal.open(dir,"scope1|original-anchor");
            require(j.confirmed().equals(List.of(b)),"Restored entry removed from journal");
            boolean rejected=false;try{j.completeRestored(List.of(c));}catch(IOException ex){rejected=true;}
            require(rejected,"Unrecorded restore refused");
            var latest=new TowerMarkerCleanupJournal.Marker(2,2,3,false);
            j.prepare(List.of(latest));j=TowerMarkerCleanupJournal.open(dir,"scope1|original-anchor");
            require(j.confirmed().isEmpty(),"Interrupted new type cannot restore previous type");
            j.prepare(List.of(latest));j.completeRemoved(List.of(latest));j=TowerMarkerCleanupJournal.open(dir,"scope1|original-anchor");
            require(j.confirmed().equals(List.of(latest)),"Newest verified type wins");
            j.completeRestored(List.of(latest));j=TowerMarkerCleanupJournal.open(dir,"scope1|original-anchor");
            require(j.confirmed().isEmpty(),"All confirmed entries restored");
            System.out.println("Tower marker cleanup journal smoke passed.");
        }finally{
            try(var paths=Files.list(dir)){for(var p:paths.toList())Files.deleteIfExists(p);}
            Files.deleteIfExists(dir);
        }
    }
}
