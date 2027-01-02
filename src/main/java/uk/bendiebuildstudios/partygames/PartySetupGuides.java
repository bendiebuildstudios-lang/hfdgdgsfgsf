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
        "For solo practice, aim at the floor and run /amongus addbot [name]. Repeat for more bots. /amongus bots lists them; /amongus bots off/on [name] toggles them without deleting.",
        "Save /amap boundary done and /amap save. Use /amap preview <map> to check the layout. For edits, /amap amongus removetask <map> deletes the looked-at task; /amap amongus cleartasks <map> clears tasks.",
        "Save the server warp using /amap route warpmap <map> warp <warp-name>. At the destination, use /amap route waypoint and /amap route track to preview guidance.",
        "Run /amap use <map>, then /amap test <map> amongus. For party play use /amongus start. Try /amongus role crewmate or impostor and /amongus colour <colour>. Complete tasks, sabotage/repair lights and call a meeting to test vote, skip and ejection."
    );
    static final List<String> HIDE_SEEK = List.of(
        "Create /amap create <map> hidenseek, or reopen /amap edit <map>.",
        "Walk the closed floor perimeter with /amap boundary paint, or use /amap boundary pos1 and /amap boundary pos2. Finish with /amap boundary fillinside.",
        "Use /amap route warpmap <map> warp <warp-name>. Stand at the arena destination and run /amap route waypoint, then /amap route track to test the arrow.",
        "Aim at the floor and use /hidenseek addbot [name]. /hidenseek bots lists them; /hidenseek bots off/on [name] toggles them.",
        "Finish with /amap boundary done and /amap save. Check /amap preview <map>, then /amap use <map>.",
        "Run /hidenseek test <map> for solo practice. Use /hidenseek start for a party. Check boundary, seeker tagging and eliminated-player display."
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
        "Hold your melee item: /amap hungergames arsenal createweapon <name>. Hold the gun model: /amap hungergames arsenal creategun <name>. Capture each different model separately. Hold the bullet cosmetic and run /hgmap createbullet for the default, or /hgmap createbullet <gun name> for one gun. /hgmap resetbullet <gun name> removes that override.",
        "Hold a grenade: /amap hungergames arsenal creategrenade <name>. Hold a frisbee: /amap hungergames arsenal createfrisbee <name>. For a throwable shield: /amap hungergames arsenal createthrowableshield <name>. /hg createthrowable <name> registers one-way items; only frisbees return.",
        "Hold food: /amap hungergames arsenal createfood <name>. Hold a shield or shield drink: /amap hungergames arsenal createshield <name> or createdrink <name>. Register every shield/health item you intend to use.",
        "Open /amap hungergames arsenal models. Configure rarities, damage, health or shield value, range, cooldown, knockback, consumption time and stack size as applicable. Check that your custom models preview correctly. Hold custom items and use /hg createmushroom, /hg createminimushroom or /hg createjetpack to register powerups. Big mushroom and jetpack durations are editable in Rules; mini lasts 20 seconds. Select a model and press GRANT, or use /hg grant <model name>, during training or a developer-hosted match.",
        "Aim at the floor and use /hg addbot [name]. /hg bots lists them; /hg bots off/on [name] toggles them. Optional training: /amap hungergames mannequin to place a target. /amap hungergames mannequin equip <model> to test it; use mannequin vitals or targetvitals <health> <shield>, and mannequin remove to finish. Use /hg forcestart in a developer-hosted lobby to bypass the podium check for testing. Open chat to drag virtual hotbar items, Q drops one, /hg clearinventory clears virtual items.",
        "Run /amap hungergames check to review setup. Use /hg, select the arena, add players with /hg add <player> if needed and stand on the pads. Test loot, shields, eliminations, winner podium and return warp. /hg end ends the match; /hg clear clears the selection."
    );
    static final List<String> BINGO = List.of(
        "Create /bmap hall create <hall> <theme>. /bmap hall themes lists background templates; /bmap hall list shows actual saved halls. Use /bmap hall use <hall> to play any theme there. /bmap hall convert <hall> <theme> changes its link without deleting the setup.",
        "Stand where the server warp drops players and run /bmap warp <hall>. Walk to the Bingo arrival point and run /bmap waypoint <hall>. Set the announced travel command with /bmap warpcommand <hall|all> /visit YourName.",
        "Return to the warp landing, then use /bmap track <hall>. Follow the glowing route and toggle it off with the same command. Check /bmap hall status <hall>.",
        "Stand where the caller should appear: /bmap npc setup <hall>. /bmap npc name <hall> <name> sets its name and /bmap npc skin <hall> <url> sets its skin.",
        "Run /bmap npc recordwalk <hall>, walk the path, then /bmap npc stopwalk <hall>. Use /bmap npc playwalk <hall> and /bmap npc preview <hall> to verify. /bmap npc remove <hall> <position|walk|skin|all> clears only that hall.",
        "Stand at the large number display position: /bmap hologram number <hall>. Stand at the latest-five display position: /bmap hologram history <hall>.",
        "Preview both displays with /bmap hologram preview <hall>, or preview one type with /bmap hologram preview <hall> <number|history> [sample]. Use /bmap hologram stop to stop the preview; /bmap hologram remove <hall> <number|history|all> and /bmap hologram status <hall> manage saved locations.",
        "For each card table, look at the chair top and run /bmap cardtable chair <hall> <seat>. Then face the same way as a seated player, look at the table top, and run /bmap cardtable set <hall> <seat>. Repeat for each chair, using distinct seat names. During Bingo the closest chair displays your live card; party members can see it while you remain there.",
        "Check the table with /bmap cardtable preview <hall> while looking at it. /bmap cardtable remove <hall> removes the looked-at table. Players right-click their own card cells to mark called numbers, or right-click the table side to hide it. Other players' cards are read-only. Missed calls glow yellow, and an equipped pet sits beside the card.",
        "For Disney in any hall, the seven snowman pieces spawn and fly together automatically around the saved caller anchor. No separate piece setup is needed.",
        "For Disney, rehearse with /bmap disney snowwoman preview <hall>; stop hides the preview. Optionally override the assembly point with /bmap disney snowwoman set <hall>. Check /bmap disney snowwoman status <hall>.",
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
        "Stand on the centre floor cell and use /amap memorybuilders addplot for a 9×9×9 plot. Use addplot ref for the reference; addplot corner uses the old north-west corner. Remove one plot with removeplot <number> or removeplot ref. Optional pos1 and pos2 corners are 8 blocks apart; the cyan outline adds a two-block flight margin.",
        "Repeat pos1 and pos2 for each player plot. Leave extra room between plots. You can have up to 16 player plots and one reference.",
        "To create the reference directly, use /amap memorybuilders pos2 ref instead of pos2. To pick an existing player plot instead, run /amap memorybuilders ref <plot number> or reference <plot number>.",
        "Use /amap memorybuilders list to see plot numbers, corners and centres. /amap memorybuilders preview toggles virtual stone-slab borders. Your own plot has a cyan border and YOUR PLOT label during a game. Old saved anchors stay put; repair any 9-block overlaps before starting.",
        "Move the whole selected arena: stand at the new reference corner and run /amap memorybuilders move. Adjust an existing player's corners with /amap memorybuilders plot <n> pos1 and plot <n> pos2.",
        "Adjust reference corners using /amap memorybuilders reference pos1 and reference pos2. Use /amap memorybuilders autolayout or resetlayout only on an empty player layout to create four spaced plots. /amap memorybuilders delete <name> deletes that saved arena.",
        "Set the arena's server warp with /amap memorybuilders warp <warp-name>. Test travel with /amap memorybuilders travel before starting.",
        "Run /amap memorybuilders test for practice against imperfect NPC builders. For party play the host uses /amap memorybuilders start. Each player receives a plot; leaving after entering starts a 3-second return countdown.",
        "Memorise the named 3D reference model, then use the supplied virtual hotbar: right-click places, left-click breaks. Server-permitted flight remains available for this game. Lower accuracy loses; /amap memorybuilders end stops the game.",
        "For an NPC launcher, stand at the launch point and use /amap npc create <id> memorybuilders <map>. Set its name and skin with /amap npc name <id> <text> and /amap npc skin <id> <url>."
    );
    static final List<String> BUILD_GUESS=List.of(
        "Stand at the lower northwest corner of a clear plot. Run /amap buildguess plot to create a named 15x15x15 plot automatically (or plot <name> to choose the name).",
        "Run /amap buildguess test for solo practice, or have the shared party host run /amap buildguess start. If everyone is already there, no warp setup is required.",
        "Optional: use <name> selects the arena, corner repositions it, preview toggles the outline, warp <warp-name> sets an optional return warp, and travel visits it (all under /amap buildguess).",
        "Each builder receives a secret prompt; others watch and submit /buildguess guess <word>. Server-permitted flight is allowed while building; right-click place, left-click remove.",
        "Correct guesses and successful builders earn points. Leave or end using /amap buildguess end; no actual server blocks or inventory are modified.");
    static final List<String> GAME_TABLES=List.of(
        "Choose a real table or flat block surface. Face the direction you want the board to face and look at its top.",
        "Use /amap gametable set all <name> on a tabletop. Existing named tables automatically support Connect Four, Checkers, Memory Match and Tic-Tac-Toe; no server blocks change.",
        "Set an arrival destination with /amap gametable warp <game> <name> <warp-name>. Use /gametable goto <game> <name> to travel explicitly.",
        "Use /amap gametable preview <game> <name> to check the board position, or list to inspect saved tables. Remove an entry using /amap gametable remove <game> <name>.",
        "Open /tabletop or the TABLETOP GAMES category in /minigames. One active tabletop per player, but you can play alongside Bingo or a world minigame. Start a solo match or invite a party member. Right-click the table to activate it. One active party match occupies each table; use another when busy. Connect Four stands upright: right-click any column; other boards stay flat. The compact and full-screen views stay synchronized.");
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
        "Optional: mark the obstructing cuboid with /amap show hidearea pos1 <name> and pos2 <name>; preview toggles the visual mask, clear removes it. Vanilla rendering only; Sodium disables it. Collision remains unchanged. Use /amap show done or finish to hide the setup guides.",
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
    static final List<String> MURDER_MYSTERY=List.of(
        "Create /amap create <name> murdermystery. Paint the floor or mark /amap boundary pos1 and pos2, then /amap boundary fillinside.",
        "Set the map warp with /amap route warpmap <map> warp <warp-name>. Use /amap route waypoint at the arrival location.",
        "Aim at the floor and use /murdermystery addbot [name]. /murdermystery bots lists them; /murdermystery bots off/on [name] toggles them.",
        "Save /amap boundary done and /amap save. Use /amap preview <map> and /murdermystery test <name>.",
        "For party play use /murdermystery start. In a round, use the virtual sword or collect ten gold for a bow. End with /murdermystery end."
    );
    static final List<String> CHECKERS=List.of(
        "No map is required. Use /checkers solo for a bot, or choose Checkers in the Minigames menu.",
        "For multiplayer, create a shared party and use /checkers start. Move your pieces diagonally; jump over opponent pieces to capture. Reach the far end to king a piece.",
        "Use the compact board for play while moving, or return to the full-screen board. If you want a physical table, use the Board Tables tutorial.",
        "Play until one side cannot move. Use the match's restart/end controls before starting another game."
    );
    static final List<String> CONNECT_FOUR=List.of(
        "Open /connectfour or /connect4. No arena is required for standard Connect Four.",
        "Choose a solo bot or invite a shared-party player. Click a column to drop a piece. Connect four horizontally, vertically or diagonally to win.",
        "Use its compact board or set a physical table with /amap gametable set connectfour <name>. See Board Tables for setup.",
        "For the giant, color-changing virtual memory-orb version, see the separate Memory Four guide. Standard Connect Four remains unchanged."
    );
    static final List<String> TIC_TAC_TOE=List.of(
        "Open /tictactoe or /ttt. Choose a solo bot or invite a shared-party player.",
        "Click a free square on your turn. Get three in a row before the opponent does.",
        "You can use the compact board or set a physical table with /amap gametable set tictactoe <name>. No arena is required for GUI play."
    );
    static final List<String> ROCK_PAPER_SCISSORS=List.of(
        "Open /rockpaperscissors or /rps. No arena is needed.",
        "Choose solo practice or invite a shared-party player. Select rock, paper or scissors before the timer ends; the round reveals both choices together.",
        "Rock beats scissors, scissors beats paper and paper beats rock. Use the compact mode if you want to move while playing."
    );
    static final List<String> MEMORY_MATCH=List.of(
        "Open /memorymatch. Choose solo practice or invite a shared-party player. No arena is required.",
        "Turn over two cards on your turn. Remember the pictures and find matching pairs.",
        "Play on the compact board or create a physical table with /amap gametable set memorymatch <name>."
    );
    static final List<String> DRAW_GUESS=List.of(
        "Open /drawguess (also /skribbl or /skribblio). No saved arena is required.",
        "Use the shared party for multiplayer: the current drawer receives a secret word and draws it in the on-screen canvas.",
        "Other players guess using the game's input field. Score points for successful guesses and drawings; take turns until the game ends."
    );
    static final List<String> GARTIC_PHONE=List.of(
        "Open /garticphone. Start with members of a shared party; no arena is needed.",
        "Write a prompt, then draw the prompt you receive. Write a description of another player's picture in the next round.",
        "When the chain is complete, reveal the results in order. Follow the on-screen round controls."
    );
    static final List<String> HANGMAN=List.of(
        "Open /hangman. Select a solo game or play with your shared party; no map is required.",
        "Choose letters on the on-screen keyboard. Wrong guesses reveal the figure one part at a time; finish the word before all six wrong guesses.",
        "For the physical room display, use the separate Hangman Display guide to place the virtual slab-and-fence stand."
    );
    static final List<String> PARTY_CARDS=List.of(
        "Open /partycards or /familycards. Use the shared party and select a game. No saved arena is required.",
        "Choose an answer card to match the current question. Follow the on-screen judge and voting instructions.",
        "Use the compact display to keep moving in the world; open chat to release the mouse and click a card."
    );
    static final List<String> KEYBOARD_HERO=List.of(
        "Open /rhythm or /guitarhero. Select a song and difficulty. No arena is needed.",
        "Hold your server keyboard and use /rhythm keyboard to register it. Look into empty air. Press D, F, J or K when the blocks reach the hit line. Accepted hits select the correct pitch and use the normal left or right mouse action.",
        "The server keyboard can be heard by nearby players if it broadcasts sound. Use /rhythm localnotes on for local practice; off restores server-keyboard mode. Imported arrangements are simplified from the provided song files.",
        "Choose Play Solo or /rhythm start <easy|normal|hard>. For multiplayer, choose Challenge a Player from your existing party or /rhythm party <player> [difficulty]. The chosen player accepts with /rhythm join; /rhythm decline cancels.",
        "Use /rhythm songs to list charts and /rhythm song <id> to select. F8 hides/shows the game; /rhythm stop ends it.",
        "Developer mode: /rhythm chartfolder opens the chart-folder instructions for importing your own timed note data. Use only exact supplied or otherwise permitted charts."
    );
    static final List<String> RHYTHM_RIDE=List.of(
        "Build a clear room with a stationary seat or optional minecart. For the full world view, allow about 32 blocks of clear space ahead; face straight down the track.",
        "Run /amap ride create <name> from that seated view to save the anchor. Repeat under different names for more rooms. Use /amap ride select <name> or /amap ride anchor <name> to reposition.",
        "Return to the saved seat to play. /amap ride preview toggles the track preview; it hides automatically when a game starts.",
        "Open /ride or /amap ride test. Choose a song and available difficulty: Easy, Normal, Hard, Expert or Expert+.",
        "Press Play Solo or /ride start <difficulty>. Left click red and right click blue at the hit zone. Independent ratings, passing scenery, virtual cart and chart-timed end light stay visible in clean ride mode. Finishing the ride triggers fireworks.",
        "For custom glow-stick visuals, hold the red item and run /amap ride cosmetic red; repeat with /amap ride cosmetic blue. No real items are equipped during play.",
        "World view is the default. For an optional diagnostic tunnel view use /ride view immersive; /ride view world restores 3D world rendering.",
        "The shared-party host uses /ride party <difficulty>. Other players sit at their own matching ride seat and /ride join before the countdown ends. Use identical song packs.",
        "Use /ride songs, /ride song <id> and /ride stop. The menu shows available difficulties, and the result shows score, accuracy and best combo."
    );
    static final List<String> MEMORY_FOUR=List.of(
        "Choose a clear floor location for the center of the giant board. Leave about seven blocks of width and height, and space on both sides for the orbs.",
        "Face the intended board direction and look at the TOP of the floor block. Run /amap memoryfour create <name>. Repeat with unique names for multiple boards.",
        "Use /amap memoryfour select <name>, /amap memoryfour anchor <name> to reposition, and /amap memoryfour preview to show or hide its virtual outline.",
        "Set arrival using /amap memoryfour warp <warp-name> and travel with /memoryfour warp. Use /amap memoryfour test or /memoryfour solo against a bot.",
        "Click one of the physical red, yellow, blue or green memory orbs on your own side. A claimed color belongs to only one player. Click another unclaimed orb to swap; click your own to return it.",
        "Both players pick an orb before the host starts with /memoryfour start. Click a board column to drop your orb. Connect four to win. You can change to a free color mid-match; your earlier pieces follow your new color.",
        "The shared-party host uses /memoryfour party <player>. The invited guest approaches the board, runs /memoryfour join, and uses the opposite side.",
        "Use /memoryfour rematch after a result or /memoryfour stop to end. This is a separate virtual game from standard Connect Four."
    );
    static final List<String> STAGE_SHOW=List.of(
        "Create a new stage using /amap stageshow create <name>. Use a unique name for each venue.",
        "Stand at opposite 3D corners of the performance area and use /amap stageshow stage pos1 and /amap stageshow stage pos2.",
        "Mark opposite corners of the back wall with /amap stageshow backdrop pos1 and /amap stageshow backdrop pos2.",
        "Mark the upper effect region using /amap stageshow upper pos1 and /amap stageshow upper pos2. These are virtual setup regions; no blocks change.",
        "Set the front with /amap stageshow facing north|east|south|west. Stand at the audience viewpoint and use /amap stageshow viewer.",
        "Use /amap stageshow preview to check the three regions and viewer marker, then /amap stageshow hide before playback. /amap stageshow use <name> selects a saved venue.",
        "Run /amap stageshow test <name> to rehearse locally, or /amap stageshow start <name> for a synchronized performance. The optional variant argument is for testing; the default random ending avoids repeats.",
        "Audience members use /amap stageshow watch on before the host starts. Watch off opts out. /amap stageshow stop ends the performance. Visual surprises are not described in this guide."
    );
    static final List<String> BRITISH_BINGO=List.of(
        "No hall is required for GUI play. /bingo opens the main menu; use the game selector to choose British Bingo.",
        "Mark the called numbers on your ticket. The round progresses through one line, two lines and full house. Claim Bingo when the required pattern is marked.",
        "Use the compact card or F8 to reopen the full card. The Bingo Hall guide explains optional physical caller, display and card-table setup."
    );
    static final List<String> AMERICAN_BINGO=List.of(
        "Open /bingo and select American Bingo. No map is required.",
        "Mark called B-I-N-G-O numbers on the 5×5 card. The center is free. Follow the announced line, pattern or full-house requirement.",
        "Use the compact card or F8 to show the full card. For an optional physical room, see Bingo Hall."
    );
    static final List<String> ARCADE_BINGO=List.of(
        "Open /bingo and select Arcade Bingo. No map is required.",
        "Match the colour and number called on the 4×4 card. Follow the current line, pattern or full-house requirement.",
        "Use the compact card or full card; the optional Bingo Hall setup is shared across modes."
    );
    static final List<String> IMAGE_BINGO=List.of(
        "Open /bingo and select Image Bingo. No map is required.",
        "Vote for a theme, then mark the called pictures on the 5×5 card. The center is free. Follow the current line, pattern or full-house requirement.",
        "Use the Bingo Hall guide for an optional physical venue. The ImagineFun guide explains custom images from held park items."
    );

    /** Canonical ordering shared by command suggestions, chat guide, and paginated screen. */
    static final List<String> BENDIE_LAUNCHER=List.of(
        "Use /bendielauncher to equip or put away your personalised virtual firework launcher.",
        "Look into open sky and right-click to launch a glowing portrait of your own Minecraft skin. The face on the launcher uses your current skin too.",
        "The launcher is cosmetic only; it never changes server blocks or inventory. Put it away before starting other games."
    );
    static final List<String> PLAYER_SCAN=List.of(
        "On ImagineFun, use /playerscan when you are ready to visit D1, D2 and D3 manually.",
        "Let each shard load its player list; the scanner deduplicates cached names and leaves you on the final shard.",
        "Use /playerscan list to check cached players and /playerscan stop to cancel. Other-shard names are last seen, not a live online guarantee."
    );
    private static final List<String> BUILD_BATTLE=List.of(
        "Use /amap create <name> buildbattle (or /amap buildbattle create <name>). Stand at the centre of a clear, flat room and run /amap buildbattle plotcenter. Alternatively addplot from the lower northwest corner. Only one shared 27×27×50 plot is needed.",
        "Preview the room with /amap buildbattle preview. Everyone has the same location but private virtual blocks, floor and invisible other participating players during the build. Nothing is placed in the actual server world.",
        "Start with /buildbattle start as party host, or /buildbattle test for solo practice versus bots. Vote from five offered themes, then use E to open a searchable virtual block inventory, 1–9 or mouse wheel to select your fake hotbar. Right-click places, left-click removes.",
        "Click the corner villager to choose your private floor. Build within the plot: after entering, leaving gives three seconds to return before elimination. Use server-permitted flight; the mod does not grant creative mode or modify your actual inventory.",
        "At time-out, everyone sees the same submitted builds, one at a time. Select the six colored terracotta ratings and right-click to cast one vote per other player, or use F8 / /buildbattle vote <1–6>. Winner is highest average rating; ties are celebrated together.",
        "The winner's build is displayed again with virtual fireworks. Review uses the building room by default; optionally set a separate /amap buildbattle reviewcenter and a trusted warp or visit command for travel. /buildbattle stop ends the host's round."
    );
    static List<String> modes(){return List.of(
        "bingo","british","american","arcade","image","amongus","hidenseek","hungergames","hotpotato","murdermystery",
        "checkers","rockpaperscissors","connectfour","tictactoe","memorymatch","drawguess","garticphone","hangman","partycards",
        "memorybuilders","buildguess","buildbattle","keyboardhero","rhythmride","memoryfour","gametable","hangmandisplay",
        "parade","show","stageshow","cosmetics","imaginefun","bendielauncher","playerscan"
    );}
    static String canonical(String mode){
        String m=mode==null?"":mode.trim().toLowerCase(java.util.Locale.ROOT).replace("_","").replace("-","");
        return switch(m){
            case "br","hg","battleroyale"->"hungergames";case "if"->"imaginefun";case "nightshow","nighttimeshow","avengers"->"show";
            case "hideandseek"->"hidenseek";case "rps"->"rockpaperscissors";case "connect4"->"connectfour";case "ttt"->"tictactoe";
            case "skribbl","skribblio"->"drawguess";case "familycards"->"partycards";case "rhythm","guitarhero","keyboard"->"keyboardhero";
            case "launcher","fireworklauncher"->"bendielauncher";case "serverscan"->"playerscan";case "ride"->"rhythmride";case "insideout"->"memoryfour";case "stage"->"stageshow";case "britishbingo"->"british";
            case "americanbingo"->"american";case "arcadebingo"->"arcade";case "imagebingo"->"image";case "bingohall"->"bingo";default->m;
        };
    }
    static boolean known(String mode){return modes().contains(canonical(mode));}
    static String label(String mode){return switch(canonical(mode)){
        case "bingo"->"Bingo Hall";case "british"->"British Bingo";case "american"->"American Bingo";case "arcade"->"Arcade Bingo";case "image"->"Image Bingo";
        case "amongus"->"Among Us";case "hidenseek"->"Hide and Seek";case "hungergames"->"Hunger Games / BR";case "hotpotato"->"Hot Potato";case "murdermystery"->"Murder Mystery";
        case "checkers"->"Checkers";case "rockpaperscissors"->"Rock Paper Scissors";case "connectfour"->"Connect Four";case "tictactoe"->"Tic-Tac-Toe";case "memorymatch"->"Memory Match";
        case "drawguess"->"Draw & Guess";case "garticphone"->"Gartic Phone";case "hangman"->"Hangman";case "partycards"->"Party Cards";
        case "memorybuilders"->"Memory Builders";case "buildguess"->"Build & Guess";case "buildbattle"->"Build Battle";case "keyboardhero"->"Keyboard Warrior";case "rhythmride"->"Rhythm Ride";
        case "memoryfour"->"Memory Four";case "gametable"->"Board Tables";case "hangmandisplay"->"Hangman Display";case "parade"->"Parade";case "show"->"Nighttime Show";case "stageshow"->"Stage Show";case "cosmetics"->"Cosmetics";case "imaginefun"->"ImagineFun";case "bendielauncher"->"Bendie Firework Launcher";case "playerscan"->"Network Player Scanner";default->"All tutorials";
    };}
    static List<String> suggestions(){java.util.ArrayList<String> out=new java.util.ArrayList<>(modes());out.addAll(List.of("all","current","br","if","rhythm","guitarhero","ride","insideout","nightshow"));return List.copyOf(out);}
    static List<String> forMode(String mode) {
        return switch(canonical(mode)){
            case "bingo" -> BINGO;case "british" -> BRITISH_BINGO;case "american" -> AMERICAN_BINGO;case "arcade" -> ARCADE_BINGO;case "image" -> IMAGE_BINGO;
            case "murdermystery" -> MURDER_MYSTERY;case "memorybuilders" -> MEMORY_BUILDERS;case "buildguess" -> BUILD_GUESS;case "buildbattle" -> BUILD_BATTLE;
            case "gametable" -> GAME_TABLES;case "hangmandisplay" -> HANGMAN_DISPLAY;case "parade" -> PARADE;case "show" -> NIGHT_SHOW;case "stageshow" -> STAGE_SHOW;
            case "amongus" -> AMONG_US;case "hidenseek" -> HIDE_SEEK;case "hotpotato" -> HOT_POTATO;case "hungergames" -> HUNGER_GAMES;
            case "checkers" -> CHECKERS;case "connectfour" -> CONNECT_FOUR;case "tictactoe" -> TIC_TAC_TOE;case "rockpaperscissors" -> ROCK_PAPER_SCISSORS;case "memorymatch" -> MEMORY_MATCH;
            case "drawguess" -> DRAW_GUESS;case "garticphone" -> GARTIC_PHONE;case "hangman" -> HANGMAN;case "partycards" -> PARTY_CARDS;
            case "keyboardhero" -> KEYBOARD_HERO;case "rhythmride" -> RHYTHM_RIDE;case "memoryfour" -> MEMORY_FOUR;case "cosmetics" -> COSMETICS;case "imaginefun" -> IMAGINE_FUN;case "bendielauncher" -> BENDIE_LAUNCHER;case "playerscan" -> PLAYER_SCAN;
            default -> List.of("Open /amap guide or /devtutorial to choose a walkthrough for any game or event.");
        };
    }
}

