package uk.bendiebuildstudios.partygames;

import java.util.List;

/** One command reference for the chat walkthroughs and the paged developer screen. */
final class PartySetupGuides {
    private PartySetupGuides() {}
    static final List<String> AMONG_US = List.of(
        "Create /amap create <map> amongus, or reopen /amap edit <map>. Use a unique map name.",
        "Walk the closed floor perimeter using /amap boundary paint, or mark opposite corners with /amap boundary pos1 and /amap boundary pos2. Run /amap boundary fillinside.",
        "Look at each room entrance: /amap amongus setroom <map> <room>. Look at each task block: /amap amongus settask <map> <room>. Hold the custom model, or use an empty hand for a marker. Repeat for every task.",
        "Aim at the meeting button block: /amap amongus meeting <map>. Test that it opens the voting panel during a round.",
        "Aim at the lights repair panel: /amap amongus setlights <map>. Use /amongus testlights to preview the effect.",
        "For solo practice, aim at each bot's floor: /amap amongus setbot 1, then 2 and 3. Optional: /amap amongus placebot <1|2|3> during a test.",
        "Save /amap boundary done and /amap save. Use /amap preview <map> to check the layout. For edits, /amap amongus removetask <map> deletes the looked-at task; /amap amongus cleartasks <map> clears tasks.",
        "Save the server warp using /amap route warpmap <map> warp <warp-name>. At the destination, use /amap route waypoint and /amap route track to preview guidance.",
        "Run /amap use <map>, then /amap test <map> amongus. For party play use /amongus start. Try /amongus role crewmate or impostor and /amongus colour <colour>. Complete tasks, sabotage/repair lights and call a meeting to test vote, skip and ejection."
    );
    static final List<String> HIDE_SEEK = List.of(
        "Create /amap create <map> hidenseek, or reopen /amap edit <map>.",
        "Walk the closed floor perimeter with /amap boundary paint, or use /amap boundary pos1 and /amap boundary pos2. Finish with /amap boundary fillinside.",
        "Use /amap route warpmap <map> warp <warp-name>. Stand at the arena destination and run /amap route waypoint, then /amap route track to test the arrow.",
        "Optional solo bot positions: aim at a floor block and use /amap amongus setbot 1, 2 or 3 (the shared practice bot editor). No tasks or meeting button are needed.",
        "Finish with /amap boundary done and /amap save. Check /amap preview <map>, then /amap use <map>.",
        "Run /amap test <map> hidenseek. Use /hidenseek start for a party. Check boundary, seeker tagging and eliminated-player display."
    );
    static final List<String> HOT_POTATO = List.of(
        "Create /amap create <map> hotpotato, or reopen /amap edit <map>.",
        "Use /amap boundary paint to walk the outline or record /amap boundary pos1 and /amap boundary pos2. Run /amap boundary fillinside.",
        "Optional route: /amap route warpmap <map> warp <warp-name>, /amap route waypoint and /amap route track.",
        "Run /amap boundary done and /amap save; verify with /amap preview <map> and /amap use <map>.",
        "Run /amap test <map> hotpotato. Check potato transfer by punch, glow, countdown and explosion."
    );
    static final List<String> HUNGER_GAMES = List.of(
        "Create /amap create <map> hungergames (or br). Existing shared maps: /amap use <map>. Legacy HG-only arenas: /amap hungergames use <map>. HG and BR share one configuration.",
        "Stand on each player's starting pad: /amap hungergames spawn. Repeat for every player slot. Check that all pads glow and that leaving a pad resets the countdown.",
        "Hold the normal chest model: /amap hungergames chestitem. Place normal chests with /amap hungergames chest. Hold the rare model: /amap hungergames rarechestitem, then place with /amap hungergames rarechest.",
        "Stand at one arena corner: /amap hungergames pos1.",
        "Stand at the opposite arena corner: /amap hungergames pos2. For a shared map, also set /amap boundary pos1 and pos2 or paint its outline, then /amap boundary fillinside and /amap save.",
        "Stand at the winner display and run /amap hungergames podium. This is separate from each player's starting pad.",
        "Set the end-of-match warp: /amap hungergames warp warp <warp-name>. Stand where the warp lands: /amap hungergames warppoint. At the arena entrance: /amap hungergames startpoint. Run /amap hungergames track.",
        "Use /amap hungergames rarechance <0-100> to configure random rare loot. Inspect arena positions with /amap hungergames info.",
        "Hold your melee item: /amap hungergames arsenal createweapon <name>. Hold the gun model: /amap hungergames arsenal creategun <name>. Capture each different model separately.",
        "Hold a grenade: /amap hungergames arsenal creategrenade <name>. Hold a frisbee: /amap hungergames arsenal createfrisbee <name>. For a throwable shield: /amap hungergames arsenal createthrowableshield <name>.",
        "Hold food: /amap hungergames arsenal createfood <name>. Hold a shield or shield drink: /amap hungergames arsenal createshield <name> or createdrink <name>. Register every shield/health item you intend to use.",
        "Open /amap hungergames arsenal models. Configure rarities, damage, health or shield value, range, cooldown, knockback, consumption time and stack size as applicable. Check that your custom models preview correctly.",
        "Optional training: /amap hungergames mannequin to place a target. /amap hungergames mannequin equip <model> to test it; use mannequin vitals or targetvitals <health> <shield>, and mannequin remove to finish.",
        "Run /amap hungergames check to review setup. Use /hg, select the arena, add players with /hg add <player> if needed and stand on the pads. Test loot, shields, eliminations, winner podium and return warp. /hg end ends the match; /hg clear clears the selection."
    );
    static final List<String> BINGO = List.of(
        "Create /bmap create <hall> or use /bmap use <hall>. /bmap edit <hall> reopens a hall and /bmap list lists saved halls. Keep one hall per venue or preset.",
        "Stand where the server warp drops players and run /bmap warp <hall>. Walk to the Bingo arrival point and run /bmap waypoint <hall>.",
        "Return to the warp landing, then use /bmap track <hall>. Follow the glowing route and toggle it off with the same command. Check /bmap hall status <hall>.",
        "Stand where the caller should appear: /bmap npc setup <hall>. /bmap npc name <hall> <name> sets its name and /bmap npc skin <hall> <url> sets its skin.",
        "Run /bmap npc recordwalk <hall>, walk the path, then /bmap npc stopwalk <hall>. Use /bmap npc playwalk <hall> and /bmap npc preview <hall> to verify. /bmap npc remove <hall> <position|walk|skin|all> clears only that hall.",
        "Stand at the large number display position: /bmap hologram number <hall>. Stand at the latest-five display position: /bmap hologram history <hall>.",
        "Preview both displays with /bmap hologram preview <hall>, or preview one type with /bmap hologram preview <hall> <number|history> [sample]. Use /bmap hologram stop to stop the preview; /bmap hologram remove <hall> <number|history|all> and /bmap hologram status <hall> manage saved locations.",
        "For each card table, look at the chair top and run /bmap cardtable chair <hall> <seat>. Then face the same way as a seated player, look at the table top, and run /bmap cardtable set <hall> <seat>. Repeat for each chair, using distinct seat names. During Bingo the closest chair displays your live card; party members can see it while you remain there.",
        "Check the table with /bmap cardtable preview <hall> while looking at it. /bmap cardtable remove <hall> removes the looked-at table. Players right-click their own card cells to mark called numbers, or right-click the table side to hide it. Other players' cards are read-only. Missed calls glow yellow, and an equipped pet sits beside the card.",
        "For Disney only: look at each ingredient and run /bmap disney snowwoman <part> <hall> for wool1, wool2, stick1, stick2, carrot, button1 and button2.",
        "For Disney, stand at the assembly point facing the right direction: /bmap disney snowwoman set <hall>. Check /bmap disney snowwoman status <hall>.",
        "Open /bingo and run a practice round. Verify the caller, displays, animations and route. Switch to another hall via /bmap use <hall> to check its settings remain separate."
    );
    static final List<String> COSMETICS = List.of(
        "Hold your coin, villager reward and party microphone in turn. Run /bcosmetics setcoin, /bcosmetics setemerald and /bcosmetics setmic. For game icons use /amap seticon <game> or /bmap seticon <mode>.",
        "Hold the full item model for a hat: /bcosmetics createhat <name> shop <price>, or /bcosmetics createhat <name> battlepass <tier>. Use sethat or addhat as aliases.",
        "List with /bcosmetics hats. Adjust pet-specific fit with /bcosmetics hatfit <name> <pet> <height> <scale>. Preview the hat on a pet before offering it.",
        "Hold your crate model and run /bcosmetics setcrate <all|companion|rare|mythic>. /bcosmetics resetcrate restores defaults.",
        "Run /bcosmetics list or /bcosmetics edit <id>. Change price with /bcosmetics setcosmetics price <id> <amount>, tier with setcosmetics tier <id> <tier>, and crate with setcosmetics crate <id> <crate>.",
        "Use /bcosmetics createcosmetics hat or createcosmetics crate as grouped shortcuts. /bcosmetics removehat <name> removes a saved custom hat. Check Shop, Inventory and pet preview."
    );
    static final List<String> IMAGINE_FUN = List.of(
        "Collect the held items you want to use for the ImagineFun Image Bingo theme.",
        "Hold each item and run /amap if <name> | <subtitle>. It saves the full model in the next of 40 slots. Repeat until the theme is filled.",
        "To replace a specific item, hold the replacement and run /amap imaginefun <slot> <name> | <subtitle>.",
        "Open Image Bingo and test the ImagineFun theme. Verify the held models and subtitles match the names."
    );
    static final List<String> MEMORY_BUILDERS=List.of(
        "Create an empty named arena with /amap create <name> memorybuilders. Use /amap memorybuilders use <name> to reopen it.",
        "Stand at one corner of an 8×8 floor area. Run /amap memorybuilders pos1. Walk seven blocks diagonally along both X and Z to the opposite corner and run /amap memorybuilders pos2. The plot is eight blocks high.",
        "Repeat pos1 and pos2 for each player plot. Leave extra room between plots. You can have up to 16 player plots and one reference.",
        "To create the reference directly, use /amap memorybuilders pos2 ref instead of pos2. To pick an existing player plot instead, run /amap memorybuilders ref <plot number> or reference <plot number>.",
        "Use /amap memorybuilders list to see plot numbers and coordinates. /amap memorybuilders preview toggles virtual stone-slab borders. They are client-side; no real server blocks change.",
        "Move the whole selected arena: stand at the new reference corner and run /amap memorybuilders move. Adjust an existing player's corners with /amap memorybuilders plot <n> pos1 and plot <n> pos2.",
        "Adjust reference corners using /amap memorybuilders reference pos1 and reference pos2. Use /amap memorybuilders resetlayout only on an empty player layout to create four spaced plots. /amap memorybuilders delete <name> deletes that saved arena.",
        "Set the arena's server warp with /amap memorybuilders warp <warp-name>. Test travel with /amap memorybuilders travel before starting.",
        "Run /amap memorybuilders test for practice against imperfect NPC builders. For party play the host uses /amap memorybuilders start. Each player receives a plot; leaving after entering starts a 3-second return countdown.",
        "Memorise the named 3D reference model, then use the supplied virtual hotbar: right-click places, left-click breaks. Server-permitted flight remains available for this game. Lower accuracy loses; /amap memorybuilders end stops the game.",
        "For an NPC launcher, stand at the launch point and use /amap npc create <id> memorybuilders <map>. Set its name and skin with /amap npc name <id> <text> and /amap npc skin <id> <url>."
    );
    static final List<String> BUILD_GUESS=List.of(
        "Stand at the lower northwest corner of a clear plot. Run /amap create <name> buildguess to save one virtual 5x5x5 building plot.",
        "Use /amap buildguess use <name> to select it, or /amap buildguess corner to reposition. /amap buildguess preview toggles its outline.",
        "Save the arena destination with /amap buildguess warp <warp-name>. Use /amap buildguess travel to test the warp. Try /amap buildguess test for solo practice. Server-permitted flight is allowed while building; right-click place, left-click remove.",
        "The shared party host runs /amap buildguess start. A different builder receives a secret prompt each turn; others watch and submit /buildguess guess <word>.",
        "Correct guesses and successful builders earn points. Leave or end using /amap buildguess end; no actual server blocks or inventory are modified.");
    static final List<String> GAME_TABLES=List.of(
        "Choose a real table or flat block surface. Face the direction you want the board to face and look at its top.",
        "Use /amap gametable set <checkers|connectfour|memorymatch|tictactoe> <name>. Each named board is separate; no real Minecraft blocks change.",
        "Set an arrival destination with /amap gametable warp <game> <name> <warp-name>. Use /gametable goto <game> <name> to travel explicitly.",
        "Use /amap gametable preview <game> <name> to check the board position, or list to inspect saved tables. Remove an entry using /amap gametable remove <game> <name>.",
        "Start a solo match or invite a party member. Right-click the configured table to activate it, then right-click board cells to play. The full-screen and compact boards continue to share the same match.");
    static final List<String> HANGMAN_DISPLAY=List.of(
        "Look at the floor where the three-by-two slab platform should stand; face the intended direction.",
        "Use /amap hangmandisplay set <name>. Set a distinct name for every location.",
        "Use /amap hangmandisplay preview <name> 6 to inspect every piece, or preview stop to hide it. Set zero through six for the reveal stage.",
        "Configure its arrival destination with /amap hangmandisplay warp <name> <warp-name>. Use /amap hangmandisplay goto <name> to travel.",
        "Play with /hangman. The chosen virtual Steve display reveals one part per wrong guess; the usual GUI letter buttons are still available.");
    static final List<String> NIGHT_SHOW=List.of(
        "Create a named nighttime show with /amap show create <name>. Look at opposite corners of the target facade and set /amap show pos1 <name> and pos2 <name>.",
        "Use /amap show facing north|east|south|west <name> for its front direction. Move the outline with /amap show move forward|backward|left|right|up|down <blocks> <name> and resize with /amap show expand width|height|depth <blocks> <name>.",
        "Use /amap show preview <name> to check the hologram, /amap show center <name> to set the looked-at center, and /amap show viewer <name> while standing at the intended viewing location.",
        "Set the watch radius around your viewer marker with /amap show watchradius <blocks> <name> (default 32). During a synced show, each participating client sets personal night on entry and requests a reset on exit. A player can use /amap show autonight off to opt out.",
        "Load the chunks containing the facade and run /amap show scan <name>. Use /amap show export <name> to save its coordinates. No server blocks are changed.",
        "When the placement is ready, /amap show test <name> rehearses locally. /amap show start <name> begins a synchronized party performance. /amap show stop ends it. All visual effects are virtual."
    );
    static final List<String> PARADE=List.of(
        "Create a named parade with /amap parade create <name>. Use /amap parade use <name> to select it later.",
        "Stand at the beginning of your street. Use /amap parade record <name>, walk the whole route, then /amap parade stop to save the walk.",
        "For a straight street, use /amap parade pos1 <name> and pos2 <name>. Use add <name> to insert an ordered waypoint if needed.",
        "To record the offstage exit, use /amap parade exitrecord <name>, walk to the exit and stop. For a closed route, /amap parade loop <name> on; off disables looping.",
        "Preview the saved route with /amap parade preview <name>. Save the server arrival warp using /amap parade setwarp <name> <warp-name>. Use /amap parade warp <name> to travel.",
        "To mark the spectator boundary, /amap parade boundary record left <name> or right <name>, walk the edge, then /amap parade boundary stop. Preview with /amap parade boundary preview <name>; clear a side with boundary clear left, right or all. The warning is visual only; step back to dismiss it.",
        "At the castle warp arrival spot, face the clubhouse direction and use /parade clubhouse arrival. The centre is eight blocks ahead; /parade clubhouse distance <4-64> adjusts it. Set /parade clubhouse warp <name> (default castle). Toggle /parade clubhouse preview to check the marker. Legacy /amap parade clubhouse or clubhouse here still sets a direct centre without a finale warp.",
        "Only opted-in players see the shared event. Use /parade join to view and opt into the configured finale warp, or /parade leave to opt out. The host and solo test automatically opt in.",
        "Duration defaults to ten minutes. Use /amap parade duration <name> <minutes> (3–20) to change it. /amap parade test <name> rehearses locally, start <name> starts the synchronized party parade, and stop ends it.",
        "Use /amap parade audio <name> on or off. Original music is included; optional replacement audio you are permitted to use goes in the named OGG sound slots in the mod resources."
    );
    static List<String> forMode(String mode) {
        return switch (mode) {
            case "murdermystery" -> List.of("Create with /amap create <name> murdermystery.",
                "Paint walkable floor or mark /amap pos1 and /amap pos2 then /amap fillinside. Gold appears on clear tiles.",
                "Use /amap setwarp warp <destination>. Aim at the floor for /amap setbot 1, 2 and 3. Remove the nearest with /amap removebot murdermystery.",
                "Run /amap save and /murdermystery test <name>. Left click with the sword or collect ten gold and right click to fire.");
            case "memorybuilders" -> MEMORY_BUILDERS;
            case "buildguess" -> BUILD_GUESS;
            case "gametable" -> GAME_TABLES;
            case "hangmandisplay" -> HANGMAN_DISPLAY;
            case "parade" -> PARADE;
            case "show","nightshow" -> NIGHT_SHOW;
            case "amongus" -> AMONG_US;
            case "hidenseek" -> HIDE_SEEK;
            case "hotpotato" -> HOT_POTATO;
            case "hungergames","br" -> HUNGER_GAMES;
            default -> List.of("Choose a mode using /amap guide <amongus|hidenseek|hotpotato|hungergames|br>.");
        };
    }
}
