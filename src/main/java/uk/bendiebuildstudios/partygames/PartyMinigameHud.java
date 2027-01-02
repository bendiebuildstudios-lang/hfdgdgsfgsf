package uk.bendiebuildstudios.partygames;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Direction guidance for the nearest unfinished Among Us task. */
public final class PartyMinigameHud implements HudElement {
    private static String podiumHint(Minecraft client) {
        var player = client.player;
        var pads = HungerGamesMapManager.activeArena().spawns();
        if (pads.isEmpty()) return "No starting pads • /hgmap spawn";
        if (pads.contains(player.blockPosition())) return "READY • Stay on your podium";
        var occupied = new java.util.HashSet<net.minecraft.core.BlockPos>();
        if (client.level != null) {
            var names = new java.util.HashSet<String>();
            for (var p : PartyMinigameState.players()) names.add(p.name);
            for (var p : client.level.players()) {
                if (names.contains(p.getName().getString())) occupied.add(p.blockPosition());
            }
        }
        double best = Double.POSITIVE_INFINITY;
        String hint = "No free podium • Check /hgmap spawn";
        for (var pad : pads) {
            if (occupied.contains(pad)) continue;
            double dx = pad.getX()+.5-player.getX(), dz = pad.getZ()+.5-player.getZ();
            double dy = pad.getY()-player.getY();
            double distance = Math.sqrt(dx*dx + dy*dy + dz*dz);
            if (distance >= best) continue;
            best = distance;
            double bearing = Math.toDegrees(Math.atan2(-dx,dz))-player.getYRot();
            int sector = Math.floorMod((int)Math.round(bearing/45),8);
            hint = "↑↗→↘↓↙←↖".charAt(sector) + " Stand on glowing podium • " + (int)Math.ceil(best) + "m";
        }
        return hint;
    }

