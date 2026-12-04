"""Reference renderer for exercise demos (ported 1:1 to Kotlin in ExerciseDemo.kt)."""
import math, sys
from PIL import Image, ImageDraw
sys.path.insert(0, '/home/claude/motion')
from motions import M, L, STAND

G = 160; SCALE = 100.0
U = G / 64.0   # prop offsets were designed on a 64 grid
SUIT=(232,236,245); FAR=(150,156,180); VISOR=(27,42,94); GLINT=(191,230,255); PROP=(110,118,160); METAL=(70,76,110)
HOT=(240,96,46); WARM=(181,65,58)
W = dict(torso=13, upper=7, fore=6, thigh=9.5, shin=7.5, foot=5)
BOOT=(201,206,221); GLOVE=(201,206,221); BELT=(142,150,176)

def dirv(a): r = math.radians(a); return (math.sin(r), math.cos(r))
def add(p, a, l): v = dirv(a); return (p[0]+v[0]*l, p[1]+v[1]*l)

def lerp_pose(a, b, t):
    keys = set(a) | set(b)
    out = {}
    for k in keys:
        va = a.get(k, a.get(k.rstrip('2'), STAND.get(k.rstrip('2'), 0)) if k.endswith('2') else STAND.get(k, 0))
        vb = b.get(k, b.get(k.rstrip('2'), STAND.get(k.rstrip('2'), 0)) if k.endswith('2') else STAND.get(k, 0))
        out[k] = va + (vb - va) * t
    return out

def joints(p, view):
    g = lambda k: p.get(k, p.get(k[:-1], 0)) if k.endswith('2') else p.get(k, STAND.get(k, 0))
    hip = (0.0, 0.0)
    sh = add(hip, g('torso'), L['torso']); sh = (sh[0], sh[1] - p.get('shrug', 0))
    head = add(sh, g('torso'), L['neck'] + L['head'])
    j = dict(hip=hip, shoulder=sh, head=head)
    if view == 'front':
        sw, hw = .085, .055
        for side, sgn in (('', 1), ('2', -1)):
            s0 = (sw*sgn, sh[1]); h0 = (hw*sgn, 0.0)
            e = add((0,0), g('upper'), L['upper']); w = add(e, g('fore'), L['fore'])
            k = add((0,0), g('thigh'), L['thigh']); a = add(k, g('shin'), L['shin'])
            j['shoulder'+side] = s0; j['hip'+side] = h0
            j['elbow'+side] = (s0[0]+e[0]*sgn, s0[1]+e[1]); j['hand'+side] = (s0[0]+w[0]*sgn, s0[1]+w[1])
            j['knee'+side] = (h0[0]+k[0]*sgn, h0[1]+k[1]); j['ankle'+side] = (h0[0]+a[0]*sgn, h0[1]+a[1])
            j['toe'+side] = (j['ankle'+side][0]+.03*sgn, j['ankle'+side][1])
        j['head'] = (0.0, sh[1] - L['neck'] - L['head'])
        return j
    j['elbow'] = add(sh, g('upper'), L['upper']); j['hand'] = add(j['elbow'], g('fore'), L['fore'])
    j['elbow2'] = add(sh, g('upper2'), L['upper']); j['hand2'] = add(j['elbow2'], g('fore2'), L['fore'])
    j['knee'] = add(hip, g('thigh'), L['thigh']); j['ankle'] = add(j['knee'], g('shin'), L['shin']); j['toe'] = add(j['ankle'], g('foot'), L['foot'])
    j['knee2'] = add(hip, g('thigh2'), L['thigh']); j['ankle2'] = add(j['knee2'], g('shin2'), L['shin']); j['toe2'] = add(j['ankle2'], g('foot2'), L['foot'])
    return j

def frame_joints(mo, i):
    """Joints of keyframe i with the anchor pinned to keyframe 0's anchor (plus dx/dy)."""
    base = joints(mo['frames'][0], mo['view'])[mo['anchor']]
    p = mo['frames'][i]; j = joints(p, mo['view']); a = j[mo['anchor']]
    sx, sy = base[0]-a[0]+p.get('dx',0), base[1]-a[1]+p.get('dy',0)
    return {k: (v[0]+sx, v[1]+sy) for k, v in j.items()}

