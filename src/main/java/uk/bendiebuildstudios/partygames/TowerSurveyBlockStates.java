package uk.bendiebuildstudios.partygames;

import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** No level writes; canonical state capture and validated baked-state resolution. */
final class TowerSurveyBlockStates {
    static String key(BlockState state){
        String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if(!TowerSurveyStateKey.partial(id))return id;
        var props=new TreeMap<String,String>();
        for(Property<?> p:state.getProperties())props.put(p.getName(),valueName(state,p));
        String key=TowerSurveyStateKey.encode(id,props);
        String safe=TowerSurveyStateKey.normalize(key);
        return safe==null?id:safe;
    }
    private static <T extends Comparable<T>> String valueName(BlockState state,Property<T> property){return property.getName(state.getValue(property));}
    static BlockState resolve(String token){
        String normalized=TowerSurveyStateKey.normalize(token);
        if(normalized==null)return null;
        String id=TowerSurveyStateKey.base(normalized);
        if(!id.startsWith("minecraft:"))return null;
        try{
            Identifier key=Identifier.parse(id);var block=BuiltInRegistries.BLOCK.getValue(key);
            if(block==null||!key.equals(BuiltInRegistries.BLOCK.getKey(block)))return null;
            BlockState state=block.defaultBlockState();
            if(state.isAir())return null;
            for(var entry:TowerSurveyStateKey.properties(normalized).entrySet()){
                Property<?> p=block.getStateDefinition().getProperty(entry.getKey());
                if(p==null)return null;
                state=apply(state,p,entry.getValue());
                if(state==null)return null;
            }
            return state;
        }catch(RuntimeException ex){return null;}
    }
    private static <T extends Comparable<T>> BlockState apply(BlockState state,Property<T> property,String value){
        var match=property.getValue(value);
        return match.isPresent()?state.setValue(property,match.get()):null;
    }
    private TowerSurveyBlockStates(){}
}
