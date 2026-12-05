"""Exercise demo motion engine (side view and front view).

World: x forward (an upright figure faces +x), y DOWN, floor at y = 0. Figure is ~1.0 tall.
Angles (degrees, absolute): 0 = down, 90 = forward (+x), 180 = up, 270/-90 = back.
The figure always faces the same way: face-down poses have the head on the right (torso ~90),
face-up poses have the head on the left (torso ~270). The visor points at torso - 90.

Limb specs per keyframe (body-relative angles keep joints anatomical while interpolating):
  leg: dict(hip=, knee=, ankle=)   relative: hip flex +, knee flex -, ankle 90 = neutral
       dict(ankle=(x, y), foot=a)  ankle target (IK, knee bends the right way), absolute foot angle
  arm: dict(sh=, el=)              relative: shoulder flex + (180 = overhead), elbow flex +
       dict(hand=(x, y))           hand target in world
       dict(trel=(fwd, up))        hand target relative to the shoulder in the torso's frame
Between two keyframes, two targets are interpolated in space (planted hands/feet stay put);
otherwise both ends are converted to relative angles and those are interpolated.
"""
import math

L = dict(neck=.035, head=.072, torso=.30, upper=.16, fore=.15, thigh=.24, shin=.23, foot=.075)
ANKLE_H = .035
STAND_HIP_Y = -(ANKLE_H + L['thigh'] + L['shin'])
LIMITS = dict(knee=(-160, 3), elbow=(-5, 160), hip=(-45, 150), shoulder=(-105, 195), ankle=(15, 150))

def dv(a): r = math.radians(a); return (math.sin(r), math.cos(r))
def ang(v): return math.degrees(math.atan2(v[0], v[1]))
def add(p, a, l): v = dv(a); return (p[0] + v[0] * l, p[1] + v[1] * l)
def norm(a):
    a = math.fmod(a, 360)
    if a > 180: a -= 360
    if a <= -180: a += 360
    return a
def wrap_sh(a):
    while a < -100: a += 360
    while a >= 260: a -= 360
    return a
def lerp(a, b, t): return a + (b - a) * t
def lerpp(p, q, t): return (lerp(p[0], q[0], t), lerp(p[1], q[1], t))

def ik(root, target, la, lb, ok):
    dx, dy = target[0] - root[0], target[1] - root[1]
    dist0 = math.hypot(dx, dy) or 1e-9
    dist = max(min(dist0, la + lb - 1e-6), abs(la - lb) + 1e-6)
    tgt = (root[0] + dx / dist0 * dist, root[1] + dy / dist0 * dist)
    base = ang((dx, dy))
    off = math.degrees(math.acos(max(-1, min(1, (la * la + dist * dist - lb * lb) / (2 * la * dist)))))
    sols = []
    for s in (1, -1):
        a = base + s * off; j = add(root, a, la)
        sols.append((a, ang((tgt[0] - j[0], tgt[1] - j[1]))))
    good = [s for s in sols if ok(*s)]
    return (good or sols)[0]

def knee_ok(th, sh): return LIMITS['knee'][0] <= norm(sh - th) <= LIMITS['knee'][1]
def elbow_ok(up, fo): return LIMITS['elbow'][0] <= norm(fo - up) <= LIMITS['elbow'][1]

def shoulder_pos(hip, torso, shrug=0.0):
    s = add(hip, torso, L['torso']); return (s[0], s[1] - shrug)

def resolve_leg(hip, torso, spec):
    """-> absolute (thigh, shin, foot)"""
    tb = torso - 180
    if isinstance(spec.get('ankle'), tuple):
        th, sh = ik(hip, spec['ankle'], L['thigh'], L['shin'], knee_ok)
        return th, sh, spec.get('foot', 90)
    th = tb + spec.get('hip', 0); sh = th + spec.get('knee', 0)
    return th, sh, sh + spec.get('ankle', 90)

