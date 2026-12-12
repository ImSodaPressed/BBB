"""Pixel-art header banners for each ship room. 128x80 at 1x, upscaled with nearest-neighbour."""
import random, math, os
from PIL import Image, ImageDraw

W, H = 128, 80
OUT = "build/banners"
os.makedirs(OUT, exist_ok=True)

def hx(s): s = s.lstrip('#'); return tuple(int(s[i:i+2], 16) for i in (0, 2, 4))
P = {k: hx(v) for k, v in dict(
    night='0B0E20', deep='080A18', panel='141834', hi='22274A', line='262C55', border='3E4680', steel='59628F', steel2='7C86B8',
    cream='E8ECFF', muted='8E97C6', peach='FF9F5A', peach2='C46A33', pink='FF6FAE', pink2='9C3C78', butter='FFD866', butter2='B8923A',
    mint='5EE0B5', mint2='2E8C72', lav='6EC8FF', lav2='3A78B8', red='FF5C6C', red2='9C2F3C', violet='8A6CFF', violet2='4A3A9C',
    wood='6B4A3A', wood2='4A3228', white='FFFFFF', black='05060C', glass='101A3A', glass2='18264E',
).items()}

def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

BAYER = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]

class Art:
    def __init__(self, bg='night', seed=1):
        self.im = Image.new('RGB', (W, H), P[bg]); self.d = ImageDraw.Draw(self.im); self.r = random.Random(seed)
    def c(self, k): return P[k] if isinstance(k, str) else k
    def px(self, x, y, k):
        if 0 <= x < W and 0 <= y < H: self.im.putpixel((int(x), int(y)), self.c(k))
    def rect(self, x0, y0, x1, y1, k): self.d.rectangle([x0, y0, x1, y1], fill=self.c(k))
    def box(self, x0, y0, x1, y1, k): self.d.rectangle([x0, y0, x1, y1], outline=self.c(k))
    def line(self, x0, y0, x1, y1, k, w=1): self.d.line([x0, y0, x1, y1], fill=self.c(k), width=w)
    def poly(self, pts, k): self.d.polygon(pts, fill=self.c(k))
    def disc(self, cx, cy, r, k): self.d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=self.c(k))
    def ell(self, x0, y0, x1, y1, k): self.d.ellipse([x0, y0, x1, y1], fill=self.c(k))
    def vgrad(self, x0, y0, x1, y1, a, b):
        a, b = self.c(a), self.c(b)
        for y in range(y0, y1 + 1):
            t = (y - y0) / max(1, y1 - y0)
            for x in range(x0, x1 + 1):
                lvl = t * 16
                self.px(x, y, b if BAYER[y % 4][x % 4] < lvl else a)
    def stars(self, x0, y0, x1, y1, n, mask=None):
        for _ in range(n):
            x, y = self.r.randint(x0, x1), self.r.randint(y0, y1)
            if mask and not mask(x, y): continue
            k = self.r.choice(['cream', 'muted', 'muted', 'steel2', 'lav', 'butter'])
            self.px(x, y, k)
            if self.r.random() < 0.08:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)): self.px(x + dx, y + dy, 'steel2')
    def planet(self, cx, cy, r, base, shade, light, ring=None):
        self.disc(cx, cy, r, base)
        for y in range(cy - r, cy + r + 1):
            for x in range(cx - r, cx + r + 1):
                dx, dy = x - cx, y - cy
                if dx * dx + dy * dy <= r * r:
                    lit = (-dx - dy) / (r * 1.4)
                    if lit < -0.25 and BAYER[y % 4][x % 4] < 10: self.px(x, y, shade)
                    elif lit < -0.45: self.px(x, y, shade)
                    elif lit > 0.45 and BAYER[y % 4][x % 4] < 8: self.px(x, y, light)
        if ring:
            for t in range(0, 360, 2):
                a = math.radians(t)
                x, y = cx + math.cos(a) * r * 1.8, cy + math.sin(a) * r * 0.45
                if math.sin(a) < 0 and (x - cx) ** 2 + (y - cy) ** 2 < r * r: continue
                self.px(round(x), round(y), ring)
    def save(self, name):
        self.im.save(f"{OUT}/{name}.png")
        self.im.resize((W * 4, H * 4), Image.NEAREST).save(f"{OUT}/{name}@4.png")

def nebula(a, x0, y0, x1, y1, col, col2, blobs=6):
    for _ in range(blobs):
        cx, cy = a.r.randint(x0, x1), a.r.randint(y0, y1); rx, ry = a.r.randint(8, 22), a.r.randint(4, 10)
        for y in range(cy - ry, cy + ry):
            for x in range(cx - rx, cx + rx):
                d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
                if d < 1 and 0 <= x < W and 0 <= y < H:
                    lvl = (1 - d) * 16
                    if BAYER[y % 4][x % 4] < lvl * 0.5: a.px(x, y, col2)
                    if BAYER[y % 4][x % 4] < lvl * 0.15: a.px(x, y, col)

def blink_row(a, x0, x1, y, cols, step=3):
    for i, x in enumerate(range(x0, x1, step)): a.px(x, y, a.r.choice(cols))

# ------------------------------------------------------------------ BRIDGE
def bridge_viewport():
    a = Art('deep', 11)
    a.stars(0, 0, W - 1, 60, 140)
    nebula(a, 10, 8, 60, 30, 'violet', 'violet2', 4)
    a.planet(92, 34, 14, 'lav2', 'glass2', 'lav', ring='butter2')
    a.disc(30, 22, 3, 'peach'); a.px(29, 21, 'butter')
    # window frame: thick struts in a trapezoid
    a.poly([(0, 0), (14, 0), (4, 80), (0, 80)], 'panel'); a.poly([(128, 0), (114, 0), (124, 80), (128, 80)], 'panel')
    a.line(14, 0, 4, 80, 'border'); a.line(114, 0, 124, 80, 'border')
    a.poly([(56, 0), (72, 0), (68, 52), (60, 52)], 'panel'); a.line(56, 0, 60, 52, 'border'); a.line(72, 0, 68, 52, 'border')
    a.rect(0, 0, 127, 3, 'panel'); a.line(0, 3, 127, 3, 'border')
    # console
    a.poly([(0, 54), (128, 54), (128, 80), (0, 80)], 'panel'); a.line(0, 54, 127, 54, 'steel')
    a.rect(0, 55, 127, 56, 'hi')
    for x0 in (8, 40, 76, 104):
        a.rect(x0, 60, x0 + 16, 68, 'glass'); a.box(x0, 60, x0 + 16, 68, 'border')
    a.line(9, 66, 12, 63, 'mint'); a.line(12, 63, 15, 65, 'mint'); a.line(15, 65, 23, 61, 'mint')
    for i in range(6): a.rect(42 + i * 2, 67 - i, 42 + i * 2, 67, 'lav')
    a.disc(84, 64, 3, 'mint2'); a.px(84, 64, 'mint'); a.px(86, 62, 'mint')
    for y in (62, 64, 66): a.line(106, y, 106 + a.r.randint(5, 13), y, 'butter2')
    blink_row(a, 4, 124, 72, ['red', 'mint', 'butter', 'lav', 'line', 'line'], 4)
    blink_row(a, 6, 124, 75, ['peach', 'line', 'line', 'mint'], 5)
    a.save('bridge_1_viewport')