def pose_at(mo, t):
    """t in [0,1) over one loop. Two keyframes ping-pong; more loop through in order."""
    fr = mo['frames']; n = len(fr)
    if n == 2:
        u = t*2 if t < .5 else 2 - t*2
        u = u*u*(3-2*u)
        return 0, 1, u
    x = t * n; i = int(x) % n; u = x - int(x); u = u*u*(3-2*u)
    return i, (i+1) % n, u

def joints_at(mo, t):
    i, k, u = pose_at(mo, t)
    a = frame_joints(mo, i); b = frame_joints(mo, k)
    # interpolate the pose (angles), then pin the anchor by interpolating anchor positions
    pa, pb = mo['frames'][i], mo['frames'][k]
    j = joints(lerp_pose(pa, pb, u), mo['view'])
    anc = (a[mo['anchor']][0]+(b[mo['anchor']][0]-a[mo['anchor']][0])*u, a[mo['anchor']][1]+(b[mo['anchor']][1]-a[mo['anchor']][1])*u)
    s = (anc[0]-j[mo['anchor']][0], anc[1]-j[mo['anchor']][1])
    return {kk: (v[0]+s[0], v[1]+s[1]) for kk, v in j.items()}

def bounds(mo):
    pts = [v for i in range(len(mo['frames'])) for v in frame_joints(mo, i).values()]
    xs=[p[0] for p in pts]; ys=[p[1] for p in pts]
    return min(xs)-.08, max(xs)+.08, min(ys)-.1, max(ys)

class Canvas:
    def __init__(s): s.g=[[None]*G for _ in range(G)]
    def px(s,x,y,c):
        x,y=int(math.floor(x)),int(math.floor(y))
        if 0<=x<G and 0<=y<G: s.g[y][x]=c
    def line(s,a,b,c,w):
        n=int(max(abs(b[0]-a[0]),abs(b[1]-a[1]))*2)+1
        for i in range(n+1):
            t=i/n; x=a[0]+(b[0]-a[0])*t; y=a[1]+(b[1]-a[1])*t
            r=w/2
            for yy in range(int(y-r)-1,int(y+r)+2):
                for xx in range(int(x-r)-1,int(x+r)+2):
                    if (xx+.5-x)**2+(yy+.5-y)**2<=r*r+.15: s.px(xx,yy,c)
    def disc(s,c,r,col):
        for yy in range(int(c[1]-r)-1,int(c[1]+r)+2):
            for xx in range(int(c[0]-r)-1,int(c[0]+r)+2):
                if (xx+.5-c[0])**2+(yy+.5-c[1])**2<=r*r: s.px(xx,yy,col)
    def rect(s,x0,y0,x1,y1,c):
        for yy in range(int(min(y0,y1)),int(max(y0,y1))+1):
            for xx in range(int(min(x0,x1)),int(max(x0,x1))+1): s.px(xx,yy,c)

