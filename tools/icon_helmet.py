import math, random
from PIL import Image
N=32
C=dict(bg='0B0E20',bg2='141834',star='E8ECFF',star2='8E97C6',
 out='05060C',w='F2F4FF',w2='C9CEEA',w3='8E97C6',rim='FFD866',rim2='B8923A',
 vis='101A3A',vis2='1B2A5E',vis3='2E4A8C',glint='FFFFFF',pl='FF9F5A',pl2='C46A33',
 ring='6EC8FF',ring2='3A78B8',red='FF5C6C',mint='5EE0B5')
g=[[None]*N for _ in range(N)]
def put(x,y,k):
    if 0<=x<N and 0<=y<N: g[y][x]=k
cx,cy,R=15.5,14.5,11.6
# neck ring / collar
for y in range(24,30):
    for x in range(N):
        half=8.5+ (y-24)*0.9
        if abs(x-cx)<=half: put(x,y,'ring' if y<27 else 'ring2')
for x in range(N):
    if g[27][x]: put(x,27,'w2')
# shell
for y in range(N):
    for x in range(N):
        dx,dy=x-cx,y-cy
        d=math.hypot(dx,dy)
        if d<=R:
            shade=(dx*0.6+dy*0.8)/R
            put(x,y,'w3' if (shade>0.55 and d>R-2.2) else 'w2' if (shade>0.3 and d>R-3.5) or shade>0.7 else 'w')
# ear pieces
for (x0,k) in ((2,'red'),(27,'mint')):
    for y in range(12,18):
        for x in range(x0,x0+3): put(x,y,'w2')
    put(x0+1,14,k); put(x0+1,15,k)
# visor (rim + glass)
vx,vy,a,b=15.5,13.5,8.2,6.6
for y in range(N):
    for x in range(N):
        e=((x-vx)/a)**2+((y-vy)/b)**2
        if e<=1:
            put(x,y,'vis')
            if e>0.80: put(x,y,'rim2' if (y>vy) else 'rim')
# visor reflections: gradient, planet, stars, glint
for y in range(N):
    for x in range(N):
        if g[y][x]=='vis':
            t=(y-(vy-b))/(2*b)
            if t<0.35: put(x,y,'vis3' if (x+y)%2==0 and t<0.2 else 'vis2')
            elif t<0.55 and (x+y)%2==0: put(x,y,'vis2')
px,py=19,15.5
for y in range(N):
    for x in range(N):
        if g[y][x] in('vis','vis2','vis3') and math.hypot(x-px,y-py)<=2.3:
            put(x,y,'pl2' if (x-px)+(y-py)>0.8 else 'pl')
for (x,y) in ((11,16),(14,18),(21,11),(12,12)):
    if g[y][x] in('vis','vis2','vis3'): put(x,y,'star')
for i,(x,y) in enumerate(((10,10),(11,9),(12,8),(10,11),(11,10))):
    put(x,y,'glint' if i<3 else 'w')
# outline
og=[row[:] for row in g]
for y in range(N):
    for x in range(N):
        if og[y][x] is None and any(0<=x+dx<N and 0<=y+dy<N and og[y+dy][x+dx] is not None for dx,dy in((1,0),(-1,0),(0,1),(0,-1))):
            g[y][x]='out'
FG=[row[:] for row in g]
# background stars (separate layer)
random.seed(7)
BGSTARS=[(random.randint(0,N-1),random.randint(0,N-1),random.choice(['star','star2','star2','ring'])) for _ in range(26)]
def render(scale, with_bg=True):
    im=Image.new('RGB',(N,N),'#'+C['bg'])
    if with_bg:
        for y in range(N):
            for x in range(N):
                t=math.hypot(x-15.5,y-14.5)/22
                if t<0.75 and (x*7+y*3)%5==0: im.putpixel((x,y),tuple(int(C['bg2'][i:i+2],16) for i in (0,2,4)))
        for x,y,k in BGSTARS:
            im.putpixel((x,y),tuple(int(C[k][i:i+2],16) for i in (0,2,4)))
    for y in range(N):
        for x in range(N):
            if FG[y][x]: im.putpixel((x,y),tuple(int(C[FG[y][x]][i:i+2],16) for i in (0,2,4)))
    return im.resize((N*scale,N*scale),Image.NEAREST)
if __name__=='__main__':
    render(32).save('/home/claude/icon/icon-1024.png')
    render(8).save('/tmp/helmet_preview.png')
