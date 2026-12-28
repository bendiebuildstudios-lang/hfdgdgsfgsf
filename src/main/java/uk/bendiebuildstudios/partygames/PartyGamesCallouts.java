package uk.bendiebuildstudios.partygames;

/** Captions matching the numbered voice recordings for Image Bingo. */
public final class PartyGamesCallouts {
    private static final String[] DISNEY = {
        "To infinity... and somewhere else! — Space Ranger / Buzz Lightyear",
        "Run like the wind! — Race Horse / Bullseye",
        "Bananas are cheese! — Jungle Bear / Baloo",
        "He's stronger than Superman! — Mr. Incredibull / Mr. Incredible",
        "Tiny body. Massive powers. — Super Baby / Jack-Jack",
        "Blink and you'll miss him! — Speed Kid / Dash",
        "I forgot... what was I saying? — Forgetful Fish / Dory",
        "Just keep swimming! — Clownfish / Nemo",
        "Ka-CHOW! — Race Car / Lightning McQueen",
        "Have a lollipop! — Marshmallow Bot / Baymax",
        "Ooooooh! — Little Green Alien / Toy Story Alien",
        "Remember me... — Guitar Kid / Miguel",
        "Bolt from the blue! — Super Pup / Bolt",
        "Anyone smell cheese? — Chef Rat / Remy",
        "Hakuna Matata! — Lion Cub / Simba",
        "Bare necessities! — Jungle Bear / Baloo",
        "Oh brother, honey bear! — Winnie the Pooh",
        "Bouncing is what I do! — Bouncy Tiger / Tigger",
        "Ohana means family! — Island Girl / Lilo",
        "Experiment 626! — Blue Space Puppy / Stitch",
        "Sprinkle a little pixie dust! — Forest Fairy / Tinker Bell",
        "I found your hat, Woody! — Slinky",
        "Mirror, mirror, magic queen! — Maleficent",
        "Be our guest! — Gentle Beast / The Beast",
        "Never had a friend like me! — Blue Wish Genie / Genie",
        "A tale as old as time! — Rose Princess / Snow White",
        "A whole new world! — Desert Adventurer / Aladdin",
        "The code never bothered me anyway! — Snow Queen / Elsa",
        "Never grow up! — Flying Adventurer / Peter Pan",
        "Tick-tock! — Fish Hook Captain / Captain Hook",
        "Can you feel the love tonight? — Warthog / Pumbaa",
        "Sssslithering into bingo! — Jungle Snake / Kaa",
        "Duuuude! — Surf Turtle / Crush",
        "The ocean is calling! — Island Voyager / Moana",
        "You're welcome! — Island Demigod / Maui",
        "Princess with seven mini men! — Snow Woman / Snow White",
        "Reach for the sky, Sheriff! — Sheriff Woody",
        "Once upon a dream... — Sleeping Princess / Aurora",
        "Down the rabbit hole... in time for tea! — White Rabbit Chaser / Alice",
        "Every bunny stay calm! — Police Bunny / Judy Hopps"
    };
    private static final String[] FOOD = {
        "Mamma Mia, Pizza Party! — The Pizza","Taco 'bout delicious! — The Taco",
        "Swipe it up before it slips you! — The Ramen","Holy guacamole! — The Avocado",
        "Lettuce celebrate! — The Burger","Spicy Meatball! — The Meatball",
        "Donut! — The Donut","You're baking bacon me hungry! — The Bacon",
        "Fries before guys! — The French Fries","Rice to meet you! — The Sushi",
        "Life's batter with pancakes! — The Pancakes","Peel the excitement! — The Banana",
        "Orange you glad it's this one? — The Orange","Sweet Dreams Are Made of Cheese! — The Cheese",
        "Nacho Average Snack! — The Nachos","Shall We Eat? — The Pasta","A-Maze-ing! — The Corn",
        "That's how the cookie crumbles! — The Cookie","Pop goes the movie night! — The Popcorn",
        "You butter believe it! — The Toast","There's a snake in my boot! — The Hot Dog",
        "New York, the Big Apple! — The Apple","Ice Cream!","Cupcake!","Watermelon!",
        "Strawberry!","Grape!","Carrot!","Broccoli!","Egg!","Fried Chicken!",
        "Don't worry, be happy! — The Burrito","Dumplings!","Pretzel!","Croissant!","Muffin!","Chocolate Bar!",
        "Sandwich!","Waffle!","Cake!"
    };
    private PartyGamesCallouts() {}
    public static String imageNumber(PartyGamesImageTheme.Theme theme,int number){
        if (theme == null || number < 1 || number > theme.imageCount()) return "Unknown picture";
        if (theme == PartyGamesImageTheme.Theme.DISNEY) {
            String id = theme.imageId(number);
            int track = switch (id) {
                case "space", "longhair_princess" -> 1; case "racehorse" -> 2; case "baloo" -> 3;
                case "strongman" -> 4; case "jackjack" -> 5; case "runningboi" -> 6; case "dory" -> 7;
                case "clownfish" -> 8; case "racecar" -> 9; case "baymax" -> 10; case "alien" -> 11;
                case "migueel" -> 12; case "chefrat" -> 14; case "simba" -> 15; case "winnie" -> 17;
                case "tigger" -> 18; case "lilo" -> 19; case "stitch" -> 20; case "tinkerbelle" -> 21;
                case "slinky" -> 22; case "male" -> 23; case "beast" -> 24; case "genie", "wishmaster" -> 25;
                case "beauty" -> -1; case "snowqueen" -> 28; case "peter_pan" -> 29; case "hook" -> 30;
                case "pumba" -> 31; case "moana" -> 34; case "demigod" -> 35; case "snow_white" -> 36;
                case "woody" -> 37; case "aurora" -> 38; case "storybook_girl" -> 39; case "judy" -> 40;
                default -> -1;
            };
            if (track > 0 && track <= DISNEY.length) return DISNEY[track - 1];
            return theme.imageName(number);
        }
        if (theme == PartyGamesImageTheme.Theme.FOOD) {
            int track = switch (theme.imageId(number)) {
                case "pizzaa" -> 1; case "taco" -> 2; case "ramen" -> 3; case "avocado" -> 4;
                case "burger" -> 5; case "meatball" -> 6; case "donut" -> 7; case "bacon" -> 8;
                case "fries" -> 9; case "sushi" -> 10; case "pancakes" -> 11; case "banana" -> 12;
                case "oramge" -> 13; case "cheese" -> 14; case "nacho" -> 15; case "pasta" -> 16;
                case "corn" -> 17; case "cookie" -> 18; case "popcorn" -> 19; case "toast" -> 20;
                case "hotdog" -> 21; case "apple" -> 22; case "icecream" -> 23; case "cupcake" -> 24;
                case "melon" -> 25; case "strawberry" -> 26; case "grape" -> 27; case "carrot" -> 28;
                case "broccoli" -> 29; case "egg" -> 30; case "fried_chicken" -> 31; case "burrito" -> 32;
                case "dumpling" -> 33; case "pretzel" -> 34; case "crossiant" -> 35; case "muffin" -> 36;
                case "chocolate" -> 37; case "sandwich" -> 38; case "waffle" -> 39; case "cake" -> 40;
                default -> -1;
            };
            if (track > 0 && track <= FOOD.length) return FOOD[track - 1];
        }
        if (theme == PartyGamesImageTheme.Theme.MARVEL) {
            return switch (theme.imageId(number)) {
                case "am" -> "Tiny suit, giant Antics!";
                case "bp" -> "The Pink Panther in black and white.";
                case "ca" -> "America's favourite frisbee-throwing enthusiast.";
                case "cm" -> "Captain Almost. Ooh, that gave me a rush!";
                case "dd" -> "The man without fear and apparently without eyesight too.";
                case "do" -> "Mechanical tentacles, back problems guaranteed.";
                case "dp" -> "Deadpool!";
                case "dpg" -> "Green Deadpool!";
                case "ds" -> "The wizard with more hand gestures than a traffic cop.";
                case "e" -> "Electricity bill infinite.";
                case "gal" -> "My second favourite Fortnite season's big bad. There, I said it.";
                case "gam" -> "Ooh, I'm gonna make a name for myself. Clearly failed if you don't know who I'm referring to.";
                case "gamo" -> "Galaxy's deadliest green assassin, unless you include the Incredible — HULK!";
                case "gg" -> "Green suit, goblin laugh, terrible landlord.";
                case "gr" -> "Fire skull on a chain. Not exactly subtle.";
                case "gro" -> "The walking tree who only says his name as if he were a Pokémon Pocket Monster.";
                case "haw" -> "The world's angriest archer.";
                case "joh" -> "Johnny Storm!";
                case "lok" -> "Mischief level: brother problems.";
                case "mag" -> "Helmet check, daddy issues, double check.";
                case "moo" -> "Moon powers, personality not included.";
                case "mr" -> "Mr Fantastic!";
                case "qui" -> "Fastest man alive. Oh wait, wrong universe. The silver-haired speedster.";
                case "red" -> "Blue face, red skull, bad skincare routine.";
                case "roc" -> "Tiny raccoon, huge attitude.";
                case "san" -> "This fellow will fill you up while you sleep. What do they call him? Sandman?";
                case "she" -> "Everybody's favourite green lawyer who looks so good in the sky.";
                case "sil" -> "Looks like this guy walked straight out of Fortnite Chrome season.";
                case "sm" -> "Spider-Man!";
                case "sta" -> "Plumber Mario's voice donor, Chris Pratt, ladies and gentlemen.";
                case "tha" -> "The big purple grape collecting shiny rocks.";
                case "tho" -> "God of Thunder and fabulous hair.";
                case "vis" -> "The shiny robot with a built-in count-laser pointer on his forehead.";
                case "wand" -> "Chaos magic. Oh, that sounds healthy.";
                case "wolv" -> "Claws sharper than my sense of humour, but he's still my bestie. Ψ";
                case "x" -> "Weapon X!";
                case "to" -> "Tony Stark / Iron Man";
                default -> theme.imageName(number);
            };
        }
        return theme.imageName(number);
    }