def resolve_arm(hip, torso, spec, shrug=0.0):
    tb = torso - 180; s = shoulder_pos(hip, torso, shrug)
    if 'hand' in spec or 'trel' in spec:
        if 'trel' in spec:
            f, u = spec['trel']; fw = dv(torso - 90); up = dv(torso)
            tgt = (s[0] + fw[0] * f + up[0] * u, s[1] + fw[1] * f + up[1] * u)
        else: tgt = spec['hand']
        return ik(s, tgt, L['upper'], L['fore'], elbow_ok)
    up = tb + spec.get('sh', 0); return up, up + spec.get('el', 0)

def leg_rel(torso, th, sh, fo):
    tb = torso - 180; return dict(hip=norm(th - tb), knee=norm(sh - th), ankle=norm(fo - sh))
def arm_rel(torso, up, fo):
    tb = torso - 180; return dict(sh=wrap_sh(up - tb), el=norm(fo - up))

class K:
    def __init__(self, hip, torso=180, leg=None, leg2=None, arm=None, arm2=None, beats=1.0, shrug=0.0, rest=0.0, z=None):
        self.hip = hip; self.torso = torso; self.z = z or {}
        self.leg = leg if leg is not None else dict(hip=0, knee=0, ankle=90)
        self.leg2 = leg2 if leg2 is not None else self.leg
        self.arm = arm if arm is not None else dict(sh=0, el=0)
        self.arm2 = arm2 if arm2 is not None else self.arm
        self.beats = beats; self.shrug = shrug; self.rest = rest

def lerp_leg(a, b, t, hip, torso):
    ta, tb_ = isinstance(a.get('ankle'), tuple), isinstance(b.get('ankle'), tuple)
    if ta and tb_:
        return resolve_leg(hip, torso, dict(ankle=lerpp(a['ankle'], b['ankle'], t), foot=lerp(a.get('foot', 90), b.get('foot', 90), t)))
    ra, rb = a['_rel'], b['_rel']
    return resolve_leg(hip, torso, {k: lerp(ra[k], rb[k], t) for k in ra})

def lerp_arm(a, b, t, hip, torso, shrug):
    def kind(s): return 'hand' if 'hand' in s else 'trel' if 'trel' in s else 'rel'
    if kind(a) == kind(b) != 'rel':
        k = kind(a); return resolve_arm(hip, torso, {k: lerpp(a[k], b[k], t)}, shrug)
    ra, rb = a['_rel'], b['_rel']
    return resolve_arm(hip, torso, {k: lerp(ra[k], rb[k], t) for k in ra}, shrug)

def prep(k):
    for side in ('leg', 'leg2'):
        s = dict(getattr(k, side)); th, sh, fo = resolve_leg(k.hip, k.torso, s); s['_rel'] = leg_rel(k.torso, th, sh, fo); setattr(k, side, s)
    for side in ('arm', 'arm2'):
        s = dict(getattr(k, side)); up, fo = resolve_arm(k.hip, k.torso, s, k.shrug); s['_rel'] = arm_rel(k.torso, up, fo); setattr(k, side, s)

def lerpz(a, b, t):
    return {k: lerp(a.get(k, 0), b.get(k, 0), t) for k in set(a) | set(b)}

def smooth(t): return t * t * (3 - 2 * t)

def pose(hip, torso, l1, l2, a1, a2, shrug, z=None):
    z = z or {}
    return dict(hx=hip[0], hy=hip[1], torso=torso, shrug=shrug, zu=z.get('upper', 0), zf=z.get('fore', 0),
                zu2=z.get('upper2', z.get('upper', 0)), zf2=z.get('fore2', z.get('fore', 0)),
                thigh=l1[0], shin=l1[1], foot=l1[2], thigh2=l2[0], shin2=l2[1], foot2=l2[2],
                upper=a1[0], fore=a1[1], upper2=a2[0], fore2=a2[1])

