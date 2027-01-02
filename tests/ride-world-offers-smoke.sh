#!/usr/bin/env bash
set -euo pipefail
d="$(mktemp -d)"
trap 'rm -rf "$d"' EXIT
p=src/main/java/uk/bendiebuildstudios/partygames
javac -d "$d" "$p/RideWorldOffers.java" tests/RideWorldOffersSmoke.java
java -cp "$d" uk.bendiebuildstudios.partygames.RideWorldOffersSmoke
python3 - <<'PY'
from pathlib import Path
import re
p=Path('src/main/java/uk/bendiebuildstudios/partygames')
shop=(p/'RideShop.java').read_text();core=(p/'PartyRhythmRide.java').read_text();screen=(p/'PartyRhythmRideScreen.java').read_text();preview=(p/'RideShop3DPreviewScreen.java').read_text();offers=(p/'RideWorldOffers.java').read_text();wallet=(p/'CosmeticProfile.java').read_text()
for theme,ident in re.findall(r'"([A-Z]+)","(ride_environment_[a-z]+)"',offers):
    assert any('new Product("'+ident+'",Category.ENVIRONMENT' in line and ',RideScenery.'+theme+',' in line for line in shop.splitlines()), (theme,ident)
assert 'RideWorldOffers.allowed(theme.name(),theme.collectionOnly(),CosmeticProfile::isOwned)' in shop
assert 'filter(theme->!theme.collectionOnly()&&RideShop.canUseTheme(theme)&&canShowScenery' in screen
assert 'MORE WORLDS • SHOP' in screen and 'RideShop.openEnvironmentsFrom(this)' in screen
assert 'filter(t->!RideShop.requiresPurchase(t)&&!t.collectionOnly())' in preview
assert 'if(RideShop.requiresPurchase(theme))' in core and 'RideShop.availableThemeNames()' in core
assert 'value.collectionOnly()||!RideShop.canUseTheme(value)||!value.supportsDimension(mode)' in core
assert 'if(!RideShop.canUseTheme(value)){RideShop.open(value)' in core
assert 'CosmeticProfile.buyRideItem(p.id(),key(p.category()),price(p))' in shop
assert 'PLUNDER_OWNED.contains(id)||permanentOwned(id)' in wallet
print('World shop, chooser, free preview, unlock/expiry and command hooks validated')
PY
