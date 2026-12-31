import sys,json,math,io,hashlib,base64,subprocess
import numpy as np
from fractions import Fraction
RATE=24000; BPM=120; LEAD=2.0; BARS=24; DURATION=51.2
NOTES=[55,57,59,60,62,64,65,67,69]
CHORDS=[
(48,[60,64,67,69],[0,1,3,5,7,8]),
(52,[55,59,62,64],[0,2,4,5,7]),
(53,[60,64,65,69],[1,3,5,6,8]),
(55,[55,59,62,65],[0,2,4,6,7]),
(57,[60,64,67,69],[1,3,5,7,8]),
(50,[57,62,64,65],[1,4,5,6,8]),
(55,[55,59,62,65],[0,2,4,6,7]),
(48,[60,64,67,69],[0,1,3,5,7,8])]
RNG=np.random.default_rng(147829)
events=[]
# Original 24-bar keyboard exercise. Each movement is independently generated
# from chord tones and varying rhythmic motifs, not sampled or quoted music.
for bar in range(BARS):
    root,chord,tones=CHORDS[(bar+bar//8*3)%len(CHORDS)]
    pattern=[0,.5,1,1.5,2,2.5,3,3.5]
    if bar%4==1: pattern=[0,.5,1,1.75,2,2.5,3,3.75]
    if bar%4==2: pattern=[0,.5,1,1.5,2,2.75,3,3.5]
    if bar%4==3: pattern=[0,.5,1,1.25,2,2.5,3,3.25]
    if bar in (7,15,23): pattern=[0,.5,1,1.5,2,2.75,3]
    prev=None
    for off in pattern:
        choices=[v for v in tones if v!=prev]
        if off%1 != 0 and RNG.random()<.37:
            near=[v for v in range(9) if prev is not None and abs(v-prev)<=2 and v!=prev]
            if near: choices=near
        lane=int(RNG.choice(choices));prev=lane
        t=round((LEAD+bar*2+off*.5)*1000)
        dur=.20 if off%1 else .31
        events.append((t,lane,dur, off in (0,2), off%1==0 or (off==1.5 and bar%3==0)))
        if bar>=8 and bar%3==2 and off in (2,3):
            partner=min(tones,key=lambda v: abs(v-lane) if abs(v-lane)>=2 else 99)
            if partner!=lane: events.append((t,partner,.30,False,False))
events.sort(key=lambda v:(v[0],v[1]))
chart={'id':'starter','title':'Neon Steps','bpm':BPM,'durationMs':round(DURATION*1000),'audio':'events/rhythm_neon_steps',
       'charts':{d:[{'ms':t,'lane':l} for t,l,dur,easy,normal in events if d=='hard' or (d=='easy' and easy) or (d=='normal' and normal)] for d in ('easy','normal','hard')}}
if sys.argv[1]=='json':
 print(json.dumps(chart,separators=(',',':')));sys.exit()
if sys.argv[1]=='stats':
 print(json.dumps({'duration_ms':chart['durationMs'],'counts':{k:len(v) for k,v in chart['charts'].items()},'first_ms':events[0][0],'last_ms':events[-1][0],'lanes':sorted(set(x[1] for x in events))}));sys.exit()
# Synthesize only this original score. Backing parts intentionally carry no
# borrowed melody. Melody guide is slightly quieter than bass/drums.
buf=np.zeros(int(DURATION*RATE),dtype=np.float64)
rng=np.random.default_rng(24681)
def hz(note):return 440*2**((note-69)/12)
def add(t,a):
 i=int(round(t*RATE));end=min(len(buf),i+len(a));buf[i:end]+=a[:end-i]
def tone(t,note,length,volume,kind):
 tt=np.arange(round(length*RATE))/RATE;f=hz(note)
 if kind=='bass':
  env=np.minimum(1,tt/.009)*np.exp(-tt*3.4);sig=np.sin(2*np.pi*f*tt)+.18*np.sin(4*np.pi*f*tt)
 elif kind=='pad':
  env=np.minimum(1,tt/.085)*np.minimum(1,(length-tt)/.22);sig=np.sin(2*np.pi*f*tt)+.28*np.sin(2*np.pi*f*1.001*tt)+.14*np.sin(4*np.pi*f*tt)
 else:
  env=np.minimum(1,tt/.005)*np.exp(-tt*8.1);sig=np.sin(2*np.pi*f*tt)+.42*np.sin(4*np.pi*f*1.0008*tt)+.17*np.sin(6*np.pi*f*tt)
 env*=np.minimum(1,(length-tt)/.025)
 add(t,sig*env*volume)
def kick(t,vol):
 tt=np.arange(int(.18*RATE))/RATE
 phase=2*np.pi*(46*tt+44*(1-np.exp(-tt*32))/32)
 add(t,np.sin(phase)*np.exp(-tt*23)*vol)
def snare(t,vol):
 tt=np.arange(int(.12*RATE))/RATE
 n=rng.normal(0,1,len(tt));n=np.concatenate(([0],np.diff(n)))*.35
 add(t,(n+.25*np.sin(2*np.pi*165*tt))*np.exp(-tt*31)*vol)
def hat(t,vol):
 tt=np.arange(int(.075*RATE))/RATE
 n=rng.normal(0,1,len(tt));n=np.concatenate(([0],np.diff(n)))*.28
 add(t,n*np.exp(-tt*65)*vol)
# Four quiet intro metronome hits.
for beat in range(4):
 hat(beat*.5,.085 if beat%4==0 else .05)
for bar in range(BARS):
 root,chord,tones=CHORDS[(bar+bar//8*3)%len(CHORDS)]; t=LEAD+bar*2
 for note in chord:tone(t,note-12 if note>66 else note,1.96,.028,'pad')
 for pos,nt in [(0,root),(1.0,root+12 if bar%2 else root+7),(1.5,root)]:
  tone(t+pos,nt,.45,.115,'bass')
 for pos in [0,1.0]+([.75] if bar%4==3 else []):kick(t+pos,.22)
 for pos in [.5,1.5]:snare(t+pos,.17)
 for k in range(8):hat(t+k*.25,.055 if k%2 else .035)
for ms,l,length,easy,norm in events:
 tone(ms/1000,NOTES[l],max(.27,length+.10),.12 if easy else .09,'piano')
# Bounded tail and normalization leave headroom for server note sounds.
fade=np.minimum(1,np.arange(len(buf))/int(.03*RATE))*np.minimum(1,(len(buf)-np.arange(len(buf)))/int(.38*RATE))
buf*=fade
buf=np.tanh(buf*1.5)
peak=max(.01,np.max(abs(buf)));buf=buf/peak*.77
raw=(buf*32767).astype('<i2').tobytes()
proc=subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-f','s16le','-ar',str(RATE),'-ac','1','-i','pipe:0','-map_metadata','-1','-c:a','libvorbis','-q:a','2','-fflags','+bitexact','-flags:a','+bitexact','-f','ogg','pipe:1'],input=raw,stdout=subprocess.PIPE,check=True)
ogg=proc.stdout
if sys.argv[1]=='info':
 decoded=subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-i','pipe:0','-f','s16le','-ar',str(RATE),'-ac','1','pipe:1'],input=ogg,stdout=subprocess.PIPE,check=True).stdout
 print(json.dumps({'bytes':len(ogg),'sha256':hashlib.sha256(ogg).hexdigest(),'gitsha':hashlib.sha1(('blob %d\\0'%len(ogg)).replace('\\0','\x00').encode()+ogg).hexdigest(),'decoded_frames':len(decoded)//2,'total_ms':len(decoded)*500/RATE,'max_pcm':int(np.max(np.abs(np.frombuffer(decoded,dtype='<i2').astype(np.int32))))}))
else:
 i=int(sys.argv[2]);k=32768
 print(base64.b64encode(ogg[i*k:(i+1)*k]).decode())
