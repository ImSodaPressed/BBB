"""Movement patterns for exercise demos: keyframe poses of a simple side/front-view figure.
Angles in degrees: 0 = pointing down, 90 = forward (right on screen), 180 = up, -90 = back.
Each segment's angle is absolute (not relative to its parent)."""
import math

L = dict(neck=.035, head=.07, torso=.30, upper=.16, fore=.15, thigh=.24, shin=.23, foot=.075)
STAND = dict(torso=180, upper=0, fore=0, thigh=0, shin=0, foot=90)

def P(**kw):
    p = dict(STAND); p.update(kw); return p

# name: dict(view, anchor, frames=[pose...], props=[...], hold=bool)
# anchor: joint kept fixed across frames ('toe','ankle','hand','hip','knee')
# optional per-frame shift: pose['dx'], pose['dy'] (moves the anchor, e.g. jumps)
M = {}
def m(name, frames, anchor='ankle', view='side', props=(), hold=False):
    M[name] = dict(frames=frames, anchor=anchor, view=view, props=list(props), hold=hold)

# --- standing pushes/pulls/arms
m('SQUAT', [P(upper=-140, fore=150), P(torso=140, thigh=85, shin=-35, upper=-150, fore=110)], props=['floor'])
m('GOBLET', [P(upper=10, fore=170), P(torso=155, thigh=88, shin=-35, upper=20, fore=175)], props=['floor'])
m('JUMP', [P(torso=145, thigh=80, shin=-35, upper=-40, fore=-30), P(upper=170, fore=175, foot=20, dy=-.12)], props=['floor'])
m('HINGE', [P(), P(torso=95, thigh=12, shin=-12, upper=0, fore=0)], props=['floor'])
m('LUNGE', [P(thigh=10, shin=0, thigh2=-10, shin2=-5), P(thigh=85, shin=0, thigh2=-25, shin2=-95, foot2=-160, dy=.10)], anchor='ankle', props=['floor'])
m('PISTOL', [P(upper=90, fore=90, thigh2=20, shin2=20, foot2=110), P(torso=135, thigh=88, shin=-35, upper=95, fore=95, thigh2=85, shin2=88, foot2=150)], props=['floor'])
m('CALF', [P(foot=90), P(foot=35, dy=-.05)], anchor='toe', props=['floor', 'step'])
m('PRESS_OVERHEAD', [P(upper=25, fore=175), P(upper=178, fore=178)], props=['floor'])
m('CURL', [P(upper=5, fore=5), P(upper=10, fore=160)], props=['floor'])
m('PUSHDOWN', [P(upper=5, fore=110), P(upper=5, fore=5)], props=['floor', 'cable_high'])
m('OH_EXT', [P(upper=170, fore=20), P(upper=175, fore=178)], props=['floor'])
m('RAISE_FRONT', [P(upper=5, fore=5), P(upper=90, fore=90)], props=['floor'])
m('RAISE_SIDE', [P(upper=5, fore=5), P(upper=85, fore=90)], view='front', props=['floor'])
m('UPRIGHT_ROW', [P(upper=12, fore=-10), P(upper=95, fore=-115)], view='front', props=['floor'])
m('SHRUG', [P(upper=0, fore=0), P(upper=0, fore=0, shrug=.035)], props=['floor'])
m('ROW', [P(torso=120, thigh=20, shin=-15, upper=0, fore=0), P(torso=120, thigh=20, shin=-15, upper=-75, fore=10)], props=['floor'])
m('REAR_FLY', [P(torso=110, thigh=15, shin=-10, upper=0, fore=0), P(torso=110, thigh=15, shin=-10, upper=-80, fore=-80)], props=['floor'])
m('KICKBACK_ARM', [P(torso=115, thigh=15, shin=-10, upper=-70, fore=10), P(torso=115, thigh=15, shin=-10, upper=-70, fore=-75)], props=['floor'])
m('FACE_PULL', [P(upper=90, fore=90), P(upper=-60, fore=150)], props=['floor', 'cable_mid'])
m('CABLE_FLY', [P(torso=165, upper=-30, fore=-20), P(torso=165, upper=60, fore=70)], view='front', props=['floor', 'cable_high'])
m('WALK', [P(thigh=20, shin=5, thigh2=-15, shin2=-25), P(thigh=-15, shin=-25, thigh2=20, shin2=5)], view='side', props=['floor'], anchor='hip')
m('KICKBACK_LEG', [P(torso=125, thigh=5, shin=0, thigh2=0, shin2=0, upper=60, fore=70), P(torso=125, thigh=-55, shin=-65, foot=10, thigh2=0, shin2=0, upper=60, fore=70)], props=['floor', 'cable_low'], anchor='ankle2')
# --- lying / seated
m('BENCH', [P(torso=-90, thigh=90, shin=0, upper=180, fore=180), P(torso=-90, thigh=90, shin=0, upper=60, fore=170)], anchor='hip', props=['bench'])
m('FLY', [P(torso=165, upper=95, fore=110), P(torso=165, upper=35, fore=-20)], view='front', props=['floor'])
m('PULLOVER', [P(torso=-90, thigh=90, shin=0, upper=-150, fore=-150), P(torso=-90, thigh=90, shin=0, upper=175, fore=175)], anchor='hip', props=['bench'])
m('SKULL', [P(torso=-90, thigh=90, shin=0, upper=165, fore=165), P(torso=-90, thigh=90, shin=0, upper=165, fore=-120)], anchor='hip', props=['bench'])
m('LEG_PRESS', [P(torso=-150, thigh=150, shin=50, foot=140, upper=70, fore=80), P(torso=-150, thigh=105, shin=105, foot=200, upper=70, fore=80)], anchor='hip', props=['seat_recline'])
m('LEG_EXT', [P(thigh=90, shin=5, upper=40, fore=60), P(thigh=90, shin=85, foot=170, upper=40, fore=60)], anchor='hip', props=['seat'])
m('LEG_CURL', [P(torso=-90, thigh=90, shin=90, foot=180, upper=-120, fore=-90, face=-1), P(torso=-90, thigh=90, shin=165, foot=80, upper=-120, fore=-90, face=-1)], anchor='hip', props=['bench_prone'])
m('ROW_SEATED', [P(thigh=88, shin=95, foot=180, upper=90, fore=90), P(torso=172, thigh=88, shin=95, foot=180, upper=-50, fore=95)], anchor='hip', props=['seat_floor', 'cable_mid'])
m('PULLDOWN', [P(thigh=90, shin=0, upper=170, fore=175), P(thigh=90, shin=0, upper=-25, fore=170)], anchor='hip', props=['seat', 'cable_high'])
m('HIP_THRUST', [P(torso=-100, thigh=40, shin=-10, upper=-120, fore=-80), P(torso=-88, thigh=88, shin=0, upper=-100, fore=-80)], anchor='ankle', props=['floor', 'bench_back'])
m('BRIDGE', [P(torso=-88, thigh=125, shin=15, upper=95, fore=90), P(torso=-68, thigh=100, shin=10, upper=115, fore=100)], anchor='ankle', props=['floor'])
m('CRUNCH', [P(torso=-90, thigh=135, shin=60, foot=150, upper=-150, fore=150), P(torso=-125, thigh=135, shin=60, foot=150, upper=-170, fore=150)], anchor='hip', props=['floor_lying'])
m('VUP', [P(torso=-90, thigh=90, shin=90, upper=-90, fore=-90), P(torso=-140, thigh=140, shin=140, upper=150, fore=150)], anchor='hip', props=['floor_lying'])
m('LYING_LEG_RAISE', [P(torso=-90, thigh=92, shin=92, foot=180, upper=90, fore=90), P(torso=-90, thigh=178, shin=178, foot=-90, upper=90, fore=90)], anchor='hip', props=['floor_lying'])
m('HOLLOW', [P(torso=-110, thigh=105, shin=105, upper=-120, fore=-120), P(torso=-112, thigh=107, shin=107, upper=-122, fore=-122)], anchor='hip', props=['floor_lying'], hold=True)
m('SUPERMAN', [P(face=-1, torso=-90, thigh=90, shin=90, foot=0, upper=-90, fore=-90), P(face=-1, torso=-75, thigh=75, shin=75, foot=0, upper=-70, fore=-70)], anchor='hip', props=['floor_lying'])
m('TWIST', [P(torso=-140, thigh=130, shin=55, upper=90, fore=60), P(torso=-140, thigh=130, shin=55, upper=-20, fore=40)], anchor='hip', props=['floor_lying'])
# --- floor & bar bodyweight
m('PUSHUP', [P(face=-1, torso=-95, thigh=85, shin=85, foot=0, upper=0, fore=0), P(face=-1, torso=-91, thigh=89, shin=89, foot=0, upper=-60, fore=30)], anchor='hand', props=['floor_hands'])
m('PIKE_PU', [P(face=-1, torso=-25, thigh=45, shin=45, foot=10, upper=-20, fore=-20), P(face=-1, torso=-50, thigh=45, shin=45, foot=10, upper=-60, fore=30)], anchor='hand', props=['floor_hands'])
m('HSPU', [P(torso=0, thigh=180, shin=180, foot=180, upper=0, fore=0), P(torso=0, thigh=180, shin=180, foot=180, upper=-50, fore=40)], anchor='hand', props=['floor_hands', 'wall'])
m('HANDSTAND', [P(torso=0, thigh=180, shin=180, foot=180, upper=0, fore=0), P(torso=3, thigh=177, shin=177, foot=180, upper=2, fore=2)], anchor='hand', props=['floor_hands'], hold=True)
m('PLANK', [P(face=-1, torso=-95, thigh=85, shin=85, foot=0, upper=0, fore=90), P(face=-1, torso=-93, thigh=87, shin=87, foot=0, upper=0, fore=90)], anchor='elbow', props=['floor_hands'], hold=True)
m('MOUNTAIN', [P(face=-1, torso=-100, thigh=80, shin=80, foot=0, thigh2=170, shin2=30, upper=0, fore=0), P(face=-1, torso=-100, thigh=170, shin=30, thigh2=80, shin2=80, foot2=0, upper=0, fore=0)], anchor='hand', props=['floor_hands'])
m('AB_WHEEL', [P(face=-1, torso=140, thigh=0, shin=-90, foot=-90, upper=20, fore=20), P(face=-1, torso=100, thigh=-50, shin=-90, foot=-90, upper=88, fore=88)], anchor='knee', props=['floor_knees', 'wheel'])
m('DIP', [P(upper=-5, fore=0, thigh=20, shin=-40), P(torso=165, upper=-55, fore=15, thigh=30, shin=-40)], anchor='hand', props=['parallel_bars'])
m('BENCH_DIP', [P(torso=180, upper=-10, fore=-5, thigh=90, shin=0), P(torso=180, upper=-75, fore=0, thigh=90, shin=0, dy=0)], anchor='hand', props=['bench_behind', 'floor'])
m('PULLUP', [P(upper=180, fore=180, thigh=10, shin=-20), P(upper=-150, fore=175, thigh=10, shin=-20)], anchor='hand', props=['bar'])
m('MUSCLE_UP', [P(upper=180, fore=180), P(upper=-150, fore=175), P(upper=-10, fore=0, thigh=10, shin=-15)], anchor='hand', props=['bar'])
m('INV_ROW', [P(torso=-110, thigh=70, shin=70, foot=-20, upper=180, fore=180), P(torso=-110, thigh=70, shin=70, foot=-20, upper=-110, fore=165)], anchor='hand', props=['floor', 'low_bar'])
m('HANG_LEG_RAISE', [P(upper=180, fore=180), P(upper=180, fore=180, thigh=95, shin=95, foot=180)], anchor='hand', props=['bar'])
m('HANG_KNEE_RAISE', [P(upper=180, fore=180), P(upper=180, fore=180, thigh=105, shin=10)], anchor='hand', props=['bar'])
m('LSIT', [P(upper=0, fore=0, thigh=90, shin=90, foot=180), P(upper=0, fore=0, thigh=92, shin=92, foot=180)], anchor='hand', props=['floor_hands'], hold=True)
m('FRONT_LEVER', [P(torso=-90, thigh=90, shin=90, foot=180, upper=-170, fore=-170), P(torso=-88, thigh=92, shin=92, foot=180, upper=-168, fore=-168)], anchor='hand', props=['bar'], hold=True)
m('NORDIC', [P(torso=180, thigh=0, shin=-90, foot=-90, upper=20, fore=60), P(torso=110, thigh=-70, shin=-90, foot=-90, upper=40, fore=60)], anchor='knee', props=['floor_knees', 'anchor_feet'])
m('WALL_SIT', [P(torso=180, thigh=90, shin=0, upper=0, fore=0), P(torso=180, thigh=91, shin=1, upper=0, fore=0)], anchor='ankle', props=['floor', 'wall_back'], hold=True)
m('BURPEE', [P(), P(torso=125, thigh=80, shin=-40, upper=10, fore=0), P(face=1, torso=-95, thigh=85, shin=85, foot=0, upper=0, fore=0, dy=.02), P(upper=170, fore=175, foot=20, dy=-.1)], props=['floor'])
m('JUMPING_JACK', [P(upper=10, fore=10, thigh=5, shin=5), P(upper=160, fore=170, thigh=25, shin=25)], view='front', anchor='hip', props=['floor'])

