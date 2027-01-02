#!/usr/bin/env bash
set -euo pipefail
repo="$(cd "$(dirname "$0")/.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" "$repo/src/main/java/uk/bendiebuildstudios/partygames/ToyManiaRules.java" "$repo/tests/ToyManiaSmoke.java"
java -cp "$tmp" uk.bendiebuildstudios.partygames.ToyManiaSmoke


javac -d "$tmp" "$repo/src/main/java/uk/bendiebuildstudios/partygames/RidePathRecording.java" "$repo/src/main/java/uk/bendiebuildstudios/partygames/BuzzRideRoute.java" "$repo/tests/BuzzRideRouteSmoke.java"
java -cp "$tmp" uk.bendiebuildstudios.partygames.BuzzRideRouteSmoke

# Verify actual skin resource PNGs and every 64x64 WIDE skin base face.
python3 - "$repo" <<'PY'
import pathlib, struct, sys, zlib
root=pathlib.Path(sys.argv[1])
folder=root/'src/main/resources/assets/partygames/textures/entity/toystory'
def load_skin(name):
    data=(folder/(name+'.png')).read_bytes()
    assert data[:8]==b'\x89PNG\r\n\x1a\n',name
    stream=b''; pos=8
    while pos<len(data):
        n=struct.unpack('>I',data[pos:pos+4])[0]; typ=data[pos+4:pos+8]; chunk=data[pos+8:pos+8+n]
        assert zlib.crc32(typ+chunk)&0xffffffff==struct.unpack('>I',data[pos+8+n:pos+12+n])[0],(name,typ)
        if typ==b'IHDR': assert struct.unpack('>IIBBBBB',chunk)==(64,64,8,6,0,0,0),name
        if typ==b'IDAT': stream+=chunk
        pos+=12+n
    raw=zlib.decompress(stream); assert len(raw)==64*257
    assert all(raw[y*257]==0 for y in range(64)),name
    rows=[raw[y*257+1:(y+1)*257] for y in range(64)]
    def pixel(x,y): return rows[y][4*x:4*x+4]
    for x,y,w,h,d in [(0,0,8,8,8),(16,16,8,12,4),(40,16,4,12,4),(0,16,4,12,4),(32,48,4,12,4),(16,48,4,12,4)]:
        for xx,yy,ww,hh in [(x+d,y,w,d),(x+d+w,y,w,d),(x,y+d,d,h),(x+d,y+d,w,h),(x+d+w,y+d,d,h),(x+2*d+w,y+d,w,h)]:
            assert all(pixel(i,j)[3]==255 for j in range(yy,yy+hh) for i in range(xx,xx+ww)),(name,xx,yy)
    assert len(set(pixel(x,y) for y in range(64) for x in range(64)))>20,name
    return pixel
for name in ['woody','jessie']:
    hat=load_skin(name);bare=load_skin(name+'_hatless')
    assert all(hat(x,y)==bare(x,y) for y in range(64) for x in range(64) if not(x>=32 and y<16)),name
    assert any(hat(x,y)!=bare(x,y) for y in range(16) for x in range(32,64)),name
    assert any(hat(x,y)[3]==0 for y in range(16) for x in range(32,64)),name
assert all(x.exists() for x in [folder/'woody.png',folder/'jessie.png'])
pet=(root/'src/main/java/uk/bendiebuildstudios/partygames/PartyNpcPet.java').read_text()
mania=(root/'src/main/java/uk/bendiebuildstudios/partygames/PartyToyMania.java').read_text()
assert 'if(cached!=null)return cached;' in pet and 'return fallbackSkin();' in pet
assert 'rideCharacterTexture(role)' in mania and '"_hatless"' in mania
print('Toy Story Mania skin resources: both complete WIDE 64x64 base UVs, outer layers and hatless variants verified.')
PY
