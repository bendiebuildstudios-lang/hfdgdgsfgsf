package uk.bendiebuildstudios.partygames;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Bounded local private-world hologram placement records. File names only,
 * world scope hash (never raw world paths), exact translated integer anchor. */
final class TowerPlacementStore {
    static final int MAX_ENTRIES=64;
    record Entry(String scopeHash,String dimension,String file,int x,int y,int z,boolean shown){
        Entry{
            if(scopeHash==null||!scopeHash.matches("[0-9a-f]{64}")||dimension==null||dimension.isBlank()||dimension.length()>160||dimension.chars().anyMatch(c->c<32||c==127)||
                file==null||file.length()>160||!file.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.csv\\.gz")||file.contains("..")||
                Math.abs((long)x)>30_000_000||Math.abs((long)y)>4096||Math.abs((long)z)>30_000_000)
                throw new IllegalArgumentException("Invalid remembered Tower placement.");
        }
        Entry visibility(boolean value){return new Entry(scopeHash,dimension,file,x,y,z,value);}
    }
    private TowerPlacementStore(){}
    static Map<String,Entry> read(Path path)throws IOException{
        if(!Files.exists(path))return new LinkedHashMap<>();
        if(!Files.isRegularFile(path)||Files.size(path)>64_000)throw new IOException("Invalid Tower placement file.");
        var result=new LinkedHashMap<String,Entry>();var lines=Files.readAllLines(path,StandardCharsets.UTF_8);
        if(lines.isEmpty()||!lines.getFirst().equals("#TowerPlacements,1"))throw new IOException("Unsupported Tower placement file.");
        for(int i=1;i<lines.size();i++){
            if(result.size()>=MAX_ENTRIES)throw new IOException("Too many saved Tower placements.");
            String[] p=lines.get(i).split(",",-1);
            try{
                if(p.length!=7||(!p[6].equals("true")&&!p[6].equals("false")))throw new IllegalArgumentException();
                String dimension=new String(Base64.getUrlDecoder().decode(p[1]),StandardCharsets.UTF_8);
                Entry e=new Entry(p[0],dimension,p[2],Integer.parseInt(p[3]),Integer.parseInt(p[4]),Integer.parseInt(p[5]),Boolean.parseBoolean(p[6]));
                if(result.putIfAbsent(e.scopeHash(),e)!=null)throw new IllegalArgumentException();
            }catch(RuntimeException bad){throw new IOException("Invalid Tower placement record "+i);}
        }
        return result;
    }
    static void write(Path file,Map<String,Entry> entries)throws IOException{
        if(entries.size()>MAX_ENTRIES)throw new IOException("Too many remembered Tower worlds.");
        StringBuilder text=new StringBuilder("#TowerPlacements,1\n");
        for(var item:entries.entrySet()){
            Entry e=item.getValue();if(!item.getKey().equals(e.scopeHash()))throw new IOException("Mismatched placement world.");
            text.append(e.scopeHash()).append(',').append(Base64.getUrlEncoder().withoutPadding().encodeToString(e.dimension().getBytes(StandardCharsets.UTF_8))).append(',').append(e.file()).append(',')
                .append(e.x()).append(',').append(e.y()).append(',').append(e.z()).append(',').append(e.shown()).append('\n');
        }
        var parent=file.toAbsolutePath().getParent();Files.createDirectories(parent);Path temp=Files.createTempFile(parent,"tower-placement-",".tmp");
        try{Files.writeString(temp,text,StandardCharsets.UTF_8);try{Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}}
        finally{Files.deleteIfExists(temp);}
    }
}
