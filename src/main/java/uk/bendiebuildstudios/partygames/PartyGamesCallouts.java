package uk.bendiebuildstudios.partygames;

/** Captions matching the numbered voice recordings for Image Bingo. */
public final class PartyGamesCallouts {
    private static final String[] DISNEY = {
        "To infinity... and somewhere else! — Space Ranger / Buzz Lightyear",
        "Run like the wind! — Race Horse / Bullseye",
        "Adventure is out there! — Balloon Grandpa / Carl Fredricksen",
        "He's stronger than Superman! — Mr. Incredibull / Mr. Incredible",
        "Tiny body. Massive powers. — Super Baby / Jack-Jack",
        "Blink and you'll miss him! — Speed Kid / Dash",
        "I forget... what was I saying? — Forgetful Fish / Dory",
        "Just keep swimming! — Clownfish / Nemo",
        "Ka-CHOW! — Race Car / Lightning McQueen",
        "Need a hug? — Marshmallow Bot / Baymax",
        "Ooooooh! — Little Green Alien / Toy Story Alien",
        "Remember me... — Guitar Kid / Miguel",
        "Bolt from the blue! — Super Pup / Bolt",
        "Anyone smell cheese? — Chef Rat / Remy",
        "Hakuna Matata! — Lion Cub / Simba",
        "Bare necessities! — Jungle Bear / Baloo",
        "Oh bother... — Honey Bear / Winnie the Pooh",
        "Bouncing is what I do! — Bouncy Tiger / Tigger",
        "Ohana means family! — Island Girl / Lilo",
        "Experiment complete! — Blue Space Puppy / Stitch",
        "Sprinkle a little pixie dust! — Forest Fairy / Tinker Bell",
        "Reach for the sky! — Sheriff / Sheriff Woody",
        "Mirror, mirror... — Magic Queen / The Evil Queen",
        "Be our guest! — Gentle Beast / The Beast",
        "Never had a friend like me! — Blue Wish Genie / Genie",
        "A tale as old as time! — Rose Princess / Belle",
        "A whole new world! — Desert Adventurer / Aladdin",
        "The cold never bothered her anyway! — Snow Queen / Elsa",
        "Never grow up! — Flying Adventurer / Peter Pan",
        "Tick-tock! — Fish Hook Captain / Captain Hook",
        "Can you feel the love tonight? — Warthog / Pumbaa",
        "Sssslithering into bingo! — Jungle Snake / Kaa",
        "Duuuude! — Surf Turtle / Crush",
        "The ocean is calling! — Island Voyager / Moana",
        "You're welcome! — Island Demigod / Maui",
        "Princess with 7 Mini Men! — Snow Woman / Snow White",
        "Thumps their foot a lot! — Foot Tapping Rabbit / Thumper",
        "Once upon a dream... — Sleeping Princess / Aurora",
        "Down the rabbit hole... in time for tea! — White Rabbit Chaser / Alice",
        "Every bunny stay calm! — Police Bunny / Judy Hopps"
    };
    private static final String[] FOOD = {
        "MAMA MIA! Pizza Party! — The Pizza","Taco 'bout delicious! — The Taco",
        "Slurp it up before it slurps you! — The Ramen","Holy guacamole! — The Avocado",
        "Lettuce celebrate! — The Burger","That's one spicy meatball! — The Meatballs",
        "Donut worry, be happy! — The Donut","You're bacon me hungry! — The Bacon",
        "Fries before guys! — The French Fries","Rice to meet ya! — The Sushi",
        "Life's batter with pancakes! — The Pancakes","Peel the excitement! — The Banana",
        "Orange you glad it's this one? — The Orange","Sweet dreams are made of cheese! — The Cheese",
        "Nacho average snack! — The Nachos","Shell we eat? — The Pasta","A-maize-ing! — The Corn",
        "That's how the cookie crumbles! — The Cookie","Pop goes the movie night! — The Popcorn",
        "You butter believe it! — The Toast","There's a snake in my boot! — The Hot Dog",
        "Newwwwyorkk — The BIG OL Apple","The Ice Cream","The Cupcake","The Watermelon",
        "The Strawberry","The Grapes","The Carrot","The Broccoli","The Egg","The Fried Chicken",
        "The Burrito","The Dumplings","The Pretzel","The Croissant","The Muffin","The Chocolate Bar",
        "The Sandwich","The Waffle","The Cake"
    };
    private PartyGamesCallouts() {}
    public static String imageNumber(PartyGamesImageTheme.Theme theme,int number){
        if (theme == null || number < 1 || number > theme.imageCount()) return "Unknown picture";
        if (theme == PartyGamesImageTheme.Theme.DISNEY) {
            int track = switch (theme.imageId(number)) {
                case "space" -> 1;
                case "racehorse" -> 2;
                case "balloongrandpa" -> 3;
                case "strongman" -> 4;
                case "jackjack" -> 5;
                case "runningboi" -> 6;
                case "dory" -> 7;
                case "clownfish" -> 8;
                case "racecar" -> 9;
                case "baymax" -> 10;
                case "alien" -> 11;
                case "migueel" -> 12;
                case "chefrat" -> 14;
                case "simba" -> 15;
                case "baloo" -> 16;
                case "winnie" -> 17;
                case "tigger", "longhair_princess" -> 18;
                case "lilo" -> 19;
                case "stitch", "slinky" -> 20;
                case "tinkerbelle" -> 21;
                case "woody" -> 22;
                case "male" -> 23;
                case "beast" -> 24;
                case "genie", "wishmaster" -> 25;
                case "beauty" -> 26;
                case "snowqueen" -> 28;
                case "peter_pan" -> 29;
                case "hook" -> 30;
                case "pumba" -> 31;
                case "moana" -> 34;
                case "demigod" -> 35;
                case "snow_white" -> 36;
                case "tapdancingrabbit" -> 37;
                case "aurora" -> 38;
                case "storybook_girl" -> 39;
                case "judy" -> 40;
                default -> -1;
            };
            if (track > 0 && track <= DISNEY.length) return DISNEY[track - 1];
            return theme.imageName(number);
        }
        if (theme == PartyGamesImageTheme.Theme.FOOD && number <= FOOD.length) return FOOD[number - 1];
        return theme.imageName(number);
    }
    public static String announcement(PartyGamesImageTheme.Theme theme,String clip){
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