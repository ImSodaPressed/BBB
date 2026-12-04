# Draws the astronaut muscle figures; paste grids.json into MuscleFigures.kt. Writes grids.json + preview.png here.
from PIL import Image, ImageDraw
import json
W,H=33,66
C=16
CODES=".kreCSULWBTFAGQHVnscsuawbtfagqhv"
# lowercase = detail line inside a muscle (darker shade of the same muscle)
CODES=".krenyo"+"CSULWBTFAGQHV"+"csulwbtfagqhv"
CODES=CODES.replace(" ","")
idx={c:i for i,c in enumerate(CODES)}
def M(x,y): return (2*C-x,y)
def poly(d,pts,ch,sym=True):
    d.polygon(pts,fill=idx[ch])
    if sym: d.polygon([M(*p) for p in pts],fill=idx[ch])
def ell(d,box,ch,sym=True):
    d.ellipse(box,fill=idx[ch])
    if sym:
        x0,y0,x1,y1=box; d.ellipse((2*C-x1,y0,2*C-x0,y1),fill=idx[ch])
def line(d,pts,ch,sym=True):
    d.line(pts,fill=idx[ch])
    if sym: d.line([M(*p) for p in pts],fill=idx[ch])

def head(d,back):
    ell(d,(10,0,22,12),'k',False)                                   # helmet
    if back:
        d.rectangle((14,3,18,5),fill=idx['n'])                       # vent
        d.point([(16,8)],fill=idx['n'])
    else:
        ell(d,(12,3,20,10),'e',False)                                # visor
        d.point([(14,4),(13,5),(14,5)],fill=idx['y'])                # glint
    d.line([(11,11),(21,11)],fill=idx['r'])                          # helmet ring
    d.rectangle((13,12,19,13),fill=idx['n'])                         # neck collar

def arms(d,upper):
    ell(d,(4,13,11,22),'S')                                         # deltoid
    ell(d,(4,21,9,30),upper)                                        # biceps / triceps
    poly(d,[(4,30),(9,30),(8,38),(4,38),(3,34)],'F')                # forearm
    line(d,[(6,31),(5,36)],'f')
    ell(d,(3,38,8,43),'k')                                          # glove
    line(d,[(3,38),(8,38)],'r')                                      # cuff

def front():
    im=Image.new('P',(W,H),0); d=ImageDraw.Draw(im)
    head(d,False)
    poly(d,[(14,11),(12,13),(9,14),(14,14)],'U')                    # traps
    arms(d,'B')
    line(d,[(6,23),(7,28)],'b')
    poly(d,[(10,14),(16,14),(16,21),(13,22),(10,20),(9,17)],'C')    # pecs
    line(d,[(16,14),(16,21)],'c',False)
    line(d,[(10,20),(13,22),(16,22)],'c')
    poly(d,[(12,23),(16,23),(16,34),(13,35),(12,33)],'A')           # abs
    poly(d,[(10,21),(12,22),(12,34),(11,33),(10,27)],'A')           # obliques
    line(d,[(16,23),(16,34)],'a',False)
    for y in (26,29,32): line(d,[(13,y),(15,y)],'a')
    line(d,[(12,23),(12,33)],'a')
    poly(d,[(10,34),(16,35),(16,41),(10,41)],'n')                   # suit hips
    line(d,[(10,35),(16,36)],'r')                                    # belt
    d.point([(16,36)],fill=idx['y'])
    poly(d,[(10,41),(15,41),(15,47),(15,53),(12,53),(10,47)],'Q')   # quads
    line(d,[(11,43),(13,48),(14,52)],'q')
    ell(d,(11,52,15,56),'k')                                        # knee
    poly(d,[(10,56),(15,56),(15,60),(14,63),(12,63),(11,60)],'V')   # lower leg
    line(d,[(13,57),(13,61)],'v')
    poly(d,[(10,62),(15,62),(15,65),(9,65)],'o')                    # moon boots
    return im

def back():
    im=Image.new('P',(W,H),0); d=ImageDraw.Draw(im)
    head(d,True)
    arms(d,'T')
    line(d,[(6,23),(6,28)],'t')
    poly(d,[(10,17),(13,20),(16,28),(15,32),(12,32),(10,26),(9,20)],'L')  # lats
    poly(d,[(16,10),(16,27),(13,21),(9,15),(13,12)],'U')                  # traps / upper back
    line(d,[(16,11),(16,26)],'u',False)
    line(d,[(11,16),(14,19)],'u')
    poly(d,[(13,28),(16,27),(16,35),(12,35),(12,32)],'W')                 # lower back
    line(d,[(16,28),(16,34)],'w',False)
    poly(d,[(10,30),(12,32),(12,35),(10,35)],'A')                         # obliques
    ell(d,(10,34,16,43),'G')                                              # glutes
    line(d,[(16,35),(16,42)],'g',False)
    poly(d,[(10,43),(15,43),(15,47),(15,53),(12,53),(10,47)],'H')         # hamstrings
    line(d,[(13,44),(13,52)],'h')
    d.rectangle((11,53,15,54),fill=idx['k']); d.rectangle((17,53,21,54),fill=idx['k'])
    ell(d,(10,54,15,62),'V')                                              # calves
    line(d,[(12,55),(12,59)],'v')
    poly(d,[(10,61),(15,61),(15,65),(9,65)],'o')
    return im

def grid(im):
    px=im.load(); return ["".join(CODES[px[x,y]] for x in range(W)) for y in range(H)]

F,B=grid(front()),grid(back())
json.dump({"front":F,"back":B},open('grids.json','w'))
col={'k':'E8ECF5','r':'8A93B8','e':'1B2A5E','y':'BFE6FF','n':'8E96B0','o':'C9CEDD'}
heat=[(0,'3A4064'),(0.5,'4FB3BF'),(4,'F2D35B'),(10,'F08A3C'),(20,'E2445C')]
def hc(v): return [c for t,c in heat if v>=t][-1]
def dark(h): 
    r,g,b=(int(h[i:i+2],16) for i in (0,2,4)); return '%02X%02X%02X'%(int(r*.72),int(g*.72),int(b*.72))
sets={'C':12,'S':7,'B':3,'T':6,'A':0,'Q':22,'G':10,'H':4,'U':5,'L':9,'W':2,'F':1,'V':0}
def colour(ch):
    if ch in sets: return hc(sets[ch])
    if ch.upper() in sets and ch.islower(): return dark(hc(sets[ch.upper()]))
    return col.get(ch)
def mus(ch): return ch.upper() if ch.upper() in sets else None
P=8; img=Image.new('RGB',(W*P*2+30,H*P+20),(0x17,0x1B,0x36)); dr=ImageDraw.Draw(img)
for ox,g in ((10,F),(W*P+20,B)):
    for y,row in enumerate(g):
        for x,ch in enumerate(row):
            c=colour(ch)
            if c: dr.rectangle([ox+x*P,10+y*P,ox+x*P+P-1,10+y*P+P-1],fill='#'+c)
    for y,row in enumerate(g):
        for x,ch in enumerate(row):
            m=mus(ch)
            if not m: continue
            r=mus(row[x+1]) if x+1<W else None
            if r and r!=m: dr.rectangle([ox+(x+1)*P-1,10+y*P,ox+(x+1)*P,10+y*P+P-1],fill='#0D1024')
            b=mus(g[y+1][x]) if y+1<H else None
            if b and b!=m: dr.rectangle([ox+x*P,10+(y+1)*P-1,ox+x*P+P-1,10+(y+1)*P],fill='#0D1024')
img.save('preview.png')
print(CODES)
