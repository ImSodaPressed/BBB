import numpy as np, subprocess, scipy.io.wavfile as wf
from scipy.signal import butter, sosfilt, lfilter
SR=44100
rng=np.random.default_rng(3)
def T(d): return np.arange(int(SR*d))/SR
def note(m): return 440*2**((m-69)/12)
def lp_var(x, cut):  # time-varying one-pole lowpass
    y=np.zeros_like(x); a=np.exp(-2*np.pi*cut/SR); prev=0.0
    for i in range(len(x)):
        prev=(1-a[i])*x[i]+a[i]*prev; y[i]=prev
    return y
def brass(f, d, vel=1.0, bright=1.0, vib=True):
    n=int(SR*d); t=T(d)
    att=min(0.04,d*0.3)
    env=np.minimum(1,t/att)*np.where(t>d-0.06, np.clip((d-t)/0.06,0,1),1)
    env*= (1-0.15*np.minimum(1,t/0.25))
    fv=f*(1+(0.004*np.sin(2*np.pi*5.5*t)*np.minimum(1,t/0.25) if vib else 0))
    # slight pitch scoop at attack (bugle lip)
    fv=fv*(1-0.02*np.exp(-t/0.02))
    ph=np.cumsum(fv)/SR
    saw=2*(ph%1)-1
    cut=(400+ 3200*bright*vel*np.minimum(1,t/att)*(0.7+0.3*env))
    y=lp_var(saw,cut)
    y+=0.02*rng.standard_normal(n)*np.exp(-t/0.03)
    return y*env*vel
def snare(d=0.12, vel=1.0):
    t=T(d); n=rng.standard_normal(len(t))
    sos=butter(2,[1500,8000],btype='band',fs=SR,output='sos')
    return (sosfilt(sos,n)*np.exp(-t/0.05)*1.5+np.sin(2*np.pi*190*t)*np.exp(-t/0.03)*0.6)*vel
def kick(d=0.3,vel=1.0):
    t=T(d); f=50+80*np.exp(-t/0.04)
    return np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-t/0.12)*vel
def cymbal(d=1.5,vel=1.0):
    t=T(d); n=rng.standard_normal(len(t)); sos=butter(2,4000,btype='high',fs=SR,output='sos')
    return sosfilt(sos,n)*np.exp(-t/0.5)*vel*0.6
def bell(f,d=1.5,vel=1.0):
    t=T(d); return sum(a*np.sin(2*np.pi*f*r*t)*np.exp(-t/(dc)) for r,a,dc in [(1,1,.8),(2.76,.5,.4),(5.4,.25,.2),(8.9,.1,.1)])*vel
def place(buf,s,at):
    i=int(at*SR); j=min(len(buf),i+len(s)); buf[i:j]+=s[:j-i]
def room(x, mix=0.25, dec=1.2):
    t=T(dec); ir=rng.standard_normal(len(t))*np.exp(-t*6/dec)
    sos=butter(1,3000,fs=SR,output='sos'); ir=sosfilt(sos,ir)
    w=np.convolve(x,ir)[:len(x)]; w/=np.max(np.abs(w))+1e-9
    return x/np.max(np.abs(x))*(1-mix)+w*mix
def out(name,x):
    x=x/np.max(np.abs(x))*0.9
    wf.write(f"build/sfx/{name}.wav",SR,(x*32767).astype(np.int16))
    subprocess.run(["ffmpeg","-y","-loglevel","error","-i",f"build/sfx/{name}.wav","-b:a","160k",f"build/sfx/{name}.mp3"])
# bugle harmonics in Bb: Bb3(58) F4(65) Bb4(70) D5(74) F5(77)
G,c,e,g,C=55,60,64,67,72  # C bugle: G3 C4 E4 G4 C5 (transpose up a 4th later)
up=5
def seq(buf, notes, start, bright=1.0, vel=1.0, legato=0.92):
    at=start
    for m,d in notes:
        if m is not None: place(buf, brass(note(m+up),d*legato,vel,bright), at)
        at+=d
    return at

# 1 Bugle Call: original short call on bugle notes
b=np.zeros(SR*4)
seq(b,[(c,.15),(e,.15),(g,.3),(e,.15),(g,.15),(C,.3),(None,.08),(g,.15),(C,.9)],0.05,1.1)
out("1 Bugle Call",room(b,0.3,1.6))

