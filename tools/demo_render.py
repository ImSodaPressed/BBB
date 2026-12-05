"""Bakes motions into pixel-space frames and renders the astronaut (reference for ExerciseDemo.kt)."""
import math, sys
from PIL import Image, ImageDraw
from demo_engine import joints_side, joints_front, dv
from demo_motions import M

G = 160
JN = ['hip', 'shoulder', 'neck', 'head', 'elbow', 'hand', 'knee', 'ankle', 'toe',
      'elbow2', 'hand2', 'knee2', 'ankle2', 'toe2', 'shoulderR', 'shoulderL', 'hipR', 'hipL']
COL = dict(metal=(70, 76, 110), pad=(86, 94, 146), prop=(112, 120, 162))

def world_joints(view, f):
    if view == 'side':
        j = joints_side(f); j['shoulderR'] = j['shoulderL'] = j['shoulder']; j['hipR'] = j['hipL'] = j['hip']
    else:
        j = joints_front(f); j['shoulderR'], j['shoulderL'] = j['shoulder'], j['shoulder2']; j['hipR'], j['hipL'] = j['hip'], j['hip2']
        j['shoulder'] = ((j['shoulderR'][0] + j['shoulderL'][0]) / 2, (j['shoulderR'][1] + j['shoulderL'][1]) / 2)
    return [j[k] for k in JN]

def bake(name):
    m = M[name]
    fr = [world_joints(m['view'], f) for f in m['frames']]
    pts = [p for f in fr for p in f]
    for p in m['props']:
        if p[0] == 'rect': pts += [(p[1], p[2]), (p[3], p[4])]
        if p[0] in ('pulley', 'bar'): pts += [(p[1], p[2])]
        if p[0] == 'rline': pts += [(p[1], p[2]), (p[3], p[4])]
    xs = [p[0] for p in pts]; ys = [p[1] for p in pts] + [0.0]
    x0, x1 = min(xs) - .09, max(xs) + .09; y0, y1 = min(ys) - .1, max(ys) + .02
    sc = min(138.0, (G - 10) / (x1 - x0), (G - 10) / (y1 - y0))
    ox = G / 2 - (x0 + x1) / 2 * sc; oy = G / 2 - (y0 + y1) / 2 * sc
    P = lambda x, y: (x * sc + ox, y * sc + oy)
    frames = [[P(*p) for p in f] for f in fr]
    props = []
    for p in m['props']:
        k = p[0]
        if k == 'floor': props.append(('floor', P(0, 0)[1] + 1))
        elif k == 'rect': a = P(p[1], p[2]); b = P(p[3], p[4]); props.append(('rect', a[0], a[1], b[0], b[1], COL[p[5]]))
        elif k == 'rline': a = P(p[1], p[2]); b = P(p[3], p[4]); props.append(('line', a[0], a[1], b[0], b[1], p[5] * sc, COL[p[6]]))
        elif k == 'bar': a = P(p[1], p[2]); props.append(('bar', a[0], a[1], .028 * sc))
        elif k == 'pulley': a = P(p[1], p[2]); props.append(('pulley', a[0], a[1], [JN.index(t) for t in p[3]]))
        elif k == 'pad': props.append(('pad', JN.index(p[1]), JN.index(p[2]), p[3], p[4], p[5] * sc, COL[p[6]]))
        elif k == 'plate': props.append(('plate', JN.index(p[1]), JN.index(p[2]), p[3] * sc, p[4] * sc, p[5] * sc, COL[p[6]]))
        elif k == 'jdisc': props.append(('jdisc', JN.index(p[1]), p[2] * sc, p[3] * sc, COL[p[4]]))
    return dict(view=m['view'], hold=m['hold'], sc=sc, frames=frames, props=props)

