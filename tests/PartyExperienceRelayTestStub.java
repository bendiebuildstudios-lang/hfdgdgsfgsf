package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Mock authenticated transport boundary. Only listed verified direct sessions are routable. */
final class PartyExperienceRelay {
  static final String A="aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",B="bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",C="cccccccc-cccc-cccc-cccc-cccccccccccc";
  static List<PartyGamesRelayClient.Player> direct=List.of();
  static Set<String> busy=Set.of();
  static String local="",event="",recipient="",value="";
  static void connect(String id){
    local=id;
    direct=List.of(new PartyGamesRelayClient.Player(A,"Alice",false,A),new PartyGamesRelayClient.Player(B,"Bob",false,B),new PartyGamesRelayClient.Player(C,"Charlie",false,C));
    busy=Set.of();event=recipient=value="";
  }
  static List<PartyGamesRelayClient.Player> players(){var p=new ArrayList<>(PartyGamesRelayClient.players());p.addAll(direct);return p;}
  static boolean member(String id){return players().stream().anyMatch(p->p.id().equals(id));}
  static boolean directPeer(String id){return direct.stream().anyMatch(p->p.id().equals(id));}
  static String selfFor(String peer){return directPeer(peer)?local:PartyGamesRelayClient.playerId();}
  static boolean unavailable(String id){return busy.contains(id);}
  static void event(String kind,String target,String field,String payload){
    if(!directPeer(target)||target.equals(local))throw new AssertionError("Unverified or self direct recipient");
    event=kind;recipient=target;value=payload;
  }
}
