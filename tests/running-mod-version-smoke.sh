#!/usr/bin/env bash
set -euo pipefail
T=$(mktemp -d);trap 'rm -rf "$T"' EXIT
cat > "$T/RunningModVersionSmoke.java" <<'JAVA'
package uk.bendiebuildstudios.partygames;
class RunningModVersionSmoke {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var v=RunningModVersion.parse("1.0.0+1207");
        check(v.full().equals("1.0.0+1207")&&v.base().equals("1.0.0")&&v.build()==1207);
        check(v.display().equals("1.0.0+1207 (build 1207)"));
        check(RunningModVersion.parse("2.3.4+90001").build()==90001);
        check(RunningModVersion.parse("1.0.0").buildLabel().equals("unknown"));
        check(RunningModVersion.parse("1.0.0+local").display().equals("1.0.0+local (build unknown)"));
        check(RunningModVersion.parse("1.0.0+9999999999").build()==-1);
        check(RunningModVersion.parse(null).full().equals("unknown"));
        check(RunningModVersion.parse("${version}").full().equals("unknown"));
        System.out.println("Running mod metadata version and build display passed.");
    }
}
JAVA
javac -d "$T" src/main/java/uk/bendiebuildstudios/partygames/RunningModVersion.java "$T/RunningModVersionSmoke.java"
java -cp "$T" uk.bendiebuildstudios.partygames.RunningModVersionSmoke