# ------------------------------------------------------------------ palette
OUT = (16, 18, 38)
SUIT, SUIT_SH = (238, 241, 248), (178, 186, 210)
FAR, FAR_SH = (146, 153, 182), (112, 118, 150)
HOT, HOT_SH = (246, 104, 52), (196, 66, 34)
WARM, WARM_SH = (204, 92, 74), (150, 58, 52)
BLUE, BLUE_SH = (88, 132, 226), (58, 92, 176)
GLOVE, GLOVE_SH = (214, 218, 232), (160, 166, 192)
BOOT, BOOT_SH, SOLE = (124, 132, 166), (92, 98, 132), (58, 62, 92)
VISOR, VISOR2, GLINT, GOLD = (24, 34, 84), (44, 70, 150), (200, 232, 255), (236, 186, 82)
PACK, PACK_SH = (206, 210, 224), (150, 156, 182)
PANEL = (52, 58, 92); LIGHTS = [(250, 90, 70), (120, 226, 130), (120, 180, 255)]
METAL, PLATE, PLATE_HI = (70, 76, 110), (92, 100, 140), (128, 136, 176)
CABLE = (150, 158, 196)
LIGHT = (-.55, -.83)

class Grid:
    def __init__(s): s.g = [[None] * G for _ in range(G)]
    def px(s, x, y, c):
        x, y = int(math.floor(x)), int(math.floor(y))
        if 0 <= x < G and 0 <= y < G: s.g[y][x] = c
    def get(s, x, y): return s.g[y][x] if 0 <= x < G and 0 <= y < G else None
    def line(s, a, b, w, c):
        r = w / 2; ax, ay = a; bx, by = b
        x0, x1 = int(min(ax, bx) - r - 1), int(max(ax, bx) + r + 2); y0, y1 = int(min(ay, by) - r - 1), int(max(ay, by) + r + 2)
        dx, dy = bx - ax, by - ay; L2 = dx * dx + dy * dy
        for y in range(max(y0, 0), min(y1, G)):
            for x in range(max(x0, 0), min(x1, G)):
                px, py = x + .5, y + .5
                t = 0 if L2 == 0 else max(0, min(1, ((px - ax) * dx + (py - ay) * dy) / L2))
                qx, qy = ax + dx * t - px, ay + dy * t - py
                if qx * qx + qy * qy <= r * r: s.g[y][x] = c
    def disc(s, c, r, col): s.line(c, c, r * 2, col)
    def rect(s, x0, y0, x1, y1, c):
        for y in range(int(min(y0, y1)), int(max(y0, y1)) + 1):
            for x in range(int(min(x0, x1)), int(max(x0, x1)) + 1): s.px(x, y, c)

def unit(v):
    n = math.hypot(*v) or 1.0; return (v[0] / n, v[1] / n)

def limb(g, a, b, w, col, sh, outline=True):
    """Outlined, two-tone segment lit from the top-left."""
    if outline: g.line(a, b, w + 2, OUT)
    g.line(a, b, w, sh)
    d = unit((b[0] - a[0], b[1] - a[1])); n = (-d[1], d[0])
    if n[0] * LIGHT[0] + n[1] * LIGHT[1] < 0: n = (-n[0], -n[1])
    o = min(1.2, w * .18)
    g.line((a[0] + n[0] * o, a[1] + n[1] * o), (b[0] + n[0] * o, b[1] + n[1] * o), max(w - 2.2, 1), col)