def bridge_nebula():
    a = Art('deep', 12)
    a.vgrad(0, 0, 127, 60, 'deep', 'night')
    nebula(a, 20, 6, 110, 40, 'pink', 'pink2', 9)
    nebula(a, 40, 14, 100, 40, 'lav', 'violet2', 4)
    a.stars(0, 0, W - 1, 56, 120)
    # galaxy swirl
    for t in range(0, 300):
        ang = t * 0.12; rr = t * 0.05
        a.px(round(100 + math.cos(ang) * rr * 1.6), round(18 + math.sin(ang) * rr * 0.6), 'cream' if t < 60 else 'muted')
    # three panes
    for x in (0, 41, 85):
        a.rect(x, 0, x + 2, 58, 'panel'); a.line(x + 2, 0, x + 2, 58, 'border')
    a.rect(125, 0, 127, 58, 'panel')
    a.rect(0, 0, 127, 2, 'panel')
    a.poly([(0, 58), (128, 58), (128, 80), (0, 80)], 'panel'); a.line(0, 58, 127, 58, 'steel')
    # captain's chair silhouette
    a.ell(54, 48, 74, 60, 'black'); a.rect(56, 40, 72, 62, 'black'); a.ell(56, 36, 72, 46, 'black')
    a.rect(50, 54, 55, 58, 'black'); a.rect(73, 54, 78, 58, 'black'); a.rect(62, 62, 66, 72, 'black'); a.rect(56, 72, 72, 74, 'black')
    a.px(51, 54, 'red'); a.px(77, 54, 'mint')
    blink_row(a, 4, 46, 66, ['lav', 'line', 'mint', 'line'], 3); blink_row(a, 84, 124, 66, ['butter', 'line', 'red', 'line'], 3)
    a.save('bridge_2_nebula')

def bridge_warp():
    a = Art('deep', 13)
    cx, cy = 64, 28
    for i in range(110):
        ang = a.r.random() * 2 * math.pi; r0 = a.r.uniform(4, 20); r1 = r0 + a.r.uniform(8, 40)
        k = a.r.choice(['cream', 'lav', 'muted', 'lav2', 'violet'])
        a.line(cx + math.cos(ang) * r0, cy + math.sin(ang) * r0 * 0.7, cx + math.cos(ang) * r1, cy + math.sin(ang) * r1 * 0.7, k)
    a.disc(cx, cy, 3, 'cream'); a.disc(cx, cy, 1, 'white')
    # rounded window frame
    for y in range(H):
        for x in range(W):
            dx, dy = (x - 64) / 70, (y - 30) / 36
            if dx * dx + dy * dy > 1: a.px(x, y, 'panel')
            elif dx * dx + dy * dy > 0.93: a.px(x, y, 'border')
    a.poly([(0, 60), (128, 60), (128, 80), (0, 80)], 'panel'); a.line(0, 60, 127, 60, 'steel')
    a.rect(44, 64, 84, 72, 'glass'); a.box(44, 64, 84, 72, 'border')
    for i, ch in enumerate('WARP'):
        pass
    for i in range(10): a.rect(46 + i * 4, 66, 48 + i * 4, 70, 'lav' if i < 8 else 'line')
    blink_row(a, 4, 40, 70, ['mint', 'line', 'butter'], 3); blink_row(a, 88, 124, 70, ['red', 'line', 'lav'], 3)
    a.save('bridge_3_warp')

# ------------------------------------------------------------------ GALLEY
def portholes(a, xs, y, r=6):
    for x in xs:
        a.disc(x, y, r + 1, 'steel'); a.disc(x, y, r, 'glass')
        for _ in range(4): a.px(x + a.r.randint(-r + 2, r - 2), y + a.r.randint(-r + 2, r - 2), 'cream')
        a.px(x - r + 2, y - 2, 'glass2'); a.px(x - r + 3, y - 3, 'glass2')

def galley_mess():
    a = Art('night', 21)
    a.rect(0, 0, 127, 46, 'panel')
    for x in range(0, 128, 16): a.line(x, 0, x, 46, 'hi')
    a.line(0, 46, 127, 46, 'border')
    portholes(a, (20, 64, 108), 22, 7)
    # hanging lamps
    for x in (42, 86):
        a.line(x, 0, x, 8, 'steel'); a.poly([(x - 5, 12), (x + 5, 12), (x + 3, 8), (x - 3, 8)], 'butter2'); a.rect(x - 2, 12, x + 2, 12, 'butter')
        for i in range(3): a.px(x - 1 + i, 13, 'butter')
    a.rect(0, 47, 127, 79, 'night')
    for x in range(0, 128, 8): a.line(x, 47, x, 79, 'deep')
    # long tables with trays
    for (y, x0, x1) in ((56, 6, 58), (56, 70, 122), (68, 14, 114)):
        a.rect(x0, y, x1, y + 3, 'steel'); a.line(x0, y, x1, y, 'steel2'); a.rect(x0 + 2, y + 4, x0 + 3, y + 9, 'border'); a.rect(x1 - 3, y + 4, x1 - 2, y + 9, 'border')
        for x in range(x0 + 4, x1 - 8, 12):
            a.rect(x, y - 2, x + 6, y - 1, 'muted'); a.px(x + 1, y - 3, a.r.choice(['peach', 'mint', 'butter', 'pink'])); a.px(x + 4, y - 3, a.r.choice(['peach', 'mint', 'pink']))
            a.rect(x + 8, y - 3, x + 8, y - 1, 'lav')
    a.save('galley_1_mess')

