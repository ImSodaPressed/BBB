import numpy as np, subprocess, scipy.io.wavfile as wf
SR=44100
def t(d): return np.arange(int(SR*d))/SR
def env(n, a=0.005, r=0.08):
    e=np.ones(n); A=int(SR*a); R=int(SR*r)
    if A: e[:A]=np.linspace(0,1,A)
    if R: e[-R:]*=np.linspace(1,0,R)
    return e
def sq(f, d, duty=0.5):
    ph=np.cumsum(np.full(int(SR*d), f) if np.isscalar(f) else f)/SR
    return np.where((ph%1)<duty,1.0,-1.0)
def tri(f,d):
    ph=(np.cumsum(np.full(int(SR*d), f) if np.isscalar(f) else f)/SR)%1
    return 4*np.abs(ph-0.5)-1
def sine(f,d):
    return np.sin(2*np.pi*np.cumsum(np.full(int(SR*d), f) if np.isscalar(f) else f)/SR)
def place(buf, sig, at):
    i=int(at*SR); buf[i:i+len(sig)]+=sig[:len(buf)-i]
def echo(x, delay=0.18, fb=0.4, n=5):
    y=x.copy(); D=int(delay*SR)
    for k in range(1,n):
        y[k*D:]+=x[:len(x)-k*D]*fb**k
    return y
def verb(x, decay=1.2):
    ir=np.random.default_rng(1).standard_normal(int(SR*decay))*np.exp(-t(decay)*5/decay)
    y=np.convolve(x, ir*0.02)[:len(x)]
    return x+y
def note(m): return 440*2**((m-69)/12)
def out(name, x):
    x=x/np.max(np.abs(x))*0.85
    wf.write(f"{name}.wav", SR, (x*32767).astype(np.int16))
    subprocess.run(["ffmpeg","-y","-loglevel","error","-i",f"{name}.wav","-b:a","128k",f"{name}.mp3"])

# 1 Docking Chime: soft triangle arpeggio, echo, twice
b=np.zeros(SR*3)
for rep in range(2):
    for i,m in enumerate([72,76,79,84]):
        d=0.22; place(b, tri(note(m),d)*env(int(SR*d),0.005,0.15)*0.6, rep*1.2+i*0.12)
out("1 Docking Chime", echo(b,0.16,0.35))

# 2 Red Alert: rising square whoops x3
b=np.zeros(int(SR*2.8))
for k in range(3):
    d=0.6; f=np.linspace(300,900,int(SR*d))**1
    place(b, sq(f,d,0.5)*env(int(SR*d),0.01,0.05)*0.35, k*0.85)
out("2 Red Alert", b)

# 3 Mission Control: quindar-like beeps then 8-bit "go"
b=np.zeros(int(SR*2.6))
for k in range(3):
    d=0.15; place(b, sine(2525,d)*env(int(SR*d),0.003,0.02)*0.5, k*0.35)
d=0.6; place(b, (sq(note(76),d,0.25)*0.25+sq(note(83),d,0.25)*0.2)*env(int(SR*d),0.005,0.3), 1.2)
out("3 Mission Control", b)

# 4 Sonar Ping: deep pings with long tail
b=np.zeros(int(SR*3.2))
for k,f in enumerate([1200,1200]):
    d=1.2; x=sine(f,d)*np.exp(-t(d)*4)+0.3*sine(f*2.01,d)*np.exp(-t(d)*7)
    place(b, x*env(len(x),0.002,0.05), k*1.1)
out("4 Sonar Ping", verb(echo(b,0.3,0.3,4),1.5))

# 5 Level Up: 8-bit chiptune jingle
b=np.zeros(int(SR*2.2))
seq=[(67,.09),(72,.09),(76,.09),(79,.09),(84,.09),(79,.09),(84,.45)]
at=0
for m,d in seq:
    place(b, sq(note(m),d,0.125)*env(int(SR*d),0.002,0.02)*0.3, at)
    place(b, tri(note(m-24),d)*env(int(SR*d),0.002,0.02)*0.4, at); at+=d
out("5 Level Up", echo(b,0.12,0.25,3))

# 6 Warp Ready: charge-up sweep + sparkle chord
b=np.zeros(int(SR*3))
d=1.3; f=200*np.exp(np.linspace(0,np.log(8),int(SR*d)))
vib=1+0.02*np.sin(2*np.pi*12*t(d))
place(b, sq(f*vib,d,0.5)*np.linspace(0.05,0.35,int(SR*d)), 0)
d=1.2
for m in [72,76,79,84,88]:
    place(b, tri(note(m),d)*np.exp(-t(d)*2.5)*0.25, 1.3)
for k in range(8):
    dd=0.05; place(b, sine(note(96+(k*5)%12),dd)*env(int(SR*dd),0.001,0.02)*0.2, 1.35+k*0.07)
out("6 Warp Ready", echo(b,0.15,0.3))

# 7 Alien Signal: theremin wobble
b=np.zeros(int(SR*2.8))
d=2.4; f=note(76)*(1+0.06*np.sin(2*np.pi*6*t(d)))*(1+0.25*np.sin(2*np.pi*0.8*t(d)))
place(b, (sine(f,d)+0.3*sine(f*2,d))*env(int(SR*d),0.15,0.6)*0.5, 0.1)
out("7 Alien Signal", verb(b,1.0))
