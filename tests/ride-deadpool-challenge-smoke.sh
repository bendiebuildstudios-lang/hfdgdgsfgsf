#!/usr/bin/env bash
set -euo pipefail
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
python3 - "$d" <<'PY'
import json,sys,pathlib
j=json.loads(pathlib.Path('src/main/resources/assets/partygames/ride/bs_3f8b8.json').read_text())
for diff,notes in j['charts'].items():
    gap={'easy':650,'normal':210,'hard':180,'expert':160,'expertplus':150}[diff]
    last=[-1000,-1000];prev=-1000;out=[]
    for note in sorted(notes,key=lambda n:(n['ms'],n['side'])):
        ms,lane=note['ms'],note['side']
        if ms-last[lane]>=gap and (diff!='easy' or ms-prev>=550):
            out.append(f'{ms}:{lane}');last[lane]=ms;prev=ms
    pathlib.Path(sys.argv[1],diff+'.txt').write_text(' '.join(out))
assert set(j['charts'])=={'hard','expert'},'New built-in difficulty: update challenge fingerprints'
PY
p=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$d" "$p/RhythmEngine.java" "$p/RideDeadpoolChallenge.java" tests/RideDeadpoolChallengeSmoke.java
java -cp "$d" uk.bendiebuildstudios.partygames.RideDeadpoolChallengeSmoke "$d"
python3 - <<'PY'
from pathlib import Path
p=Path('src/main/java/uk/bendiebuildstudios/partygames')
profile=(p/'CosmeticProfile.java').read_text();shop=(p/'RideShop.java').read_text();screen=(p/'PartyRideShopScreen.java').read_text();core=(p/'PartyRhythmRide.java').read_text();fits=(p/'RideSaberFits.java').read_text();transfer=(p/'PartyCosmeticTransferScreen.java').read_text()
assert 'if(!permanentOwned("ride_environment_deadpool")||deadpoolKatanasEarned())return false;' in profile
assert 'ride.challenge.deadpoolKatanas' in profile and 'if(save()){rideOwnershipEpoch++;return true;}' in profile
assert 'if(registeredDeadpool(p))return deadpoolKatanasUnlocked()' in shop
assert 'theme==RideScenery.DEADPOOL&&deadpoolKatanasUnlocked()?"katana"' in shop
assert 'RideShop.deadpoolKatanasUnlocked()&&' in fits and 'RideShop.deadpoolKatanasUnlocked()&&PartyRhythmRideCosmetics.hasDeadpoolSnapshot()' in transfer
assert 'ZERO-MISS CHALLENGE' in screen and 'RideDeadpoolChallenge.complete(game,challengeSong.audio(),!watching&&!calibrating&&!recording&&!lyricOnly()&&!preview)' in core
assert core.index('if(game.finished()&&t>=game.chart().durationMs())')<core.index('CosmeticProfile.earnDeadpoolKatanas()')
print('Permanent entitlement, shop, equipped model, transfer and genuine finish hooks validated')
PY
