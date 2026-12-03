#!/usr/bin/env python3
"""
Generates app/src/main/java/com/macrotrack/app/SpriteData.kt: 16x16 food icons in the lofi night palette.

Each icon is drawn from simple shapes in "materials" (cream, yolk, crust, leaf…). Every material has a
three-tone ramp; pixels are shaded automatically with light from the top-left (rim light on top/left
edges, shadow on bottom/right edges), and a soft dark-purple outline is added around the silhouette.

  python3 tools/sprites.py                 # writes SpriteData.kt
  python3 tools/sprites.py --preview x.png # also renders a labelled preview sheet
"""
import math, sys, os

N = 16
# material -> (light, base, shadow)
RAMPS = {
    "cream":  ("#FFFBEF", "#F3E9D2", "#C8B898"),
    "white":  ("#FFFFFF", "#E9E4F2", "#B4ABC8"),
    "yolk":   ("#FFE9A8", "#F6C945", "#C98F26"),
    "butter": ("#FFF1B8", "#F6D365", "#C9A23F"),
    "orange": ("#FFC38F", "#F4A261", "#BF6A35"),
    "red":    ("#FF9A8F", "#E5484D", "#9E2B3A"),
    "berry":  ("#FF8FA0", "#D93B5C", "#8E2142"),
    "pink":   ("#FFC6D6", "#E98AA6", "#AE5577"),
    "leaf":   ("#B8EFA8", "#7BD389", "#3E8F5B"),
    "forest": ("#7FCB8F", "#3C8D5A", "#1F5A3D"),
    "mint":   ("#A6E8CF", "#6CC4A1", "#3D8A70"),
    "crust":  ("#F5D29A", "#D9A066", "#9C6438"),
    "tan":    ("#FBE6BD", "#EBC88E", "#B8915A"),
    "brown":  ("#C98A5E", "#9A5F3B", "#5E3622"),
    "choc":   ("#9C6A4E", "#6B4130", "#3D2219"),
    "meat":   ("#E0786A", "#B34B45", "#74282C"),
    "blue":   ("#B9DCFF", "#7AAEF0", "#4568B5"),
    "lav":    ("#D6CCF7", "#A99BD9", "#6C5FA5"),
    "grape":  ("#C4A3F0", "#8E62C9", "#563A8C"),
    "metal":  ("#EEEAF5", "#BDB6CC", "#7E7794"),
    "steel":  ("#9C95B0", "#6E6785", "#463F5A"),
}
OUTLINE = "#1E1629"
SPARK = "#FFFFFF"


