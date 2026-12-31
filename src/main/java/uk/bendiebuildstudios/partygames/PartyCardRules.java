package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Original all-ages party-card deck and host-authoritative game rules. */
final class PartyCardRules {
    static final int HAND_SIZE=5, MAX_PLAYERS=12, POINTS_TO_WIN=5;
    static final long SUBMIT_MS=45_000,JUDGE_MS=35_000,RESULT_MS=10_000;
    static final long BOT_SUBMIT_DELAY_MS=4_000,BOT_STAGGER_MS=2_000,BOT_JUDGE_DELAY_MS=12_000;
    enum Phase { LOBBY,SUBMIT,JUDGE,RESULT,FINISHED }
    static final List<String> PROMPTS=List.of(
        "My plan for a perfect Sunday includes ____.",
        "The new school mascot is ____.",
        "I opened my lunchbox and found ____.",
        "The wizard accidentally turned me into ____.",
        "The best birthday surprise would be ____.",
        "The museum's newest exhibit is ____.",
        "My secret superpower is ____.",
        "Our team won thanks to ____.",
        "The moon is actually made of ____.",
        "The next big dance craze is ____.",
        "I packed everything for camp except ____.",
        "This week's weather forecast: ____.",
        "A robot's favorite snack is ____.",
        "The mystery door leads to ____.",
        "The king's new crown is made of ____.",
        "A terrible name for a pet is ____.",
        "I traded my homework for ____.",
        "The invisible monster is afraid of ____.",
        "The secret ingredient in this cake is ____.",
        "Every good pirate ship needs ____.",
        "I would win a talent show by showing off ____.",
        "My dream treehouse has ____.",
        "The strangest thing to find at the beach is ____.",
        "The last item on my shopping list is ____.",
        "I never leave home without ____.",
        "Tonight's fireworks look like ____.",
        "The world's smallest superhero carries ____.",
        "The alien ambassador brought ____.",
        "A new holiday celebrates ____.",
        "My video game has an unexpected final boss: ____.",
        "A chicken crossed the road to find ____.",
        "The magic carpet refuses to fly without ____.",
        "The lost treasure chest contained ____.",
        "The very polite dragon asked for ____.",
        "The park's newest ride features ____.",
        "Our band is famous for ____.",
        "I won first prize for ____.",
        "The best thing about robots is ____.",
        "The castle's secret password is ____.",
        "The penguin's first summer vacation involved ____.",
        "The circus ran out of everything except ____.",
        "The professor's latest invention is ____.",
        "The book I borrowed was about ____.",
        "For breakfast, the giant ordered ____.",
        "My balloon floated away with ____.",
        "The theme of our fancy dress party is ____.",
        "Nobody expected the parade to include ____.",
        "The fairy godmother gave me ____.",
        "The best umbrella replacement is ____.",
        "My mailbox is full of ____."
    );
    static final List<String> ANSWERS=List.of(
        "A backpack full of pancakes","Seven very small ducks","An extremely polite volcano","A banana with a top hat","A sleepy blue dragon",
        "A squeaky rubber boot","A rainbow-colored potato","A penguin on roller skates","One suspicious sandwich","A giant marshmallow",
        "A sock puppet orchestra","A dog who knows karate","An invisible birthday cake","A crown made of cereal","A confused calculator",
        "A thousand paper airplanes","A professional cloud watcher","An elephant-sized cookie","A tiny umbrella for a mouse","A very fancy spoon",
        "A singing cactus","A turtle with rocket shoes","A pocket-sized castle","A bowl of moon dust","A frog wearing sunglasses",
        "A secret handshake","An army of jumping beans","A hat full of butterflies","A pancake mountain","A goldfish with a map",
        "A wizard's spare wand","A parade of dancing spoons","A blanket fort","A collection of shiny pebbles","A wind-up dinosaur",
        "A snowman on vacation","A bicycle made of balloons","A brave little tomato","A very dramatic llama","A jar of giggles",
        "The world's largest pencil","A drum kit made of pots","A talking teapot","A pillow that tells jokes","A flock of rubber chickens",
        "A pizza delivery spaceship","An ice cream telescope","A backpack that walks itself","A single magnificent noodle","A singing toothbrush",
        "A suitcase full of confetti","A mysterious blue button","A robot that only says hello","A castle made of waffles","A hedgehog in a bow tie",
        "A jellybean waterfall","An underwater picnic","A tiny door in a tree","A library on wheels","A very important paperclip",
        "A dancing scarecrow","A moon-shaped biscuit","A bicycle with square wheels","A mountain of popcorn","A glittery cardboard crown",
        "A cat detective","A hamster-sized skateboard","A box of mismatched socks","A magic pencil case","A chair that compliments you",
        "A friendly ghost with slippers","A fleet of toy boats","A pair of enormous glasses","A cloud shaped like a bunny","A very loud watermelon",
        "A sandwich-shaped phone","A giant book of riddles","A fish-shaped kite","A sheep with headphones","A treasure map drawn in crayons",
        "An orange that can tell time","A tiny marching band","A pocket full of stars","A nest of paper cranes","A train made of blocks",
        "A trombone-playing octopus","An unusually tall cupcake","A suitcase of clean laundry","A pet rock named Pebble","A giraffe knitting scarves",
        "A broom that missed the bus","A wizard wearing rain boots","A dancing bowl of soup","A moonwalk competition","A shoebox-sized robot",
        "A hamster running a bakery","A magical garden gnome","A mushroom-shaped house","A waffle with a monocle","An umbrella that sings",
        "A cheerful jellyfish","An unexpected rain of stickers","A pancake-shaped pillow","A very fast snail","A crown of daisies",
        "A giant paper fan","A picnic basket with wheels","A sausage-shaped balloon","A sleeping bag for a dragon","A musical doorbell",
        "A broccoli bouquet","A blue ribbon for being silly","A rubber duck with a suitcase","An excellent imaginary friend","A kite that is afraid of heights",
        "A robot chef wearing mittens","A mountain of tiny lanterns","A suitcase full of bubbles","An orange octopus with eight hats","A sheep who can tap dance",
        "A puppy with detective glasses","A pumpkin wearing headphones","A teacup-shaped skateboard","A small but mighty sandwich","A book of terrible puns",
        "A cupcake with a cape","A miniature lighthouse","A tunnel made of toast","A coat rack that dances","A very determined paper boat",
        "A squirrel with a shopping list","A magical piece of chalk","A jar of tiny paper stars","A pillow shaped like toast","A party balloon named Bob",
        "A bear who loves puzzles","A robot's favorite sweater","A grand piano for ants","A very serious snowflake","A football made of cotton",
        "A train conductor's silly hat","A lantern full of fireflies","An apple that wears a scarf","A tiny traffic jam of turtles","A stuffed animal convention",
        "A chocolate-colored rainbow","A sun hat for a cactus","A friendly frog choir","A maze made of pillows","A dinosaur with a diary"
    );
    static final class Player {
        final String id;
        int score=0;
        final ArrayList<Integer> hand=new ArrayList<>();
        Player(String id){this.id=id;}
    }
    final LinkedHashMap<String,Player> players=new LinkedHashMap<>();
    final Map<String,Integer> submitted=new LinkedHashMap<>();
    final ArrayList<Integer> options=new ArrayList<>();
    final ArrayDeque<Integer> promptBag=new ArrayDeque<>();
    final Random random;
    Phase phase=Phase.LOBBY;
    int round=0,prompt=-1,roundLimit=8;
    String judge="",winner="",message="";
    int winningCard=-1;
    long deadline=0;
    PartyCardRules(Random random){this.random=Objects.requireNonNull(random);}
    boolean join(String id){
        if(phase!=Phase.LOBBY||id==null||id.isBlank()||players.size()>=MAX_PLAYERS||players.containsKey(id))return false;
        players.put(id,new Player(id));return true;
    }
    boolean start(long now){
        if(phase!=Phase.LOBBY||players.size()<3)return false;
        roundLimit=Math.max(8,players.size()*2);
        List<String> shuffled=new ArrayList<>(players.keySet());Collections.shuffle(shuffled,random);
        LinkedHashMap<String,Player> reordered=new LinkedHashMap<>();
        for(String id:shuffled)reordered.put(id,players.get(id));
        players.clear();players.putAll(reordered);
        judge=shuffled.get(0); nextRound(now,false);return true;
    }
    private void refill(){
        HashSet<Integer> used=new HashSet<>();
        for(Player p:players.values())used.addAll(p.hand);
        // Distinct cards across all concurrent hands; keep remaining cards between rounds.
        ArrayList<Integer> available=new ArrayList<>();
        for(int i=0;i<ANSWERS.size();i++)if(!used.contains(i))available.add(i);
        Collections.shuffle(available,random);
        int at=0;
        for(Player p:players.values())while(p.hand.size()<HAND_SIZE&&at<available.size())p.hand.add(available.get(at++));
    }
    private void nextRound(long now,boolean advanceJudge){
        if(players.size()<3){finish("Not enough players.");return;}
        if(round>=roundLimit||players.values().stream().anyMatch(p->p.score>=POINTS_TO_WIN)){finish("Table complete.");return;}
        if(advanceJudge){
            List<String> ids=new ArrayList<>(players.keySet());
            judge=ids.get((ids.indexOf(judge)+1)%ids.size());
        }
        round++;
        submitted.clear();options.clear();winner="";winningCard=-1;message="";
        if(promptBag.isEmpty()){
            ArrayList<Integer> all=new ArrayList<>();
            for(int i=0;i<PROMPTS.size();i++)all.add(i);
            Collections.shuffle(all,random);promptBag.addAll(all);
        }
        prompt=promptBag.removeFirst();refill();
        phase=Phase.SUBMIT;deadline=now+SUBMIT_MS;
    }
    boolean submit(String actor,int card,long now){
        Player p=players.get(actor);
        if(phase!=Phase.SUBMIT||now>=deadline||p==null||actor.equals(judge)||submitted.containsKey(actor)||!p.hand.contains(card))return false;
        p.hand.remove(Integer.valueOf(card));submitted.put(actor,card);
        if(submitted.size()==players.size()-1)openJudge(now);
        return true;
    }
    private void openJudge(long now){
        options.clear();options.addAll(submitted.values());Collections.shuffle(options,random);
        if(options.isEmpty()){result("No answers were played.",now);return;}
        phase=Phase.JUDGE;deadline=now+JUDGE_MS;
    }
    boolean choose(String actor,int card,long now){
        if(phase!=Phase.JUDGE||now>=deadline||!judge.equals(actor)||!options.contains(card))return false;
        for(Map.Entry<String,Integer> e:submitted.entrySet())if(e.getValue()==card){
            Player p=players.get(e.getKey());if(p==null)return false;
            winner=e.getKey();winningCard=card;p.score++;
            result("One point awarded!",now);return true;
        }
        return false;
    }
    private void result(String msg,long now){phase=Phase.RESULT;deadline=now+RESULT_MS;message=msg;}
    void finish(String msg){phase=Phase.FINISHED;deadline=0;message=msg;}
    boolean remove(String id,long now){
        if(players.remove(id)==null)return false;
        Integer played=submitted.remove(id);if(played!=null)options.remove(played);
        if(phase==Phase.LOBBY||phase==Phase.FINISHED)return true;
        if(players.size()<3){finish("Not enough players.");return true;}
        if(id.equals(judge)){
            judge="";result("The judge left the table.",now);return true;
        }
        if(phase==Phase.SUBMIT&&submitted.size()==players.size()-1)openJudge(now);
        else if(phase==Phase.JUDGE&&options.isEmpty())result("No answers remaining.",now);
        return true;
    }
    boolean tick(long now,Set<String> bots){
        if(phase==Phase.SUBMIT&&now<deadline&&now>=deadline-SUBMIT_MS+BOT_SUBMIT_DELAY_MS){
            boolean changed=false;int order=0;long opened=deadline-SUBMIT_MS;
            for(String id:bots.stream().sorted().toList()){
                Player p=players.get(id);if(p==null||id.equals(judge))continue;
                long ready=opened+BOT_SUBMIT_DELAY_MS+order++*BOT_STAGGER_MS;
                if(now>=ready&&!submitted.containsKey(id)&&!p.hand.isEmpty()&&phase==Phase.SUBMIT)
                    changed|=submit(id,p.hand.get(random.nextInt(p.hand.size())),now);
            }
            if(changed)return true;
        }
        if(phase==Phase.JUDGE&&bots.contains(judge)&&!options.isEmpty()&&now>=deadline-JUDGE_MS+BOT_JUDGE_DELAY_MS&&now<deadline)
            return choose(judge,options.get(random.nextInt(options.size())),now);
        if(now<deadline)return false;
        return switch(phase){
            case SUBMIT->{openJudge(now);yield true;}
            case JUDGE->{result("Judge ran out of time.",now);yield true;}
            case RESULT->{nextRound(now,true);yield true;}
            default->false;
        };
    }
    List<Integer> hand(String id){Player p=players.get(id);return p==null?List.of():List.copyOf(p.hand);}
    List<Integer> choices(){return List.copyOf(options);}
    int score(String id){Player p=players.get(id);return p==null?0:p.score;}
    static String promptText(int id){return id>=0&&id<PROMPTS.size()?PROMPTS.get(id):"";}
    static String answerText(int id){return id>=0&&id<ANSWERS.size()?ANSWERS.get(id):"";}
}
