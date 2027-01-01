package uk.bendiebuildstudios.partygames;
public final class TowerStageImportPolicySmoke {
    public static void main(String[] args){
        if(!TowerStageImportPolicy.safeFile("TowerCalibrated-local.json")||TowerStageImportPolicy.safeFile("../bad.json")||TowerStageImportPolicy.safeFile("dir/bad.json")||TowerStageImportPolicy.safeFile("bad.txt"))throw new AssertionError("Filename scope");
        if(!TowerStageImportPolicy.modeAllowed("local",true,false,false)||TowerStageImportPolicy.modeAllowed("local",false,true,false)||TowerStageImportPolicy.modeAllowed("original",true,false,true)||!TowerStageImportPolicy.modeAllowed("original",false,true,true)||TowerStageImportPolicy.modeAllowed("original",false,true,false))throw new AssertionError("World mode");
        System.out.println("Tower stage import policy smoke passed");
    }
}