def d(a): return (math.sin(math.radians(a)), math.cos(math.radians(a)))
def add(p, a, l): v = d(a); return (p[0] + v[0] * l, p[1] + v[1] * l)

def joints(p):
    hip = (0.0, 0.0)
    sh = add(hip, p['torso'], L['torso'])
    sh = (sh[0], sh[1] - p.get('shrug', 0))
    head = add(sh, p['torso'], L['neck'] + L['head'])
    el = add(sh, p['upper'], L['upper']); wr = add(el, p['fore'], L['fore'])
    kn = add(hip, p['thigh'], L['thigh']); an = add(kn, p['shin'], L['shin']); to = add(an, p['foot'], L['foot'])
    kn2 = add(hip, p.get('thigh2', p['thigh']), L['thigh']); an2 = add(kn2, p.get('shin2', p['shin']), L['shin'])
    to2 = add(an2, p.get('foot2', p['foot']), L['foot'])
    el2 = add(sh, p.get('upper2', p['upper']), L['upper']); wr2 = add(el2, p.get('fore2', p['fore']), L['fore'])
    return dict(hip=hip, shoulder=sh, head=head, elbow=el, hand=wr, knee=kn, ankle=an, toe=to,
                knee2=kn2, ankle2=an2, toe2=to2, elbow2=el2, hand2=wr2)
