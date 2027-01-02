package uk.bendiebuildstudios.partygames;

import java.util.*;

/** User-provided Fortnite arcade item catalog, with strict consistency and split-based questioning.
 *  Original 230 entries and 35 historical questions retained; supplemental missing game items
 *  include Infinity Gauntlet, Shock Rock and named Exotics. This is a game catalog, not real weapons. */
final class FortniteArcadeAkinatorRules {
    static final String[] ITEMS={"Assault Rifle",
"Burst Assault Rifle",
"Heavy Assault Rifle",
"Infantry Rifle",
"Tactical Assault Rifle",
"Suppressed Assault Rifle",
"Scoped Assault Rifle",
"Thermal Scoped Assault Rifle",
"Drum Gun",
"Light Machine Gun",
"Minigun",
"Combat Assault Rifle",
"MK-Seven Assault Rifle",
"Ranger Assault Rifle",
"Hammer Assault Rifle",
"Red-Eye Assault Rifle",
"Havoc Suppressed Assault Rifle",
"Twin Mag Assault Rifle",
"Nemesis AR",
"Striker AR",
"Warforged Assault Rifle",
"Chaos Exploder Rifle",
"Surgical Burst Rifle",
"The Voidblade's Burst Rifle",
"DMR",
"Cobra DMR",
"Thermal DMR",
"Huntress DMR",
"Pump Shotgun",
"Tactical Shotgun",
"Heavy Shotgun",
"Double Barrel Shotgun",
"Combat Shotgun",
"Drum Shotgun",
"Charge Shotgun",
"Lever Action Shotgun",
"Prime Shotgun",
"Two-Shot Shotgun",
"Maven Auto Shotgun",
"Thunder Shotgun",
"Havoc Pump Shotgun",
"Sharp Tooth Shotgun",
"Frenzy Auto Shotgun",
"Hammer Pump Shotgun",
"Gatekeeper Shotgun",
"Sovereign Shotgun",
"Extending Focus Shotgun",
"Reacher Extending Shotgun",
"Chaos Reloader Shotgun",
"Wolfe's Maven Auto Shotgun",
"Striker Pump Shotgun",
"Submachine Gun",
"Tactical SMG",
"Suppressed SMG",
"Compact SMG",
"Burst SMG",
"Rapid Fire SMG",
"Machine Pistol",
"Stinger SMG",
"Combat SMG",
"Twin Mag SMG",
"Hyper SMG",
"Thunder Burst SMG",
"Harbinger SMG",
"Veiled Precision SMG",
"Flex SMG",
"Pistol",
"Suppressed Pistol",
"Hand Cannon",
"Dual Pistols",
"Flint-Knock Pistol",
"Revolver",
"Scoped Revolver",
"Six Shooter",
"Lock On Pistol",
"Tactical Pistol",
"Mammoth Pistol",
"Ranger Pistol",
"Lancehead Pistol",
"9mm Baba Yaga",
"Where We Droppin Pistol",
"Bolt-Action Sniper Rifle",
"Semi-Auto Sniper Rifle",
"Heavy Sniper Rifle",
"Suppressed Sniper Rifle",
"Hunting Rifle",
"Storm Scout Sniper Rifle",
"Automatic Sniper Rifle",
"Hunter Bolt-Action Sniper",
"Reaper Sniper Rifle",
"Rocket Launcher",
"Grenade Launcher",
"Quad Launcher",
"Guided Missile",
"Proximity Grenade Launcher",
"Snowball Launcher",
"Pumpkin Launcher",
"Anvil Rocket Launcher",
"Explosive Goo Gun",
"Sticky Grenade Launcher",
"Boom Bow",
"Mechanical Explosive Bow",
"Mechanical Shockwave Bow",
"Primal Flame Bow",
"Primal Stink Bow",
"Crossbow",
"Cupid Crossbow",
"Grenade",
"Clinger",
"Dynamite",
"Stink Bomb",
"Boogie Bomb",
"Impulse Grenade",
"Shockwave Grenade",
"Port-A-Fort",
"Port-A-Fortress",
"Junk Rift",
"Air Strike",
"Firefly Jar",
"Shield Breaker EMP",
"Business Turret",
"Overdrive Grenade",
"Cluster Clinger",
"Bush",
"Sneaky Snowman",
"Cardboard Box",
"Bandage",
"Med Kit",
"Small Shield Potion",
"Shield Potion",
"Chug Jug",
"Slurp Juice",
"Chug Splash",
"Slurpfish",
"Flopper",
"Shield Fish",
"Jellyfish",
"Spicy Fish",
"Med-Mist",
"Guzzle Juice",
"Pizza Party",
"Flowberry Fizz",
"FlowBerry",
"Klomberry",
"Slap Juice",
"Slap Berry",
"Apple",
"Banana",
"Coconut",
"Corn",
"Meat",
"Mushroom",
"Midas Flopper",
"Mythic Goldfish",
"Grappler",
"Rift-To-Go",
"Launch Pad",
"Bouncer",
"Crash Pad",
"Jetpack",
"Balloons",
"Witch Broom",
"Inflate-A-Bull",
"Rocket Ram",
"Grapple Blade",
"Wings of Icarus",
"ODM Gear",
"Spider-Man's Web Shooters",
"Nimbus Cloud",
"Kinetic Boomerang",
"Pulse Scanner",
"Portable Extractor",
"Seven Sliders",
"Limitless Seven Sliders",
"Self-Revive Device",
"Sprite Dust",
"Infinity Blade",
"Reforged Infinity Blade",
"Lightsaber",
"Kinetic Blade",
"Shockwave Hammer",
"Nitro Fists",
"Chains of Hades",
"Sideways Scythe",
"Iron Man's Repulsor Gauntlets",
"Iron Man's Unibeam",
"Thor's Mjolnir Strike",
"Wolverine Claws",
"Groot's Bramble Shield",
"Venom Symbiote",
"Carnage Symbiote",
"Kamehameha",
"Deku's Smash",
"Waterbending",
"Airbending",
"Firebending",
"Earthbending",
"Hades Chains",
"Thunderbolt of Zeus",
"War Machine Arsenal",
"Captain America Shield",
"Midas' Drum Gun",
"Brutus' Minigun",
"Skye's Assault Rifle",
"Meowscles' Peow Peow Rifle",
"TNTina's Ka-Boom Bow",
"Ocean's Burst Assault Rifle",
"Kit's Charge Shotgun",
"Kit's Shockwave Launcher",
"Jules' Drum Gun",
"Doctor Doom's Arcane Gauntlets",
"Doctor Doom's Mystical Bomb",
"The Mandalorian's Amban Sniper Rifle",
"The Foundation's MK-Seven Assault Rifle",
"Gunnar's Stinger SMG",
"Huntmaster Saber's Thermal Rifle",
"Slone's Striker Burst Rifle",
"The Herald's Burst Rifle",
"Overclocked Pulse Rifle",
"Megalo Don's Nitro Fists",
"The Ageless Champion's Shockwave Hammer",
"Dark Voyager's Chaos Rifle",
"Water Sprite",
"Earth Sprite",
"Fire Sprite",
"King Sprite",
"Ghost Sprite",
"Duck Sprite",
"Demon Sprite",
"Fishy Sprite",
"Infinity Gauntlet",
"Shock Rock",
"The Dub",
"Dragon's Breath Sniper",
"Boom Sniper Rifle",
"Shadow Tracker",
"Chug Cannon",
"Hop Rock Dualies",
"Heisted Accelerant Shotgun",
"Heisted Breacher Shotgun",
"Heisted Explosive Assault Rifle",
"Heisted Blink Mag SMG",
"Heisted Run 'N' Gun SMG",
"Icy Grappler",
"Burst Quad Launcher",
"Marksman Six Shooter"};
    private static final String[] BASE_QUESTIONS={"DOES IT SHOOT OR USE AMMUNITION?",
"IS IT A SHOTGUN?",
"IS IT AN ASSAULT RIFLE OR DMR?",
"IS IT AN SMG, MINIGUN OR RAPID-FIRE GUN?",
"IS IT A PISTOL / HANDGUN?",
"IS IT A SNIPER OR HUNTING RIFLE?",
"IS IT A LAUNCHER / EXPLOSIVE GUN?",
"IS ITS MAIN TYPE A MELEE WEAPON?",
"DO YOU THROW OR DEPLOY IT?",
"CAN IT HEAL HEALTH?",
"CAN IT GIVE SHIELD?",
"IS MOBILITY / MOVEMENT A MAIN PURPOSE?",
"DOES IT CAUSE EXPLOSIVE OR AREA DAMAGE?",
"IS IT A CONSUMABLE THAT GETS USED UP?",
"IS IT MYTHIC, A BOSS ITEM OR A SPECIAL POWER?",
"IS IT A COLLAB SUPERPOWER / ABILITY?",
"DOES IT USE LIGHT BULLETS?",
"DOES IT USE MEDIUM BULLETS?",
"DOES IT USE HEAVY BULLETS?",
"DOES IT USE SHOTGUN SHELLS?",
"DOES IT USE ROCKET / EXPLOSIVE AMMO?",
"IS IT AUTOMATIC / RAPID-FIRE?",
"DOES IT HAVE A SCOPE OR LONG-RANGE OPTIC?",
"IS IT FOOD, FISH OR A DRINK?",
"DOES IT DEPLOY A STRUCTURE, FIELD OR TURRET?",
"DID IT FIRST APPEAR IN CHAPTER 1?",
"IS IT A NAMED BOSS MYTHIC?",
"DO YOU HOLD / RIDE / SWING IT FOR MOVEMENT?",
"IS IT A GRENADE, BOMB OR THROWABLE EXPLOSIVE?",
"DOES IT HEAL / SHIELD AN AREA OR SPLASH?",
"IS IT A SPECIAL BLADE, HAMMER, FISTS OR SWORD?",
"IS IT ASSOCIATED WITH CHAPTER 7, NOT A CHAPTER 1 ORIGINAL?",
"IS IT A UTILITY ITEM LIKE A SCANNER, EMP, RIFT OR TURRET?",
"IS IT A BOW OR CROSSBOW?",
"IS IT A FISH / FORAGED FOOD ITEM?",
"IS IT AN EXOTIC ITEM?"};
    private static final int[][] YES={{0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70,71,72,73,74,75,76,77,78,79,80,81,82,83,84,85,86,87,88,89,90,91,92,93,94,95,96,97,98,99,100,101,102,103,104,105,106,199,201,202,203,204,205,206,207,208,209,212,213,214,215,216,217,218,221,232,233,234,235,237,238,239,240,241,242,244,245},
{28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,207,232,238,239},
{0,1,2,3,4,5,6,7,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,203,204,206,213,215,216,217,218,221,240},
{8,9,10,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,201,202,209,214,241,242},
{66,67,68,69,70,71,72,73,74,75,76,77,78,79,80,235,237,245},
{81,82,83,84,85,86,87,88,89,212,233,234},
{90,91,92,93,94,95,96,97,98,99,208,244},
{164,169,176,177,178,179,180,181,182,183,187,189,190,197,219,220},
{107,108,109,110,111,112,113,114,115,116,117,118,119,120,121,122,123,124,125,153,200},
{126,127,130,131,132,133,134,136,137,138,139,140,143,144,145,146,147,148,149,150,174,188,193,222,236},
{128,129,130,131,132,133,135,136,140,141,142,143,148,151,188,196,200,222,223,236},
{102,112,113,121,137,142,144,145,154,155,156,157,158,159,160,161,162,163,164,165,166,167,168,169,170,171,172,173,174,175,177,179,180,181,189,190,194,208,219,220,230,231,232,237,238,241,242,243},
{21,90,91,92,93,94,95,96,97,98,99,100,101,107,108,109,116,117,118,122,153,186,191,192,195,198,199,205,210,211,224,228,230,233,234,240,244},
{123,126,127,128,129,130,131,132,133,134,135,136,137,138,139,140,141,142,143,144,145,146,147,148,149,150,151,152,153,155,160,161,172,173,175,222,223,224,225,226,227,228,229,231},
{23,47,49,79,152,153,165,166,167,168,173,176,177,178,182,183,184,185,186,187,188,189,190,191,192,193,194,195,196,197,198,199,200,201,202,203,204,205,206,207,208,209,210,211,212,213,214,215,216,217,218,219,220,221,222,223,224,225,226,227,228,229,230},
{166,167,168,178,184,185,186,187,188,189,190,191,192,193,194,195,196,197,198,199,200,210,211,230},
{10,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,74,75,77,79,80,202,214,235,241,242},
{0,1,2,3,4,5,6,7,8,9,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,69,71,72,73,78,87,201,203,204,206,209,213,215,216,217,218,221,237,240,245},
{68,70,76,81,82,83,84,85,86,88,89,212,233,234},
{28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46,47,48,49,50,207,232,238,239},
{90,91,92,93,94,95,96,97,99,208,244},
{8,9,10,11,12,14,16,17,18,19,20,21,29,33,38,42,49,51,52,53,54,56,57,58,59,60,61,63,64,65,75,82,87,201,202,203,204,209,213,214,218,221,235,241,242},
{6,7,12,15,24,25,26,27,72,74,81,82,83,84,86,87,88,89,212,213,215,233,234,240},
{128,129,130,131,139,140,141,142,143,144,145,146,147,148,149,150,151},
{114,115,120,124,125,140,156,157,158,171,223},
{0,1,2,3,4,5,6,7,8,9,10,28,29,30,31,51,52,53,54,55,66,67,68,69,70,71,72,73,81,82,83,84,85,86,90,91,92,93,94,95,96,100,105,106,107,108,109,110,111,112,113,114,115,116,117,123,124,126,127,128,129,130,131,132,146,147,148,151,154,155,156,157,159,160,176,230},
{23,47,49,201,202,203,204,205,206,207,208,209,210,211,212,213,214,215,216,217,218,219,220,221},
{154,159,160,161,162,163,164,165,166,167,168,172,173,177,179,180,181,194,243},
{107,108,109,110,111,112,113,121,122},
{132,136,141,236},
{176,177,178,179,180,181,182,183,187,219,220},
{20,21,22,23,38,46,47,48,49,50,58,65,77,78,79,80,119,120,121,135,136,137,139,152,153,170,171,172,173,174,175,177,221,222,223,224,225,226,227,228,229},
{111,114,115,116,117,119,120,123,124,125,155,156,157,158,170,171,174,175,225,226,227,229,231},
{100,101,102,103,104,105,106,205},
{133,134,135,136,137,152,153,229},
{232,233,234,235,236,237,238,239,240,241,242,243,244,245}};
    private record Question(String label,BitSet yes,boolean nameClue){}
    private static final List<Question> QUESTIONS=buildQuestions();
    static final int BASE_COUNT=BASE_QUESTIONS.length;
    static int questionCount(){return QUESTIONS.size();}
    static String question(int q){return QUESTIONS.get(q).label();}
    static boolean trait(int item,int q){return QUESTIONS.get(q).yes().get(item);}
    private static List<Question> buildQuestions(){
        ArrayList<Question> out=new ArrayList<>();
        for(int q=0;q<BASE_QUESTIONS.length;q++){
            BitSet yes=new BitSet(ITEMS.length);for(int i:YES[q])yes.set(i);
            out.add(new Question(BASE_QUESTIONS[q],yes,false));
        }
        // Only used after trait questions cannot distinguish remaining answers. Ask objective
        // name fragments rather than making a random/unjustified guess between identical traits.
        String[] clues={"Suppressed","Tactical","Heavy","Burst","Rapid","Thermal","Scoped","Drum","Combat","Charge","Pump","Auto","Rifle","Sniper","Shotgun","Pistol","Launcher","Grenade","Shield","Slurp","Chug","Shockwave","Sprite","Mythic","Blade","Hammer","Fish","Bow","Twin","Havoc","Hunter","Striker","Grapple","Midas","Doom","Heisted","Reforged","Infinity","Jules","Storm","Prime","Lever","Flame","Rocket","Wind","Witch","Hunting","Water","Fire","Earth","Iron","Nimbus","Spider","Gold","Seven","Chaos","Thunder"};
        for(String s:clues){
            BitSet yes=new BitSet(ITEMS.length);String needle=s.toLowerCase(Locale.ROOT);
            for(int i=0;i<ITEMS.length;i++)if(ITEMS[i].toLowerCase(Locale.ROOT).contains(needle))yes.set(i);
            if(!yes.isEmpty()&&yes.cardinality()<ITEMS.length)out.add(new Question("DOES ITS NAME CONTAIN “"+s.toUpperCase(Locale.ROOT)+"”?",yes,true));
        }
        return List.copyOf(out);
    }
    enum Reply{YES,NO,UNKNOWN}
    private record Snapshot(BitSet candidates,BitSet seen,int answered,boolean forcedGuess,boolean won,int rejected){}
    static final class Game{
        private BitSet candidates=new BitSet(ITEMS.length),seen=new BitSet(QUESTIONS.size());
        private final Deque<Snapshot> history=new ArrayDeque<>();
        private int answered,rejected;private boolean forcedGuess,won;
        Game(){candidates.set(0,ITEMS.length);}
        int possible(){return candidates.cardinality();}
        int answered(){return answered;}
        int rejected(){return rejected;}
        boolean won(){return won;}
        boolean exhausted(){return candidates.isEmpty();}
        boolean canUndo(){return !history.isEmpty();}
        boolean contains(int i){return candidates.get(i);}
        List<Integer> candidates(){return candidates.stream().boxed().toList();}
        int currentQuestion(){
            if(won||forcedGuess||possible()<=1)return -1;
            int q=best(false);return q>=0?q:best(true);
        }
        private int best(boolean names){
            int best=-1,bestSplit=0,total=possible();
            for(int q=0;q<QUESTIONS.size();q++){
                if(seen.get(q)||QUESTIONS.get(q).nameClue()!=names)continue;
                // If the player confirmed Chapter 1, Chapter 7 is logically unavailable,
                // and vice versa; all conventional ammo classes and weapon classes also
                // naturally vanish once the candidate set proves their answers.
                int yes=0;for(int i=candidates.nextSetBit(0);i>=0;i=candidates.nextSetBit(i+1))if(trait(i,q))yes++;
                int split=Math.min(yes,total-yes);if(split>bestSplit){best=q;bestSplit=split;}
            }
            return best;
        }
        boolean guessing(){return !won&&!exhausted()&&currentQuestion()<0;}
        int currentGuess(){return candidates.nextSetBit(0);}
        String guessName(){int i=currentGuess();return i<0?"":ITEMS[i];}
        private void save(){history.push(new Snapshot((BitSet)candidates.clone(),(BitSet)seen.clone(),answered,forcedGuess,won,rejected));}
        boolean answer(Reply reply){
            int q=currentQuestion();if(q<0)return false;save();seen.set(q);answered++;
            if(reply==Reply.YES)candidates.and(QUESTIONS.get(q).yes());
            else if(reply==Reply.NO)candidates.andNot(QUESTIONS.get(q).yes());
            return true;
        }
        boolean guessNow(){if(won||exhausted()||guessing())return false;save();forcedGuess=true;return true;}
        boolean confirm(){if(!guessing())return false;save();won=true;return true;}
        boolean reject(){
            if(!guessing())return false;save();candidates.clear(currentGuess());rejected++;
            // Return to remaining helpful questions; never resurrect a rejected candidate.
            forcedGuess=false;return true;
        }
        boolean keepAsking(){if(!forcedGuess||won||exhausted())return false;save();forcedGuess=false;return true;}
        boolean canKeepAsking(){return forcedGuess&&!won&&!exhausted()&&(best(false)>=0||best(true)>=0);}
        boolean undo(){if(history.isEmpty())return false;Snapshot s=history.pop();candidates=(BitSet)s.candidates().clone();seen=(BitSet)s.seen().clone();answered=s.answered();forcedGuess=s.forcedGuess();won=s.won();rejected=s.rejected();return true;}
    }
}