def galley_kitchen():
    a = Art('night', 22)
    a.rect(0, 0, 127, 50, 'panel')
    for y in range(0, 50, 6):
        for x in range((y // 6) % 2 * 4, 128, 8): a.rect(x, y, x + 6, y + 4, 'hi')
    # shelves with jars
    for y in (12, 24):
        a.rect(6, y, 54, y + 1, 'steel')
        for x in range(8, 52, 6):
            k = a.r.choice(['peach', 'mint', 'pink', 'butter', 'lav'])
            h = a.r.randint(3, 5); a.rect(x, y - h, x + 3, y - 1, k); a.rect(x, y - h, x + 3, y - h, 'cream')
    portholes(a, (78,), 18, 8)
    # fridge
    a.rect(100, 4, 122, 56, 'steel'); a.box(100, 4, 122, 56, 'steel2'); a.line(100, 24, 122, 24, 'border'); a.rect(103, 10, 104, 18, 'cream'); a.rect(103, 28, 104, 38, 'cream')
    a.px(118, 8, 'mint')
    # counter + stove
    a.rect(0, 50, 98, 56, 'steel2'); a.rect(0, 57, 98, 79, 'border')
    for x in range(4, 96, 16): a.box(x, 60, x + 13, 76, 'steel'); a.rect(x + 5, 62, x + 8, 62, 'steel2')
    for x, k in ((14, 'red'), (36, 'peach'), (58, 'mint')):
        a.rect(x, 43, x + 12, 49, 'muted'); a.rect(x - 1, 43, x + 13, 43, 'steel2'); a.rect(x + 2, 44, x + 10, 45, k)
        for i in range(5):
            sx = x + 3 + i * 2; a.px(sx + (i % 2), 40 - i % 3, 'steel2'); a.px(sx, 36 - i % 2, 'muted')
        a.rect(x + 1, 50, x + 11, 50, 'red2')
    a.save('galley_2_kitchen')

def galley_garden():
    a = Art('night', 23)
    a.rect(0, 0, 127, 79, 'deep')
    portholes(a, (64,), 22, 12)
    a.disc(70, 18, 4, 'lav2'); a.px(69, 17, 'lav')
    for x in (0, 104):
        pass
    # grow-light bars
    for x0 in (4, 84):
        a.rect(x0, 4, x0 + 38, 6, 'steel'); a.rect(x0 + 1, 7, x0 + 37, 7, 'pink')
        for y in range(9, 40, 3):
            for x in range(x0 + 2, x0 + 38, 4):
                if a.r.random() < 0.15: a.px(x, y, 'pink2')
        # trays of plants
        for y in (28, 50):
            a.rect(x0, y, x0 + 38, y + 4, 'steel'); a.line(x0, y, x0 + 38, y, 'steel2')
            for x in range(x0 + 3, x0 + 36, 5):
                h = a.r.randint(5, 10)
                a.line(x, y - 1, x, y - h, 'mint2')
                for j in range(1, h, 2):
                    a.px(x - 1, y - j, 'mint'); a.px(x + 1, y - j - 1, 'mint')
                if a.r.random() < 0.4: a.px(x, y - h - 1, a.r.choice(['red', 'butter', 'peach']))
    a.rect(0, 62, 127, 79, 'panel'); a.line(0, 62, 127, 62, 'border')
    for x in range(0, 128, 6): a.px(x, 64, 'mint2')
    a.save('galley_3_garden')

# ------------------------------------------------------------------ GYM
def plates(a, x, y, k='red', h=10):
    a.rect(x, y - h // 2, x + 2, y + h // 2, k); a.rect(x + 3, y - h // 2 + 2, x + 4, y + h // 2 - 2, k)

def gym_weights():
    a = Art('night', 31)
    a.rect(0, 0, 127, 52, 'panel')
    # big window with planet
    a.rect(30, 4, 98, 40, 'deep'); a.stars(31, 5, 97, 39, 40)
    a.planet(80, 30, 12, 'peach2', 'wood2', 'peach')
    a.box(30, 4, 98, 40, 'steel'); a.line(64, 4, 64, 40, 'steel')
    # rack with barbell
    for x in (6, 22):
        a.rect(x, 10, x + 2, 56, 'steel2')
    a.rect(4, 24, 26, 25, 'steel'); a.line(0, 22, 30, 22, 'cream'); plates(a, 2, 22, 'red', 12); plates(a, 24, 22, 'red', 12)
    # dumbbell rack right
    a.rect(102, 30, 126, 32, 'steel2'); a.rect(102, 42, 126, 44, 'steel2'); a.rect(104, 33, 105, 56, 'border'); a.rect(123, 33, 124, 56, 'border')
    for i, k in enumerate(['lav', 'mint', 'butter', 'peach']):
        x = 104 + i * 6; a.rect(x, 26, x + 4, 29, k); a.line(x + 1, 28, x + 3, 28, 'steel')
        a.rect(x, 38, x + 4, 41, k)
    # floor + bench
    a.rect(0, 53, 127, 79, 'night')
    for x in range(0, 128, 10): a.line(x, 53, x - 12, 79, 'deep')
    a.rect(44, 52, 84, 56, 'red2'); a.line(44, 52, 84, 52, 'red'); a.rect(48, 57, 50, 66, 'steel'); a.rect(78, 57, 80, 66, 'steel')
    a.line(32, 47, 96, 47, 'cream'); plates(a, 30, 47, 'lav', 14); plates(a, 94, 47, 'lav', 14); a.rect(46, 48, 47, 52, 'steel'); a.rect(81, 48, 82, 52, 'steel')
    a.save('gym_1_weights')

def gym_zerog():
    a = Art('deep', 32)
    a.stars(0, 0, W - 1, H - 1, 160)
    nebula(a, 0, 40, 128, 80, 'violet', 'violet2', 5)
    a.planet(18, 62, 22, 'mint2', 'glass2', 'mint')
    # floating astronaut doing a curl with a dumbbell
    cx, cy = 74, 32
    a.disc(cx, cy - 10, 6, 'cream'); a.ell(cx - 4, cy - 13, cx + 4, cy - 8, 'glass'); a.px(cx - 2, cy - 12, 'lav'); a.d.arc([cx - 4, cy - 13, cx + 4, cy - 7], 180, 360, fill=P['butter2'])
    a.rect(cx - 6, cy - 4, cx + 6, cy + 8, 'cream'); a.rect(cx - 6, cy + 2, cx + 6, cy + 3, 'lav')
    a.rect(cx - 9, cy - 3, cx - 7, cy + 5, 'cream'); a.rect(cx + 7, cy - 3, cx + 9, cy + 2, 'cream'); a.rect(cx + 7, cy - 8, cx + 9, cy - 3, 'cream')
    a.rect(cx + 6, cy - 11, cx + 12, cy - 9, 'steel2'); a.rect(cx + 5, cy - 12, cx + 6, cy - 8, 'peach'); a.rect(cx + 12, cy - 12, cx + 13, cy - 8, 'peach')
    a.rect(cx - 5, cy + 9, cx - 1, cy + 18, 'cream'); a.rect(cx + 1, cy + 9, cx + 5, cy + 16, 'cream'); a.rect(cx - 6, cy + 18, cx - 1, cy + 20, 'steel'); a.rect(cx + 1, cy + 16, cx + 6, cy + 18, 'steel')
    a.line(cx - 9, cy + 6, cx - 30, cy + 30, 'steel2')  # tether
    # floating plates and kettlebell
    plates(a, 104, 20, 'red', 10); a.disc(110, 52, 4, 'steel'); a.d.arc([107, 44, 113, 50], 180, 360, fill=P['steel2'])
    a.disc(40, 16, 3, 'lav'); a.line(38, 16, 42, 16, 'lav2')
    a.save('gym_2_zerog')

def gym_ring():
    a = Art('night', 33)
    # curved centrifuge corridor (floor curving up)
    a.rect(0, 0, 127, 79, 'panel')
    for y in range(80):
        for x in range(128):
            fy = 62 - ((x - 64) / 64) ** 2 * 26
            if y > fy: a.px(x, y, 'night' if (x // 8 + y // 8) % 2 else 'deep')
            elif y > fy - 1.2: a.px(x, y, 'border')
    # ceiling arches
    for x in range(8, 128, 24):
        a.line(x, 0, x + 6, 40 - abs(x - 64) // 3, 'hi')
    for y in range(4, 30, 8): blink_row(a, 10, 120, y, ['line', 'line', 'lav2'], 6)
    # treadmill and bike on the curve
    for x, kind in ((28, 'tread'), (64, 'bike'), (98, 'tread')):
        fy = int(62 - ((x - 64) / 64) ** 2 * 26)
        if kind == 'tread':
            a.rect(x - 9, fy - 3, x + 9, fy - 1, 'steel'); a.line(x - 9, fy - 3, x + 9, fy - 3, 'steel2'); a.line(x + 7, fy - 3, x + 9, fy - 14, 'steel2'); a.rect(x + 6, fy - 16, x + 11, fy - 14, 'glass'); a.px(x + 8, fy - 15, 'mint')
        else:
            a.disc(x - 5, fy - 4, 3, 'steel'); a.line(x - 5, fy - 4, x + 3, fy - 12, 'peach'); a.line(x + 3, fy - 12, x + 6, fy - 4, 'peach'); a.rect(x + 1, fy - 14, x + 5, fy - 13, 'steel2'); a.rect(x - 7, fy - 12, x - 4, fy - 11, 'steel2'); a.disc(x + 6, fy - 4, 3, 'steel')
    a.rect(52, 6, 76, 14, 'glass'); a.box(52, 6, 76, 14, 'border'); [a.rect(54 + i * 3, 12 - i % 4, 55 + i * 3, 12, 'mint') for i in range(7)]
    a.save('gym_3_ring')

# ------------------------------------------------------------------ MED BAY
def cross(a, x, y, k, s=3):
    a.rect(x - s, y - 1 - s // 3, x + s, y + 1 + s // 3, k); a.rect(x - 1 - s // 3, y - s, x + 1 + s // 3, y + s, k)

def medbay_bed():
    a = Art('night', 41)
    a.rect(0, 0, 127, 54, 'panel')
    for x in range(0, 128, 20): a.rect(x, 0, x + 1, 54, 'hi')
    a.line(0, 54, 127, 54, 'border')
    cross(a, 18, 18, 'red', 6); a.box(8, 8, 28, 28, 'red2')
    # heart monitor
    a.rect(42, 8, 86, 30, 'glass'); a.box(42, 8, 86, 30, 'steel')
    pts = [(44, 22), (52, 22), (54, 18), (56, 26), (59, 12), (62, 24), (64, 22), (74, 22), (76, 19), (78, 22), (84, 22)]
    for i in range(len(pts) - 1): a.line(*pts[i], *pts[i + 1], 'mint')
    a.px(80, 11, 'red'); a.rect(70, 11, 76, 12, 'mint2')
    a.line(64, 30, 64, 40, 'steel')
    # IV stand
    a.line(112, 8, 112, 58, 'steel2'); a.line(106, 8, 118, 8, 'steel2'); a.rect(108, 9, 114, 18, 'lav2'); a.rect(109, 12, 113, 17, 'lav'); a.line(111, 19, 96, 44, 'muted')
    a.rect(106, 58, 118, 59, 'steel')
    # bed
    a.rect(30, 42, 100, 48, 'cream'); a.rect(30, 40, 46, 44, 'white'); a.rect(46, 41, 100, 44, 'lav2'); a.rect(28, 48, 102, 52, 'steel'); a.rect(32, 53, 34, 66, 'steel2'); a.rect(96, 53, 98, 66, 'steel2'); a.rect(28, 34, 30, 52, 'steel2')
    a.rect(0, 55, 127, 79, 'night')
    for x in range(0, 128, 16): a.line(x, 55, x, 79, 'deep')
    a.save('medbay_1_bed')

def medbay_pod():
    a = Art('deep', 42)
    a.rect(0, 0, 127, 79, 'night')
    for y in range(0, 80, 10): a.line(0, y, 127, y, 'deep')
    # scanner pod
    a.ell(44, 4, 84, 16, 'steel'); a.ell(44, 58, 84, 70, 'steel')
    a.rect(46, 10, 82, 64, 'glass')
    for y in range(10, 64):
        for x in range(46, 83):
            if BAYER[y % 4][x % 4] < 3: a.px(x, y, 'mint2')
    a.line(46, 10, 46, 64, 'steel2'); a.line(82, 10, 82, 64, 'steel2'); a.line(50, 12, 50, 62, 'cream')
    # figure inside (silhouette)
    a.disc(64, 20, 4, 'mint2'); a.rect(59, 25, 69, 42, 'mint2'); a.rect(60, 43, 63, 58, 'mint2'); a.rect(65, 43, 68, 58, 'mint2')
    a.line(46, 34, 82, 34, 'mint'); a.line(46, 35, 82, 35, 'mint2')
    a.ell(48, 6, 80, 12, 'mint')
    # DNA hologram
    for y in range(8, 54):
        x1 = 108 + math.sin(y * 0.35) * 7; x2 = 108 - math.sin(y * 0.35) * 7
        a.px(round(x1), y, 'lav'); a.px(round(x2), y, 'pink')
        if y % 4 == 0: a.line(round(x1), y, round(x2), y, 'lav2')
    a.ell(98, 54, 118, 58, 'steel'); a.ell(100, 54, 116, 56, 'lav2')
    # readout screen
    a.rect(8, 12, 34, 40, 'glass'); a.box(8, 12, 34, 40, 'steel')
    for i, k in enumerate(['mint', 'mint', 'butter', 'mint', 'red']):
        a.line(11, 16 + i * 5, 11 + a.r.randint(8, 20), 16 + i * 5, k)
    cross(a, 21, 46, 'red', 4)
    a.rect(0, 66, 127, 79, 'panel'); a.line(0, 66, 127, 66, 'border')
    a.save('medbay_2_pod')

def medbay_lab():
    a = Art('night', 43)
    a.rect(0, 0, 127, 52, 'panel')
    portholes(a, (110,), 16, 8)
    # shelves of vials
    for y in (14, 28, 42):
        a.rect(4, y, 92, y + 1, 'steel')
        for x in range(6, 90, 5):
            k = a.r.choice(['mint', 'pink', 'lav', 'butter', 'red', 'violet'])
            a.rect(x, y - 6, x + 2, y - 1, 'glass2'); a.rect(x, y - a.r.randint(2, 5), x + 2, y - 1, k); a.px(x + 1, y - 7, 'steel2')
    # bench with scale and microscope
    a.rect(0, 52, 127, 56, 'steel2'); a.rect(0, 57, 127, 79, 'border')
    for x in range(6, 124, 20): a.box(x, 60, x + 16, 76, 'steel')
    a.rect(20, 46, 40, 51, 'steel'); a.rect(22, 44, 38, 45, 'cream'); a.rect(26, 47, 34, 49, 'glass'); a.rect(27, 48, 32, 48, 'mint')
    a.rect(70, 42, 74, 51, 'steel'); a.line(70, 42, 80, 34, 'steel2', 3); a.rect(78, 30, 82, 34, 'steel'); a.rect(66, 50, 84, 51, 'steel')
    a.rect(100, 40, 110, 51, 'glass2'); a.rect(101, 45, 109, 51, 'pink'); a.rect(103, 36, 107, 40, 'glass2')
    for i in range(3): a.px(104 + i, 33 - i * 2, 'pink2')
    a.save('medbay_3_lab')

# ------------------------------------------------------------------ COMMS
def comms_dish():
    a = Art('deep', 51)
    a.stars(0, 0, W - 1, 60, 130)
    a.planet(98, 70, 34, 'lav2', 'glass2', 'lav')
    for i in range(6): a.px(80 + i * 5, 50 + (i % 2) * 3, 'mint')
    # hull and dish
    a.poly([(0, 62), (70, 56), (90, 80), (0, 80)], 'panel'); a.line(0, 62, 70, 56, 'steel')
    a.rect(30, 40, 33, 58, 'steel2'); a.rect(24, 56, 40, 58, 'steel')
    a.d.chord([12, 18, 44, 50], 120, 300, fill=P['steel2']); a.d.arc([12, 18, 44, 50], 120, 300, fill=P['cream'])
    a.line(28, 34, 40, 26, 'steel'); a.disc(41, 25, 2, 'red')
    for r in (8, 14, 20):
        a.d.arc([41 - r, 25 - r, 41 + r, 25 + r], 300, 30, fill=P['mint'])
    # second small antenna
    a.line(58, 56, 58, 38, 'steel2'); a.line(54, 42, 62, 42, 'steel2'); a.line(55, 46, 61, 46, 'steel2'); a.px(58, 37, 'butter')
    blink_row(a, 4, 60, 70, ['line', 'lav2', 'line'], 4)
    a.save('comms_1_dish')

def comms_console():
    a = Art('night', 52)
    a.rect(0, 0, 127, 79, 'panel')
    # big screens
    for i, (x0, k) in enumerate(((4, 'mint'), (46, 'lav'), (88, 'pink'))):
        a.rect(x0, 6, x0 + 36, 34, 'glass'); a.box(x0, 6, x0 + 36, 34, 'steel')
        if i == 0:
            for x in range(x0 + 2, x0 + 35):
                y = 20 + math.sin(x * 0.5) * 6 * math.sin(x * 0.08)
                a.px(x, round(y), k)
        elif i == 1:
            a.disc(x0 + 18, 20, 11, 'glass2'); a.d.ellipse([x0 + 7, 9, x0 + 29, 31], outline=P['lav2']); a.d.ellipse([x0 + 12, 14, x0 + 24, 26], outline=P['lav2'])
            a.line(x0 + 18, 20, x0 + 27, 13, k); a.px(x0 + 23, 16, 'butter'); a.px(x0 + 12, 24, 'red')
        else:
            for j in range(4):
                a.rect(x0 + 3, 9 + j * 6, x0 + 3 + a.r.randint(10, 28), 11 + j * 6, 'pink2' if j % 2 else 'hi')
            a.rect(x0 + 3, 9, x0 + 5, 11, k)
    # console desk
    a.poly([(0, 46), (128, 46), (128, 80), (0, 80)], 'hi'); a.line(0, 46, 127, 46, 'steel')
    for x in range(6, 124, 6):
        a.rect(x, 52, x + 3, 54, a.r.choice(['steel', 'steel', 'lav2', 'mint2', 'red2']))
        a.rect(x, 58, x + 3, 60, a.r.choice(['steel', 'border']))
    # headset and mic
    a.d.arc([54, 34, 74, 50], 180, 360, fill=P['steel2']); a.rect(53, 40, 56, 46, 'steel'); a.rect(72, 40, 75, 46, 'steel'); a.line(56, 45, 62, 48, 'steel'); a.px(62, 48, 'red')
    a.rect(0, 70, 127, 79, 'panel')
    a.save('comms_2_console')

def comms_relay():
    a = Art('deep', 53)
    a.stars(0, 0, W - 1, H - 1, 160)
    nebula(a, 30, 10, 100, 70, 'lav', 'lav2', 4)
    # two ships far apart with a beam via a satellite
    def ship(x, y, k):
        a.poly([(x, y), (x + 14, y + 3), (x, y + 6)], 'steel2'); a.rect(x - 3, y + 1, x, y + 5, 'steel'); a.px(x - 4, y + 2, k); a.px(x - 4, y + 4, k); a.px(x + 8, y + 3, 'lav')
    ship(10, 52, 'peach')
    a.poly([(118, 14), (104, 17), (118, 20)], 'steel2'); a.rect(118, 15, 121, 19, 'steel'); a.px(122, 16, 'pink'); a.px(122, 18, 'pink'); a.px(110, 17, 'lav')
    sx, sy = 64, 36
    a.rect(sx - 3, sy - 3, sx + 3, sy + 3, 'butter2'); a.rect(sx - 2, sy - 2, sx + 2, sy + 2, 'butter')
    a.rect(sx - 16, sy - 2, sx - 5, sy + 2, 'lav2'); a.rect(sx + 5, sy - 2, sx + 16, sy + 2, 'lav2')
    for x in list(range(sx - 15, sx - 5, 2)) + list(range(sx + 6, sx + 16, 2)): a.line(x, sy - 2, x, sy + 2, 'glass')
    a.line(sx, sy - 3, sx, sy - 8, 'steel2'); a.px(sx, sy - 9, 'red')
    for i in range(0, 50, 2):
        t = i / 50
        a.px(round(26 + (sx - 26) * t), round(55 + (sy - 55) * t), 'mint')
        a.px(round(sx + (104 - sx) * t), round(sy + (17 - sy) * t), 'pink')
    a.save('comms_3_relay')

# ------------------------------------------------------------------ LOG ROOM
def log_servers():
    a = Art('night', 61)
    a.rect(0, 0, 127, 79, 'deep')
    for x0 in range(2, 128, 25):
        a.rect(x0, 2, x0 + 21, 66, 'panel'); a.box(x0, 2, x0 + 21, 66, 'border')
        for y in range(6, 64, 5):
            a.rect(x0 + 2, y, x0 + 19, y + 3, 'hi')
            for x in range(x0 + 3, x0 + 18, 3):
                if a.r.random() < 0.5: a.px(x, y + 1, a.r.choice(['mint', 'mint', 'lav', 'butter', 'red']))
            a.line(x0 + 13, y + 2, x0 + 18, y + 2, 'line')
    a.rect(0, 67, 127, 79, 'panel'); a.line(0, 67, 127, 67, 'border')
    for x in range(0, 128, 4): a.px(x, 72, 'lav2')
    a.save('log_1_servers')

def log_chart():
    a = Art('night', 62)
    a.rect(0, 0, 127, 79, 'panel')
    # holo wall: star map with route + line chart
    a.rect(6, 4, 121, 50, 'glass'); a.box(6, 4, 121, 50, 'steel')
    for x in range(8, 120, 10): a.line(x, 5, x, 49, 'glass2')
    for y in range(8, 50, 8): a.line(7, y, 120, y, 'glass2')
    route = [(14, 40), (30, 32), (44, 36), (60, 22), (76, 26), (92, 14), (112, 10)]
    for i in range(len(route) - 1): a.line(*route[i], *route[i + 1], 'butter')
    for p in route: a.rect(p[0] - 1, p[1] - 1, p[0] + 1, p[1] + 1, 'butter');
    a.disc(112, 10, 2, 'peach')
    for i in range(10): a.rect(14 + i * 10, 46 - a.r.randint(2, 10), 18 + i * 10, 46, 'lav2')
    a.planet(36, 16, 5, 'violet2', 'glass2', 'violet')
    # desk + projector
    a.poly([(0, 58), (128, 58), (128, 80), (0, 80)], 'hi'); a.line(0, 58, 127, 58, 'steel')
    a.ell(54, 54, 74, 60, 'steel'); a.rect(62, 50, 66, 55, 'steel2'); a.px(64, 49, 'lav')
    for i in range(4): a.rect(10 + i * 8, 62, 15 + i * 8, 70, a.r.choice(['peach2', 'lav2', 'mint2', 'pink2']))
    a.save('log_2_chart')

def log_library():
    a = Art('night', 63)
    a.rect(0, 0, 127, 79, 'panel')
    for y in (16, 34, 52):
        a.rect(0, y, 127, y + 2, 'wood'); a.line(0, y, 127, y, 'peach2')
        x = 2
        while x < 124:
            w = a.r.choice([2, 3, 3, 4]); h = a.r.randint(9, 13); k = a.r.choice(['lav2', 'mint2', 'pink2', 'peach2', 'violet2', 'butter2', 'red2'])
            if a.r.random() < 0.08: x += 4; continue
            a.rect(x, y - h, x + w - 1, y - 1, k); a.px(x, y - h + 3, 'cream')
            x += w + (1 if a.r.random() < 0.2 else 0)
    # data tablets glowing on bottom
    a.rect(0, 55, 127, 79, 'night')
    a.rect(40, 62, 88, 66, 'wood'); a.rect(42, 67, 44, 79, 'wood2'); a.rect(84, 67, 86, 79, 'wood2')
    a.rect(48, 58, 60, 61, 'glass'); a.line(50, 59, 58, 59, 'lav'); a.rect(66, 58, 78, 61, 'glass'); a.line(68, 59, 74, 59, 'mint')
    a.ell(58, 50, 70, 58, 'butter2'); a.line(64, 58, 64, 62, 'steel'); a.ell(60, 51, 68, 55, 'butter')
    a.save('log_3_library')

# ------------------------------------------------------------------ QUARTERS
def quarters_bunks():
    a = Art('night', 71)
    a.rect(0, 0, 127, 79, 'panel')
    portholes(a, (64,), 22, 10)
    a.planet(68, 26, 4, 'mint2', 'glass2', 'mint')
    for x0, k in ((4, 'peach2'), (88, 'lav2')):
        a.rect(x0, 4, x0 + 36, 6, 'steel'); a.rect(x0, 4, x0 + 1, 70, 'steel'); a.rect(x0 + 35, 4, x0 + 36, 70, 'steel')
        for y in (20, 50):
            a.rect(x0 + 2, y, x0 + 34, y + 4, 'steel2'); a.rect(x0 + 2, y - 4, x0 + 34, y - 1, k); a.rect(x0 + 3, y - 6, x0 + 10, y - 3, 'cream')
        for y in range(8, 48, 4): a.line(x0 + 33, y, x0 + 35, y, 'steel2')
    # posters
    a.rect(48, 40, 58, 54, 'glass2'); a.disc(53, 46, 3, 'peach'); a.rect(70, 40, 80, 54, 'glass2'); a.poly([(75, 42), (78, 50), (72, 50)], 'butter')
    a.rect(0, 70, 127, 79, 'night')
    a.save('quarters_1_bunks')

def quarters_cabin():
    a = Art('night', 72)
    a.rect(0, 0, 127, 79, 'panel')
    a.rect(60, 6, 122, 40, 'deep'); a.stars(61, 7, 121, 39, 40); a.planet(98, 24, 10, 'pink2', 'violet2', 'pink', ring='lav')
    a.box(60, 6, 122, 40, 'steel'); a.line(91, 6, 91, 40, 'steel')
    # desk, lamp, chair
    a.rect(4, 44, 56, 47, 'wood'); a.rect(6, 48, 8, 66, 'wood2'); a.rect(52, 48, 54, 66, 'wood2')
    a.line(12, 43, 12, 30, 'steel2'); a.line(12, 30, 20, 26, 'steel2'); a.poly([(17, 24), (25, 28), (22, 31)], 'butter2'); a.px(22, 30, 'butter')
    for y in range(31, 44):
        for x in range(16, 34):
            if BAYER[y % 4][x % 4] < (44 - y) * 0.3 and abs(x - 22 - (y - 31) * 0.5) < (y - 29): a.px(x, y, 'butter2')
    a.rect(30, 38, 46, 43, 'glass'); a.box(30, 38, 46, 43, 'steel'); a.line(32, 40, 42, 40, 'mint')
    a.rect(62, 48, 124, 56, 'lav2'); a.rect(62, 44, 76, 48, 'cream'); a.rect(60, 56, 126, 60, 'wood')
    # plant
    a.rect(108, 36, 114, 44, 'peach2'); [a.px(109 + i % 5, 34 - i // 2, 'mint') for i in range(10)]
    a.rect(0, 66, 127, 79, 'night')
    a.save('quarters_2_cabin')

def quarters_lockers():
    a = Art('night', 73)
    a.rect(0, 0, 127, 79, 'panel')
    # suit lockers with astronaut suits hanging
    for i, x0 in enumerate(range(4, 124, 30)):
        a.rect(x0, 4, x0 + 26, 70, 'hi'); a.box(x0, 4, x0 + 26, 70, 'border')
        a.rect(x0 + 2, 8, x0 + 24, 9, 'steel2')
        cx = x0 + 13; k = ['peach', 'lav', 'mint', 'pink'][i]
        a.disc(cx, 18, 6, 'cream'); a.ell(cx - 4, 15, cx + 4, 21, 'glass'); a.px(cx - 2, 16, 'lav')
        a.rect(cx - 7, 24, cx + 7, 46, 'cream'); a.rect(cx - 7, 34, cx + 7, 35, k); a.rect(cx - 10, 25, cx - 8, 42, 'cream'); a.rect(cx + 8, 25, cx + 10, 42, 'cream')
        a.rect(cx - 6, 47, cx - 1, 62, 'cream'); a.rect(cx + 1, 47, cx + 6, 62, 'cream'); a.rect(cx - 7, 62, cx - 1, 65, 'steel'); a.rect(cx + 1, 62, cx + 7, 65, 'steel')
        a.rect(cx - 3, 27, cx + 3, 31, 'steel2'); a.px(cx - 2, 28, 'red'); a.px(cx, 28, 'mint')
        a.rect(x0 + 2, 66, x0 + 24, 67, k)
    a.rect(0, 71, 127, 79, 'night'); a.rect(10, 72, 118, 74, 'wood')
    a.save('quarters_3_lockers')

ALL = [bridge_viewport, bridge_nebula, bridge_warp, galley_mess, galley_kitchen, galley_garden, gym_weights, gym_zerog, gym_ring,
       medbay_bed, medbay_pod, medbay_lab, comms_dish, comms_console, comms_relay, log_servers, log_chart, log_library,
       quarters_bunks, quarters_cabin, quarters_lockers]
if __name__ == '__main__':
    for f in ALL: f()
    names = [f.__name__ for f in ALL]
    sheet = Image.new('RGB', (W * 3 * 3 + 8, (H * 3 + 4) * 7), (0, 0, 0))
    for i, n in enumerate(names):
        im = Image.open(f"{OUT}/{'_'.join([n.split('_')[0], str(i % 3 + 1), n.split('_', 1)[1]])}.png").resize((W * 3, H * 3), Image.NEAREST)
        sheet.paste(im, ((i % 3) * (W * 3 + 4), (i // 3) * (H * 3 + 4)))
    sheet.save('/tmp/banners_sheet.png')

# ------------------------------------------------------------------ more BRIDGE
def bridge_earthrise():
    a = Art('deep', 14)
    a.stars(0, 0, W - 1, 50, 110)
    # big planet horizon (earth) at the bottom of the window
    for y in range(30, 60):
        for x in range(W):
            dx, dy = (x - 64) / 110, (y - 120) / 90
            d = dx * dx + dy * dy
            if d < 1:
                k = 'lav2'
                n = (math.sin(x * 0.21 + y * 0.4) + math.sin(x * 0.07 - y * 0.3)) * 0.5
                if n > 0.35: k = 'mint2'
                if n > 0.75: k = 'mint'
                if math.sin(x * 0.17) * math.sin(y * 0.55 + x * 0.05) > 0.7: k = 'cream'
                if d > 0.97: k = 'lav'
                a.px(x, y, k)
            elif d < 1.05 and BAYER[y % 4][x % 4] < 6: a.px(x, y, 'lav2')
    # sun flare at the rim
    a.disc(28, 34, 3, 'white'); 
    for r, k in ((6, 'butter'), (10, 'butter2')):
        for t in range(0, 360, 4):
            if a.r.random() < 0.6: a.px(round(28 + math.cos(math.radians(t)) * r), round(34 + math.sin(math.radians(t)) * r * 0.5), k)
    a.line(10, 34, 46, 34, 'butter')
    a.disc(104, 14, 4, 'muted'); a.px(103, 13, 'cream'); a.px(105, 15, 'steel')  # moon
    # frame: hexagonal window
    a.poly([(0, 0), (20, 0), (0, 20)], 'panel'); a.poly([(128, 0), (108, 0), (128, 20)], 'panel')
    a.line(20, 0, 0, 20, 'border'); a.line(108, 0, 127, 19, 'border')
    a.rect(0, 0, 127, 2, 'panel')
    a.poly([(0, 58), (128, 58), (128, 80), (0, 80)], 'panel'); a.line(0, 58, 127, 58, 'steel')
    # two pilot seats (the brothers)
    for cx, k in ((40, 'peach'), (88, 'lav')):
        a.ell(cx - 9, 46, cx + 9, 62, 'black'); a.rect(cx - 8, 52, cx + 8, 66, 'black'); a.rect(cx - 7, 46, cx + 7, 48, k)
    blink_row(a, 4, 124, 70, ['mint', 'line', 'butter', 'line', 'lav'], 3)
    a.save('bridge_4_earthrise')

def bridge_asteroids():
    a = Art('deep', 15)
    a.stars(0, 0, W - 1, 56, 100)
    a.planet(20, 14, 9, 'peach2', 'wood2', 'peach')
    def rock(cx, cy, r):
        pts = [(cx + math.cos(t) * r * a.r.uniform(.7, 1.1), cy + math.sin(t) * r * a.r.uniform(.6, 1.0)) for t in [i * 0.8 for i in range(8)]]
        a.poly(pts, 'steel'); a.poly([(x - 1, y - 1) for x, y in pts[3:7]], 'border')
        a.px(cx - r // 3, cy - r // 3, 'steel2'); a.px(cx + r // 4, cy, 'border')
    for cx, cy, r in ((50, 20, 6), (82, 30, 9), (104, 12, 4), (36, 40, 3), (116, 42, 5), (66, 44, 2), (94, 50, 2)): rock(cx, cy, r)
    # HUD reticle on the big rock
    cx, cy = 82, 30
    for t in range(0, 360, 6):
        if t % 90 > 20: a.px(round(cx + math.cos(math.radians(t)) * 14), round(cy + math.sin(math.radians(t)) * 14), 'mint')
    a.line(cx - 20, cy, cx - 16, cy, 'mint'); a.line(cx + 16, cy, cx + 20, cy, 'mint'); a.line(cx, cy - 20, cx, cy - 16, 'mint'); a.line(cx, cy + 16, cx, cy + 20, 'mint')
    a.rect(cx + 16, cy - 18, cx + 30, cy - 15, 'mint2'); a.line(cx + 17, cy - 17, cx + 27, cy - 17, 'mint')
    # frame + console
    a.rect(0, 0, 3, 56, 'panel'); a.rect(124, 0, 127, 56, 'panel'); a.rect(0, 0, 127, 2, 'panel')
    a.poly([(0, 56), (128, 56), (128, 80), (0, 80)], 'panel'); a.line(0, 56, 127, 56, 'steel')
    a.rect(4, 60, 30, 70, 'glass'); a.box(4, 60, 30, 70, 'border')
    for i in range(5): a.px(8 + i * 5, 63 + (i % 2) * 3, 'red' if i == 2 else 'mint')
    a.rect(98, 60, 124, 70, 'glass'); a.box(98, 60, 124, 70, 'border'); a.rect(101, 63, 101 + 16, 66, 'peach2'); a.rect(101, 63, 101 + 10, 66, 'peach')
    a.disc(64, 66, 5, 'steel'); a.disc(64, 66, 3, 'border'); a.rect(63, 60, 65, 62, 'red')  # joystick base
    blink_row(a, 34, 94, 74, ['lav', 'line', 'mint', 'line'], 3)
    a.save('bridge_5_asteroids')

def bridge_docking():
    a = Art('deep', 16)
    a.stars(0, 0, W - 1, 56, 120)
    nebula(a, 70, 4, 126, 30, 'mint', 'mint2', 3)
    # space station ahead: ring + hub
    cx, cy = 64, 26
    a.d.ellipse([cx - 30, cy - 9, cx + 30, cy + 9], outline=P['steel2']); a.d.ellipse([cx - 28, cy - 7, cx + 28, cy + 7], outline=P['steel'])
    a.rect(cx - 2, cy - 16, cx + 2, cy + 16, 'steel'); a.rect(cx - 6, cy - 5, cx + 6, cy + 5, 'steel2'); a.rect(cx - 4, cy - 3, cx + 4, cy + 3, 'glass2')
    for i in range(-24, 26, 8): a.px(cx + i, cy + (8 if abs(i) < 20 else 5), 'butter')
    a.rect(cx - 22, cy - 2, cx - 14, cy + 2, 'lav2'); a.rect(cx + 14, cy - 2, cx + 22, cy + 2, 'lav2')
    a.px(cx, cy - 17, 'red'); a.rect(cx - 1, cy + 4, cx + 1, cy + 5, 'mint')
    # approach guide lights converging
    for i in range(6):
        t = i / 6
        a.px(round(20 + (cx - 6 - 20) * t), round(56 + (cy + 6 - 56) * t), 'mint'); a.px(round(108 + (cx + 6 - 108) * t), round(56 + (cy + 6 - 56) * t), 'mint')
    # window frame w/ split
    a.poly([(0, 0), (8, 0), (2, 56), (0, 56)], 'panel'); a.poly([(128, 0), (120, 0), (126, 56), (128, 56)], 'panel'); a.rect(0, 0, 127, 2, 'panel')
    a.poly([(0, 56), (128, 56), (128, 80), (0, 80)], 'panel'); a.line(0, 56, 127, 56, 'steel')
    a.rect(44, 60, 84, 70, 'glass'); a.box(44, 60, 84, 70, 'border')
    a.line(64, 61, 64, 69, 'mint2'); a.line(45, 65, 83, 65, 'mint2'); a.rect(62, 63, 66, 67, 'mint')
    blink_row(a, 4, 40, 66, ['butter', 'line', 'mint'], 3); blink_row(a, 88, 124, 66, ['lav', 'line', 'red'], 3)
    blink_row(a, 6, 122, 74, ['line', 'line', 'lav2', 'mint2'], 4)
    a.save('bridge_6_docking')

# ------------------------------------------------------------------ more GALLEY
def galley_diner():
    a = Art('night', 24)
    a.rect(0, 0, 127, 79, 'panel')
    # wide window to space
    a.rect(6, 6, 121, 34, 'deep'); a.stars(7, 7, 120, 33, 60); a.planet(100, 20, 8, 'pink2', 'violet2', 'pink', ring='butter2')
    for x in (6, 44, 83, 121): a.rect(x, 6, x + 1, 34, 'steel')
    a.rect(6, 5, 122, 6, 'steel')
    # neon sign
    a.rect(20, 10, 40, 18, 'black'); a.box(20, 10, 40, 18, 'pink')
    for i, x in enumerate((23, 29, 35)):  # E A T
        k = 'pink'
        if i == 0: a.line(x, 12, x, 16, k); a.line(x, 12, x + 3, 12, k); a.line(x, 14, x + 2, 14, k); a.line(x, 16, x + 3, 16, k)
        if i == 1: a.line(x, 13, x, 16, k); a.line(x + 3, 13, x + 3, 16, k); a.line(x + 1, 12, x + 2, 12, k); a.line(x, 14, x + 3, 14, k)
        if i == 2: a.line(x, 12, x + 3, 12, k); a.line(x + 1, 12, x + 1, 16, k); a.line(x + 2, 12, x + 2, 16, k)
    # checker floor
    a.rect(0, 58, 127, 79, 'night')
    for y in range(58, 80, 4):
        for x in range(0, 128, 4):
            if (x // 4 + y // 4) % 2: a.rect(x, y, x + 3, y + 3, 'hi')
    # booths: red seats + tables
    for x0 in (4, 68):
        a.rect(x0, 36, x0 + 8, 58, 'red2'); a.rect(x0, 36, x0 + 8, 38, 'red'); a.rect(x0 + 48, 36, x0 + 56, 58, 'red2'); a.rect(x0 + 48, 36, x0 + 56, 38, 'red')
        a.rect(x0 + 12, 44, x0 + 44, 47, 'cream'); a.line(x0 + 12, 44, x0 + 44, 44, 'white'); a.rect(x0 + 27, 48, x0 + 29, 58, 'steel2')
        a.rect(x0 + 16, 41, x0 + 18, 43, 'butter'); a.rect(x0 + 22, 40, x0 + 24, 43, 'peach'); a.rect(x0 + 34, 41, x0 + 38, 43, 'muted'); a.px(x0 + 36, 40, 'peach')
        a.rect(x0 + 40, 39, x0 + 41, 43, 'mint')
    a.save('galley_4_diner')

def galley_replicator():
    a = Art('night', 25)
    a.rect(0, 0, 127, 79, 'panel')
    for x in range(0, 128, 12): a.line(x, 0, x, 60, 'hi')
    # replicator alcove
    a.rect(40, 6, 88, 58, 'steel'); a.rect(44, 10, 84, 50, 'black'); a.box(40, 6, 88, 58, 'steel2')
    for y in range(10, 50):
        for x in range(44, 85):
            if BAYER[y % 4][x % 4] < (1 + (y - 10) // 8) and abs(x - 64) < 12: a.px(x, y, 'lav2')
    for x in range(52, 77, 2): a.px(x, 12 + (x % 3), 'lav')
    a.rect(52, 10, 76, 12, 'lav'); 
    # plate with meal materializing
    a.ell(50, 42, 78, 48, 'cream'); a.ell(54, 39, 74, 45, 'peach2'); a.rect(58, 38, 62, 41, 'mint'); a.rect(66, 38, 70, 42, 'butter'); a.px(63, 37, 'red')
    for i in range(8): a.px(52 + i * 3, 30 + (i * 7) % 9, 'cream')
    a.rect(40, 50, 88, 52, 'steel2')
    # menu screens either side
    for x0, k in ((6, 'mint'), (96, 'peach')):
        a.rect(x0, 10, x0 + 26, 44, 'glass'); a.box(x0, 10, x0 + 26, 44, 'steel')
        for j in range(5):
            a.rect(x0 + 3, 14 + j * 6, x0 + 5, 16 + j * 6, k); a.line(x0 + 8, 15 + j * 6, x0 + 8 + a.r.randint(6, 14), 15 + j * 6, 'muted')
    a.rect(0, 60, 127, 79, 'night'); a.line(0, 60, 127, 60, 'border')
    a.rect(30, 64, 98, 68, 'steel2'); a.line(30, 64, 98, 64, 'cream')
    a.save('galley_5_replicator')

def galley_pantry():
    a = Art('night', 26)
    a.rect(0, 0, 127, 79, 'deep')
    for x in range(0, 128, 32): a.rect(x, 0, x + 1, 64, 'line')
    # shelves of cans and ration packs
    for y in (16, 34):
        a.rect(0, y, 127, y + 1, 'steel')
        x = 2
        while x < 120:
            kind = a.r.choice(['can', 'can', 'box', 'jar'])
            k = a.r.choice(['red', 'peach', 'mint', 'lav', 'butter', 'pink'])
            if kind == 'can': a.rect(x, y - 6, x + 3, y - 1, 'steel2'); a.rect(x, y - 4, x + 3, y - 3, k); x += 5
            elif kind == 'box': a.rect(x, y - 9, x + 6, y - 1, k + '2' if k + '2' in P else k); a.rect(x + 1, y - 7, x + 5, y - 5, 'cream'); x += 8
            else: a.rect(x, y - 7, x + 4, y - 1, 'glass2'); a.rect(x, y - 4, x + 4, y - 1, k); a.rect(x, y - 8, x + 4, y - 7, 'steel'); x += 6
    # cargo crates on the floor
    a.rect(0, 64, 127, 79, 'panel'); a.line(0, 64, 127, 64, 'border')
    for x0, y0, w, h, k in ((6, 46, 22, 18, 'wood'), (30, 52, 16, 12, 'wood2'), (84, 44, 24, 20, 'steel'), (108, 52, 16, 12, 'wood'), (12, 36, 12, 10, 'wood2')):
        a.rect(x0, y0, x0 + w, y0 + h, k); a.box(x0, y0, x0 + w, y0 + h, 'black'); a.line(x0, y0, x0 + w, y0 + h, 'black'); a.line(x0 + w, y0, x0, y0 + h, 'black')
    a.rect(88, 50, 104, 56, 'butter2'); a.rect(90, 52, 102, 54, 'black')
    a.rect(50, 40, 78, 63, 'glass'); a.box(50, 40, 78, 63, 'steel2'); a.rect(53, 44, 75, 48, 'mint2'); a.line(54, 46, 70, 46, 'mint'); a.rect(53, 52, 75, 54, 'hi'); a.rect(53, 57, 75, 59, 'hi')
    a.save('galley_6_pantry')

EXTRA = [bridge_earthrise, bridge_asteroids, bridge_docking, galley_diner, galley_replicator, galley_pantry]