    private static int suitColour(int index) {
        int[] colours={0xFFE34B59,0xFF5599FF,0xFF55D878,0xFFFFD34E,0xFFB46BE8,0xFF35D8D0,
            0xFFFF9A42,0xFFFF83B8,0xFF9BDF48,0xFFFF55E5,0xFF8ADCF0,0xFFBFC7D2,
            0xFF777777,0xFF9A6846,0xFF292929,0xFFF2F2F2};
        return colours[Math.floorMod(index,colours.length)];
    }
    private static void crewOverlay(GuiGraphicsExtractor g,Minecraft c){
        int w=g.guiWidth(),h=g.guiHeight(),cx=w/2,cy=h/2;
        var panel=PartyMinigameState.darkPanel();
        AmongBlackoutRoute.hud(g,c,panel);
        String action=PartyMinigameState.contextAction();
        if(!action.isEmpty()){
            g.fill(cx-95,h-78,cx+95,h-58,0xed8a1d32);
            g.centeredText(c.font,Component.literal("RIGHT CLICK  •  "+action),cx,h-72,0xffffffff);
        }
        if(PartyMinigameState.meetingActive()){
            if(!PartyMinigameState.meetingResolved()&&!(c.gui.screen() instanceof PartyMeetingScreen))
                g.centeredText(c.font,Component.literal("F8 • VOTE   "+PartyMinigameState.meetingSeconds()+"s"),w-70,h-48,0xffd8edff);
            if(!PartyMinigameState.meetingResolved())return;
            var e=PartyMinigameState.player(PartyMinigameState.ejected());
            if(e==null)return;
            float t=PartyMinigameState.ejectionProgress();
            g.fill(0,0,w,94,0xfd0b1124);
            for(int i=0;i<70;i++){
                int x=Math.floorMod(i*97-(int)(t*(35+i)),w),y=i*47%90;
                g.fill(x,y,x+2,y+1,0xff8fa3cc);
            }
            g.pose().pushMatrix();
            try{
                g.pose().translate(-20+t*(w+40),40+(float)Math.sin(t*6)*12);
                g.pose().rotate(t*12.56f);g.pose().scale(1.75f,1.75f);
                PartyMeetingScreen.suit(g,0,0,suitColour(e.woolColour));
            }finally{g.pose().popMatrix();}
            g.centeredText(c.font,Component.literal(PartyMinigameState.meetingResult()),cx,76,0xffffffff);
        }else if(PartyMinigameState.game()==PartyMinigameState.Game.AMONG_US){
            for(var p:PartyMinigameState.players()){
                long elapsed=System.currentTimeMillis()-p.deathTime;
                if(!p.deadBody||elapsed<0||elapsed>1450)continue;
                boolean victim=p.id.equals(PartyMinigameState.localPlayerId());
                var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());
                if(!victim&&(me==null||!"IMPOSTOR".equals(me.role)))continue;
                float t=Math.min(1,elapsed/550f);
                g.fill(0,cy-43,w,cy+43,0xe4551021);
                g.pose().pushMatrix();
                try{
                    g.pose().translate(cx,cy-7);g.pose().rotate(t*1.57f);g.pose().scale(2f,2f);
                    PartyMeetingScreen.suit(g,0,0,suitColour(p.woolColour));
                }finally{g.pose().popMatrix();}
                for(int j=-35;j<35;j++){
                    int x=cx+(int)(t*200)-100+j;
                    g.fill(x,cy-j/2-4,x+5,cy-j/2,0xffffcd99);
                }
                g.centeredText(c.font,Component.literal(victim?"YOU WERE ELIMINATED":p.name+" eliminated"),cx,cy+27,0xffffffff);
                break;
            }
        }
    }

    private static void hungerBar(GuiGraphicsExtractor g,int x,int y,int w,int h,int points,int color){
        g.fill(x,y,x+w,y+h,0xff1b2632);
        int fill=(int)Math.round(w*Math.max(0,Math.min(20,points))/20.0);
        if(fill>0){g.fill(x,y,x+fill,y+h,color);g.fill(x,y,x+fill,y+1,0x66ffffff);}
    }
    private static void hungerTeamHud(GuiGraphicsExtractor g,Minecraft mc){
        var roster=PartyMinigameState.hungerLobbyMembers();
        int y=7,w=Math.max(70,Math.min(130,g.guiWidth()/3));
        for(var p:PartyMinigameState.hungerLocalTeam()){
            var member=roster.stream().filter(m->m.name().equalsIgnoreCase(p.name)).findFirst().orElse(null);
            g.fill(5,y,5+w,y+34,0xd9121b29);
            g.fill(5,y,7,y+34,p.hungerKnocked?0xffff9e46:p.alive?0xff75e0b6:0xffa0a0a0);
            if(member!=null)net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g,PartyLobbySkins.skin(member),10,y+4,24);
            g.text(mc.font,Component.literal(mc.font.plainSubstrByWidth(p.name+(p.hungerKnocked?" (DOWN)":"") ,w-38)),38,y+3,p.hungerKnocked?0xffffb261:p.alive?0xffffffff:0xffaaaaaa);
            if(p.hungerKnocked){
                hungerBar(g,38,y+15,w-38,5,p.hungerReviveTicks*20/HungerReviveRules.REVIVE_TICKS,0xff42ddf5);
                hungerBar(g,38,y+22,w-38,6,p.hungerBleedTicks*20/HungerReviveRules.BLEED_TICKS,0xffff8b42);
            }else{
                hungerBar(g,38,y+15,w-38,5,p.shield,0xff2e9bff);
                hungerBar(g,38,y+22,w-38,6,p.health,0xff55db69);
            }
            y+=37;
        }
        if(!PartyMinigameState.hungerTraining()){
            int per=Math.max(1,Math.min(8,(g.guiWidth()/2-6)/20));
            int shown=Math.min(roster.size(),per*2);
            for(int i=0;i<shown;i++){
                var m=roster.get(i);int x=g.guiWidth()-23-(i%per)*20,py=30+(i/per)*22;
                g.fill(x-1,py-1,x+19,py+19,0xc91a2938);
                net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g,PartyLobbySkins.skin(m),x,py,18);
                var player=PartyMinigameState.players().stream().filter(p->p.name.equalsIgnoreCase(m.name())).findFirst().orElse(null);
                if(player!=null&&!player.alive){g.fill(x,py,x+18,py+18,0x99111111);g.centeredText(mc.font,Component.literal("×"),x+9,py+4,0xffff6666);}
                else if(player!=null&&player.hungerKnocked){g.fill(x,py,x+18,py+18,0x99bf5d18);g.centeredText(mc.font,Component.literal("↓"),x+9,py+4,0xffffdf89);}
            }
            var roundPlayers=PartyMinigameState.players();
            long alive=roundPlayers.stream().filter(p->p.alive).count();
            int feedY=30+((shown+per-1)/per)*22;
            String count=alive+" / "+roundPlayers.size()+" PLAYERS ALIVE"+(roster.size()>shown?"  +"+(roster.size()-shown)+" heads":"");
            int wCount=mc.font.width(count);
            g.fill(g.guiWidth()-wCount-12,feedY,g.guiWidth()-4,feedY+14,0xd9121b29);
            g.text(mc.font,Component.literal(count),g.guiWidth()-wCount-8,feedY+3,0xffeeeeee);
            feedY+=18;
            long now=System.currentTimeMillis();
            var recent=roundPlayers.stream().filter(p->!p.alive&&p.deathTime>0&&now-p.deathTime<15000).sorted(java.util.Comparator.comparingLong((PartyMinigameState.PlayerState p)->p.deathTime).reversed()).limit(4).toList();
            for(var fallen:recent){
                String line=fallen.hungerEliminatedBy.isBlank()?fallen.name+" was eliminated":fallen.hungerEliminatedBy+" eliminated "+fallen.name;
                line=mc.font.plainSubstrByWidth(line,Math.max(60,Math.min(190,g.guiWidth()/2-12)));
                int width=mc.font.width(line);
                g.fill(g.guiWidth()-width-12,feedY,g.guiWidth()-4,feedY+14,0xc9121b29);
                g.text(mc.font,Component.literal(line),g.guiWidth()-width-8,feedY+3,0xffff9c9c);
                feedY+=16;
            }
        }
    }
    private static void hungerReviveHud(GuiGraphicsExtractor g,Minecraft mc){
        if(!PartyMinigameState.active()||PartyMinigameState.hungerCountdownSeconds()>0)return;
        var me=PartyMinigameState.player(PartyMinigameState.localPlayerId());if(me==null||!me.alive)return;
        var target=me.hungerKnocked?me:PartyMinigameState.hungerReviveTarget();if(target==null)return;
        int cx=g.guiWidth()/2,y=g.guiHeight()/2+31,w=Math.min(212,g.guiWidth()-14);
        g.fill(cx-w/2,y,cx+w/2,y+35,0xe51e1820);
        String title=me.hungerKnocked?"KNOCKED DOWN • "+((me.hungerBleedTicks+19)/20)+"s":"HOLD RIGHT CLICK TO REVIVE";
        g.centeredText(mc.font,Component.literal(title),cx,y+4,me.hungerKnocked?0xffffa24e:0xff8eeeff);
        String detail=me.hungerKnocked?(target.hungerReviveBy.isBlank()?"Wait for your teammate":"Your teammate is reviving you"):target.name;
        g.centeredText(mc.font,Component.literal(mc.font.plainSubstrByWidth(detail,w-8)),cx,y+16,0xffffffff);
        int progress=target.hungerReviveTicks*20/HungerReviveRules.REVIVE_TICKS;
        hungerBar(g,cx-w/2+9,y+27,w-18,5,progress,0xff44d8f3);
    }
    private static void hungerLocalVitals(GuiGraphicsExtractor g,Minecraft mc,PartyMinigameState.PlayerState me){
        int w=Math.max(76,Math.min(140,g.guiWidth()/3)),x=g.guiWidth()-w-9;
        int y=g.guiHeight()-41;
        if(x<g.guiWidth()/2+97)y-=31;
        g.fill(x-5,y-12,x+w+4,y+28,0xdd101924);
        g.text(mc.font,Component.literal("SHIELD"),x,y-10,0xffa8dcff);
        int value=me.shield*5;g.text(mc.font,Component.literal(value+"/100"),x+w-mc.font.width(value+"/100"),y-10,0xffffffff);
        hungerBar(g,x,y,w,8,me.shield,0xff319bff);
        int health=me.health*5;g.text(mc.font,Component.literal("HEALTH"),x,y+10,0xffaff9b3);
        g.text(mc.font,Component.literal(health+"/100"),x+w-mc.font.width(health+"/100"),y+10,0xffffffff);
        hungerBar(g,x,y+19,w,8,me.health,0xff53d96c);
    }
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        if(PartyMapEditor.lightsTest()||PartyMinigameState.game()==PartyMinigameState.Game.AMONG_US){
            crewOverlay(graphics,client);
            if(PartyMinigameState.localLightsBlindness()||PartyMinigameState.darkPanel()!=null||PartyMinigameState.meetingActive())return;
        }
        if(PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.ROCK_PAPER_SCISSORS){
            if(!(client.gui.screen() instanceof PartyMinigameScreen)){int cx=graphics.guiWidth()/2;graphics.fill(cx-95,8,cx+95,34,0xdd17142b);graphics.centeredText(client.font,Component.literal("ROCK PAPER SCISSORS • "+((PartyMinigameState.timer()+19)/20)+"s"),cx,12,0xffffcf58);graphics.centeredText(client.font,Component.literal("F8 to choose • /rps end"),cx,24,0xffffffff);}return;
        }
        if(PartyMinigameState.active()&&PartyMinigameState.game()==PartyMinigameState.Game.MURDER_MYSTERY){
            if(!PartyMinigameState.mysteryRoomActive()){graphics.centeredText(client.font,Component.literal("MURDER MYSTERY • ENTER THE MAPPED ROOM"),graphics.guiWidth()/2,12,0xffffd675);return;}
            var p=PartyMinigameState.player(PartyMinigameState.localPlayerId());if(p==null)return;
            int row=8;
            if(!PartyGamesClient.gameScreenMinimized())for(var member:PartyMinigameState.players()){
                if(row>graphics.guiHeight()-36)break;
                int right=graphics.guiWidth()-6;
                graphics.fill(right-101,row,right,row+12,0xda111628);
                graphics.centeredText(client.font,Component.literal(client.font.plainSubstrByWidth(member.name,96)),right-51,row+2,member.alive?0xffffdb64:0xff999999);
                if(!member.alive)graphics.fill(right-96,row+6,right-5,row+7,0xff888888);
                row+=13;
            }
            boolean killer=p.role.equals("KILLER");
            int colour=!p.alive?0xff999999:killer?0xffff5757:0xfffadd6e;
            graphics.fill(7,7,199,43,0xe2121831);graphics.fill(7,7,199,10,colour);
            graphics.centeredText(client.font,Component.literal("MURDER MYSTERY  •  "+PartyMinigameState.timer()/20+"s"),103,15,0xffffffff);
            graphics.centeredText(client.font,Component.literal(!p.alive?"SPECTATING":killer?"KILLER  •  "+p.eliminations+" KILLS":"INNOCENT  •  "+p.score+"/10 GOLD"),103,29,colour);
            PartyMystery.renderHotbar(graphics,client,p);
            return;
        }
        if(PartyMinigameState.game()==PartyMinigameState.Game.MURDER_MYSTERY&&PartyMinigameState.resultVisible())
            graphics.centeredText(client.font,Component.literal(PartyMinigameState.winner()),graphics.guiWidth()/2,48,0xffffd675);
        java.util.List<PartyGamesRelayClient.Player> relayMembers=PartyMinigameState.netPlayers();
        if (!PartyMinigameState.active()) {
            int centre=graphics.guiWidth()/2;
            if (PartyMinigameState.showingHungerWinner()) {
                hungerTeamHud(graphics,client);
                String result = PartyMinigameState.winnerDetails();
                int half = Math.max(72,client.font.width(result)/2+10);
                graphics.fill(centre-half,28,centre+half,59,0xEA151125);
                graphics.fill(centre-half,28,centre+half,30,0xFFFFD84D);
                graphics.centeredText(client.font,Component.literal("HUNGER GAMES WINNER"),centre,34,0xFFFFD84D);
                graphics.centeredText(client.font,Component.literal(result),centre,46,0xFFFFFFFF);
            }
            String[] arrows={"↑","↗","→","↘","↓","↙","←","↖"};
            BingoHallManager.Point hallWaypoint=BingoHallManager.activeWaypoint();
            if(BingoHallManager.waypointTracking()&&hallWaypoint!=null){
                double dx=hallWaypoint.x()+0.5-client.player.getX(),dz=hallWaypoint.z()+0.5-client.player.getZ();
                double bearing=Math.toDegrees(Math.atan2(-dx,dz)),relative=bearing-client.player.getYRot();
                while(relative<=-180)relative+=360;while(relative>180)relative-=360;
                int sector=Math.floorMod((int)Math.round(relative/45.0),8);
                int distance=(int)Math.round(Math.sqrt(dx*dx+Math.pow(hallWaypoint.y()+0.5-client.player.getY(),2)+dz*dz));
                graphics.fill(centre-125,78,centre+125,106,0xDD07130D);
                graphics.centeredText(client.font,Component.literal(arrows[sector]+"  BINGO HALL WAYPOINT  •  "+distance+"m"),centre,84,0xFFFFFFFF);
                graphics.centeredText(client.font,Component.literal("Follow the arrow to this hall's saved destination"),centre,95,0xFFB8F3CE);
            }
            PartyMapEditor.Point mapWaypoint=PartyMapEditor.activeWaypoint();
            if(PartyMapEditor.waypointTracking()&&mapWaypoint!=null){
                double dx=mapWaypoint.x()+0.5-client.player.getX(),dz=mapWaypoint.z()+0.5-client.player.getZ();
                double bearing=Math.toDegrees(Math.atan2(-dx,dz)),relative=bearing-client.player.getYRot();
                while(relative<=-180)relative+=360;while(relative>180)relative-=360;
                int sector=Math.floorMod((int)Math.round(relative/45.0),8);
                int distance=(int)Math.round(Math.sqrt(dx*dx+Math.pow(mapWaypoint.y()+0.5-client.player.getY(),2)+dz*dz));
                graphics.fill(centre-125,110,centre+125,126,0xDD07130D);
                graphics.centeredText(client.font,Component.literal(arrows[sector]+"  MINIGAME MAP WAYPOINT  •  "+distance+"m"),centre,113,0xFFFFFFFF);
            }
            if (!PartyGamesGameState.hideBingoHeadsForHunger && PartyMinigameState.game() != PartyMinigameState.Game.HUNGER_GAMES && !PartyBingoPopout.enabled())
                PartyGamesGameScreen.drawPartyHeads(graphics,graphics.guiWidth(),54,relayMembers);
            return;
        }
        if(PartyMinigameState.game()==PartyMinigameState.Game.AMONG_US){
            int seconds=PartyMinigameState.amongUsCountdownSeconds();
            if(seconds>0||PartyMinigameState.amongUsGo()){
                int centre=graphics.guiWidth()/2,middle=graphics.guiHeight()/2;
                graphics.fill(centre-83,middle-46,centre+83,middle+39,0xD9101420);
                graphics.fill(centre-83,middle-46,centre+83,middle-43,0xFF55E58B);
                graphics.centeredText(client.font,Component.literal("AMONG US"),centre,middle-35,0xFFFFFFFF);
                graphics.pose().pushMatrix();graphics.pose().scale(3f,3f);
                graphics.centeredText(client.font,Component.literal(seconds>0?Integer.toString(seconds):"GO!"),Math.round(centre/3f),Math.round((middle-9)/3f),seconds>0?0xFFFFFFFF:0xFF55E58B);
                graphics.pose().popMatrix();
                graphics.centeredText(client.font,Component.literal(seconds>0?"GET READY":"ROUND STARTED"),centre,middle+25,0xFFB8F3CE);
                if(seconds>0)return;
            }
        }
        if(PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES){hungerTeamHud(graphics,client);hungerReviveHud(graphics,client);}
        if (PartyMinigameState.game() == PartyMinigameState.Game.HUNGER_GAMES
                && PartyMinigameState.hungerCountdownSeconds() > 0) {
            if (PartyMinigameState.waitingForHungerPlayers()) {
                int cx = graphics.guiWidth()/2;
                graphics.fill(cx-115, 26, cx+115, 70, 0xEC071621);
                graphics.fill(cx-115, 26, cx+115, 28, 0xFF55FF88);
                graphics.centeredText(client.font, Component.literal("Waiting for other players to join"), cx, 32, 0xFFFFFFFF);
                graphics.centeredText(client.font, Component.literal(podiumHint(client)), cx, 45, 0xFF70FF99);
                graphics.centeredText(client.font, Component.literal(PartyMinigameState.players().size()
                    + " players • " + HungerGamesMapManager.activeArena().spawns().size() + " starting pads"), cx, 57, 0xFFFFDC76);
                return;
            }
        }
        java.util.List<PartyGamesRelayClient.Player> visibleMembers=new java.util.ArrayList<>();
        String localMemberId=PartyMinigameState.localPlayerId();
        var connection=client.getConnection();
        for(PartyMinigameState.PlayerState member:PartyMinigameState.players()){
            if (PartyMinigameState.game() == PartyMinigameState.Game.HUNGER_GAMES && !member.alive) continue;
            PartyGamesRelayClient.Player relay=relayMembers.stream().filter(p->p.id().equals(member.id)).findFirst().orElse(null);
            String uuid=relay!=null?relay.uuid():(member.id.startsWith("server:")?member.id.substring(7):member.id.startsWith("solo:")?member.id.substring(5):"");
            boolean stillHere;
            if(member.id.startsWith("server:"))stillHere=connection!=null&&connection.getOnlinePlayers().stream().anyMatch(info->info.getProfile().id().toString().equals(uuid));
            else stillHere=member.id.startsWith("practice-bot")||member.id.equals(localMemberId)||relay!=null;
            if(stillHere)visibleMembers.add(new PartyGamesRelayClient.Player(member.id,member.name,relay!=null&&relay.host(),uuid));
        }
        if(!PartyGamesClient.gameScreenMinimized()){
        if (PartyMinigameState.game() == PartyMinigameState.Game.AMONG_US) {
            int right=graphics.guiWidth()-10,y=30;
            for(PartyMinigameState.PlayerState member:PartyMinigameState.players()){
                int colour=member.alive?suitColour(member.woolColour):0xff858585;
                String label=member.name+(member.id.equals(localMemberId)?" (YOU)":"");
                int w=client.font.width(label);
                graphics.fill(right-w-17,y-2,right,y+10,0xAA071019);
                graphics.fill(right-w-17,y-2,right-w-13,y+10,colour);
                graphics.centeredText(client.font,Component.literal(label),right-w-10+w/2,y,member.alive?0xFFFFFFFF:0xFF9A9A9A);
                y+=14;
            }
        } else if(PartyMinigameState.game()==PartyMinigameState.Game.HIDE_AND_SEEK)
            PartyGamesGameScreen.drawPartyHeadsCentered(graphics,graphics.guiWidth(),30,visibleMembers);
        else if(PartyMinigameState.game()!=PartyMinigameState.Game.HUNGER_GAMES)PartyGamesGameScreen.drawPartyHeads(graphics,graphics.guiWidth(),54,visibleMembers);
        }
        if(PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES){
            var me=PartyMinigameState.player(localMemberId);
            if(me!=null){
                hungerLocalVitals(graphics,client,me);
                if(me.alive){
                    int y=graphics.guiHeight()-77,x=8;
                    if(me.powerups.ticks()>0){
                        String effect=(me.powerups.mode()==HungerPowerupTimers.BIG?"BIG MUSHROOM":"MINI MUSHROOM")+" • "+((me.powerups.ticks()+19)/20)+"s";
                        graphics.fill(x-3,y-2,x+client.font.width(effect)+3,y+10,0xDD17212C);graphics.text(client.font,Component.literal(effect),x,y,0xFF8EEF83);y-=15;
                    }
                    if(me.powerups.jetpackTicks()>0){
                        String fuel="JETPACK FUEL • "+((me.powerups.jetpackTicks()+19)/20)+"s";
                        graphics.fill(x-3,y-2,x+client.font.width(fuel)+3,y+10,0xDD17212C);graphics.text(client.font,Component.literal(fuel),x,y,0xFFFFD785);
                    }
                }
                int cell=20, barX=graphics.guiWidth()/2-90,barY=graphics.guiHeight()-29;
                if(!HungerInventoryOverlay.visible(client.gui.screen()))for(int i=0;i<9;i++){
                    int bx=barX+i*cell;graphics.fill(bx,barY,bx+19,barY+27,i==me.selectedSlot?0xFFFFD84D:0xFF39435A);
                    graphics.fill(bx+1,barY+1,bx+18,barY+20,0xDE151923);
                    var model=HungerArsenal.roundModel(me.hotbar[i]);if(model!=null)graphics.item(model.preview(),bx+1,barY+2);
                    if(me.hotbarCounts[i]>1){
                        String count=""+me.hotbarCounts[i];int cw=client.font.width(count);
                        graphics.fill(bx+18-cw-1,barY+10,bx+18,barY+20,0xDA10141F);
                        graphics.centeredText(client.font,Component.literal(count),bx+17-cw/2,barY+11,0xFFFFFFFF);
                    }
                    graphics.centeredText(client.font,Component.literal(""+(i+1)),bx+9,barY+20,0xFFB8C1D4);
                }
                var selected=HungerArsenal.roundModel(me.item);
                if(selected!=null&&!HungerInventoryOverlay.visible(client.gui.screen()))graphics.centeredText(client.font,Component.literal(selected.name()+" • "+selected.rarity()),graphics.guiWidth()/2,barY-13,0xFFFFFFFF);
                if(me.consumeRemaining>0&&me.consumeTotal>0){
                    int centre=graphics.guiWidth()/2,cy=barY-30;
                    graphics.fill(centre-65,cy,centre+65,cy+7,0xDD222A3A);
                    int progress=(int)(130*(1-me.consumeRemaining/(double)me.consumeTotal));
                    if(progress>0)graphics.fill(centre-65,cy,centre-65+progress,cy+7,0xFF64EAA5);
                    graphics.centeredText(client.font,Component.literal("Using item • "+String.format(java.util.Locale.ROOT,"%.1fs",me.consumeRemaining/20.0)),centre,cy-12,0xFFFFFFFF);
                }else if(me.weaponCooldown>0&&me.weaponCooldownTotal>0){
                    int centre=graphics.guiWidth()/2,cy=barY-23;
                    graphics.fill(centre-40,cy,centre+40,cy+4,0xDD222A3A);
                    int progress=(int)(80*(1-me.weaponCooldown/(double)me.weaponCooldownTotal));
                    if(progress>0)graphics.fill(centre-40,cy,centre-40+progress,cy+4,0xFFFFD84D);
                }
                if(!me.alive)graphics.centeredText(client.font,Component.literal("SPECTATING"),graphics.guiWidth()/2,66,0xFFFFFFFF);
            }
        }
        if(PartyMinigameState.hungerTraining()){
            graphics.centeredText(client.font,Component.literal("TRAINING MANNEQUIN"),graphics.guiWidth()/2,12,0xFFFFD84D);
            graphics.centeredText(client.font,Component.literal("/hgmap mannequin shoot • revive • remove"),graphics.guiWidth()/2,25,0xFFFFFFFF);
            var dummy=PartyMinigameState.players().stream().filter(p->p.botPositionSet).findFirst().orElse(null);
            if(dummy!=null)graphics.centeredText(client.font,Component.literal("Health "+dummy.health+"/20  •  Shield "+dummy.shield+"/20"),graphics.guiWidth()/2,38,0xFFFFFFFF);
        }
        if(PartyMinigameState.game()==PartyMinigameState.Game.HUNGER_GAMES){
            String label=PartyMinigameState.hungerCountdownLabel();
            if(!label.isBlank()){
                int centre=graphics.guiWidth()/2,middle=graphics.guiHeight()/2;
                graphics.pose().pushMatrix();graphics.pose().scale(5f,5f);
                graphics.centeredText(client.font,Component.literal(label),Math.round(centre/5f),Math.round((middle-20)/5f),label.equals("GO")?0xFF55FF88:label.equals("1")?0xFFFF5555:0xFFFFFFFF);
                graphics.pose().popMatrix();
                if(!label.equals("GO"))return;
            }
        }
        if (PartyMinigameState.game() == PartyMinigameState.Game.HOT_POTATO) {
            int centre = graphics.guiWidth() / 2;
            PartyMinigameState.PlayerState holder = PartyMinigameState.player(PartyMinigameState.potatoHolder());
            String holderName = holder == null ? "Waiting for holder" : holder.name;
            int seconds = PartyMinigameState.potatoSeconds();
            int barWidth = Math.min(250,Math.max(100,graphics.guiWidth()-28));
            int left = centre - barWidth / 2;
            graphics.fill(left - 8, 7, left + barWidth + 8, 53, 0xDD171018);
            graphics.centeredText(client.font, Component.literal("HOT POTATO  •  " + holderName),
                centre, 12, 0xFFFFE7B0);
            graphics.centeredText(client.font, Component.literal("EXPLODES IN  " + seconds + "s"),
                centre, 25, seconds <= 5 ? 0xFFFF5555 : 0xFFFFFFFF);
            graphics.fill(left, 40, left + barWidth, 48, 0xFF3B1717);
            int remaining = Math.round(barWidth * PartyMinigameState.potatoProgress());
            if (remaining > 0) graphics.fill(left, 40, left + remaining, 48, 0xFFFF3030);
            String localId = PartyMinigameState.localPlayerId();
            if (localId.equals(PartyMinigameState.potatoHolder())) {
                int w=graphics.guiWidth(),h=graphics.guiHeight(),red=0xAAFF3030;
                graphics.fill(0,0,w,3,red);graphics.fill(0,h-3,w,h,red);
                graphics.fill(0,3,3,h-3,red);graphics.fill(w-3,3,w,h-3,red);
                graphics.pose().pushMatrix();graphics.pose().scale(2f,2f);
                graphics.item(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.POTATO),centre/2-8,35);
                graphics.pose().popMatrix();
                graphics.centeredText(client.font, Component.literal("YOU HAVE THE POTATO — PASS IT!"),
                    centre, 58, 0xFFFFD65A);
            } else {
                graphics.centeredText(client.font, Component.literal("The holder must punch another player • /hotpotato end"),
                    centre, 58, 0xFFE8E8E8);
            }
            return;
        }
        if(PartyMinigameState.game()!=PartyMinigameState.Game.AMONG_US)return;
        String localId=PartyMinigameState.localPlayerId();
        PartyMinigameState.PlayerState localPlayer = PartyMinigameState.player(localId);
        if (localPlayer != null && localPlayer.alive && "IMPOSTOR".equals(localPlayer.role)
            && !PartyMinigameState.meetingActive()) {
            int right = graphics.guiWidth() - 18;
            int bottom = graphics.guiHeight() - 42;
            graphics.fill(right - 76, bottom - 25, right, bottom + 2, 0xEED51D2A);
            graphics.fill(right - 74, bottom - 23, right - 2, bottom, 0xFF8F101B);
            graphics.centeredText(client.font, Component.literal("Q"), right - 56, bottom - 20, 0xFFFFFFFF);
            graphics.centeredText(client.font, Component.literal("KILL"), right - 25, bottom - 20, 0xFFFFFFFF);
        }
        PartyMinigameState.PlayerState me = PartyMinigameState.player(localId);
        if (me == null) return;
        graphics.fill(8, 8, 166, 56, 0xDD101A25);
        graphics.fill(8, 8, 166, 11, "IMPOSTOR".equals(me.role) ? 0xFFE34B59 : 0xFF55E58B);
        graphics.centeredText(client.font, Component.literal("AMONG US"), 87, 15, 0xFFFFFFFF);
        graphics.centeredText(client.font, Component.literal("ROLE: " + me.role), 87, 28,
            "IMPOSTOR".equals(me.role) ? 0xFFFF7777 : 0xFF9BFFBD);
        graphics.centeredText(client.font, Component.literal("TASKS: " + me.tasksDone + "/" + PartyMinigameState.taskCount()),
            87, 41, 0xFFE8F0F7);
        if (!"CREWMATE".equals(me.role) && !PartyMinigameState.soloTest()) {
            graphics.centeredText(client.font, Component.literal("Find and stop the impostor."),
                graphics.guiWidth() / 2, 64, 0xFFFF7777);
            return;
        }
        if (PartyMinigameState.taskCount() == 0) {
            graphics.centeredText(client.font, Component.literal("NO MAP TASKS REGISTERED — SET TASKS WITH /AMAP SETTASK"),
                graphics.guiWidth() / 2, 64, 0xFFFFD45A);
            return;
        }
        int nearest = -1;
        double nearestDistance = Double.MAX_VALUE;
        PartyMapEditor.Point target = null;
        for (int i = 0; i < PartyMinigameState.mapTasks().size(); i++) {
            if (PartyMinigameState.taskCompleted(localId, i)) continue;
            PartyMapEditor.Point point = PartyMinigameState.mapTasks().get(i);
            double dx = point.x() + 0.5 - client.player.getX();
            double dy = point.y() - client.player.getY();
            double dz = point.z() + 0.5 - client.player.getZ();
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < nearestDistance) { nearestDistance = distance; nearest = i; target = point; }
        }
        if (target == null) {
            if (PartyMinigameState.taskCount() > 0)
                graphics.centeredText(client.font, Component.literal("✓ ALL MAP TASKS COMPLETE"), graphics.guiWidth() / 2,
                    34, 0xFF75F0A0);
            return;
        }
        double dx = target.x() + 0.5 - client.player.getX();
        double dz = target.z() + 0.5 - client.player.getZ();
        double bearing = Math.toDegrees(Math.atan2(-dx, dz));
        double relative = bearing - client.player.getYRot();
        while (relative <= -180) relative += 360;
        while (relative > 180) relative -= 360;
        String[] arrows = {"↑","↗","→","↘","↓","↙","←","↖"};
        int sector = Math.floorMod((int)Math.round(relative / 45.0), 8);
        int remaining = PartyMinigameState.taskCount() - me.tasksDone;
        int distance = (int)Math.round(Math.sqrt(nearestDistance));
        int centre = graphics.guiWidth() / 2;
        graphics.fill(centre - 104, 8, centre + 104, 45, 0xAA07130D);
        String room=PartyMinigameState.taskRoomLabel(nearest);
        graphics.centeredText(client.font, Component.literal(arrows[sector] + "  TASK " + (nearest + 1)
            + (room.isBlank()?"":" • "+room.toUpperCase(java.util.Locale.ROOT)) + "  •  " + distance + "m  •  " + remaining + " LEFT"), centre, 14, 0xFFFFFFFF);
        graphics.centeredText(client.font, Component.literal("Open the task and finish its activity"),centre,29,0xFFB8F3CE);
        int total=PartyMinigameState.taskCount(),done=Math.min(total,me.tasksDone);
        graphics.fill(centre-104,48,centre+104,55,0xFF17251D);
        if(total>0)graphics.fill(centre-104,48,centre-104+(int)(208.0*done/total),55,0xFF55E58B);
        graphics.fill(8,64,158,Math.min(graphics.guiHeight()-8,74+Math.min(8,total)*15),0xAA07130D);
        graphics.centeredText(client.font,Component.literal("TASKS  "+done+"/"+total),83,68,0xFFFFFFFF);
        for(int i=0;i<Math.min(8,total);i++){boolean complete=PartyMinigameState.taskCompleted(localId,i);String taskRoom=PartyMinigameState.taskRoomLabel(i);
            graphics.centeredText(client.font,Component.literal((complete?"✓ ":"□ ")+"TASK "+(i+1)+(taskRoom.isBlank()?"":" "+taskRoom)),83,82+i*15,complete?0xFF75F0A0:0xFFFFFFFF);}
    }
}
