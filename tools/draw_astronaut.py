"""Detailed astronaut muscle map: drawn as labelled shapes at 5x, reduced to a 60x120 pixel grid."""
from PIL import Image, ImageDraw
from collections import Counter

W, H, F = 300, 600, 5
L = dict(bg=0, suit=1, visor=2, ring=3, glove=4, boot=5, glint=6, gold=7, sole=8, panel=9,
         CHEST=20, SHOULDERS=21, ABS=22, BICEPS=23, FOREARMS=24, QUADS=25, CALVES=26,
         UPPER_BACK=27, LATS=28, LOWER_BACK=29, TRICEPS=30, GLUTES=31, HAMSTRINGS=32, DETAIL=40)

def mirror(pts): return [(W - x, y) for x, y in pts]
def both(d, pts, lab):
    d.polygon(pts, fill=lab); d.polygon(mirror(pts), fill=lab)
def both_ell(d, cx, cy, rx, ry, lab):
    for x in (cx, W - cx): d.ellipse((x - rx, cy - ry, x + rx, cy + ry), fill=lab)
def both_line(d, pts, lab, w=4):
    d.line(pts, fill=lab, width=w); d.line(mirror(pts), fill=lab, width=w)

def arm(d, lab_upper, lab_fore, front):
    # A-pose arm, slightly away from the body
    s = L['suit']
    both(d, [(76, 134), (104, 146), (92, 254), (84, 344), (48, 340), (56, 252), (58, 170)], s)
    both(d, [(60, 190), (92, 188), (88, 248), (74, 258), (58, 250)], lab_upper)
    both(d, [(56, 266), (88, 264), (80, 330), (52, 328)], lab_fore)
    both(d, [(48, 330), (84, 334), (82, 344), (46, 340)], L['ring'])
    both_ell(d, 64, 360, 18, 21, L['glove'])
    both(d, [(56, 254), (90, 252), (88, 262), (54, 264)], L['ring'])  # elbow joint

def body(d, back):
    s = L['suit']
    # backpack corners peek out behind the shoulders (front view)
    if not back: both(d, [(96, 112), (124, 112), (124, 250), (96, 250)], L['boot'])
    both(d, [(102, 296), (150, 300), (148, 380), (142, 450), (144, 540), (110, 540), (104, 450), (98, 380)], s)
    d.polygon([(76, 132), (224, 132), (212, 196), (192, 296), (108, 296), (88, 196)], fill=s)
    d.rectangle((104, 288, 196, 336), fill=s)
    d.ellipse((98, 6, 202, 116), fill=s)
    d.rectangle((118, 106, 182, 124), fill=L['ring'])
    if not back:
        d.ellipse((110, 26, 190, 98), fill=L['gold']); d.ellipse((114, 30, 186, 94), fill=L['visor'])
        d.ellipse((126, 40, 146, 56), fill=L['glint']); d.ellipse((150, 44, 156, 50), fill=L['glint'])
    else:
        d.rectangle((134, 70, 166, 78), fill=L['boot'])  # back vent
    both(d, [(106, 536), (148, 536), (152, 590), (96, 590)], L['boot']); both(d, [(94, 584), (154, 584), (154, 596), (94, 596)], L['sole'])
    both(d, [(108, 530), (146, 530), (146, 540), (108, 540)], L['ring'])
    d.rectangle((104, 292, 196, 302), fill=L['ring'])  # belt
    if not back: d.rectangle((140, 290, 160, 304), fill=L['gold'])  # buckle

def front(d):
    body(d, False)
    arm(d, L['BICEPS'], L['FOREARMS'], True)
    both_ell(d, 86, 156, 24, 26, L['SHOULDERS'])
    both(d, [(108, 134), (148, 138), (148, 196), (128, 204), (108, 192), (102, 162)], L['CHEST'])
    d.polygon([(128, 208), (172, 208), (174, 286), (150, 292), (126, 286)], fill=L['ABS'])
    both(d, [(108, 200), (124, 208), (124, 284), (112, 280), (106, 240)], L['ABS'])
    both(d, [(104, 312), (148, 312), (146, 380), (140, 438), (126, 448), (110, 438), (102, 380)], L['QUADS'])
    both_ell(d, 126, 458, 15, 11, L['ring'])
    both(d, [(106, 474), (118, 472), (118, 524), (110, 524)], L['CALVES'])
    both(d, [(136, 476), (144, 476), (142, 520), (136, 522)], L['CALVES'])
    dl = L['DETAIL']
    d.line([(150, 142), (150, 198)], fill=dl, width=4)
    d.line([(150, 210), (150, 288)], fill=dl, width=4)
    for y in (232, 254, 274): d.line([(130, y), (170, y)], fill=dl, width=4)
    both_line(d, [(110, 178), (128, 200)], dl)
    both_line(d, [(114, 330), (122, 400), (138, 438)], dl)
    both_line(d, [(70, 268), (68, 326)], dl)