    public static String announcement(PartyGamesImageTheme.Theme theme,String clip){
        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) return switch(clip) {
            case "eyes-down" -> "Eyes Down, focus up, red.";
            case "red-school" -> "Red School";
            case "first-a-line" -> "First a line";
            case "two-lines" -> "Two lines";
            case "full-house" -> "Full house";
            case "we-have-a-bingo" -> "You have a Bingo! What are you waiting for?";
            default -> "";
        };
        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.AMERICAN_75) return switch(clip) {
            case "good-luck" -> "Welcome to American Bingo!";
            case "eyes-down" -> "Eyes Down";
            case "first-a-line" -> "First a line";
            case "then-a-pattern" -> "Then a pattern";
            case "full-house" -> "Full house";
            case "we-have-a-bingo" -> "You have a Bingo! What are you waiting for?";
            default -> "";
        };
        if (PartyGamesGameState.mode == PartyGamesGameState.Mode.ARCADE_4X4) return switch(clip) {
            case "good-luck", "eyes-down" -> "Heads Down, Thumbs Up";
            case "first-a-line" -> "First a line";
            case "then-a-pattern" -> "Then a pattern";
            case "full-house" -> "Full house";
            case "we-have-a-bingo" -> "You have a Bingo! What are you waiting for?";
            default -> "";
        };
        if(theme==PartyGamesImageTheme.Theme.MARVEL)return switch(clip){
            case "good-luck" -> "Welcome to Image Bingo! Today's theme is MARVEL. Heroes, villains and legends — eyes down and match the pictures!";
            case "next-game-soon" -> "Another Marvel challenge is coming soon!";
            case "first-a-line" -> "First a line! Assemble your winning row!";
            case "then-a-pattern" -> "Then a pattern! Follow the shape, heroes!";
            case "full-house" -> "Full House! Every hero has found their place!";
            case "we-have-a-bingo" -> "We have a Bingo! A true superhero moment!";
            case "bingo-called" -> "Bingo called! Assemble!";
            case "eyes-down" -> "Eyes down, heroes! The Marvel game is starting!";
            case "here-we-go" -> "Here we go! Avengers assemble!";
            case "anyone-else-have-a-bingo" -> "Any other heroes got a Bingo?";
            case "what-are-you-waiting-for" -> "What are you waiting for? Claim your Bingo!";
            default -> "";
        };
        if(theme==PartyGamesImageTheme.Theme.FORTNITE)return switch(clip){
            case "good-luck" -> "Welcome to Image Bingo! Today's theme is FORTNITE. Drop in, spot the pictures and get ready to win!";
            case "next-game-soon" -> "The next drop is coming soon!";
            case "first-a-line" -> "First a line! Lock in that row!";
            case "then-a-pattern" -> "Then a pattern! Follow the storm!";
            case "full-house" -> "Full House! Victory Royale!";
            case "we-have-a-bingo" -> "We have a Bingo! Victory Royale!";
            case "bingo-called" -> "Bingo called! GG!";
            case "eyes-down" -> "Eyes down! The Fortnite game is starting!";
            case "here-we-go" -> "Here we go! Drop in!";
            case "anyone-else-have-a-bingo" -> "Anyone else got a Bingo?";
            case "what-are-you-waiting-for" -> "What are you waiting for? Claim it!";
            default -> "";
        };
        if(theme==PartyGamesImageTheme.Theme.DISNEY)return switch(clip){
            case "good-luck" -> "Time for Image Bingo! Theme: Magic, adventure, talking animals, a magical lamp and a bouncing ball. Everything you see today is totally original. Any resemblance to magical kingdoms, animated toys, or singing princesses is purely... enchanted coincidence. Now then... I can't say anybody's actual names, so I'll describe them instead. Match the pictures. If you know, you know.";
            case "next-game-soon" -> "Our next magical adventure will begin shortly. Hold onto your fairy dust!";
            case "first-a-line" -> "First line! Every great story has to start somewhere.";
            case "then-a-pattern" -> "Pattern time! It's like finding the hidden Mickey...";
            case "full-house" -> "Full House! That's every square. A happily ever after!";
            case "we-have-a-bingo" -> "Bingo! Someone just earned their happily ever after!";
            case "bingo-called" -> "A magical Bingo has been called!";
            case "eyes-down" -> "Eyes down! Keep your eyes on the enchanted cards.";
            case "here-we-go" -> "Here we go! Let the magic begin!";
            case "anyone-else-have-a-bingo" -> "Any other heroes, princesses, or talking animals with a Bingo?";
            case "what-are-you-waiting-for" -> "What are you waiting for? Your fairy godmother isn't going to press the button for you!";
            default -> "";
        };
        if(theme==PartyGamesImageTheme.Theme.FOOD)return switch(clip){
            case "good-luck" -> "Time for Image Bingo YEEHAW. Theme: FOOD. WELCOME TO MY BBQ NIGHT, IM COWBOY BARRY AND ITS TIME FOR B-I-N-G-O AND BINGO WAS HIS NAME-O";
            case "next-game-soon" -> "Our next game will start soon, hang tight partner.";
            case "first-a-line" -> "First a line!";
            case "then-a-pattern" -> "Then a pattern!";
            case "full-house" -> "Then a full house!";
            case "we-have-a-bingo" -> "We have a Bingo folks!";
            case "bingo-called" -> "YEEEHAWW Bingo called!";
            case "eyes-down" -> "Eyes down, FORKS UP!";
            case "here-we-go" -> "Here we go!";
            case "anyone-else-have-a-bingo" -> "Anyone else have a bingo?";
            case "what-are-you-waiting-for" -> "What are you waiting for? You have a bingo!";
            default -> "";
        };
        return "";
    }
}