def render(mo, t, work=None, equip='none'):
    face = mo['frames'][0].get('face', 1)
    """work: dict segment -> 'p' (primary) / 'h' (helper)."""
    work = work or {}
    x0,x1,y0,y1 = bounds(mo)
    sc = min(SCALE, (G-14)/max(x1-x0, .01), (G-14)/max(y1-y0, .01))
    ox = G/2 - (x0+x1)/2*sc; oy = G/2 - (y0+y1)/2*sc + 1
    S = lambda p: (p[0]*sc+ox, p[1]*sc+oy)
    f0 = {k: S(v) for k, v in frame_joints(mo, 0).items()}
    j = {k: S(v) for k, v in joints_at(mo, t).items()}
    floor = y1*sc+oy+3
    cv = Canvas(); pr = mo['props']
    col = lambda seg, base=SUIT: HOT if work.get(seg)=='p' else WARM if work.get(seg)=='h' else base
    far = lambda seg: tuple(int(c*.7) for c in col(seg, FAR)) if work.get(seg) else FAR
    # props behind the figure
    if any(p.startswith('floor') for p in pr) or any(p in pr for p in ('step','wall','wall_back','parallel_bars','bench_behind','bench_back','low_bar','seat','seat_recline','bench','bench_prone')):
        cv.rect(1, floor, G-2*U, floor, PROP)
    if 'bar' in pr: hy=f0['hand'][1]-1.5*U; cv.rect(4,hy,G-5*U,hy,METAL)
    if 'low_bar' in pr: h=f0['hand']; cv.rect(h[0]-4*U,h[1]-1*U,h[0]+4*U,h[1]-1*U,METAL); cv.rect(h[0]+4*U,h[1]-1*U,h[0]+4*U,floor,METAL)
    if 'parallel_bars' in pr: h=f0['hand']; cv.rect(h[0]-8*U,h[1]+1.5*U,h[0]+8*U,h[1]+1.5*U,METAL); cv.rect(h[0]-7*U,h[1]+1.5*U,h[0]-7*U,floor,METAL); cv.rect(h[0]+7*U,h[1]+1.5*U,h[0]+7*U,floor,METAL)
    if 'wall' in pr: x=min(v[0] for v in f0.values())-3*U; cv.rect(x,2,x+1*U,floor,PROP)
    if 'wall_back' in pr: x=min(v[0] for v in f0.values())-1.5*U; cv.rect(x-1*U,2,x,floor,PROP)
    if 'step' in pr: tt=f0['toe']; cv.rect(tt[0]-6*U,tt[1]+1.5*U,tt[0]+1*U,floor,PROP)
    if 'bench' in pr or 'bench_prone' in pr:
        a,b=f0['shoulder'],f0['hip']; y=max(a[1],b[1])+3.5*U; xa,xb=min(a[0],b[0])-2*U,max(a[0],b[0])+2*U
        cv.rect(xa,y,xb,y+1*U,METAL); cv.rect(xa+2*U,y+1*U,xa+2*U,floor,METAL); cv.rect(xb-2*U,y+1*U,xb-2*U,floor,METAL)
    if 'bench_back' in pr: a=f0['shoulder']; y=a[1]+3.5*U; cv.rect(a[0]-5*U,y,a[0]+2*U,y+1*U,METAL); cv.rect(a[0]-2*U,y+1*U,a[0]-2*U,floor,METAL)
    if 'bench_behind' in pr: h=f0['hand']; cv.rect(h[0]-7*U,h[1]+1.5*U,h[0]+2*U,h[1]+2.5*U,METAL); cv.rect(h[0]-5*U,h[1]+2.5*U,h[0]-5*U,floor,METAL)
    if 'seat' in pr: h=f0['hip']; cv.rect(h[0]-3*U,h[1]+3*U,h[0]+5*U,h[1]+4*U,METAL); cv.rect(h[0],h[1]+4*U,h[0]+1*U,floor,METAL)
    if 'seat_recline' in pr:
        h,s=f0['hip'],f0['shoulder']; cv.line((h[0]+1*U,h[1]+3*U),(s[0]+1*U,s[1]+3*U),METAL,2); cv.rect(h[0],h[1]+3*U,h[0]+1*U,floor,METAL)
    pulley=None
    if 'cable_high' in pr: pulley=(max(v[0] for v in f0.values())+5*U, 3*U)
    if 'cable_mid' in pr: pulley=(G-4*U, f0['shoulder'][1])
    if 'cable_low' in pr: pulley=(G-4*U, floor-2*U)
    # far limbs (side view)
    if mo['view']=='side':
        cv.line(j['hip'],j['knee2'],far('thigh'),W['thigh']); cv.line(j['knee2'],j['ankle2'],far('shin'),W['shin']); cv.line(j['ankle2'],j['toe2'],FAR,W['foot'])
        cv.line(j['shoulder'],j['elbow2'],far('upper'),W['upper']); cv.line(j['elbow2'],j['hand2'],far('fore'),W['fore']); cv.disc(j['hand2'],W['fore']/2+1,FAR)
        cv.disc(j['knee2'],W['shin']/2+.5,far('shin'))
    # body
    if mo['view']=='front':
        for sd in ('','2'):
            cv.line(j['hip'+sd],j['knee'+sd],col('thigh'),W['thigh']); cv.line(j['knee'+sd],j['ankle'+sd],col('shin'),W['shin']); cv.line(j['ankle'+sd],j['toe'+sd],SUIT,W['foot'])
        cv.line(((j['shoulder'][0]+j['shoulder2'][0])/2, j['shoulder'][1]+3), ((j['hip'][0]+j['hip2'][0])/2, j['hip'][1]-2), col('torso'), 17)
        cv.line(j['shoulder2'],j['shoulder'],col('torso'),8)
        for sd in ('','2'):
            cv.line(j['shoulder'+sd],j['elbow'+sd],col('upper'),W['upper']); cv.line(j['elbow'+sd],j['hand'+sd],col('fore'),W['fore'])
        hc=j['head']; cv.disc(hc,L['head']*sc+1,BELT); cv.disc(hc,L['head']*sc,SUIT); cv.disc((hc[0],hc[1]+1.5),L['head']*sc*.64,VISOR); cv.disc((hc[0]-2,hc[1]-.5),1.3,GLINT)
        for sd in ('','2'): cv.disc(j['hand'+sd],W['fore']/2+1,GLOVE); cv.disc(j['ankle'+sd],W['foot']/2+1.5,BOOT)
    else:
        cv.line(j['hip'],j['knee'],col('thigh'),W['thigh']); cv.disc(j['knee'],W['shin']/2+.5,col('shin'))
        cv.line(j['knee'],j['ankle'],col('shin'),W['shin']); cv.line(j['ankle'],j['toe'],BOOT,W['foot']); cv.disc(j['ankle'],W['foot']/2+1,BOOT)
        cv.line(j['hip'],j['shoulder'],col('torso'),W['torso'])
        # belt
        bx,by=j['hip']; tx,ty=j['shoulder']; n=math.hypot(tx-bx,ty-by) or 1
        cv.line((bx+(tx-bx)/n*2.5-(ty-by)/n*6,by+(ty-by)/n*2.5+(tx-bx)/n*6),(bx+(tx-bx)/n*2.5+(ty-by)/n*6,by+(ty-by)/n*2.5-(tx-bx)/n*6),BELT,2.5)
        hc=j['head']; cv.disc(hc,L['head']*sc,SUIT)
        vx,vy=hc[0]-j['shoulder'][0],hc[1]-j['shoulder'][1]; n=math.hypot(vx,vy) or 1
        fx,fy=vy/n*face,-vx/n*face   # perpendicular, facing the body's front
        cv.disc(hc,L['head']*sc+1,BELT); cv.disc(hc,L['head']*sc,SUIT)
        vc=(hc[0]+fx*L['head']*sc*.32,hc[1]+fy*L['head']*sc*.32); cv.disc(vc,L['head']*sc*.62,VISOR)
        cv.disc((vc[0]-1.5,vc[1]-1.5),1.3,GLINT)
        cv.disc(j['shoulder'],W['upper']/2+1.5,col('upper'))
        cv.line(j['shoulder'],j['elbow'],col('upper'),W['upper']); cv.disc(j['elbow'],W['fore']/2+.5,col('fore'))
        cv.line(j['elbow'],j['hand'],col('fore'),W['fore']); cv.disc(j['hand'],W['fore']/2+1,GLOVE)
    # equipment + cables in front
    hands=[j['hand']] + ([j['hand2']] if mo['view']=='front' else [])
    if pulley:
        for h in hands: cv.line(pulley,h,PROP,1.5)
        cv.disc(pulley,3.5,METAL)
    if 'wheel' in pr: cv.disc((j['hand'][0],j['hand'][1]+1),2.2,METAL)
    for h in hands:
        if equip=='barbell': cv.disc(h,8,METAL); cv.disc(h,6.5,(88,95,135)); cv.disc(h,2,PROP)
        elif equip=='dumbbell': cv.rect(h[0]-5,h[1]-1,h[0]+5,h[1]+1,METAL); cv.rect(h[0]-6,h[1]-3.5,h[0]-3,h[1]+3.5,METAL); cv.rect(h[0]+3,h[1]-3.5,h[0]+6,h[1]+3.5,METAL)
    return cv.g

def sheet(names, path, per_row=3, steps=(0,.25,.5)):
    P=1.5; cw=int(G*P)+6
    rows=(len(names)+per_row-1)//per_row
    img=Image.new('RGB',(per_row*(cw*len(steps)+14)+10, int(rows*(G*P+22))+10),(23,27,54)); dr=ImageDraw.Draw(img)
    for i,name in enumerate(names):
        mo=M[name]; ox=10+(i%per_row)*(cw*len(steps)+14); oy=10+(i//per_row)*int(G*P+22)
        dr.text((ox,oy),name,fill=(200,200,220))
        for si,t in enumerate(steps):
            g=render(mo,t,work={'thigh':'p','torso':'h'},equip='barbell' if i%3==0 else 'dumbbell' if i%3==1 else 'none')
            for y in range(G):
                for x in range(G):
                    if g[y][x]: dr.rectangle([ox+si*cw+x*P,oy+12+y*P,ox+si*cw+x*P+P,oy+12+y*P+P],fill=g[y][x])
    img.save(path)

if __name__=='__main__':
    names=list(M)
    sheet(['SQUAT','BENCH','PULLUP','HINGE','RAISE_SIDE','PUSHUP'], '/home/claude/motion/hi_test.png')
    print('ok')
