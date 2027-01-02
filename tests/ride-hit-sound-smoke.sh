#!/usr/bin/env bash
set -euo pipefail
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
pkg=uk.bendiebuildstudios.partygames
cat > "$d/RideShop.java" <<'EOF'
package uk.bendiebuildstudios.partygames;
final class RideShop { enum Category { SOUND } record Product(String id,Category category,String name,String description,int price,int red,int blue,Object baseTheme,String song){} static String equipped(Category c){return CosmeticProfile.equipped;} }
EOF
cat > "$d/CosmeticProfile.java" <<'EOF'
package uk.bendiebuildstudios.partygames;
final class CosmeticProfile { static String equipped="ride_sound_classic"; static boolean buyRideItem(String id,String category,int price){if(!category.equals("sound")||price<0)return false;equipped=id;return true;} }
EOF
cat > "$d/Identifier.java" <<'EOF'
package net.minecraft.resources;
public record Identifier(String namespace,String path){public static Identifier fromNamespaceAndPath(String namespace,String path){return new Identifier(namespace,path);}}
EOF
cat > "$d/SoundEvent.java" <<'EOF'
package net.minecraft.sounds;
import net.minecraft.resources.Identifier;
public record SoundEvent(Identifier id){public static SoundEvent createVariableRangeEvent(Identifier id){return new SoundEvent(id);}}
EOF
cat > "$d/SimpleSoundInstance.java" <<'EOF'
package net.minecraft.client.resources.sounds;
import net.minecraft.sounds.SoundEvent;
public record SimpleSoundInstance(SoundEvent event,float pitch,float volume){public static SimpleSoundInstance forUI(SoundEvent e,float pitch,float volume){return new SimpleSoundInstance(e,pitch,volume);}}
EOF
cat > "$d/Minecraft.java" <<'EOF'
package net.minecraft.client;
import java.util.ArrayList;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
public final class Minecraft{private static final Minecraft INSTANCE=new Minecraft();private final Manager manager=new Manager();public static Minecraft getInstance(){return INSTANCE;}public Manager getSoundManager(){return manager;}public static final class Manager{public final ArrayList<SimpleSoundInstance> sounds=new ArrayList<>();public void play(SimpleSoundInstance sound){sounds.add(sound);}}}
EOF
javac -d "$d" "$d"/*.java src/main/java/uk/bendiebuildstudios/partygames/RideHitSoundCatalog.java src/main/java/uk/bendiebuildstudios/partygames/RideHitSoundShop.java tests/RideHitSoundSmoke.java
java -cp "$d" "$pkg.RideHitSoundSmoke"

# Integration anchors: shop tab, free preview, existing wallet/equipment and local fallback.
python3 - <<'PY'
from pathlib import Path
base=Path('src/main/java/uk/bendiebuildstudios/partygames')
shop=(base/'RideShop.java').read_text();screen=(base/'PartyRideShopScreen.java').read_text()
profile=(base/'CosmeticProfile.java').read_text();core=(base/'PartyRhythmRide.java').read_text()
assert 'Category.SOUND)return RideHitSoundShop.products()' in shop
assert 'case SOUND->"HIT SOUNDS"' in screen and 'PartyRhythmRide.previewShopHitSound(p)' in screen
assert 'CosmeticProfile.buyRideItem(p.id(),key(p.category()),price(p))' in shop
assert 'List.of("saber","block","environment","sound")' in profile
assert 'List.of("saber","block","environment","song","sound")' in profile
assert 'if(!category.equals("song"))DATA.setProperty("rideEquip."+category,id)' in profile
assert 'p.id().equals(RideShop.equipped(p.category()))?"EQUIPPED":"OWNED"' in screen
i=core.index('private static void playSlice(')
j=core.index('private static void pollMouse(',i)
play=core[i:j]
assert play.index('RideHitSoundShop.playEquipped(')<play.index('RideHitSound.play(customHitSound,hitSoundVolume)')<play.index('RideHitSoundShop.playClassic(')
assert 'previewShopHitSound(RideShop.Product p)' in core and 'RideHitSoundShop.selectClassic()' in core
print('Hit sound shop integration hooks validated')
PY