class Canvas:
    def __init__(self):
        self.m = [[None] * N for _ in range(N)]      # material name per pixel
        self.tone = [[None] * N for _ in range(N)]   # forced tone: 0 light, 1 base, 2 shadow, 'k', 'W'

    def put(self, x, y, mat, tone=None):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < N and 0 <= y < N:
            self.m[y][x] = mat
            self.tone[y][x] = tone

    def clear(self, x, y):
        if 0 <= x < N and 0 <= y < N:
            self.m[y][x] = None; self.tone[y][x] = None

    # ---- shapes (coordinates are pixel centers; inclusive)
    def ellipse(self, cx, cy, rx, ry, mat, tone=None):
        for y in range(N):
            for x in range(N):
                if ((x - cx) / (rx + 0.5)) ** 2 + ((y - cy) / (ry + 0.5)) ** 2 <= 1.0:
                    self.put(x, y, mat, tone)

    def unellipse(self, cx, cy, rx, ry):
        for y in range(N):
            for x in range(N):
                if ((x - cx) / (rx + 0.5)) ** 2 + ((y - cy) / (ry + 0.5)) ** 2 <= 1.0:
                    self.clear(x, y)

    def rect(self, x0, y0, x1, y1, mat, tone=None):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, mat, tone)

    def poly(self, pts, mat, tone=None):
        for y in range(N):
            for x in range(N):
                if inside(x, y, pts):
                    self.put(x, y, mat, tone)

    def line(self, x0, y0, x1, y1, mat, tone=None):
        steps = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
        for i in range(steps + 1):
            t = i / max(steps, 1)
            self.put(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, mat, tone)

    def dots(self, pts, mat, tone=None):
        for x, y in pts:
            self.put(x, y, mat, tone)

    def k(self, pts):           # inner dark lines
        for x, y in pts:
            self.put(x, y, "_k", "k")

    def spark(self, pts):       # white highlight pixels
        for x, y in pts:
            self.put(x, y, "_w", "W")

    # ---- render to colours
    def render(self):
        out = [[None] * N for _ in range(N)]
        filled = lambda x, y: 0 <= x < N and 0 <= y < N and self.m[y][x] is not None
        same = lambda x, y, mat: 0 <= x < N and 0 <= y < N and self.m[y][x] == mat
        for y in range(N):
            for x in range(N):
                mat = self.m[y][x]
                if mat is None:
                    continue
                t = self.tone[y][x]
                if t == "k":
                    out[y][x] = OUTLINE; continue
                if t == "W":
                    out[y][x] = SPARK; continue
                ramp = RAMPS[mat]
                if t is None:
                    lit = not same(x, y - 1, mat) or not same(x - 1, y, mat)
                    dark = not same(x, y + 1, mat) or not same(x + 1, y, mat)
                    t = 2 if dark and not lit else 0 if lit and not dark else 1
                out[y][x] = ramp[t]
        # outline around the silhouette (4-neighbourhood)
        for y in range(N):
            for x in range(N):
                if out[y][x] is None and any(filled(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    out[y][x] = OUTLINE
        return out


def inside(x, y, pts):
    c = False
    j = len(pts) - 1
    for i in range(len(pts)):
        xi, yi = pts[i]; xj, yj = pts[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi + 1e-9) + xi:
            c = not c
        j = i
    return c


SPRITES = {}


def sprite(name):
    def deco(fn):
        c = Canvas(); fn(c); SPRITES[name] = c.render(); return fn
    return deco


# ============================================================ fruit
@sprite("APPLE")
def _(c):
    c.ellipse(5.5, 9, 3.6, 4.6, "red"); c.ellipse(9.5, 9, 3.6, 4.6, "red")
    c.clear(7, 4); c.clear(8, 4)
    c.line(8, 1, 7, 4, "brown"); c.poly([(9, 3), (12, 1), (13, 2), (10, 4)], "leaf")
    c.spark([(4, 7), (4, 8), (5, 6)])

@sprite("BANANA")
def _(c):
    c.poly([(1, 10), (3, 13), (7, 14), (11, 12), (13, 8), (14, 4), (13, 1), (11, 2), (11, 6), (9, 9), (6, 11), (2, 10)], "butter")
    c.line(3, 12, 10, 11, "butter", 2); c.line(10, 11, 12, 7, "butter", 2)
    c.dots([(12, 1), (13, 1), (13, 0)], "brown"); c.dots([(1, 10), (1, 11)], "brown")
    c.spark([(11, 4), (12, 5)])

@sprite("ORANGE")
def _(c):
    c.ellipse(7.5, 8.5, 5.6, 5.6, "orange")
    c.poly([(8, 3), (11, 1), (12, 2), (9, 4)], "leaf"); c.dots([(7, 3), (7, 2)], "brown")
    c.dots([(9, 9), (6, 11), (10, 12), (5, 8)], "orange", 2)
    c.spark([(5, 5), (4, 6)])

@sprite("LEMON")
def _(c):
    c.ellipse(7.5, 8.5, 6.2, 4.4, "butter"); c.dots([(1, 8), (14, 9)], "butter")
    c.poly([(8, 4), (11, 2), (12, 3), (9, 5)], "leaf")
    c.spark([(5, 6), (4, 7)])

@sprite("STRAWBERRY")
def _(c):
    c.poly([(2, 5), (13, 5), (13, 8), (8, 15), (7, 15), (2, 8)], "berry")
    c.ellipse(7.5, 6, 5.5, 2.2, "berry")
    c.poly([(4, 4), (7, 2), (7.5, 0), (8, 2), (11, 4), (8, 5), (7, 5)], "forest")
    c.dots([(4, 7), (7, 8), (10, 7), (5, 10), (9, 10), (7, 12), (11, 9)], "yolk", 1)
    c.spark([(3, 6)])

@sprite("GRAPES")
def _(c):
    for cx, cy in [(5, 5), (8, 5), (11, 5), (6.5, 8), (9.5, 8), (5, 10.5), (8, 11), (11, 10.5)][:7] + [(8, 13.5)]:
        c.ellipse(cx, cy, 1.6, 1.6, "grape")
    c.line(8, 1, 8, 3, "brown"); c.poly([(9, 2), (12, 0), (13, 1), (10, 3)], "leaf")
    c.spark([(4, 4), (6, 7), (4, 10)])

@sprite("CHERRY")
def _(c):
    c.ellipse(4.5, 11, 2.8, 2.8, "berry"); c.ellipse(10.5, 11.5, 2.8, 2.8, "berry")
    c.line(5, 8, 9, 2, "forest"); c.line(10, 9, 9, 2, "forest")
    c.poly([(9, 2), (13, 1), (12, 3)], "leaf")
    c.spark([(3, 10), (9, 10)])

@sprite("WATERMELON")
def _(c):
    c.poly([(1, 5), (14, 5), (7.5, 14)], "forest")
    c.poly([(2, 5), (13, 5), (7.5, 12.6)], "white")
    c.poly([(2, 5), (13, 5), (7.5, 11.8)], "red")
    c.dots([(5, 7), (8, 7), (11, 7), (7, 9), (9, 9)], "choc", 1)

@sprite("PEACH")
def _(c):
    c.ellipse(7.5, 9, 5.6, 5.2, "pink"); c.line(7.5, 5, 7.5, 12, "pink", 2)
    c.poly([(8, 4), (12, 2), (12, 4), (9, 5)], "leaf"); c.dots([(7, 3)], "brown")
    c.spark([(4, 7), (5, 6)])

@sprite("PINEAPPLE")
def _(c):
    c.ellipse(7.5, 10, 4.2, 4.6, "butter")
    for x, y in [(5, 8), (7, 9), (9, 8), (6, 11), (8, 12), (10, 11), (4, 11)]:
        c.put(x, y, "crust", 2)
    c.poly([(5, 6), (6, 1), (7.5, 4), (9, 0), (9.5, 4), (11, 2), (10, 6)], "forest")
    c.spark([(5, 8)])

@sprite("AVOCADO")
def _(c):
    c.ellipse(7.5, 9.5, 5.2, 5.2, "forest"); c.ellipse(7.5, 4.5, 3.2, 3.2, "forest")
    c.ellipse(7.5, 9.5, 4, 4, "leaf"); c.ellipse(7.5, 5, 2, 2, "leaf")
    c.ellipse(7.5, 10, 2, 2, "brown")
    c.spark([(6, 9)])

# ============================================================ vegetables
@sprite("BROCCOLI")
def _(c):
    c.poly([(6, 9), (9, 9), (10, 14), (5, 14)], "leaf")
    for cx, cy, r in [(4, 6, 2.6), (8, 4, 3), (11.5, 6.5, 2.6), (7.5, 7.5, 2.6)]:
        c.ellipse(cx, cy, r, r, "forest")
    c.dots([(7, 3), (4, 5), (11, 5), (9, 7)], "forest", 0)

@sprite("CARROT")
def _(c):
    c.poly([(3, 13.5), (10, 4), (13, 7)], "orange")
    c.poly([(9.5, 5), (12, 0), (12.5, 4), (15, 3), (12.5, 6.5)], "leaf")
    c.line(6, 9, 7.5, 10, "orange", 2); c.line(8, 7, 9.5, 8, "orange", 2)

@sprite("TOMATO")
def _(c):
    c.ellipse(7.5, 9, 6, 5, "red")
    c.poly([(4, 4), (7, 5), (7.5, 2), (8, 5), (11, 4), (9.5, 6), (5.5, 6)], "forest")
    c.spark([(4, 7), (3, 8)])

@sprite("SALAD")
def _(c):
    for cx, cy in [(4, 7), (7.5, 5.5), (11, 7), (6, 8), (9.5, 8)]:
        c.ellipse(cx, cy, 2.6, 2, "leaf")
    c.dots([(5, 6), (9, 5)], "forest"); c.ellipse(10, 6.5, 1.2, 1, "red"); c.ellipse(5, 8, 1, 1, "orange")
    c.poly([(1, 9), (14, 9), (12, 13), (3, 13)], "lav"); c.rect(5, 14, 10, 14, "lav")

@sprite("POTATO")
def _(c):
    c.ellipse(7.5, 8.5, 6.2, 4.4, "crust"); c.ellipse(5, 6.5, 3, 2, "crust")
    c.dots([(5, 7), (9, 9), (11, 7), (7, 11)], "brown", 1)
    c.spark([(4, 5)])

@sprite("FRIES")
def _(c):
    for x, top in [(4, 3), (6, 1), (8, 2), (10, 1), (12, 3), (5, 5), (11, 5)]:
        c.rect(x, top, x, 9, "butter")
    c.poly([(2, 7), (13, 7), (12, 14), (3, 14)], "red")
    c.rect(5, 10, 10, 11, "white")

@sprite("CORN")
def _(c):
    c.ellipse(8, 7, 2.8, 6, "yolk")
    for y in range(2, 13, 2):
        for x in (7, 9):
            c.put(x, y, "yolk", 2)
    c.poly([(3, 15), (6, 8), (8, 13)], "leaf"); c.poly([(13, 15), (10, 8), (8, 13)], "leaf")
    c.spark([(6, 4)])

@sprite("PEAS")
def _(c):
    c.poly([(1, 10), (5, 6), (11, 4), (15, 4), (12, 8), (6, 11)], "leaf")
    for cx, cy in [(5, 8.5), (8, 7), (11, 6)]:
        c.ellipse(cx, cy, 1.3, 1.3, "mint")
    c.line(12, 3, 14, 1, "forest")

@sprite("BEANS")
def _(c):
    for cx, cy in [(4, 5), (11, 5.5), (7.5, 11)]:
        c.ellipse(cx, cy, 2.8, 1.9, "brown")
    c.k([(4, 6), (11, 6), (7, 12)])
    c.spark([(3, 4), (10, 4), (6, 10)])

@sprite("PEPPER")
def _(c):
    c.ellipse(5.5, 9.5, 3, 4.8, "red"); c.ellipse(9.5, 9.5, 3, 4.8, "red"); c.ellipse(7.5, 10, 2.4, 5, "red")
    c.line(7.5, 4.5, 7.5, 14, "red", 2)
    c.rect(4, 4, 11, 4, "forest"); c.line(7, 4, 8, 1, "forest"); c.put(9, 1, "forest")
    c.spark([(4, 7), (4, 8), (4, 9)])

@sprite("MUSHROOM")
def _(c):
    c.ellipse(7.5, 6, 6, 4, "brown"); c.rect(1, 7, 14, 8, "brown")
    for y in range(9, 16): c.clear(1, y)
    c.rect(5, 9, 10, 14, "cream")
    c.dots([(5, 4), (9, 3), (11, 6)], "tan", 1)

# ============================================================ grains & bakery
@sprite("BREAD")
def _(c):
    c.ellipse(7.5, 7, 6.5, 4.5, "crust"); c.rect(1, 7, 14, 13, "crust")
    for x in (4, 7, 10):
        c.line(x, 5, x + 1.5, 7, "crust", 2)
    c.spark([(3, 5)])

@sprite("TOAST")
def _(c):
    c.ellipse(4.5, 5, 3.5, 3.5, "brown"); c.ellipse(10.5, 5, 3.5, 3.5, "brown"); c.rect(2, 5, 13, 14, "brown")
    c.ellipse(4.5, 5.5, 2.4, 2.4, "tan"); c.ellipse(10.5, 5.5, 2.4, 2.4, "tan"); c.rect(3, 6, 12, 13, "tan")
    c.rect(6, 8, 9, 10, "butter")

@sprite("BAGEL")
def _(c):
    c.ellipse(7.5, 8, 6.5, 5.5, "crust"); c.unellipse(7.5, 8, 1.6, 1.4)
    c.dots([(4, 5), (7, 3), (11, 5), (12, 9), (3, 10), (9, 12)], "cream", 1)

@sprite("CROISSANT")
def _(c):
    c.ellipse(7.5, 9, 6.5, 4.5, "crust"); c.unellipse(7.5, 14.5, 5, 3.5)
    for x in (4, 7.5, 11):
        c.line(x, 5, x, 10, "crust", 2)
    c.spark([(3, 7)])

@sprite("PANCAKES")
def _(c):
    for y in (12, 9.5, 7):
        c.ellipse(7.5, y, 6.5, 1.8, "crust")
    c.rect(6, 4, 9, 5, "butter")
    c.poly([(3, 7), (12, 7), (12, 10), (11, 11), (10, 8), (5, 8), (4, 10)], "choc")
    c.spark([(6, 4)])

@sprite("WAFFLE")
def _(c):
    c.rect(2, 2, 13, 13, "crust")
    for i in (4, 7, 10):
        c.line(i, 2, i, 13, "crust", 2); c.line(2, i, 13, i, "crust", 2)
    c.rect(6, 5, 9, 6, "butter")

@sprite("CEREAL")
def _(c):
    c.ellipse(7.5, 7, 6, 1.6, "white")
    for x, y, m in [(4, 6, "yolk"), (7, 5, "orange"), (10, 6, "yolk"), (6, 7, "pink"), (9, 7, "orange"), (12, 7, "pink")]:
        c.put(x, y, m)
    c.poly([(1, 8), (14, 8), (12, 13), (3, 13)], "blue"); c.rect(5, 14, 10, 14, "blue")

@sprite("RICE")
def _(c):
    c.ellipse(7.5, 7, 5.5, 3.2, "white")
    c.dots([(5, 6), (8, 5), (10, 7), (6, 8)], "white", 2)
    c.poly([(1, 8), (14, 8), (12, 13), (3, 13)], "lav"); c.rect(5, 14, 10, 14, "lav")
    c.line(10, 1, 14, 5, "crust"); c.line(12, 0, 15, 4, "crust")

@sprite("NOODLES")
def _(c):
    c.ellipse(7.5, 7.5, 6, 1.8, "butter")
    for x in (3, 6, 9, 12):
        c.line(x, 6, x + 1, 8, "butter", 2)
    c.ellipse(7.5, 6.5, 2, 1, "red")
    c.poly([(1, 8), (14, 8), (12, 13), (3, 13)], "red", None); c.rect(5, 14, 10, 14, "red")
    c.line(11, 0, 9, 6, "metal")

@sprite("SOUP")
def _(c):
    c.ellipse(7.5, 8, 6, 1.6, "orange"); c.dots([(5, 8), (9, 8)], "leaf")
    c.poly([(1, 8.5), (14, 8.5), (12, 13), (3, 13)], "lav"); c.rect(5, 14, 10, 14, "lav")
    for x in (5, 8, 11):
        c.dots([(x, 5), (x - 1, 4), (x, 3), (x - 1, 2)], "lav", 0)

@sprite("OATMEAL")
def _(c):
    c.ellipse(7.5, 7.5, 6, 2, "tan")
    c.dots([(5, 7), (8, 6), (10, 8)], "grape"); c.dots([(7, 8), (11, 7)], "berry")
    c.poly([(1, 8.5), (14, 8.5), (12, 13), (3, 13)], "white"); c.rect(5, 14, 10, 14, "white")

# ============================================================ protein
@sprite("EGG")
def _(c):
    for cx, cy, r in [(7.5, 8.5, 5.5), (4, 7, 3), (11, 7, 3), (9, 11.5, 3)]:
        c.ellipse(cx, cy, r, r * 0.9, "white")
    c.ellipse(7, 7.5, 2.6, 2.6, "yolk")
    c.spark([(6, 6)])

@sprite("DRUMSTICK")
def _(c):
    c.ellipse(9, 6.5, 5, 5, "orange")
    c.line(5, 10, 2.5, 12.5, "white"); c.line(6, 10, 3.5, 12.5, "white")
    c.ellipse(1.8, 13, 1.1, 1.1, "white"); c.ellipse(3.2, 14.2, 1.1, 1.1, "white")
    c.dots([(11, 8), (9, 10)], "orange", 2)
    c.spark([(7, 3), (6, 4)])

@sprite("STEAK")
def _(c):
    c.ellipse(7.5, 8, 6.5, 5, "meat"); c.ellipse(11, 5, 3, 2.5, "meat")
    c.line(2, 9, 6, 12.5, "cream", 1); c.line(1, 8, 2, 9, "cream", 1)
    for i in (4, 7, 10):
        c.line(i - 1, 5, i + 2, 9, "choc", 1)

@sprite("BACON")
def _(c):
    for y0, mat in [(4, "meat"), (6, "pink"), (8, "meat"), (10, "pink")]:
        for x in range(1, 15):
            c.put(x, y0 + round(math.sin(x / 2.2)), mat)
            c.put(x, y0 + 1 + round(math.sin(x / 2.2)), mat)

@sprite("SAUSAGE")
def _(c):
    for t in range(0, 40):
        a = math.pi * (0.15 + 0.7 * t / 39)
        c.ellipse(7.5 - 6 * math.cos(a), 12 - 7 * math.sin(a), 1.8, 1.8, "meat")
    c.dots([(3, 9), (6, 6), (10, 6)], "meat", 0)

@sprite("HOTDOG")
def _(c):
    c.ellipse(7.5, 9.5, 7, 3.5, "crust"); c.ellipse(7.5, 8, 7, 1.6, "meat")
    for x in range(2, 14):
        c.put(x, 8 - (1 if (x // 2) % 2 else 0) + 0, "yolk", 1 if x % 2 else 0)

@sprite("FISH")
def _(c):
    c.ellipse(7, 8, 5.5, 3.8, "blue")
    c.poly([(11, 8), (15, 4), (15, 12)], "blue")
    c.line(4, 9, 8, 9, "blue", 0)
    c.put(4, 7, "_k", "k"); c.spark([(3, 6)])
    c.line(7, 5, 8, 11, "blue", 2)

@sprite("SALMON")
def _(c):
    c.poly([(1, 6), (12, 3), (15, 8), (12, 13), (1, 10)], "orange")
    for x in (4, 7, 10):
        c.line(x, 5, x + 1, 11, "pink", 0)
    c.line(1, 10, 12, 13, "metal")

@sprite("SHRIMP")
def _(c):
    for t in range(0, 30):
        a = math.pi * (0.1 + 1.2 * t / 29)
        r = 5.2 - 2.2 * t / 29
        c.ellipse(7.5 + r * math.cos(a), 8 - r * math.sin(a), 1.7 - 0.6 * t / 29, 1.7 - 0.6 * t / 29, "pink")
    c.poly([(12, 9), (15, 12), (12, 13)], "orange")
    c.dots([(5, 4), (9, 3)], "pink", 2); c.k([(3, 7)])

@sprite("CHEESE")
def _(c):
    c.poly([(1, 7), (14, 3), (14, 13), (1, 13)], "yolk")
    c.rect(1, 7, 14, 8, "butter", 0)
    for cx, cy, r in [(5, 10.5, 1), (10, 8.5, 1.2), (12, 11.5, 0.8)]:
        c.ellipse(cx, cy, r, r, "yolk", 2)

@sprite("TOFU")
def _(c):
    c.poly([(1, 7), (6, 4), (14, 5), (14, 12), (9, 14), (1, 12)], "cream")
    c.poly([(1, 7), (6, 4), (14, 5), (9, 7)], "white", 0)
    c.line(9, 7, 9, 14, "cream", 2)

@sprite("NUTS")
def _(c):
    for cx, cy, a in [(4.5, 9, 0), (8, 5.5, 0), (11, 10, 0)]:
        c.ellipse(cx, cy, 2.4, 3.2, "crust")
        c.line(cx, cy - 2, cx, cy + 2, "crust", 2)
    c.spark([(3, 7), (7, 3), (10, 8)])

@sprite("PEANUT_BUTTER")
def _(c):
    c.rect(3, 5, 12, 14, "brown"); c.rect(2, 2, 13, 4, "red")
    c.rect(4, 8, 11, 11, "cream"); c.ellipse(7.5, 9.5, 1.5, 1, "crust")

@sprite("PROTEIN_POWDER")
def _(c):
    c.rect(2, 4, 13, 14, "steel"); c.rect(3, 2, 12, 3, "lav")
    c.rect(4, 7, 11, 11, "mint"); c.dots([(6, 9), (7, 9), (8, 9), (9, 9)], "white", 1)

# ============================================================ dairy
@sprite("MILK")
def _(c):
    c.poly([(3, 5), (7.5, 1), (12, 5)], "blue")
    c.rect(3, 5, 12, 14, "white"); c.rect(3, 9, 12, 11, "blue")
    c.rect(6, 0, 9, 1, "white")

@sprite("YOGURT")
def _(c):
    c.poly([(2, 5), (13, 5), (11, 14), (4, 14)], "white")
    c.rect(1, 3, 14, 4, "pink")
    c.poly([(4, 8), (11, 8), (10.5, 11), (4.5, 11)], "berry")
    c.line(11, 0, 9, 4, "metal")

@sprite("ICE_CREAM")
def _(c):
    c.poly([(4, 8), (11, 8), (7.5, 15)], "crust")
    c.line(5, 9, 8, 13, "crust", 2); c.line(10, 9, 7, 13, "crust", 2)
    c.ellipse(7.5, 5.5, 4.2, 3.6, "pink"); c.ellipse(7.5, 2, 1.2, 1.2, "berry")
    c.spark([(5, 4)])

@sprite("BUTTER")
def _(c):
    c.ellipse(7.5, 11.5, 7, 2.5, "lav")
    c.poly([(3, 6), (6, 4), (14, 6), (11, 9), (3, 9)], "butter")
    c.poly([(3, 6), (6, 4), (14, 6), (11, 7.5)], "butter", 0)

# ============================================================ sweets & snacks
@sprite("COOKIE")
def _(c):
    c.ellipse(7.5, 8, 6.5, 6.5, "crust"); c.unellipse(14, 3, 2.2, 2.2)
    for x, y in [(5, 5), (9, 7), (6, 10), (10, 11), (4, 8), (8, 4)]:
        c.put(x, y, "choc"); c.put(x + 1, y, "choc", 2)
    c.spark([(4, 4)])

@sprite("CAKE")
def _(c):
    c.poly([(1, 7), (14, 5), (14, 14), (1, 14)], "crust")
    c.rect(1, 9, 14, 10, "cream"); c.rect(1, 12, 14, 12, "cream")
    c.poly([(1, 6), (14, 4), (14, 6), (1, 8)], "pink")
    c.ellipse(9, 2.5, 1.4, 1.4, "berry"); c.spark([(8, 2)])

@sprite("DONUT")
def _(c):
    c.ellipse(7.5, 8, 6.8, 5.8, "crust")
    c.ellipse(7.5, 7.5, 5.8, 4.6, "pink")
    c.unellipse(7.5, 7.5, 1.6, 1.3)
    for x, y, m in [(4, 6, "yolk"), (10, 5, "blue"), (11, 9, "white"), (5, 10, "mint"), (8, 4, "white")]:
        c.put(x, y, m, 1)

@sprite("MUFFIN")
def _(c):
    c.poly([(3, 9), (12, 9), (11, 15), (4, 15)], "lav")
    for x in (5, 7, 9):
        c.line(x, 10, x, 14, "lav", 2)
    c.ellipse(7.5, 6.5, 6, 4, "crust")
    c.dots([(5, 5), (9, 4), (10, 7), (6, 8)], "grape")

@sprite("CHOCOLATE")
def _(c):
    c.rect(3, 1, 12, 14, "choc")
    for y in (4, 7, 10):
        c.line(3, y, 12, y, "choc", 2)
    c.line(7, 1, 7, 14, "choc", 2)
    c.poly([(3, 9), (12, 7), (12, 14), (3, 14)], "red")
    c.line(3, 9, 12, 7, "metal")

@sprite("CANDY")
def _(c):
    c.ellipse(7.5, 8, 3.5, 3, "pink")
    c.poly([(4, 8), (0, 4), (0, 12)], "pink"); c.poly([(11, 8), (15, 4), (15, 12)], "pink")
    c.line(6, 6, 9, 10, "white", 1)

@sprite("CHIPS")
def _(c):
    c.poly([(3, 1), (12, 1), (13, 14), (2, 14)], "orange")
    c.rect(3, 1, 12, 2, "red"); c.rect(2, 13, 13, 14, "red")
    c.ellipse(7.5, 8, 3, 2.5, "yolk"); c.dots([(7, 7), (8, 9)], "yolk", 2)

@sprite("CRACKERS")
def _(c):
    c.rect(1, 6, 9, 14, "crust"); c.poly([(6, 2), (14, 4), (12, 12), (8, 11)], "tan")
    for x, y in [(3, 8), (6, 8), (3, 11), (6, 11), (10, 5), (12, 7)]:
        c.put(x, y, "crust", 2)

@sprite("POPCORN")
def _(c):
    for cx, cy in [(4, 5), (7.5, 3.5), (11, 5), (6, 6.5), (9.5, 6.5)]:
        c.ellipse(cx, cy, 2.2, 2, "cream")
    c.dots([(5, 4), (9, 3)], "butter")
    c.poly([(2, 7), (13, 7), (11.5, 15), (3.5, 15)], "white")
    for x in (4, 7, 10):
        c.line(x, 7, x + 0.5, 15, "red")

@sprite("PROTEIN_BAR")
def _(c):
    c.poly([(1, 9), (11, 2), (14, 6), (4, 13)], "lav")
    c.poly([(4, 8), (9, 4.5), (11, 7), (6, 10.5)], "mint")
    c.line(1, 9, 4, 13, "steel"); c.line(11, 2, 14, 6, "steel")

# ============================================================ meals
@sprite("PIZZA")
def _(c):
    c.poly([(1, 3), (14, 3), (7.5, 15)], "butter")
    c.rect(1, 1, 14, 3, "crust")
    for cx, cy in [(5, 6), (10, 6.5), (7.5, 10)]:
        c.ellipse(cx, cy, 1.4, 1.2, "red")
    c.dots([(8, 7), (4, 8)], "leaf")

@sprite("BURGER")
def _(c):
    c.ellipse(7.5, 4.5, 6.5, 3.5, "crust"); c.rect(1, 5, 14, 6, "crust")
    c.dots([(5, 3), (8, 2), (10, 4)], "cream", 1)
    c.rect(0, 7, 15, 7, "leaf"); c.rect(1, 8, 14, 8, "yolk"); c.rect(1, 9, 14, 10, "choc")
    c.rect(1, 11, 14, 13, "crust")

@sprite("SANDWICH")
def _(c):
    c.poly([(1, 13), (14, 13), (14, 2)], "tan")
    c.line(2, 12, 13, 3, "leaf"); c.line(3, 11, 13, 4, "pink")
    c.line(4, 10, 13, 5, "yolk")
    c.line(1, 13, 14, 2, "crust", 1)

@sprite("TACO")
def _(c):
    for y in range(N):
        for x in range(N):
            if ((x - 7.5) / 7.5) ** 2 + ((y - 5) / 9.5) ** 2 <= 1.0 and y >= 7:
                c.put(x, y, "yolk")
    for cx, cy in [(3.5, 6), (6.5, 5), (9.5, 5), (12, 6)]:
        c.ellipse(cx, cy, 2, 1.6, "leaf")
    c.dots([(5, 6), (8, 4), (11, 5)], "red"); c.dots([(4, 7), (7, 6), (10, 6), (12, 7)], "brown")
    c.dots([(6, 7), (9, 7)], "butter", 0)
    c.line(2, 10, 6, 13, "yolk", 2)

@sprite("BURRITO")
def _(c):
    c.poly([(1, 10), (10, 1), (15, 6), (6, 15)], "tan")
    c.ellipse(12, 4, 2.6, 2.6, "leaf"); c.dots([(12, 4), (13, 3)], "red"); c.put(11, 5, "brown")
    c.line(3, 10, 8, 5, "tan", 2); c.line(6, 12, 11, 7, "tan", 2)

@sprite("SUSHI")
def _(c):
    c.ellipse(7.5, 9, 6, 4.5, "steel"); c.ellipse(7.5, 9, 4.5, 3.2, "white"); c.ellipse(7.5, 9, 2, 1.5, "orange")

# ============================================================ drinks
@sprite("COFFEE")
def _(c):
    c.rect(2, 6, 11, 14, "cream"); c.ellipse(6.5, 6, 4.5, 1, "choc")
    c.ellipse(13, 10, 2, 2.5, "cream"); c.unellipse(13, 10, 0.6, 1.2)
    for x in (5, 8):
        c.dots([(x, 4), (x - 1, 3), (x, 2), (x - 1, 1)], "lav", 0)

@sprite("JUICE")
def _(c):
    c.poly([(3, 3), (12, 3), (11, 15), (4, 15)], "white")
    c.poly([(3.5, 6), (11.5, 6), (11, 14), (4, 14)], "orange")
    c.line(9, 0, 9, 9, "pink"); c.spark([(5, 7), (5, 8)])

@sprite("SODA")
def _(c):
    c.rect(4, 2, 11, 14, "red"); c.rect(4, 1, 11, 1, "metal"); c.rect(5, 0, 10, 0, "metal")
    c.rect(4, 7, 11, 9, "white"); c.rect(4, 14, 11, 15, "metal")
    c.spark([(5, 3), (5, 4)])

@sprite("WATER")
def _(c):
    c.rect(6, 0, 9, 1, "mint"); c.rect(6, 2, 9, 3, "blue")
    c.ellipse(7.5, 5, 3.5, 1.5, "blue"); c.rect(4, 5, 11, 15, "blue")
    c.rect(4, 8, 11, 10, "white"); c.spark([(5, 6), (5, 11), (5, 12)])

@sprite("SMOOTHIE")
def _(c):
    c.poly([(3, 5), (12, 5), (11, 15), (4, 15)], "pink")
    c.ellipse(7.5, 4.5, 5, 2, "white"); c.line(9, 0, 8, 6, "mint")
    c.dots([(6, 9), (9, 11)], "berry")

@sprite("TEA")
def _(c):
    c.ellipse(7, 9, 5.5, 4, "mint"); c.rect(1, 6, 13, 9, "mint")
    c.ellipse(7, 6, 5.5, 1.2, "brown")
    c.ellipse(13.5, 8.5, 1.5, 2, "mint"); c.unellipse(13.5, 8.5, 0.5, 0.8)
    c.ellipse(7, 14, 6.5, 1, "lav")

@sprite("WINE")
def _(c):
    c.ellipse(7.5, 5, 4.5, 4, "white"); c.rect(3, 1, 12, 4, "white")
    c.ellipse(7.5, 5.5, 3.8, 3, "berry"); c.rect(4, 4, 11, 5, "berry")
    c.rect(7, 9, 8, 13, "white"); c.ellipse(7.5, 14, 4, 0.8, "white")

# ============================================================ pantry
@sprite("SAUCE")
def _(c):
    c.rect(6, 0, 9, 2, "white"); c.rect(5, 3, 10, 4, "red")
    c.ellipse(7.5, 10, 5, 5.5, "red"); c.rect(3, 5, 12, 9, "red")
    c.rect(4, 8, 11, 11, "cream"); c.spark([(4, 6)])

@sprite("OIL")
def _(c):
    c.rect(6, 0, 9, 2, "forest"); c.poly([(5, 3), (10, 3), (12, 6), (12, 15), (3, 15), (3, 6)], "butter")
    c.rect(4, 9, 11, 12, "white"); c.spark([(4, 7), (4, 8)])

@sprite("JAM")
def _(c):
    c.rect(2, 2, 13, 4, "pink"); c.rect(3, 5, 12, 14, "grape")
    c.rect(4, 8, 11, 11, "cream"); c.ellipse(7.5, 9.5, 1.4, 1, "berry")

@sprite("HONEY")
def _(c):
    c.rect(3, 2, 12, 4, "crust"); c.ellipse(7.5, 10, 5.5, 5, "yolk"); c.rect(3, 5, 12, 9, "yolk")
    c.rect(5, 8, 10, 11, "cream"); c.spark([(4, 6)])

@sprite("CAN")
def _(c):
    c.ellipse(7.5, 2.5, 5, 1.5, "metal"); c.rect(3, 3, 12, 13, "metal"); c.ellipse(7.5, 13, 5, 1.5, "metal")
    c.rect(3, 6, 12, 11, "orange"); c.rect(5, 8, 10, 9, "cream")

@sprite("PLATE")
def _(c):
    c.ellipse(7.5, 8, 6.5, 6.5, "white"); c.ellipse(7.5, 8, 4.3, 4.3, "lav")
    c.ellipse(7.5, 8, 3.6, 3.6, "white")
    c.spark([(4, 4)])

# ------------------------------------------------------------ UI icons: kept from the old file (9x9, tinted)
UI = {
    "HOME": ["....x....", "...xxx...", "..xxxxx..", ".xxxxxxx.", "xxxxxxxxx", ".xx...xx.", ".xx.x.xx.", ".xx.x.xx.", ".xxxxxxx."],
}


def kt_color(hexs):
    return "Color(0xFF" + hexs[1:].upper() + ")"


def write_kotlin(path, here):
    ui_block = open(os.path.join(here, "ui_sprites.kt.txt")).read()
    legacy = open(os.path.join(here, "sprite_legacy.kt.txt")).read()
    loader = open(os.path.join(here, "sprite_loader.kt.txt")).read()
    colors = sorted({c for s in SPRITES.values() for row in s for c in row if c})
    alphabet = "abcdefghijklmnopqrstuvwyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!@#%^&*()-_=+[]{};:,<>/?|~"
    assert len(colors) <= len(alphabet), len(colors)
    key = {c: alphabet[i] for i, c in enumerate(colors)}
    lines = ["package com.macrotrack.app", "", "import androidx.compose.ui.graphics.Color", "",
             "// GENERATED by tools/sprites.py: edit that script (and tools/*.kt.txt) and re-run it.",
             "// Food icons: 16x16, three-tone shading in the lofi palette ([FOOD_PALETTE]).",
             "// UI icons: 9x9, 'x' = tint colour. Loader frames use the original 12x12 palette.",
             "class PixelSprite(val rows: List<String>, val palette: Map<Char, Color> = SPRITE_PALETTE)", "",
             legacy.rstrip(), "",
             "val FOOD_PALETTE: Map<Char, Color> = mapOf("]
    for c in colors:
        lines.append(f"    '{key[c]}' to {kt_color(c)},")
    lines += [")", "", "private fun food(vararg rows: String) = PixelSprite(rows.toList(), FOOD_PALETTE)", "", "object Sprites {"]
    for name, s in SPRITES.items():
        lines.append(f"    val {name} = food(")
        for row in s:
            esc = "".join(key[c] if c else "." for c in row).replace("\\", "\\\\").replace('"', '\\"')
            lines.append('        "' + esc + '",')
        lines.append("    )")
    lines.append(ui_block.rstrip())
    lines += ["", "    /** Every food icon by name. */", "    val FOOD: Map<String, PixelSprite> by lazy { mapOf("]
    for name in SPRITES:
        lines.append(f'        "{name}" to {name},')
    lines += ["    ) }", "}", "", loader.rstrip(), ""]
    open(path, "w").write("\n".join(lines))


def preview(path, scale=6):
    from PIL import Image, ImageDraw
    names = list(SPRITES)
    cols = 10
    cell = N * scale + 24
    rows = (len(names) + cols - 1) // cols
    img = Image.new("RGB", (cols * cell, rows * (cell + 14)), "#1B1726")
    d = ImageDraw.Draw(img)
    for i, name in enumerate(names):
        ox, oy = (i % cols) * cell + 12, (i // cols) * (cell + 14) + 8
        d.rectangle([ox - 6, oy - 6, ox + N * scale + 5, oy + N * scale + 5], fill="#2F2742")
        for y, row in enumerate(SPRITES[name]):
            for x, c in enumerate(row):
                if c:
                    d.rectangle([ox + x * scale, oy + y * scale, ox + (x + 1) * scale - 1, oy + (y + 1) * scale - 1], fill=c)
        d.text((ox - 4, oy + N * scale + 8), name.lower()[:14], fill="#B9AECF")
    img.save(path)


if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    out = os.path.join(here, "..", "app", "src", "main", "java", "com", "macrotrack", "app", "SpriteData.kt")
    write_kotlin(out, here)
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1])
    print(f"{len(SPRITES)} food icons")