def backv(d):
    body(d, True)
    arm(d, L['TRICEPS'], L['FOREARMS'], False)
    both_ell(d, 86, 156, 24, 26, L['SHOULDERS'])
    d.polygon([(150, 120), (198, 140), (176, 168), (150, 232), (124, 168), (102, 140)], fill=L['UPPER_BACK'])
    both(d, [(104, 160), (122, 172), (146, 236), (132, 262), (112, 250), (104, 206)], L['LATS'])
    d.polygon([(132, 244), (150, 238), (168, 244), (174, 290), (126, 290)], fill=L['LOWER_BACK'])
    both_ell(d, 127, 332, 23, 24, L['GLUTES'])
    both(d, [(104, 360), (148, 360), (144, 440), (110, 442), (100, 400)], L['HAMSTRINGS'])
    both(d, [(106, 466), (146, 466), (142, 524), (112, 524)], L['CALVES'])
    dl = L['DETAIL']
    d.line([(150, 128), (150, 290)], fill=dl, width=4)
    both_line(d, [(124, 392), (126, 440)], dl)
    both_line(d, [(126, 472), (126, 520)], dl)
    both_line(d, [(74, 198), (74, 246)], dl)

def grid(draw_fn):
    im = Image.new('L', (W, H), 0); draw_fn(ImageDraw.Draw(im))
    px = im.load(); g = []
    for gy in range(H // F):
        row = []
        for gx in range(W // F):
            c = Counter(px[gx * F + i, gy * F + j] for i in range(F) for j in range(F))
            # thin detail lines win if present at all; otherwise majority
            if c.get(L['DETAIL'], 0) >= 6: row.append(L['DETAIL'])
            elif c.get(L['glint'], 0) >= 8: row.append(L['glint'])
            else: row.append(c.most_common(1)[0][0])
        g.append(row)
    # a detail pixel takes the muscle it sits on
    for y in range(len(g)):
        for x in range(len(g[0])):
            if g[y][x] == L['DETAIL']:
                n = Counter(v for dy in (-1, 0, 1) for dx in (-1, 0, 1)
                            if 0 <= y + dy < len(g) and 0 <= x + dx < len(g[0]) and (v := g[y + dy][x + dx]) >= 20 and v != L['DETAIL'])
                g[y][x] = -(n.most_common(1)[0][0]) if n else L['suit']
    return g

FRONT, BACK = grid(front), grid(backv)

STOPS = [(0, (0x3A, 0x3F, 0x5A)), (1, (0x5E, 0x3F, 0x52)), (5, (0xB5, 0x41, 0x3A)), (10, (0xF0, 0x60, 0x2E)), (15, (0xFF, 0x8F, 0x2E)), (20, (0xFF, 0xC9, 0x4A))]
def heat(s):
    s = max(0, min(20, s))
    for (a, ca), (b, cb) in zip(STOPS, STOPS[1:]):
        if s <= b:
            t = (s - a) / (b - a); return tuple(int(ca[i] + (cb[i] - ca[i]) * t) for i in range(3))
    return STOPS[-1][1]
def mul(c, f): return tuple(max(0, min(255, int(v * f))) for v in c)
BASE = {L['suit']: (230, 234, 246), L['ring']: (88, 132, 226), L['glove']: (206, 212, 230), L['boot']: (124, 132, 166),
        L['sole']: (58, 62, 92), L['visor']: (28, 40, 96), L['glint']: (200, 232, 255), L['gold']: (236, 186, 82), L['panel']: (52, 58, 92)}
NAMES = {v: k for k, v in L.items()}

def render(g, sets, scale):
    h, w = len(g), len(g[0])
    def lab(x, y): return abs(g[y][x]) if 0 <= x < w and 0 <= y < h else 0
    img = Image.new('RGBA', (w * scale, h * scale), (0, 0, 0, 0)); p = img.load()
    for y in range(h):
        for x in range(w):
            v = g[y][x]; a = abs(v)
            if a == 0:
                # outline: background touching the figure
                if any(lab(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))): col = (16, 18, 38)
                else: continue
            else:
                col = heat(sets.get(NAMES[a], 0)) if a >= 20 else BASE[a]
                if v < 0: col = mul(col, .68)                                  # detail line
                elif a not in (L['visor'], L['glint'], L['gold']):
                    if lab(x - 1, y) != a or lab(x, y - 1) != a: col = mul(col, 1.12) if a >= 20 else col      # lit edge
                    if lab(x + 1, y) != a or lab(x, y + 1) != a: col = mul(col, .78)  # shadow edge
            for j in range(scale):
                for i in range(scale): p[x * scale + i, y * scale + j] = col + (255,)
    return img

if __name__ == '__main__':
    import sys
    you = dict(CHEST=13, SHOULDERS=17, TRICEPS=11, UPPER_BACK=6, LATS=4, ABS=3, BICEPS=2, FOREARMS=1)
    danny = dict(QUADS=16, GLUTES=19, HAMSTRINGS=12, CALVES=11, LOWER_BACK=9, ABS=6, CHEST=2, LATS=3, UPPER_BACK=2)
    out = sys.argv[1]
    for nm, s in (('you', you), ('danny', danny)):
        render(FRONT, s, 4).save(f'{out}/{nm}_front.png'); render(BACK, s, 4).save(f'{out}/{nm}_back.png')
    sheet = Image.new('RGBA', (4 * 250, 500), (13, 16, 36, 255))
    for i, f in enumerate(['you_front', 'you_back', 'danny_front', 'danny_back']):
        sheet.paste(Image.open(f'{out}/{f}.png'), (i * 250 + 5, 10), Image.open(f'{out}/{f}.png'))
    sheet.save(f'{out}/sheet.png')
