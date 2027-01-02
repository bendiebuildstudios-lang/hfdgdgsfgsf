package uk.bendiebuildstudios.partygames;

import java.util.*;
/** Name resolution for /ashow. All show and path tokens are validated before local command dispatch. */
final class ShowCommandRouting {
    enum Type {
        TOWER("tower","amap show"),PARADE("parade","amap parade"),THEATRE("theatre","amap stageshow");
        final String id,path;Type(String id,String path){this.id=id;this.path=path;}
    }
    record Ref(Type type,String name){
        Ref{Objects.requireNonNull(type);if(!valid(name))throw new IllegalArgumentException("Invalid show name");}
        String qualified(){return type.id+"."+name;}
    }
    private ShowCommandRouting(){}
    static boolean valid(String value){return value!=null&&value.matches("[A-Za-z0-9_-]{1,40}");}
    static List<Ref> matches(Collection<Ref> known,String query,Set<Type> permitted){
        if(query==null||query.isBlank())return List.of();
        Type wanted=null;String name=query;int dot=query.indexOf('.');
        if(dot>=0){String prefix=query.substring(0,dot);name=query.substring(dot+1);for(Type type:Type.values())if(type.id.equalsIgnoreCase(prefix))wanted=type;if(wanted==null&&prefix.equalsIgnoreCase("villains"))wanted=Type.THEATRE;if(wanted==null)return List.of();}
        if(!valid(name))return List.of();
        List<Ref> all=new ArrayList<>();for(Ref ref:known)if(permitted.contains(ref.type())&&(wanted==null||wanted==ref.type())&&ref.name().equalsIgnoreCase(name)&&!all.contains(ref))all.add(ref);
        // For historical case-sensitive parade names, exact spelling resolves ambiguity only within
        // a single type. Same name across different show types always requires a type qualifier.
        if(all.size()>1&&all.stream().map(Ref::type).distinct().count()==1){
            String exact=name;List<Ref> matching=all.stream().filter(r->r.name().equals(exact)).toList();if(matching.size()==1)return matching;
        }
        return List.copyOf(all);
    }
    static List<String> suggestions(Collection<Ref> known,Set<Type> permitted){
        var refs=known.stream().filter(ref->permitted.contains(ref.type())).distinct().toList();Set<String> names=new LinkedHashSet<>();
        for(Ref ref:refs){long count=refs.stream().filter(other->other.name().equalsIgnoreCase(ref.name())).count();names.add(count>1?ref.qualified():ref.name());}
        return names.stream().sorted(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder())).toList();
    }
    static String namedPath(Ref ref,String operation){return ref.type().path+" "+operation+" "+ref.name();}
    static String warpPath(Ref ref,String warp){if(warp==null||!warp.matches("[A-Za-z0-9_-]{1,48}"))throw new IllegalArgumentException("Invalid warp name");return ref.type().path+" "+(ref.type()==Type.PARADE?"setwarp":"warp")+" "+ref.name()+" "+warp;}
}
