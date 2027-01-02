#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)";trap 'rm -rf "$TMP"' EXIT
P="$ROOT/src/main/java/uk/bendiebuildstudios/partygames"
cat > "$TMP/Parse.java" <<'JAVA'
import java.util.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
public class Parse{
 public static void main(String[] args)throws Exception{
  var compiler=ToolProvider.getSystemJavaCompiler();var diagnostics=new DiagnosticCollector<JavaFileObject>();
  try(var fm=compiler.getStandardFileManager(diagnostics,null,null)){
   var task=(JavacTask)compiler.getTask(null,fm,diagnostics,List.of("-proc:none"),null,fm.getJavaFileObjectsFromStrings(Arrays.asList(args)));
   task.parse();for(var d:diagnostics.getDiagnostics())if(d.getKind()==Diagnostic.Kind.ERROR)throw new AssertionError(d.toString());
  }
  System.out.println("Tower preparation and overlay command syntax PASS");
 }
}
JAVA
javac -d "$TMP" "$TMP/Parse.java"
java -cp "$TMP" Parse "$P/TowerShowPreparation.java" "$P/TowerSurveyOverlay.java" "$P/PartyNightShow.java"
python3 - "$P" "$TMP/PrepFixture.java" <<'PY'
from pathlib import Path
import sys,re
p=Path(sys.argv[1]);prep=(p/"TowerShowPreparation.java").read_text();overlay=(p/"TowerSurveyOverlay.java").read_text();show=(p/"PartyNightShow.java").read_text()
assert 'TowerShowPreparation.planForSchedule(selected)' in show and 'if(phase.equals("announce"))' in show
assert 'PartyNightShowSetup.named(name)' in show
assert 'sameVerifiedPair(oldFile,newFile)&&TowerSurveyRemovals.enabled()&&removalScope.equals(manualScope(plan))' in overlay
assert 'var prior=suspended;suspended=null;\n        if(prior==null)return;' in overlay
assert 'projectionSource(stage)==null' in overlay and '!delta.legacy()' in overlay
assert 'TowerSurveyDelta.compare(old,now,hash,dimension,false)' in overlay
assert 'localPairExists(plan)' in prep and 'literal("apply")' in prep and 'literal("remember")' in prep and 'literal("set")' in prep
assert 'if(!old.playback()' in prep and 'TowerSurveyOverlay.ownsScheduled(old.id())' in prep
# The real lifecycle method bodies, compiled against controlled dependencies.
methods=[]
for name in ['planForSchedule','announcement','starting','activeFor','playback','end','endPlayback','tick']:
 m=re.search(r'^    static [^\n]*\b'+name+r'\([^\n]*',prep,re.M)
 if not m: raise AssertionError(name)
 start=m.start();n=re.search(r'^    (?:static|private static) [^\n]*',prep[m.end():],re.M)
 end=m.end()+n.start() if n else prep.rfind('\n}')
 methods.append(prep[start:end])
lease=re.search(r'^    private record Lease[^\n]+',prep,re.M).group(0)
harness=r'''
import java.util.*;
public final class PrepFixture {
 record Plan(String captured,String baseline){}
 static final Map<String,Plan> plans=new HashMap<>();static final Set<String> disabled=new HashSet<>();
 static Lease lease;
 static final List<String> notices=new ArrayList<>();
 static String key(String scope,String name){return scope+"|"+name;}
 static Plan plan(PartyNightShowSetup.Stage s){return s==null?null:plans.get(key(s.worldKey(),s.name()));}
 static boolean save(){return true;}
 static void notice(String s){notices.add(s);}
 static class Minecraft {
  static final Minecraft M=new Minecraft();static Minecraft getInstance(){return M;}
  Object level=new Object(),player=new Object();Object getSingleplayerServer(){return null;}
 }
 static class PartyNightShowSetup {
  record Stage(String worldKey,String name){}
  static String scope(){return "scope";}
 }
 static class PartyGamesRelayClient {
  record Peer(String id,boolean host){}
  static boolean hasPartyMembership(){return true;}static List<Peer> players(){return List.of(new Peer("host",true));}
 }
 static class PartyExperienceRelay {static boolean directPeer(String actor){return true;}}
 static class ShowSchedule {static String id="countdown";static String scheduledId(String k){return id;}}
 static class TowerSurveyOverlay {
  static boolean busy;static String owner="";static int activations,restores;
  static boolean localPairExists(Plan p){return true;}
  static boolean comparisonBusy(){return busy;}
  static boolean beginScheduled(String id,Plan p){if(busy)return false;owner=id;activations++;return true;}
  static boolean ownsScheduled(String id){return owner.equals(id);}
  static void endScheduled(String id){if(owner.equals(id)){owner="";restores++;}}
  static Plan rememberedPlan(PartyNightShowSetup.Stage s){return s.name().equals("TowerCalibratedV6")?new Plan("FinalBuild","baseline"):null;}
 }
 static void ok(boolean condition){if(!condition)throw new AssertionError();}
 public static void main(String[] args){
  var exact=new PartyNightShowSetup.Stage("scope","TowerCalibratedV6");var other=new PartyNightShowSetup.Stage("scope","other");
  ok(planForSchedule(other)==null);disabled.add(key(exact.worldKey(),exact.name()));ok(planForSchedule(exact)==null);disabled.clear();
  var pair=planForSchedule(exact);ok(pair!=null&&plan(exact).equals(pair));
  long due=System.currentTimeMillis()+60000;
  // Busy cancellation must not activate or restore any manual state.
  TowerSurveyOverlay.busy=true;announcement("one",exact.name(),pair,due,null);ok(lease.waiting()&&TowerSurveyOverlay.activations==0);end("one");ok(lease==null&&TowerSurveyOverlay.restores==0);
  // Prepared as soon as the pending manual comparison becomes ready.
  announcement("two",exact.name(),pair,due,null);TowerSurveyOverlay.busy=false;tick();ok(TowerSurveyOverlay.ownsScheduled("two")&&!lease.waiting());
  starting("two");playback(exact.name());ShowSchedule.id="";tick();ok(lease.playback()&&TowerSurveyOverlay.activations==1);endPlayback();ok(lease==null&&TowerSurveyOverlay.restores==1);
  // A failed asynchronous comparison invalidates its failed lease.
  ShowSchedule.id="countdown";announcement("three",exact.name(),pair,due,null);TowerSurveyOverlay.owner="";tick();ok(lease==null);
  System.out.println("Named verified fallback, explicit off, queue/cancel, handoff, finish and failed-lease cleanup PASS");
 }
'''
# The extracted methods refer to Lease; declare it in the enclosing fixture before closing brace.
Path(sys.argv[2]).write_text(harness+"\n"+lease+"\n"+"\n".join(methods)+"\n}")
PY
javac -d "$TMP" "$TMP/PrepFixture.java"
java -cp "$TMP" PrepFixture