def build(keys, fps_beat=10, loop='pingpong'):
    """Dense poses. pingpong: A→…→Z→…→A; cycle: A→…→Z→A. Each key's .beats = time to reach it."""
    for k in keys: prep(k)
    seq = keys + (keys[-2:0:-1] if loop == 'pingpong' and len(keys) > 1 else [])
    out = []
    n = len(seq)
    for i in range(n):
        a, b = seq[i], seq[(i + 1) % n]
        if a.rest:
            for _ in range(int(round(a.rest * fps_beat))):
                out.append(pose(a.hip, a.torso, lerp_leg(a.leg, a.leg, 0, a.hip, a.torso), lerp_leg(a.leg2, a.leg2, 0, a.hip, a.torso),
                                lerp_arm(a.arm, a.arm, 0, a.hip, a.torso, a.shrug), lerp_arm(a.arm2, a.arm2, 0, a.hip, a.torso, a.shrug), a.shrug, a.z))
        steps = max(3, int(round(fps_beat * b.beats)))
        for s in range(steps):
            t = smooth(s / steps)
            hip = lerpp(a.hip, b.hip, t); torso = lerp(a.torso, b.torso, t); sg = lerp(a.shrug, b.shrug, t)
            out.append(pose(hip, torso, lerp_leg(a.leg, b.leg, t, hip, torso), lerp_leg(a.leg2, b.leg2, t, hip, torso),
                            lerp_arm(a.arm, b.arm, t, hip, torso, sg), lerp_arm(a.arm2, b.arm2, t, hip, torso, sg), sg, lerpz(a.z, b.z, t)))
    return out

def check(frames):
    bad = []
    for i, f in enumerate(frames):
        rl = leg_rel(f['torso'], f['thigh'], f['shin'], f['foot']); rl2 = leg_rel(f['torso'], f['thigh2'], f['shin2'], f['foot2'])
        ra = arm_rel(f['torso'], f['upper'], f['fore']); ra2 = arm_rel(f['torso'], f['upper2'], f['fore2'])
        for sd, r, q in (('', rl, ra), ('2', rl2, ra2)):
            arm3d = abs(f.get('zu' + sd, 0)) > 25 or abs(f.get('zf' + sd, 0)) > 25
            for nm, v in (('hip', r['hip']), ('knee', r['knee']), ('ankle', r['ankle']), ('shoulder', q['sh']), ('elbow', q['el'])):
                if arm3d and nm in ('shoulder', 'elbow'): continue
                lo, hi = LIMITS[nm]
                if not (lo - 1.5 <= v <= hi + 1.5): bad.append((i, nm + sd, round(v)))
    return bad

def joints_side(f):
    hip = (f['hx'], f['hy']); sh = shoulder_pos(hip, f['torso'], f['shrug'])
    j = dict(hip=hip, shoulder=sh, neck=add(sh, f['torso'], L['neck']), head=add(sh, f['torso'], L['neck'] + L['head']))
    for sd in ('', '2'):
        cz = lambda k: math.cos(math.radians(f.get(k + sd, 0)))
        el = add(sh, f['upper' + sd], L['upper'] * cz('zu')); ha = add(el, f['fore' + sd], L['fore'] * cz('zf'))
        kn = add(hip, f['thigh' + sd], L['thigh']); an = add(kn, f['shin' + sd], L['shin']); to = add(an, f['foot' + sd], L['foot'])
        j.update({'elbow' + sd: el, 'hand' + sd: ha, 'knee' + sd: kn, 'ankle' + sd: an, 'toe' + sd: to})
    return j

