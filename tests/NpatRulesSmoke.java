package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class NpatRulesSmoke{
 public static void main(String[] args){
  if(NpatRules.dictionarySize()<1000)throw new AssertionError("dictionary");
  for(int n=0;n<200;n++){var rs=NpatRules.rounds(new Random(n));if(rs.size()!=5||rs.stream().map(NpatRules.Round::letter).distinct().count()!=5)throw new AssertionError("letters");for(var r:rs)for(String cat:r.categories())if(NpatRules.options(cat,r.letter()).size()<3)throw new AssertionError("insufficient options");}
  var round=new NpatRules.Round('A',List.of("Name","Place","Animal","Thing"));
  var m=new LinkedHashMap<String,List<String>>();
  m.put("a",List.of("Ashley","Arizona","Antelope","Air conditioner"));m.put("b",List.of(" ashLEY ","Australia","banana","nonsense"));
  var r=NpatRules.score(round,m);if(!r.get("a").stream().map(NpatRules.Answer::points).toList().equals(List.of(5,10,10,10)))throw new AssertionError(r);
  if(!r.get("b").stream().map(NpatRules.Answer::points).toList().equals(List.of(5,10,0,0)))throw new AssertionError(r);
  if(NpatRules.ROUND_SECONDS!=120||!NpatRules.canonical("Thing","air conditioner",'A').equals("Air conditioner"))throw new AssertionError();
  System.out.println("NPAT scoring, dictionary and 5 unique rounds passed");
 }
}