def render(d, t, work=None, equip='NONE'):
    work = work or {}
    fr = d['frames']; n = len(fr); x = t * n; i = int(x) % n; u = x - int(x); k = (i + 1) % n
    J = {nm: (fr[i][q][0] + (fr[k][q][0] - fr[i][q][0]) * u, fr[i][q][1] + (fr[k][q][1] - fr[i][q][1]) * u) for q, nm in enumerate(JN)}
    sc = d['sc']; g = Grid(); side = d['view'] == 'side'
    W = dict(torso=.15 * sc, upper=.068 * sc, fore=.06 * sc, thigh=.09 * sc, shin=.072 * sc, foot=.055 * sc)
    HR = .082 * sc
    def colr(seg, far=False):
        w = work.get(seg)
        if w == 'p': return (HOT, HOT_SH) if not far else (HOT_SH, tuple(int(c * .8) for c in HOT_SH))
        if w == 'h': return (WARM, WARM_SH) if not far else (WARM_SH, tuple(int(c * .8) for c in WARM_SH))
        return (FAR, FAR_SH) if far else (SUIT, SUIT_SH)
    floor = None
    # ---------------- props behind
    for p in d['props']:
        if p[0] == 'floor': floor = p[1]; g.rect(0, p[1], G - 1, p[1] + 1, (60, 66, 104)); g.rect(0, p[1] + 2, G - 1, p[1] + 2, (40, 44, 78))
        elif p[0] == 'rect': g.rect(p[1] - 1, p[2] - 1, p[3] + 1, p[4] + 1, OUT); g.rect(p[1], p[2], p[3], p[4], p[5])
        elif p[0] == 'line': g.line((p[1], p[2]), (p[3], p[4]), p[5] + 2, OUT); g.line((p[1], p[2]), (p[3], p[4]), p[5], p[6])
        elif p[0] == 'bar':
            g.rect(p[1] - .5, 0, p[1] + .5, p[2], METAL); g.disc((p[1], p[2]), p[3] + 1, OUT); g.disc((p[1], p[2]), p[3], PLATE_HI)
    def foot(a, b, kn, col=BOOT, sh=BOOT_SH, far=False):
        # chunky boot with a dark sole on the side away from the knee
        dd = unit((b[0] - a[0], b[1] - a[1])); nn = (-dd[1], dd[0])
        if nn[0] * (kn[0] - a[0]) + nn[1] * (kn[1] - a[1]) > 0: nn = (-nn[0], -nn[1])
        w = W['foot'] + 2
        g.line(a, b, w + 2, OUT); g.line(a, b, w, sh if not far else FAR_SH)
        g.line((a[0] - nn[0] * .8, a[1] - nn[1] * .8), (b[0] - nn[0] * .8, b[1] - nn[1] * .8), max(w - 2.5, 1), col if not far else FAR)
        o = w / 2 - .6
        g.line((a[0] + nn[0] * o - dd[0], a[1] + nn[1] * o - dd[1]), (b[0] + nn[0] * o + dd[0] * .5, b[1] + nn[1] * o + dd[1] * .5), 1.6, SOLE)
    def glove(c, far=False):
        r = W['fore'] / 2 + 1.4
        g.disc(c, r + 1, OUT); g.disc(c, r, GLOVE_SH if not far else FAR_SH); g.disc((c[0] - .5, c[1] - .6), r - 1.2, GLOVE if not far else FAR)
    def cuff(a, b, at, w, c):
        # a short band across the segment a→b at fraction `at`
        dd = unit((b[0] - a[0], b[1] - a[1])); p = (a[0] + (b[0] - a[0]) * at, a[1] + (b[1] - a[1]) * at)
        h = w / 2 - .6; nn = (-dd[1] * h, dd[0] * h)
        g.line((p[0] - nn[0], p[1] - nn[1]), (p[0] + nn[0], p[1] + nn[1]), 1.8, c)
    def helmet(c, face, up):
        r = HR
        g.disc(c, r + 1, OUT); g.disc(c, r, SUIT_SH); g.disc((c[0] - .7, c[1] - .9), r - 1.3, SUIT)
        # visor: front part of the helmet, gold rim
        vc = (c[0] + face[0] * r * .3 + up[0] * r * .05, c[1] + face[1] * r * .3 + up[1] * r * .05); vr = r * .7
        for yy in range(int(c[1] - r - 2), int(c[1] + r + 3)):
            for xx in range(int(c[0] - r - 2), int(c[0] + r + 3)):
                px, py = xx + .5, yy + .5
                if (px - c[0]) ** 2 + (py - c[1]) ** 2 > (r - .6) ** 2: continue
                dv_ = math.hypot(px - vc[0], py - vc[1])
                if dv_ <= vr: g.px(xx, yy, VISOR if (px - vc[0]) * LIGHT[0] + (py - vc[1]) * LIGHT[1] < vr * .25 else VISOR2)
                elif dv_ <= vr + 1.1: g.px(xx, yy, GOLD)
        gl = (vc[0] + LIGHT[0] * vr * .45, vc[1] + LIGHT[1] * vr * .45); g.disc(gl, max(1.0, r * .13), GLINT)
        g.disc((gl[0] + face[0] * 2.2 - LIGHT[0] * 1.5, gl[1] + face[1] * 2.2 - LIGHT[1] * 1.5), .7, GLINT)
        if side:  # comms ear-piece at the back of the helmet
            ep = (c[0] - face[0] * r * .35, c[1] - face[1] * r * .35); g.disc(ep, r * .24 + 1, OUT); g.disc(ep, r * .24, BLUE)
    hip, sh, neck, head = J['hip'], J['shoulder'], J['neck'], J['head']
    tdir = unit((sh[0] - hip[0], sh[1] - hip[1]))
    face = (tdir[1], -tdir[0])  # dir(torso - 90): the chest's side
    face = (-face[0], -face[1]) if False else face
    # dir(a-90) = (sin(a-90), cos(a-90)) = (-cos a, sin a); tdir = (sin a, cos a) -> face = (-tdir[1], tdir[0])
    face = (-tdir[1], tdir[0])
    if side:
        # far limbs
        th, tc = colr('thigh', True); shc, shs = colr('shin', True); uc, us = colr('upper', True); fc, fs = colr('fore', True)
        limb(g, hip, J['knee2'], W['thigh'], th, tc); limb(g, J['knee2'], J['ankle2'], W['shin'], shc, shs)
        foot(J['ankle2'], J['toe2'], J['knee2'], far=True)
        limb(g, sh, J['elbow2'], W['upper'], uc, us); limb(g, J['elbow2'], J['hand2'], W['fore'], fc, fs); glove(J['hand2'], True)
        # backpack
        tl = math.hypot(sh[0] - hip[0], sh[1] - hip[1])
        pw = .1 * sc; back = (-face[0], -face[1]); off = W['torso'] / 2 + pw / 2 - 1.5
        if back[1] > .55: pw = 0  # lying on the back: the pack is hidden under the body
        pa = (hip[0] + tdir[0] * tl * .3 + back[0] * off, hip[1] + tdir[1] * tl * .3 + back[1] * off)
        pb = (hip[0] + tdir[0] * tl * .95 + back[0] * off, hip[1] + tdir[1] * tl * .95 + back[1] * off)
        if pw:
            g.line(pa, pb, pw + 2, OUT); g.line(pa, pb, pw, PACK_SH); g.line((pa[0] - back[0] * .8 + LIGHT[0] * .5, pa[1] - back[1] * .8 + LIGHT[1] * .5), pb, pw - 2.4, PACK)
            cuff(pa, pb, .55, pw - 3, BLUE_SH)
        # near leg
        th, tc = colr('thigh'); shc, shs = colr('shin')
        limb(g, hip, J['knee'], W['thigh'], th, tc); limb(g, J['knee'], J['ankle'], W['shin'], shc, shs)
        g.disc(J['knee'], W['shin'] / 2 - .2, BLUE)
        cuff(J['knee'], J['ankle'], .86, W['shin'] + .2, BLUE_SH)
        foot(J['ankle'], J['toe'], J['knee'])
        # torso
        to, ts = colr('torso')
        limb(g, hip, sh, W['torso'], to, ts)
        cuff(hip, sh, .13, W['torso'] + .5, BLUE_SH)          # belt
        cp = (hip[0] + tdir[0] * tl * .68 + face[0] * (W['torso'] / 2 - 2.6), hip[1] + tdir[1] * tl * .68 + face[1] * (W['torso'] / 2 - 2.6))
        g.line((cp[0] - tdir[0] * 2.2, cp[1] - tdir[1] * 2.2), (cp[0] + tdir[0] * 2.2, cp[1] + tdir[1] * 2.2), 4.2, PANEL)
        for q, lc in enumerate(LIGHTS): g.px(cp[0] + tdir[0] * (q - 1) * 1.6, cp[1] + tdir[1] * (q - 1) * 1.6, lc)
        g.disc(neck, W['torso'] * .32 + 1, OUT); g.disc(neck, W['torso'] * .32, BLUE_SH)
        helmet(head, face, tdir)
        # near arm
        uc, us = colr('upper'); fc, fs = colr('fore')
        limb(g, sh, J['elbow'], W['upper'], uc, us); g.disc(sh, W['upper'] / 2 + 1.2, OUT); g.disc(sh, W['upper'] / 2 + .3, uc)
        g.disc((sh[0] + LIGHT[0] * .3, sh[1] + LIGHT[1] * .3), W['upper'] / 2 * .55, BLUE)  # mission patch
        limb(g, J['elbow'], J['hand'], W['fore'], fc, fs); g.disc(J['elbow'], W['fore'] / 2 - .3, BLUE)
        cuff(J['elbow'], J['hand'], .84, W['fore'] + .3, BLUE_SH)
        glove(J['hand'])
    else:
        hR, hL, sR, sL = J['hipR'], J['hipL'], J['shoulderR'], J['shoulderL']
        tl = math.hypot(sh[0] - hip[0], sh[1] - hip[1])
        # backpack peeking out behind the shoulders
        g.line((sR[0] + 1, sR[1] + 2), (sL[0] - 1, sL[1] + 2), W['torso'] * .9 + 6, OUT)
        g.line((sR[0] + 1, sR[1] + 2), (sL[0] - 1, sL[1] + 2), W['torso'] * .9 + 4, PACK_SH)
        for sd, hh in (('', hR), ('2', hL)):
            th, tc = colr('thigh'); shc, shs = colr('shin')
            limb(g, hh, J['knee' + sd], W['thigh'], th, tc); limb(g, J['knee' + sd], J['ankle' + sd], W['shin'], shc, shs)
            g.disc(J['knee' + sd], W['shin'] / 2 - .2, BLUE)
            a = J['ankle' + sd]; tt = J['toe' + sd]
            g.line(a, tt, W['foot'] + 4, OUT); g.line(a, tt, W['foot'] + 2, BOOT_SH); g.line((a[0], a[1] - .6), (tt[0], tt[1] - .6), W['foot'], BOOT)
        to, ts = colr('torso')
        mh = ((hR[0] + hL[0]) / 2, (hR[1] + hL[1]) / 2)
        wv = W['torso'] * 1.25
        limb(g, (mh[0] + tdir[0] * 2, mh[1] + tdir[1] * 2), (sh[0] - tdir[0] * 3, sh[1] - tdir[1] * 3), wv, to, ts)
        limb(g, sR, sL, W['upper'] + 3, to, ts)
        cuff(mh, sh, .1, wv, BLUE_SH)
        cp = (mh[0] + tdir[0] * tl * .62, mh[1] + tdir[1] * tl * .62)
        g.rect(cp[0] - 3.5, cp[1] - 2.5, cp[0] + 3.5, cp[1] + 2.5, OUT); g.rect(cp[0] - 2.5, cp[1] - 1.5, cp[0] + 2.5, cp[1] + 1.5, PANEL)
        for q, lc in enumerate(LIGHTS): g.px(cp[0] - 1.5 + q * 1.5, cp[1] - .5, lc)
        g.disc(neck, W['torso'] * .38 + 1, OUT); g.disc(neck, W['torso'] * .38, BLUE_SH)
        helmet(head, (0, .35), tdir)
        for sd, ss in (('', sR), ('2', sL)):
            uc, us = colr('upper'); fc, fs = colr('fore')
            limb(g, ss, J['elbow' + sd], W['upper'], uc, us); limb(g, J['elbow' + sd], J['hand' + sd], W['fore'], fc, fs)
            g.disc(J['elbow' + sd], W['fore'] / 2 - .3, BLUE); cuff(J['elbow' + sd], J['hand' + sd], .84, W['fore'] + .3, BLUE_SH)
            glove(J['hand' + sd])
    # ---------------- props in front: pads, cables, equipment
    pl = [p for p in d['props'] if p[0] == 'pulley']
    for p in d['props']:
        if p[0] == 'pad':
            a, b = J[JN[p[1]]], J[JN[p[2]]]; dd = unit((b[0] - a[0], b[1] - a[1])); nn = (dd[1], -dd[0])
            # nn = dir(angle(b-a)+90) in screen space
            nn = (math.sin(math.atan2(dd[0], dd[1]) + math.pi / 2), math.cos(math.atan2(dd[0], dd[1]) + math.pi / 2))
            c = (a[0] + (b[0] - a[0]) * p[3] + nn[0] * p[4] * (p[5] + W['shin'] / 2), a[1] + (b[1] - a[1]) * p[3] + nn[1] * p[4] * (p[5] + W['shin'] / 2))
            g.disc(c, p[5] + 1, OUT); g.disc(c, p[5], p[6]); g.disc(c, p[5] * .35, OUT)
        elif p[0] == 'plate':
            a, b = J[JN[p[1]]], J[JN[p[2]]]; dd = unit((b[0] - a[0], b[1] - a[1]))
            ang_ = math.atan2(dd[0], dd[1]) - math.pi / 2; nn = (math.sin(ang_), math.cos(ang_))
            m = ((a[0] + b[0]) / 2 + nn[0] * p[3], (a[1] + b[1]) / 2 + nn[1] * p[3])
            e1 = (m[0] - dd[0] * p[4] / 2, m[1] - dd[1] * p[4] / 2); e2 = (m[0] + dd[0] * p[4] / 2, m[1] + dd[1] * p[4] / 2)
            g.line(e1, e2, p[5] + 2, OUT); g.line(e1, e2, p[5], p[6])
        elif p[0] == 'jdisc':
            c = (J[JN[p[1]]][0], J[JN[p[1]]][1] + p[2]); g.disc(c, p[3] + 1, OUT); g.disc(c, p[3], METAL); g.disc(c, p[3] * .4, PLATE_HI)
    for p in pl:
        for q in p[3]: g.line((p[1], p[2]), J[JN[q]], 1.3, CABLE)
        g.disc((p[1], p[2]), .035 * sc + 1, OUT); g.disc((p[1], p[2]), .035 * sc, METAL); g.disc((p[1], p[2]), 1.2, PLATE_HI)
    hands = [J['hand']] if side else [J['hand'], J['hand2']]
    if equip == 'BARBELL':
        if side:
            h = hands[0]; r = .11 * sc
            g.disc(h, r + 1, OUT); g.disc(h, r, PLATE); g.disc(h, r * .72, METAL); g.disc(h, r * .62, PLATE); g.disc(h, r * .2, PLATE_HI)
            glove(h)
        else:
            a, b = J['hand'], J['hand2']; dd = unit((a[0] - b[0], a[1] - b[1]))
            e1 = (a[0] + dd[0] * .2 * sc, a[1] + dd[1] * .2 * sc); e2 = (b[0] - dd[0] * .2 * sc, b[1] - dd[1] * .2 * sc)
            g.line(e1, e2, 3, OUT); g.line(e1, e2, 1.5, PLATE_HI)
            for e in (e1, e2): g.line((e[0], e[1] - .09 * sc), (e[0], e[1] + .09 * sc), 5, OUT); g.line((e[0], e[1] - .09 * sc + 1), (e[0], e[1] + .09 * sc - 1), 3, PLATE)
            for h in hands: glove(h)
    elif equip == 'DUMBBELL':
        gr = W['fore'] / 2 + 1.4
        for h in hands:
            if side:
                # head seen end-on, bigger than the glove, with the far head peeking out behind
                r = max(.075 * sc, gr + 3.5)
                b = (h[0] + 2.5, h[1] - 2)
                g.disc(b, r + 1, OUT); g.disc(b, r, METAL)
                g.disc(h, r + 1, OUT); g.disc(h, r, PLATE); g.disc((h[0] - .6, h[1] - .8), r - 1.6, PLATE_HI); g.disc(h, r - 2.6, PLATE)
            else:
                # held across the hand: handle with a head on each side of the glove
                o = max(.075 * sc, gr + 3.5); hh = .05 * sc
                g.line((h[0] - o, h[1]), (h[0] + o, h[1]), 3, OUT); g.line((h[0] - o, h[1]), (h[0] + o, h[1]), 1.5, PLATE_HI)
                for sx in (-1, 1):
                    g.rect(h[0] + sx * o - 2.5, h[1] - hh - 1, h[0] + sx * o + 2.5, h[1] + hh + 1, OUT)
                    g.rect(h[0] + sx * o - 1.5, h[1] - hh, h[0] + sx * o + 1.5, h[1] + hh, PLATE)
                    g.rect(h[0] + sx * o - 1.5, h[1] - hh, h[0] + sx * o - .5, h[1] + hh, PLATE_HI)
            glove(h)
    return g.g

