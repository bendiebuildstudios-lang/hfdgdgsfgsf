package uk.bendiebuildstudios.partygames;

import java.util.*;

/** A local chart without light metadata may reuse a bundled timeline only when
 * the active recording and effective notechart are exact matches. */
final class RideAuthoredLightInheritance {
    private RideAuthoredLightInheritance(){}
    static <D,T> Map<D,T> merge(String priorAudio,long priorDuration,Map<D,RhythmEngine.Chart> priorCharts,Map<D,T> priorLights,
                                String nextAudio,long nextDuration,Map<D,RhythmEngine.Chart> nextCharts,Map<D,T> nextLights,Set<D> declared,boolean verifiedAudio){
        Map<D,T> result=new HashMap<>(nextLights);
        if(!verifiedAudio||priorAudio==null||priorAudio.isBlank()||!Objects.equals(priorAudio,nextAudio)||priorDuration!=nextDuration)return Map.copyOf(result);
        for(var e:priorLights.entrySet()){
            D d=e.getKey();if(result.containsKey(d)||declared.contains(d))continue;
            var before=priorCharts.get(d);var after=nextCharts.get(d);
            if(before!=null&&after!=null&&before.id().equals(after.id())&&before.durationMs()==after.durationMs()&&before.difficulty()==after.difficulty()&&before.notes().equals(after.notes()))result.put(d,e.getValue());
        }
        return Map.copyOf(result);
    }
}
