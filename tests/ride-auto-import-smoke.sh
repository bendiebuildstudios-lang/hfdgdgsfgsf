#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
gson=$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1/com.google.code.gson/gson" -name 'gson-*.jar' ! -name '*sources*' ! -name '*javadoc*' -print -quit)
if [ -z "$gson" ]; then echo 'Gson dependency missing: run Gradle build before this test.'; exit 1; fi
cat > "$build/RideLocalAudio.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
import java.io.IOException;
final class RideLocalAudio {
 static final int MAX_BYTES=40*1024*1024;
 static final String PREFIX="local_ride/";
 static long duration(byte[] data)throws IOException{if(!java.util.Arrays.equals(data,RideAutoImportSmoke.AUDIO))throw new IOException("Not synthetic test audio");return 5000;}
}
JAVA
p=src/main/java/uk/bendiebuildstudios/partygames
javac -cp "$gson" -d "$build" "$p/RideAutoImportState.java" "$p/RideAutoImport.java" "$p/RideBeatSaberImport.java" "$p/RhythmEngine.java" "$p/RhythmRideEffects.java" "$build/RideLocalAudio.java" tests/RideAutoImportSmoke.java
java -cp "$build:$gson" uk.bendiebuildstudios.partygames.RideAutoImportSmoke "$build"
python3 - <<'PY'
from pathlib import Path
p=Path('src/main/java/uk/bendiebuildstudios/partygames')
s=(p/'PartyRhythmRide.java').read_text();worker=(p/'RideAutoImport.java').read_text()
assert 'pollAutoImports(mc)' in s and 'RideAutoImport.scan(CHART_DIR,IMPORT_DIR,reserved,now)' in s
assert 'RideAutoImport.manual(CHART_DIR,IMPORT_DIR,filename,reserved,withAudio)' in s
assert 'CompletableFuture.supplyAsync' in s and 'if(game!=null||importing||librarySyncing' in s
assert 'RideBeatSaberImport.convert(imports,name,reserved(charts,existing),true)' in worker
assert 'Files.move(temp,destination)' in worker and 'Files.move(a,recording)' in worker
assert 'auto-beatsaber-receipts.properties' in worker and 'importSourceFingerprint' in worker
print('Automatic idle scan, manual compatibility and no-overwrite entry hooks validated')
PY
