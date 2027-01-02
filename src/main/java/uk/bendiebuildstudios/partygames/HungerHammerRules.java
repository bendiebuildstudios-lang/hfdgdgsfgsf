package uk.bendiebuildstudios.partygames;
import java.text.Normalizer;
import java.util.Locale;
/** Compatibility for previously registered named Thor hammer models. */
public final class HungerHammerRules {
    private HungerHammerRules(){}
    static boolean isNamedHammer(String name){
        if(name==null)return false;
        String key=Normalizer.normalize(name.replaceAll("§.","").toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("[^a-z0-9]","");
        return key.contains("thorshammer")||key.contains("thorhammer")||key.contains("mjolnir");
    }
    static boolean withinRadius(double squared){return squared>=0&&squared<=9.0;}
}
