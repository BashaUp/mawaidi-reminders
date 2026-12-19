#!/usr/bin/env python3
"""Generate simple non-musical alarm tones tone4..tone12 (no melodies/music).
Outputs WAV; convert to OGG for the APK: ffmpeg -i toneN.wav -c:a libvorbis -q:a 3 toneN.ogg"""
import math, random, struct, wave, os

SR = 22050
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "app/res/raw")
random.seed(42)

def save(name, samples):
    samples = [max(-1.0, min(1.0, s)) for s in samples]
    path = os.path.join(OUT, name)
    with wave.open(path, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", int(s * 30000)) for s in samples))
    print(name, round(len(samples)/SR, 2), "s", os.path.getsize(path))

def tone(freq, dur, vol=0.7, kind="sine", attack=0.005, decay=None):
    n = int(SR*dur); out=[]
    for i in range(n):
        t=i/SR; ph=2*math.pi*freq*t
        if kind=="sine": v=math.sin(ph)
        elif kind=="square": v=0.6 if math.sin(ph)>=0 else -0.6
        elif kind=="bell": v=math.sin(ph)+0.45*math.sin(2.76*ph)+0.22*math.sin(5.4*ph)
        elif kind=="dual": v=0.6*math.sin(ph)+0.6*math.sin(2*math.pi*1209*t)
        else: v=math.sin(ph)
        env=min(1.0, i/(SR*attack)) if attack else 1.0
        if decay: env*=math.exp(-t/decay)
        # short fade out to avoid clicks
        fade=min(1.0,(n-i)/(SR*0.01))
        out.append(vol*env*fade*v)
    return out

def silence(dur): return [0.0]*int(SR*dur)
def seq(*parts):
    out=[]
    for p in parts: out+=p
    return out

# tone4 classic alarm: rapid same-pitch beeps
save("tone4.wav", seq(*[seq(tone(1568,0.12,0.65,"square"),silence(0.08)) for _ in range(8)]))
# tone5 repeated bell strikes, same pitch
save("tone5.wav", seq(*[seq(tone(1318,0.45,0.55,"bell",decay=0.16),silence(0.12)) for _ in range(4)]))
# tone6 electronic alert: short square beeps in groups
save("tone6.wav", seq(*[seq(tone(2093,0.09,0.55,"square"),silence(0.07),
                            tone(2093,0.09,0.55,"square"),silence(0.28)) for _ in range(3)]))
# tone7 strong alert: alternating two-tone warning (not a melody)
parts=[]
for _ in range(6):
    parts += [tone(880,0.16,0.8,"square"), tone(1175,0.16,0.8,"square")]
save("tone7.wav", seq(*parts))
# tone8 telephone ring: dual-tone bursts
save("tone8.wav", seq(tone(440,0.7,0.5,"dual"),silence(0.25),tone(440,0.7,0.5,"dual"),silence(0.2)))
# tone9 knocks: filtered noise thumps
def knock():
    n=int(SR*0.14); out=[]; lp=0.0
    for i in range(n):
        t=i/SR; noise=random.uniform(-1,1)
        lp += 0.08*(noise-lp)
        out.append(1.6*lp*math.exp(-t/0.035)+0.5*math.sin(2*math.pi*110*t)*math.exp(-t/0.05))
    return out
save("tone9.wav", seq(knock(),silence(0.16),knock(),silence(0.16),knock(),silence(0.35),knock(),silence(0.16),knock()))
# tone10 light whistle: single pitch with vibrato, two blows
def whistle(dur):
    n=int(SR*dur); out=[]; phase=0.0
    for i in range(n):
        t=i/SR; f=2200+60*math.sin(2*math.pi*18*t); phase+=2*math.pi*f/SR
        env=min(1.0,i/(SR*0.03))*min(1.0,(n-i)/(SR*0.04))
        out.append(0.45*env*(math.sin(phase)+0.25*math.sin(2*phase)))
    return out
save("tone10.wav", seq(whistle(0.45),silence(0.18),whistle(0.65)))
# tone11 school bell: metallic repeated strikes same pitch, faster
save("tone11.wav", seq(*[seq(tone(1760,0.28,0.5,"bell",decay=0.09),silence(0.05)) for _ in range(7)]))
# tone12 rising-volume pulses: same pitch, volume increases (no melody)
parts=[]
for v in (0.18,0.32,0.48,0.66,0.85):
    parts += [tone(1046,0.22,v,"sine",attack=0.02), silence(0.12)]
save("tone12.wav", seq(*parts))