# front view: angles are in the frontal plane, side '' is on screen-right (+x). 0 = down, 90 = out to the side.
# optional depth: f['zu'] etc. shrinks a segment (cos of how much it points at the viewer).
def joints_front(f):
    hip = (f['hx'], f['hy']); sh = shoulder_pos(hip, f['torso'], f['shrug'])
    j = dict(hip=hip, shoulder=sh, neck=add(sh, f['torso'], L['neck']), head=add(sh, f['torso'], L['neck'] + L['head']))
    tb = f['torso'] - 180
    sw, hw = .085, .055
    for sd, sg in (('', 1), ('2', -1)):
        s0 = (sh[0] + math.cos(math.radians(tb)) * sw * sg, sh[1] - math.sin(math.radians(tb)) * sw * sg)
        h0 = (hip[0] + math.cos(math.radians(tb)) * hw * sg, hip[1] - math.sin(math.radians(tb)) * hw * sg)
        def seg(p, a, l, z): v = dv(a); k = math.cos(math.radians(z)); return (p[0] + v[0] * l * k * sg, p[1] + v[1] * l * k)
        # limb angles are relative to the torso's tilt in front view
        el = seg(s0, f['upper' + sd], L['upper'], f.get('zu' + sd, 0)); ha = seg(el, f['fore' + sd], L['fore'], f.get('zf' + sd, 0))
        kn = seg(h0, f['thigh' + sd], L['thigh'], f.get('zt' + sd, 0)); an = seg(kn, f['shin' + sd], L['shin'], f.get('zs' + sd, 0))
        j.update({'shoulder' + sd: s0, 'hip' + sd: h0, 'elbow' + sd: el, 'hand' + sd: ha, 'knee' + sd: kn, 'ankle' + sd: an,
                  'toe' + sd: (an[0] + .035 * sg, an[1] + .012)})
    return j

# ------------------------------------------------------------------ pose helpers
def flat(x, foot=90): return dict(ankle=(x, -ANKLE_H), foot=foot)
def toes(x, foot=0):
    """ankle target with the toes on the floor at x (foot angle = direction ankle→toe)."""
    v = dv(foot); return dict(ankle=(x - v[0] * L['foot'], -v[1] * L['foot'] - .012), foot=foot)
def leg(hip=0, knee=0, ankle=90): return dict(hip=hip, knee=knee, ankle=ankle)
def arm(sh=0, el=0): return dict(sh=sh, el=el)
def hand(x, y): return dict(hand=(x, y))
def trel(f, u): return dict(trel=(f, u))

FRONT_KEYS = ['torso', 'upper', 'fore', 'thigh', 'shin', 'upper2', 'fore2', 'thigh2', 'shin2', 'zu', 'zf', 'zu2', 'zf2', 'zt', 'zs', 'zt2', 'zs2', 'shrug']
def F(hip, torso=180, upper=0, fore=0, thigh=0, shin=0, beats=1.0, rest=0.0, **kw):
    d = dict(hip=hip, torso=torso, upper=upper, fore=fore, thigh=thigh, shin=shin, beats=beats, rest=rest, shrug=0)
    for k in ('upper', 'fore', 'thigh', 'shin', 'zu', 'zf', 'zt', 'zs'):
        d.setdefault(k, 0)
        d[k + '2'] = kw.pop(k + '2', kw.get(k, d[k]))
    d.update(kw)
    return d

def build_front(keys, fps_beat=10, loop='pingpong'):
    seq = keys + (keys[-2:0:-1] if loop == 'pingpong' and len(keys) > 1 else [])
    out = []; n = len(seq)
    def mk(a, b, t):
        p = {k: lerp(a.get(k, 0), b.get(k, 0), t) for k in FRONT_KEYS}
        hp = lerpp(a['hip'], b['hip'], t); p['hx'], p['hy'] = hp; p['foot'] = p['foot2'] = 90
        return p
    for i in range(n):
        a, b = seq[i], seq[(i + 1) % n]
        for _ in range(int(round(a['rest'] * fps_beat))): out.append(mk(a, a, 0))
        steps = max(3, int(round(fps_beat * b['beats'])))
        for s_ in range(steps): out.append(mk(a, b, smooth(s_ / steps)))
    return out