# 2 Drumroll Salute: snare roll crescendo, cymbal + brass chord hit
b=np.zeros(int(SR*4.2))
n=40
for i in range(n):
    place(b, snare(0.09,0.25+0.75*i/n), 0.02+i*0.04)
hit=1.7
place(b,cymbal(2.0,1.0),hit); place(b,kick(0.4,1.2),hit)
for m in [c,e,g,C]:
    place(b,brass(note(m+up),1.8,0.8,1.2),hit)
out("2 Drumroll Salute",room(b,0.25,1.8))

# 3 Brass Fanfare: harmonized trumpet trio, rising
b=np.zeros(int(SR*4))
mel=[(67,.12),(67,.12),(67,.12),(72,.45),(None,.05),(71,.12),(72,.12),(76,1.1)]
har=[(64,.12),(64,.12),(64,.12),(67,.45),(None,.05),(67,.12),(67,.12),(72,1.1)]
bas=[(60,.12),(60,.12),(60,.12),(60,.45),(None,.05),(55,.12),(55,.12),(48,1.1)]
seq(b,mel,0.05,1.2,0.9); seq(b,har,0.05,1.0,0.6); 
at=0.05
for m,d in bas:
    if m: place(b,brass(note(m),d*0.92,0.7,0.6),at)
    at+=d
place(b,kick(0.5,1.0),0.05+0.36); place(b,cymbal(1.5,0.6),0.05+1.01)
out("3 Brass Fanfare",room(b,0.3,1.8))

# 4 Medal Ceremony: two snare taps, then slow noble brass line + bell
b=np.zeros(int(SR*4.5))
place(b,snare(0.12,1),0.05); place(b,snare(0.12,1),0.3)
seq(b,[(c,.5),(g,.25),(C,.25),(e+12-12,.0)],0.6,0.8,0.9)  # c g C
for m in [c,e,g]:
    place(b,brass(note(m+up),1.6,0.6,0.8),1.6)
place(b,brass(note(C+up),1.6,0.8,1.0),1.6)
place(b,bell(note(84+up),2.5,0.35),1.6)
out("4 Medal Ceremony",room(b,0.35,2.2))

# 5 8-Bit Bugle: chiptune square version of a bugle call
def sq(f,d,duty=0.25):
    ph=np.cumsum(np.full(int(SR*d),f))/SR; e=np.ones(int(SR*d)); r=int(0.02*SR); e[-r:]=np.linspace(1,0,r)
    return np.where(ph%1<duty,1.,-1.)*e
b=np.zeros(int(SR*3))
at=0.02
for m,d in [(c,.1),(e,.1),(g,.1),(None,.04),(g,.1),(None,.04),(g,.1),(e,.1),(g,.1),(C,.6)]:
    if m: place(b,sq(note(m+up+12),d*0.9)*0.3,at); place(b,sq(note(m+up),d*0.9,0.5)*0.2,at)
    at+=d
for i in range(4):
    t=T(0.06); place(b,rng.standard_normal(len(t))*np.exp(-t/0.02)*0.3,0.02+i*0.27)
out("5 8-Bit Bugle",b)

# 6 March Cadence: snare cadence + bass drum, brass stab at end
b=np.zeros(int(SR*3.6))
pat=[(0,1),(0.125,.5),(0.1875,.5),(0.25,1),(0.5,1),(0.625,.5),(0.6875,.5),(0.75,1),(0.875,.6)]
bpm_beat=0.5
for bar in range(2):
    for p,v in pat: place(b,snare(0.1,v),0.05+bar*1.0+p*1.0)
    place(b,kick(0.3,1),0.05+bar*1.0); place(b,kick(0.3,0.8),0.05+bar*1.0+0.5)
hit=2.1
place(b,kick(0.5,1.3),hit); place(b,cymbal(1.4,0.8),hit)
for m in [c,g,C,e+12]: place(b,brass(note(m+up),0.25,0.9,1.3),hit)
for m in [c,g,C,e+12]: place(b,brass(note(m+up+0),1.0,0.9,1.3),hit+0.35)
out("6 March Cadence",room(b,0.25,1.5))