def sheet(names, path, steps=(0, .25, .5, .75), work=None, equip=None, cell=2):
    cw = G * cell + 4
    img = Image.new('RGB', (len(steps) * cw + 8, len(names) * (G * cell + 16) + 8), (13, 16, 36)); dr = ImageDraw.Draw(img)
    for r, nm in enumerate(names):
        d = bake(nm); oy = 6 + r * (G * cell + 16)
        dr.text((6, oy), nm, fill=(220, 220, 240))
        for c, t in enumerate(steps):
            gr = render(d, t, work or {'thigh': 'p', 'torso': 'h'}, (equip or {}).get(nm, 'NONE'))
            for y in range(G):
                for x in range(G):
                    if gr[y][x]: dr.rectangle([6 + c * cw + x * cell, oy + 12 + y * cell, 6 + c * cw + x * cell + cell - 1, oy + 12 + y * cell + cell - 1], fill=gr[y][x])
    img.save(path)

if __name__ == '__main__':
    names = sys.argv[2:] or list(M)
    EQ = dict(SQUAT='BARBELL', DEADLIFT='BARBELL', RDL='BARBELL', GOOD_MORNING='BARBELL', BENCH='BARBELL', ROW='BARBELL', PRESS_OVERHEAD='BARBELL',
              HIP_THRUST='BARBELL', UPRIGHT_ROW='BARBELL', SKULL='BARBELL', CURL='DUMBBELL', LUNGE='DUMBBELL', SPLIT_SQUAT='DUMBBELL', GOBLET='DUMBBELL',
              FLY='DUMBBELL', RAISE_SIDE='DUMBBELL', RAISE_FRONT='DUMBBELL', SHRUG='DUMBBELL', KICKBACK_ARM='DUMBBELL', REAR_FLY='DUMBBELL', WALK='DUMBBELL',
              SWING='DUMBBELL', STEP_UP='DUMBBELL', PULLOVER='DUMBBELL', OH_EXT='DUMBBELL', FRONT_SQUAT='BARBELL')
    sheet(names, sys.argv[1], cell=1 if len(names) > 5 else 2, equip=EQ, work={'x': 'p'})
