package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Puzzle content transcribed from the supplied Verse minigames. Pure rules for local testing. */
final class FortniteArcadePuzzleRules {
static final String[] THEMES={"FORTNITE FRENZY","BATTLE ROYALE","LOOT ISLAND","VICTORY RUN","STORM ESCAPE","COLOR SPLASH","MYTHOLOGY","FAST FOOD","HORROR NIGHT","MUSIC STUDIO","SPACE MISSION","GALAXY RUN","ALIEN WORLDS","STAR VOYAGE","COSMIC QUEST","JUNGLE TREK","WILD SAFARI","TROPICAL TRAIL","CANOPY QUEST","JUNGLE BEASTS","DINOSAUR DIG","FOSSIL HUNT","JURASSIC JOLT","PREHISTORIC","RAPTOR RUN","PIRATE COVE","TREASURE SEAS","CAPTAIN QUEST","ISLAND RAID","SAILOR SEARCH","HAUNTED HOUSE","MONSTER MASH","SPOOKY NIGHT","WITCHING HOUR","GHOST HUNT","CANDY KINGDOM","SWEET SHOP","SNACK ATTACK","DESSERT DASH","TASTY TREATS","FARMYARD FUN","BARNYARD BASH","COUNTRY LIFE","ANIMAL FARM","HARVEST DAY","WILD WEST","RANCH RIDE","DUSTY TRAIL","SHERIFF TOWN","WESTERN QUEST","WINTER WONDER","SNOW DAY","FROZEN FUN","ICE WORLD","BLIZZARD BLAST","COMIC BOOKS","SCIENCE LAB","CARNIVAL","MUSEUM NIGHT","SPACE DINER","ROBOT FACTORY","CYBER CITY","TECH LAB","MACHINE AGE","DIGITAL WORLD","MAGIC KINGDOM","WIZARD SCHOOL","FAIRY FOREST","DRAGON REALM","SORCERER QUEST","SPORTS ARENA","CHAMPION DAY","TEAM SPIRIT","STADIUM FUN","ATHLETE QUEST","RACING RUSH","SPEEDWAY","ROAD TRIP","MOTOR MAYHEM","VEHICLE VAULT","MUSIC MIX","POP PARTY","ROCK NIGHT","BEAT BOX","CONCERT CLUB","CITY LIFE","TRAVEL TIME","AIRPORT DASH","METRO QUEST","WORLD TOUR","NATURE WALK","WEATHER WATCH","FOREST TRAIL","RAINY DAY","MOUNTAIN AIR","SCHOOL DAYS","PUZZLE CLASS","BRAIN TRAIN","BOOK CLUB","WORD WIZ"};
static final String[][] WORDS={{"AXE","CROWN","STORM","PEELY","LLAMA","BUS","CARDS","SNAKE","FORTNITE"},
{"GUN","PEELY","LLAMA","CARDS","SNAKE","MAP","BUILD","CHEST","GAMEPLAY"},
{"BUS","CARDS","SNAKE","BUILD","CHEST","WIN","EMOTE","GLIDE","DROPSHIP"},
{"MAP","BUILD","CHEST","EMOTE","GLIDE","BOT","SQUAD","QUEST","SURVIVAL"},
{"WIN","EMOTE","GLIDE","SQUAD","QUEST","KEY","SHOCK","STARS","LOOTDROP"},
{"PAC","MARIO","SONIC","ZELDA","KIRBY","CPU","LUIGI","BLOCK","GAMEOVER"},
{"GOD","ATLAS","HADES","TITAN","MUSES","ELF","NYMPH","HYDRA","CERBERUS"},
{"BBQ","PIZZA","TACOS","RAMEN","FRIES","PIE","BACON","DONUT","CUPCAKES"},
{"BOO","GHOST","WITCH","SKULL","BLOOD","BAT","GRAVE","CROWS","VAMPIRES"},
{"RAP","PIANO","DRUMS","NOTES","SONGS","POP","VOCAL","ALBUM","PLAYLIST"},
{"UFO","SPACE","ALIEN","COMET","EARTH","SKY","VENUS","PLUTO","STARSHIP"},
{"SUN","COMET","EARTH","VENUS","PLUTO","JET","STARS","ORBIT","ASTEROID"},
{"SKY","VENUS","PLUTO","STARS","ORBIT","ORB","LASER","MOONS","UNIVERSE"},
{"JET","STARS","ORBIT","LASER","MOONS","AIR","SOLAR","ROVER","GALAXIES"},
{"ORB","LASER","MOONS","SOLAR","ROVER","UFO","SPACE","ALIEN","STARDUST"},
{"APE","TIGER","ZEBRA","VINES","MANGO","BUG","TREES","SLOTH","WILDLIFE"},
{"ANT","VINES","MANGO","TREES","SLOTH","BAT","SNAKE","FERNS","ELEPHANT"},
{"BUG","TREES","SLOTH","SNAKE","FERNS","CAT","FRUIT","PONDS","TROPICAL"},
{"BAT","SNAKE","FERNS","FRUIT","PONDS","OWL","RHINO","HIPPO","MONSOONS"},
{"CAT","FRUIT","PONDS","RHINO","HIPPO","APE","TIGER","ZEBRA","CANOPIES"},
{"REX","TRICE","CLAWS","TAILS","ROARS","TAR","STONE","BONES","DINOSAUR"},
{"EGG","TAILS","ROARS","STONE","BONES","DIG","TRACK","EARTH","REPTILES"},
{"TAR","STONE","BONES","TRACK","EARTH","ASH","SKULL","FLINT","VOLCANOS"},
{"DIG","TRACK","EARTH","SKULL","FLINT","ERA","CAVES","AMBER","TRILOBIT"},
{"ASH","SKULL","FLINT","CAVES","AMBER","REX","TRICE","CLAWS","MAMMOTHS"},
{"SEA","SHIPS","COINS","CHEST","SWORD","RUM","PLANK","BOATS","TREASURE"},
{"MAP","CHEST","SWORD","PLANK","BOATS","GEM","SKULL","HOOKS","CAPTAINS"},
{"RUM","PLANK","BOATS","SKULL","HOOKS","KEY","WAVES","SAILS","SHIPMATE"},
{"GEM","SKULL","HOOKS","WAVES","SAILS","GUN","ISLES","CREWS","SEAFARER"},
{"KEY","WAVES","SAILS","ISLES","CREWS","SEA","SHIPS","COINS","PIRATING"},
{"BAT","GHOST","WITCH","SKULL","CANDY","WEB","BONES","NIGHT","PUMPKINS"},
{"BOO","SKULL","CANDY","BONES","NIGHT","CAT","BLOOD","CROWS","MONSTERS"},
{"WEB","BONES","NIGHT","BLOOD","CROWS","HEX","SCARY","MASKS","SKELETON"},
{"CAT","BLOOD","CROWS","SCARY","MASKS","OWL","GRAVE","SPELL","HAUNTING"},
{"HEX","SCARY","MASKS","GRAVE","SPELL","BAT","GHOST","WITCH","VAMPIRES"},
{"PIE","CANDY","SWEET","DONUT","SUGAR","EGG","CAKES","CHIPS","CUPCAKES"},
{"JAM","DONUT","SUGAR","CAKES","CHIPS","TEA","PIZZA","TACOS","PANCAKES"},
{"EGG","CAKES","CHIPS","PIZZA","TACOS","HAM","RAMEN","FRIES","SANDWICH"},
{"TEA","PIZZA","TACOS","RAMEN","FRIES","NUT","BACON","TOAST","MEATBALL"},
{"HAM","RAMEN","FRIES","BACON","TOAST","PIE","APPLE","GRAPE","LOLLIPOP"},
{"COW","HORSE","SHEEP","GOATS","DUCKS","HEN","GEESE","CHICK","FARMYARD"},
{"PIG","GOATS","DUCKS","GEESE","CHICK","DOG","FARMS","BARNS","CHICKENS"},
{"HEN","GEESE","CHICK","FARMS","BARNS","CAT","CROPS","WHEAT","SHEEPDOG"},
{"DOG","FARMS","BARNS","CROPS","WHEAT","EWE","BULLS","TRACT","BARNYARD"},
{"CAT","CROPS","WHEAT","BULLS","TRACT","COW","HORSE","SHEEP","HARVESTS"},
{"HAT","RANCH","HORSE","BOOTS","ROPES","BAR","DUSTY","TRAIL","WESTWARD"},
{"GUN","BOOTS","ROPES","DUSTY","TRAIL","COW","WAGON","SPURS","FRONTIER"},
{"BAR","DUSTY","TRAIL","WAGON","SPURS","RAY","BADGE","RIDER","HORSEMAN"},
{"COW","WAGON","SPURS","BADGE","RIDER","SUN","STEER","CREEK","RANCHERS"},
{"RAY","BADGE","RIDER","STEER","CREEK","HAT","RANCH","HORSE","GUNFIGHT"},
{"ICE","SNOWY","FROST","SLEDS","BOOTS","HAT","SCARF","FLAKE","SNOWBALL"},
{"SKI","SLEDS","BOOTS","SCARF","FLAKE","FOX","CHILL","WHITE","BLIZZARD"},
{"HAT","SCARF","FLAKE","CHILL","WHITE","FIR","GLOVE","STORM","SNOWFALL"},
{"FOX","CHILL","WHITE","GLOVE","STORM","CUP","SLEET","POLAR","FREEZING"},
{"FIR","GLOVE","STORM","SLEET","POLAR","ICE","SNOWY","FROST","ICEBOUND"},
{"INK","COMIC","CAPES","PANEL","MASKS","POW","VILLA","STORY","SIDEKICK"},
{"LAB","LASER","ATOMS","FLASK","CELLS","DNA","ROBOT","LIGHT","SCIENCES"},
{"FUN","RIDES","CLOWN","CANDY","MUSIC","WIN","GAMES","LIGHT","CARNIVAL"},
{"ART","RELIC","COINS","FRAME","HALLS","OLD","PAINT","GUIDE","ARTIFACT"},
{"EAT","ALIEN","PIZZA","SHAKE","FRIES","UFO","PLATE","SPACE","MOONCAFE"},
{"BOT","ROBOT","LASER","WIRES","METAL","RAM","CHIPS","PIXEL","ROBOTICS"},
{"CPU","WIRES","METAL","CHIPS","PIXEL","APP","POWER","CLOUD","COMPUTER"},
{"RAM","CHIPS","PIXEL","POWER","CLOUD","WEB","MOUSE","LOGIC","KEYBOARD"},
{"APP","POWER","CLOUD","MOUSE","LOGIC","LED","DRIVE","BYTES","SOFTWARE"},
{"WEB","MOUSE","LOGIC","DRIVE","BYTES","BOT","ROBOT","LASER","HARDWARE"},
{"ELF","MAGIC","SPELL","WANDS","FAIRY","HEX","DRUID","SWORD","WIZARDRY"},
{"ORB","WANDS","FAIRY","DRUID","SWORD","FAE","QUEST","CROWN","PRINCESS"},
{"HEX","DRUID","SWORD","QUEST","CROWN","OWL","TROLL","ELVES","SORCERER"},
{"FAE","QUEST","CROWN","TROLL","ELVES","IMP","CHARM","STAFF","FANTASIA"},
{"OWL","TROLL","ELVES","CHARM","STAFF","ELF","MAGIC","SPELL","ENCHANTS"},
{"BAT","SCORE","TEAMS","BALLS","COACH","WIN","FIELD","COURT","FOOTBALL"},
{"RUN","BALLS","COACH","FIELD","COURT","CUP","GOALS","RUGBY","BASEBALL"},
{"WIN","FIELD","COURT","GOALS","RUGBY","NET","GLOVE","RACES","SWIMMING"},
{"CUP","GOALS","RUGBY","GLOVE","RACES","GYM","TRACK","SERVE","ATHLETES"},
{"NET","GLOVE","RACES","TRACK","SERVE","BAT","SCORE","TEAMS","STADIUMS"},
{"CAR","RACES","SPEED","DRIFT","TRACK","VAN","WHEEL","BRAKE","RACECARS"},
{"BUS","DRIFT","TRACK","WHEEL","BRAKE","JET","MOTOR","TRUCK","AIRPLANE"},
{"VAN","WHEEL","BRAKE","MOTOR","TRUCK","SUV","DRIVE","TIRES","VEHICLES"},
{"JET","MOTOR","TRUCK","DRIVE","TIRES","CAB","RIDER","ROUTE","ROADTRIP"},
{"SUV","DRIVE","TIRES","RIDER","ROUTE","CAR","RACES","SPEED","SPEEDWAY"},
{"RAP","MUSIC","PIANO","DRUMS","NOTES","HIT","SONGS","BEATS","KEYBOARD"},
{"POP","DRUMS","NOTES","SONGS","BEATS","JAM","VOCAL","RADIO","DRUMBEAT"},
{"HIT","SONGS","BEATS","VOCAL","RADIO","AMP","ROCKS","DANCE","MELODIES"},
{"JAM","VOCAL","RADIO","ROCKS","DANCE","MIC","ALBUM","CHOIR","PLAYLIST"},
{"AMP","ROCKS","DANCE","ALBUM","CHOIR","RAP","MUSIC","PIANO","CONCERTS"},
{"BUS","HOTEL","TRAIN","ROADS","SHOPS","MAP","PARKS","TOWER","AIRPLANE"},
{"TAX","ROADS","SHOPS","PARKS","TOWER","JET","LIGHT","METRO","BUILDING"},
{"MAP","PARKS","TOWER","LIGHT","METRO","AIR","PLANE","TAXIS","ROADTRIP"},
{"JET","LIGHT","METRO","PLANE","TAXIS","CAB","TOURS","STOPS","AIRPORTS"},
{"AIR","PLANE","TAXIS","TOURS","STOPS","BUS","HOTEL","TRAIN","CITYLIFE"},
{"SUN","STORM","CLOUD","RIVER","TREES","FOG","GRASS","WINDY","SUNSHINE"},
{"SKY","RIVER","TREES","GRASS","WINDY","DEW","EARTH","STONE","RAINBOWS"},
{"FOG","GRASS","WINDY","EARTH","STONE","OAK","BLOOM","LEAFY","MOUNTAIN"},
{"DEW","EARTH","STONE","BLOOM","LEAFY","AIR","WOODS","RAINY","RAINFALL"},
{"OAK","BLOOM","LEAFY","WOODS","RAINY","SUN","STORM","CLOUD","FORESTED"},
{"PEN","BOOKS","CLASS","DESKS","PAPER","SUM","RULER","MATHS","NOTEBOOK"},
{"MAP","DESKS","PAPER","RULER","MATHS","ABC","WORDS","BRAIN","HOMEWORK"},
{"SUM","RULER","MATHS","WORDS","BRAIN","ART","LOGIC","TESTS","LEARNING"},
{"ABC","WORDS","BRAIN","LOGIC","TESTS","INK","SOLVE","STUDY","SPELLING"},
{"ART","LOGIC","TESTS","SOLVE","STUDY","PEN","BOOKS","CLASS","BRAINBOX"}};
static final String[] SCRAMBLES={"XAE","RMSTO","NCORW","YPEEL","ITONTFRE","ASTUBELBT","AKWCOHSVE","TOVRENOAB","YWRRBFOLE","OEYVYLIRATCRO","LAMLA","NEAKS","GLIERD","EIMKTD","OSNYEJ","PREPLRAG","PEIKCXA","OARTRPTFO","SDPPORPLUY","CPARFEMI","CIOKEO","MRDNAAG","YRAOCTF","USCROR","ANANBA","TORKCE","LTCAES","ANRDOG","APNTLE","LYXAGA","TAEIRP","TRESUAER","BEOIMZ","TOSGH","SMRNETO","AIWZRD","KGITNH","ISPENSRC","LNILAIV","OEHR","ACRARCE","GENENI","UTBRO","VDIRER","RKCTA","USIMC","UGRATI","ONPAI","EMURDRM","RNTECOC","AZPIZ","GRERBU","CAOT","MARNE","EFWFLA","ONUDT","OABNC","PORCPON","UHSSI","RJOCOIAKE","EIGTR","NPAAD","OYMNKE","ULETTR","BTBRAI","ILDNOPH","RKSAH","PNEGNUI","LROIGAL","ETCHEHA","CONOAVL","OTRDNAO","RNEDTHU","NBIWOAR","ENUNHISS","RZDABLIZ","EETSRD","FSTERO","TMNONAUI","LREFTLAWA","RMEOCPTU","AOBEKDRY","NOOITMR","OBOTR","EALRS","ATROLP","BTTNUO","CAERAD","LZPUZE","EOYMMR","BFLTOLAO","SEBTLLBKAA","TENNSI","NBGOIX","RAGNIC","WNGSMIIM","RKEOSTBDAA","SABLLEAB","HYECKO","NCIAPOHM"};
static final String[][] CHOICES={{"AXE","GRANDMA","MOUNTAIN","JONESY"},
{"GUITAR","STORM","TACO","MEDKIT"},
{"SNAKE","KNIGHT","CROWN","MEMORY"},
{"DRIVER","DRAGON","GHOST","PEELY"},
{"FORTNITE","TORNADO","VILLAIN","BASEBALL"},
{"FLOWBERRY","BATTLEBUS","COOKIEJAR","PORTAFORT"},
{"MOUNTAIN","GRAPPLER","SHOCKWAVE","SWIMMING"},
{"BATTLEBUS","COOKIEJAR","COMPUTER","REBOOTVAN"},
{"FLOWBERRY","GRAPPLER","BATTLEBUS","SUNSHINE"},
{"PIRATE","VICTORYROYALE","PRINCESS","CHEETAH"},
{"CASTLE","DRIVER","LLAMA","TURTLE"},
{"PIANO","MONKEY","WIZARD","SNAKE"},
{"GLIDER","RABBIT","CROWN","RAINBOW"},
{"TORNADO","MEDKIT","BANANA","DRUMMER"},
{"BURGER","DONUT","JONESY","TURTLE"},
{"VOLCANO","KEYBOARD","PRINCESS","GRAPPLER"},
{"PICKAXE","PIRATE","TENNIS","DRUMMER"},
{"COOKIEJAR","PORTAFORT","BASKETBALL","SUNSHINE"},
{"COOKIEJAR","SKATEBOARD","SUPPLYDROP","SHOCKWAVE"},
{"TORNADO","SWIMMING","GRANDMA","CAMPFIRE"},
{"COOKIE","HOCKEY","DRAGON","TRACK"},
{"MOUNTAIN","GRANDMA","DRAGON","CURSOR"},
{"PUZZLE","TENNIS","FACTORY","BUTTON"},
{"GRANDMA","SHARK","BANANA","CURSOR"},
{"BANANA","MONITOR","SNAKE","RACECAR"},
{"THUNDER","ROCKET","TURBO","SHARK"},
{"PANDA","RACING","CASTLE","ROBOT"},
{"STORM","CHEETAH","ZOMBIE","DRAGON"},
{"PLANET","PICKAXE","PUZZLE","JONESY"},
{"PANDA","GALAXY","PIANO","ROCKET"},
{"LLAMA","POPCORN","PIRATE","CASTLE"},
{"CAMPFIRE","FLOWBERRY","DRUMMER","TREASURE"},
{"ZOMBIE","PORTAL","PANDA","DRUMMER"},
{"TRACK","GHOST","TENNIS","PANDA"},
{"DRAGON","JONESY","MONSTER","ZOMBIE"},
{"ROBOT","PUZZLE","VOLCANO","WIZARD"},
{"KNIGHT","ROBOT","DONUT","RAINBOW"},
{"RACECAR","PRINCESS","DOLPHIN","REBOOTVAN"},
{"DRAGON","CURSOR","VILLAIN","GLIDER"},
{"CROWN","PIZZA","PIANO","HERO"},
{"RACECAR","BLIZZARD","DRAGON","PLANET"},
{"ARCADE","ENGINE","DRAGON","TURTLE"},
{"RABBIT","DONUT","TURBO","CROWN"},
{"PLANET","MEMORY","TURBO","DRIVER"},
{"TRACK","SNAKE","BOXING","DRAGON"},
{"GHOST","MUSIC","PORTAL","COOKIE"},
{"DONUT","BANANA","GUITAR","PIZZA"},
{"ARCADE","GUITAR","DRIVER","PIANO"},
{"DRUMMER","HOCKEY","JONESY","FACTORY"},
{"MONITOR","CONCERT","CAMPFIRE","VOLCANO"},
{"LASER","ARCADE","PIZZA","BACON"},
{"BANANA","PIRATE","RACECAR","BURGER"},
{"TACO","PIZZA","PEELY","AXE"},
{"COOKIE","RAMEN","TIGER","DRIVER"},
{"COOKIE","BANANA","WAFFLE","BURGER"},
{"ROBOT","DESERT","PEELY","DONUT"},
{"BACON","MEDKIT","DRAGON","KNIGHT"},
{"ROCKET","POPCORN","GLIDER","BANANA"},
{"MEMORY","BANANA","SUSHI","COOKIE"},
{"PORTAFORT","BATTLEBUS","BLIZZARD","COOKIEJAR"},
{"TIGER","PUZZLE","GLIDER","SNAKE"},
{"PIRATE","PANDA","CURSOR","COOKIE"},
{"PUZZLE","TURBO","MONKEY","TRACK"},
{"PANDA","DONUT","PIANO","TURTLE"},
{"RABBIT","PIZZA","CROWN","ARCADE"},
{"GLIDER","DOLPHIN","VILLAIN","FOOTBALL"},
{"ROCKET","ARCADE","SHARK","CROWN"},
{"GALAXY","PIRATE","FACTORY","PENGUIN"},
{"GORILLA","FORTNITE","KEYBOARD","RACING"},
{"JONESY","CHEETAH","PICKAXE","GUITAR"},
{"TENNIS","KNIGHT","VOLCANO","ENGINE"},
{"CASTLE","BASEBALL","COMPUTER","TORNADO"},
{"THUNDER","VOLCANO","MEMORY","ROCKET"},
{"BURGER","RAINBOW","FACTORY","ENGINE"},
{"COOKIEJAR","PICKAXE","SUNSHINE","RACECAR"},
{"PORTAFORT","SUNSHINE","PICKAXE","BLIZZARD"},
{"DESERT","HOCKEY","RAINBOW","STORM"},
{"WIZARD","FOREST","TRACK","SUSHI"},
{"WATERFALL","POPCORN","MOUNTAIN","REBOOTVAN"},
{"PORTAFORT","BASKETBALL","MOUNTAIN","WATERFALL"},
{"COMPUTER","GRAPPLER","MOUNTAIN","POPCORN"},
{"TORNADO","KEYBOARD","VOLCANO","THUNDER"},
{"GORILLA","ROCKET","MONITOR","ARCADE"},
{"COOKIE","PEELY","GLIDER","ROBOT"},
{"LASER","MEMORY","BACON","SNAKE"},
{"GHOST","PORTAL","DRUMMER","PIANO"},
{"ROBOT","FACTORY","BUTTON","RAMEN"},
{"BANANA","STORM","MEMORY","ARCADE"},
{"PUZZLE","CONCERT","MONSTER","GUITAR"},
{"SHARK","MEMORY","PIRATE","BUTTON"},
{"THUNDER","DRUMMER","FOOTBALL","FORTNITE"},
{"COOKIEJAR","WATERFALL","SUPPLYDROP","BASKETBALL"},
{"TENNIS","TURBO","ROCKET","MEDKIT"},
{"MEDKIT","BOXING","STORM","PUZZLE"},
{"GRANDMA","GUITAR","RACING","PEELY"},
{"WATERFALL","VOLCANO","BLIZZARD","SWIMMING"},
{"SKATEBOARD","REBOOTVAN","SUPPLYDROP","BASKETBALL"},
{"RACECAR","BASEBALL","FACTORY","FORTNITE"},
{"VOLCANO","DONUT","HOCKEY","MONITOR"},
{"SUNSHINE","GRAPPLER","SHOCKWAVE","CHAMPION"}};
static final int[] CORRECT={0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3,0,1,2,3};
static final String[] ANSWERS={"APPLE","BRICK","CROWN","DREAM","FLAME","GHOST","HOUSE","LIGHT","MONEY","NIGHT","OCEAN","PEACH","PLANT","QUEEN","RIVER","SNAKE","STORM","TABLE","TIGER","WATER","WORLD","BEACH","CLOUD","HEART","MOUSE","PIZZA","ROBOT","SPACE","TRAIN","GREEN","BLACK","WHITE","SMILE","BREAD","CHAIR","GRAPE","MUSIC","CLOCK","BRAVE","MAGIC"};
static int[] line(int a,int b,int n) {
    if(a<0||b<0||a>=n*n||b>=n*n)return new int[0];
    int ar=a/n,ac=a%n,br=b/n,bc=b%n,dr=br-ar,dc=bc-ac;
    if(dr!=0&&dc!=0&&Math.abs(dr)!=Math.abs(dc))return new int[0];
    int len=Math.max(Math.abs(dr),Math.abs(dc))+1;int[] cells=new int[len];
    for(int i=0;i<len;i++)cells[i]=(ar+i*Integer.signum(dr))*n+ac+i*Integer.signum(dc);
    return cells;
}
static String letters(char[] board,int[] cells){StringBuilder b=new StringBuilder();for(int cell:cells)b.append(board[cell]);return b.toString();}
static int find(String[] words,boolean[] found,String s){String r=new StringBuilder(s).reverse().toString();for(int i=0;i<words.length;i++)if(!found[i]&&(words[i].equals(s)||words[i].equals(r)))return i;return -1;}
static char[] wordSearch(int theme,Random random){
    String[] words=WORDS[theme];
    // Randomized placement, with no overwrite of conflicting letters. Retry until all nine fit.
    for(int tries=0;tries<300;tries++){
        char[] b=new char[144];boolean ok=true;
        for(String word:words){
            boolean set=false;
            for(int attempts=0;attempts<1000&&!set;attempts++){
                int start=random.nextInt(144),dr=random.nextInt(3)-1,dc=random.nextInt(3)-1;
                if(dr==0&&dc==0)continue;
                int r=start/12,c=start%12,er=r+(word.length()-1)*dr,ec=c+(word.length()-1)*dc;
                if(er<0||er>=12||ec<0||ec>=12)continue;
                boolean good=true;for(int j=0;j<word.length();j++){char current=b[(r+j*dr)*12+c+j*dc];if(current!=0&&current!=word.charAt(j)){good=false;break;}}
                if(!good)continue;
                for(int j=0;j<word.length();j++)b[(r+j*dr)*12+c+j*dc]=word.charAt(j);
                set=true;
            }
            if(!set){ok=false;break;}
        }
        if(ok){for(int i=0;i<b.length;i++)if(b[i]==0)b[i]=(char)('A'+random.nextInt(26));return b;}
    }
    throw new IllegalStateException("Unable to generate word search");
}
static int[] shuffled(int n,Random random){int[] a=new int[n];for(int i=0;i<n;i++)a[i]=i;for(int i=n-1;i>0;i--){int j=random.nextInt(i+1),t=a[i];a[i]=a[j];a[j]=t;}return a;}
static final int[] SUDOKU={5,3,4,6,7,8,9,1,2,6,7,2,1,9,5,3,4,8,1,9,8,3,4,2,5,6,7,8,5,9,7,6,1,4,2,3,4,2,6,8,5,3,7,9,1,7,1,3,9,2,4,8,5,6,9,6,1,5,3,7,2,8,4,2,8,7,4,1,9,6,3,5,3,4,5,2,8,6,1,7,9};
static final int[][] CLUES={{0,1,4,9,12,13,14,19,20,25,27,31,35,36,39,41,44,45,49,53,55,60,61,66,67,68,71,76,79,80},{0,3,4,8,10,13,17,18,20,24,28,31,34,36,40,44,46,49,52,56,60,62,64,67,70,72,76,77,80},{1,4,7,9,11,15,17,18,22,25,29,30,35,36,38,42,44,45,50,53,55,58,61,63,67,69,73,76,79},{0,2,5,8,10,12,16,19,21,25,27,32,34,37,40,43,46,48,53,54,58,60,64,66,70,72,75,78,80}};
static int[] sudokuSolution(Random r){int[] perm=shuffled(9,r),out=new int[81];for(int i=0;i<81;i++)out[i]=perm[SUDOKU[i]-1]+1;return out;}
static int[] sudokuClues(int puzzle,int[] solution){int[] board=new int[81];for(int i:CLUES[puzzle])board[i]=solution[i];return board;}
static boolean validSudoku(int[] a){if(a.length!=81)return false;for(int i=0;i<9;i++){int rows=0,cols=0,box=0;for(int j=0;j<9;j++){int x=a[i*9+j],y=a[j*9+i],z=a[(i/3*3+j/3)*9+i%3*3+j%3];if(x<1||x>9||y<1||y>9||z<1||z>9)return false;rows|=1<<x;cols|=1<<y;box|=1<<z;}if(rows!=1022||cols!=1022||box!=1022)return false;}return true;}
static boolean adjacent(int a,int b){return a!=b&&Math.abs(a/8-b/8)<=1&&Math.abs(a%8-b%8)<=1;}
static int mineCount(boolean[] mines,int i){int n=0;for(int j=0;j<64;j++)if(mines[j]&&adjacent(i,j))n++;return n;}
static boolean[] mines(Random r){boolean[] m=new boolean[64];int[] order=shuffled(64,r);for(int i=0;i<8;i++)m[order[i]]=true;return m;}
static int reveal(boolean[] mines,boolean[] shown,boolean[] flags,int i){if(shown[i]||flags[i])return 0;if(mines[i])return -1;shown[i]=true;int count=1;if(mineCount(mines,i)==0)for(int j=0;j<64;j++)if(adjacent(i,j)&&!shown[j]&&!flags[j])count+=Math.max(0,reveal(mines,shown,flags,j));return count;}
static int[] evaluate(String guess,String answer){if(guess.length()!=5||answer.length()!=5)throw new IllegalArgumentException();int[] out=new int[5],remaining=new int[26];for(int i=0;i<5;i++){if(guess.charAt(i)==answer.charAt(i))out[i]=2;else remaining[answer.charAt(i)-'A']++;}for(int i=0;i<5;i++)if(out[i]==0&&remaining[guess.charAt(i)-'A']>0){out[i]=1;remaining[guess.charAt(i)-'A']--;}return out;}
static String theme(int answer){return switch(answer){case 0,11,25,33,35->"FOOD";case 1,6,17,34,37->"OBJECTS";case 10,12,14,16,19,21,22->"NATURE";case 18,24->"ANIMALS";case 29,30,31->"COLOURS";case 2,5,13,39->"FANTASY";case 26->"TECHNOLOGY";case 27->"SPACE";case 28->"TRAVEL";case 36->"MUSIC";default->"EVERYDAY WORDS";};}
static String sortChars(String s){char[] a=s.toCharArray();Arrays.sort(a);return new String(a);}
static String scramble(int i,Random r){String s=SCRAMBLES[i],answer=CHOICES[i][CORRECT[i]];if(sortChars(s).equals(sortChars(answer))&&!s.equals(answer))return s;char[] a=answer.toCharArray();int[] order=shuffled(a.length,r);StringBuilder b=new StringBuilder();for(int p:order)b.append(a[p]);return b.toString().equals(answer)?new StringBuilder(answer).reverse().toString():b.toString();}
static int distance(int a,int b){return Math.abs(a/5-b/5)+Math.abs(a%5-b%5);}
static int heat(int d){return d<=1?3:d<=2?2:d<=4?1:0;}
static int[] targetNumbers(Random r,int[] target){int[] n=new int[8];for(int i=0;i<8;i++)n[i]=r.nextInt(9)+1;target[0]=n[0]+n[1];int[] order=shuffled(8,r),out=new int[8];for(int i=0;i<8;i++)out[i]=n[order[i]];return out;}
}
