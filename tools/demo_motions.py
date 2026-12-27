"""Every exercise demo, posed from how the lifts are actually performed (see notes per motion)."""
import math
from demo_engine import *

M = {}
Y0 = STAND_HIP_Y  # standing hip height (-0.505)

def side(name, keys, props=(), loop='pingpong', fps=10, hold=False):
    M[name] = dict(view='side', frames=build(keys, fps, loop), props=list(props), hold=hold)
def front(name, keys, props=(), loop='pingpong', fps=10, hold=False):
    M[name] = dict(view='front', frames=build_front(keys, fps, loop), props=list(props), hold=hold)

# prop helpers (world units)
FLOOR = ('floor',)
def rect(x0, y0, x1, y1, c='metal'): return ('rect', x0, y0, x1, y1, c)
def bench(x0, x1, top=-.24, legs=True):
    out = [rect(x0, top, x1, top + .045, 'pad')]
    if legs: out += [rect(x0 + .05, top + .045, x0 + .075, 0), rect(x1 - .075, top + .045, x1 - .05, 0)]
    return out
def pulley(x, y, *to): return ('pulley', x, y, list(to) or ['hand'])
def bar(x, y): return ('bar', x, y)
def jl(j, a, b, w=.025, c='metal'): return ('jl', j, a[0], a[1], b[0], b[1], w, c)

def hip_below(sh, torso): v = dv(torso); return (sh[0] - v[0] * L['torso'], sh[1] - v[1] * L['torso'])

STAND = lambda **kw: K((0, Y0), 180, flat(0), flat(0), **kw)

# ============================================================== squats & legs
# Back squat: hip crease to parallel, trunk ~parallel to the shins, bar over mid-foot.
BAR_BACK = arm(-40, 205); BB_Z = dict(upper=32, fore=26)
side('SQUAT', [K((0, Y0 + .005), 178, flat(0), arm=BAR_BACK, z=BB_Z, rest=.3),
               K((-.11, -.225), 145, flat(0), arm=BAR_BACK, z=BB_Z, beats=1.4, rest=.15)], [FLOOR])
# Front / goblet squat: more upright trunk, deeper.
side('FRONT_SQUAT', [K((0, Y0 + .005), 180, flat(0), arm=arm(95, 150), rest=.3),
                     K((-.08, -.205), 160, flat(0), arm=arm(95, 150), beats=1.4, rest=.15)], [FLOOR])
side('GOBLET', [K((0, Y0 + .005), 180, flat(0), arm=arm(25, 145), rest=.3),
                K((-.08, -.2), 158, flat(0), arm=arm(35, 145), beats=1.4, rest=.15)], [FLOOR])
side('BW_SQUAT', [K((0, Y0 + .005), 180, flat(0), arm=arm(5, 5), rest=.3),
                  K((-.1, -.215), 150, flat(0), arm=arm(85, 0), beats=1.4, rest=.15)], [FLOOR])
# Jump squat: dip, explode with arm swing, land soft.
side('JUMP', [K((0, Y0 + .005), 180, flat(0), arm=arm(5, 10), rest=.2),
              K((-.08, -.29), 150, flat(0), arm=arm(-40, 15), beats=1.0),
              K((0, Y0 - .13), 180, leg(0, -5, 140), arm=arm(170, 5), beats=.55),
              K((0, Y0 - .02), 180, toes(.04, 40), arm=arm(120, 10), beats=.45),
              K((-.08, -.29), 150, flat(0), arm=arm(-20, 15), beats=.6)], [FLOOR], loop='cycle')
# Box jump: arm swing and dip, explode up, tuck the knees, land softly in a half squat on top of the box,
# stand tall, then step back down one foot at a time.
BX = .12; BOX_TOP = -.30; ON_BOX = dict(ankle=(.50, BOX_TOP - ANKLE_H), foot=90)
side('BOX_JUMP', [
    K((BX, Y0 + .005), 180, flat(BX), arm=arm(5, 10), rest=.3),
    K((BX - .08, -.30), 150, flat(BX), arm=arm(-45, 15), beats=.8),
    K((BX + .06, Y0 - .06), 172, leg(0, -5, 140), arm=arm(150, 10), beats=.3),
    K((BX + .24, -.70), 160, leg(90, -110, 100), arm=arm(100, 20), beats=.35),
    K((BX + .26, -.56), 150, ON_BOX, arm=arm(60, 20), beats=.3),
    K((.50, BOX_TOP - ANKLE_H - L['thigh'] - L['shin'] + .005), 180, ON_BOX, arm=arm(5, 10), beats=.7, rest=.3),
    K((.47, -.70), 176, dict(ankle=(.30, -.43), foot=60), ON_BOX, arm=arm(8, 12), beats=.45),
    K((.36, -.50), 172, toes(.24, 40), ON_BOX, arm=arm(10, 15), beats=.5),
    K((.22, -.49), 176, flat(.18), dict(ankle=(.32, -.40), foot=70), arm=arm(8, 12), beats=.5),
], [FLOOR, rect(.36, BOX_TOP, .68, 0, 'pad')], loop='cycle')
# Deadlift: bar over mid-foot touching the shins, shoulders just in front of the bar, flat back,
# trunk ~28° above horizontal at the start; bar travels straight up.
side('DEADLIFT', [K((-.2, -.30), 118, flat(0), arm=hand(.045, -.135), rest=.25),
                  K((0, Y0 + .005), 180, flat(0), arm=hand(.035, -.50), beats=1.4, rest=.3)], [FLOOR])
# Romanian deadlift: soft knees, hips push back, bar slides to mid-shin.
side('RDL', [K((0, Y0 + .005), 180, flat(0), arm=hand(.035, -.50), rest=.3),
             K((-.17, -.455), 100, flat(0), arm=hand(.06, -.215), beats=1.5, rest=.15)], [FLOOR])
side('GOOD_MORNING', [K((0, Y0 + .005), 180, flat(0), arm=BAR_BACK, z=BB_Z, rest=.3),
                      K((-.16, -.46), 102, flat(0), arm=BAR_BACK, z=BB_Z, beats=1.5, rest=.15)], [FLOOR])
# Kettlebell swing: hike between the legs, snap the hips, bell floats to chest height.
side('SWING', [K((-.12, -.44), 115, flat(0), arm=hand(-.06, -.36), rest=.05),
               K((0, Y0 + .005), 182, flat(0), arm=arm(90, 0), beats=1.0, rest=.1)], [FLOOR])
# Lunge (split squat): front knee ~90° over the foot, back knee hovers under the hip, torso upright.
BACK_TOE = toes(-.25, 45)
side('LUNGE', [K((-.03, -.445), 180, flat(.2), BACK_TOE, rest=.25),
               K((-.03, -.27), 178, flat(.2), BACK_TOE, beats=1.3, rest=.15)], [FLOOR])
# Bulgarian split squat: rear foot laces-down on a bench.
REAR = dict(ankle=(-.31, -.285), foot=-72)
side('SPLIT_SQUAT', [K((.03, -.43), 176, flat(.28), REAR, rest=.25),
                     K((.05, -.27), 168, flat(.28), REAR, beats=1.3, rest=.15)], [FLOOR] + bench(-.56, -.28, -.255))
side('STEP_UP', [K((-.01, -.44), 175, dict(ankle=(.22, -.235), foot=90), flat(-.05), rest=.2),
                 K((.2, -.70), 180, dict(ankle=(.22, -.235), foot=90), leg(25, -70, 100), beats=1.4, rest=.2)],
     [FLOOR, rect(.1, -.2, .46, 0, 'pad')])
# Pistol: free leg held out front, trunk leans forward to balance, arms forward.
side('PISTOL', [K((0, Y0 + .005), 180, flat(0), leg(80, -5, 100), arm=arm(85, 0), rest=.2),
                K((-.12, -.16), 138, flat(0), leg(125, -5, 100), arm=arm(95, 0), beats=1.5, rest=.1)], [FLOOR])
# Calf raise on a step edge: heels drop below, rise onto the toes.
def calf(fa):
    t = (.07, -.10); v = dv(fa); an = (t[0] - v[0] * L['foot'], t[1] - v[1] * L['foot'] - .01)
    return K((an[0], an[1] - L['thigh'] - L['shin']), 180, dict(ankle=an, foot=fa), arm=arm(0, 0))
c1, c2 = calf(115), calf(40); c2.beats = 1.0; c2.rest = .25; c1.rest = .2
side('CALF', [c1, c2], [FLOOR, rect(-.12, -.10, .09, 0, 'pad')])
# Wall sit: thighs parallel, back flat on the wall.
side('WALL_SIT', [K((-.0, -.265), 180, flat(.24), arm=arm(0, 10), rest=.5),
                  K((-.0, -.27), 180, flat(.24), arm=arm(0, 12), beats=1.5, rest=.5)], [FLOOR, rect(-.14, -1.05, -.11, 0, 'prop')], hold=True)
# Nordic curl: ankles anchored, knees on a pad, lower as one straight line from the knees.
def nordic(phi, a):
    h = (math.sin(math.radians(phi)) * .24, -.03 - math.cos(math.radians(phi)) * .24)
    return K(h, 180 - phi, dict(ankle=(-.23, -.04), foot=-60), arm=a)
n1 = nordic(0, arm(10, 30)); n1.rest = .2; n2 = nordic(62, arm(70, 40)); n2.beats = 1.8; n2.rest = .05
side('NORDIC', [n1, n2], [FLOOR, rect(-.3, -.075, -.2, -.055, 'metal')])
# Glute kickback on a low cable: hinge slightly, kick the strapped leg back.
side('KICKBACK_LEG', [K((0, Y0 + .02), 158, leg(15, -20, 95), flat(.02), arm=hand(.33, -.6), rest=.1),
                      K((0, Y0 + .02), 158, leg(-38, -15, 115), flat(.02), arm=hand(.33, -.6), beats=1.1, rest=.2)],
     [FLOOR, pulley(.52, -.03, 'ankle'), rect(.36, -.66, .40, 0, 'metal')])
side('PULL_THROUGH', [K((-.15, -.45), 105, flat(-.05), flat(.08), arm=hand(-.11, -.27), rest=.1),
                      K((0, Y0 + .005), 180, flat(-.05), flat(.08), arm=hand(.05, -.43), beats=1.2, rest=.2)],
     [FLOOR, pulley(-.55, -.03)])

# ============================================================== machines & lying
# Bench press: shoulder blades on the bench, feet flat, touch the lower chest with forearms
# vertical, press up and slightly back to over the shoulders.
SH_BENCH = (-.31, -.295)
LIE = (SH_BENCH[0] + L['torso'], SH_BENCH[1])
side('BENCH', [K(LIE, 270, flat(.33), arm=hand(-.29, -.605), rest=.2),
               K(LIE, 270, flat(.33), arm=hand(-.2, -.37), beats=1.3, rest=.1)], [FLOOR] + bench(-.5, .12, -.25))
side('FLY', [K(LIE, 270, flat(.33), arm=arm(90, 12), rest=.2),
             K(LIE, 270, flat(.33), arm=arm(90, 25), z=dict(upper=84, fore=84), beats=1.4, rest=.1)], [FLOOR] + bench(-.5, .12, -.25))
side('PULLOVER', [K(LIE, 270, flat(.33), arm=arm(92, 10), rest=.2),
                  K(LIE, 270, flat(.33), arm=arm(172, 15), beats=1.4, rest=.1)], [FLOOR] + bench(-.5, .12, -.25))
side('SKULL', [K(LIE, 270, flat(.33), arm=arm(100, 3), rest=.2),
               K(LIE, 270, flat(.33), arm=arm(112, 125), beats=1.2, rest=.1)], [FLOOR] + bench(-.5, .12, -.25))
# Leg press (45° sled): back on the pad, knees come toward the chest, press without locking out.
LP_HIP = (0, -.22)
def lp(d):
    a = 135; v = dv(a); an = (LP_HIP[0] + v[0] * d, LP_HIP[1] + v[1] * d)
    return dict(ankle=an, foot=218)
side('LEG_PRESS', [K(LP_HIP, 232, lp(.455), arm=arm(25, 40), rest=.2),
                   K(LP_HIP, 232, lp(.21), arm=arm(25, 40), beats=1.4, rest=.1)],
     [FLOOR, ('plate', 'ankle', 'toe', .025, .22, .03, 'metal'), ('rline', -.02, -.12, -.36, -.385, .05, 'pad'), rect(-.17, -.24, -.13, 0)])
SEAT = [rect(-.17, -.235, .2, -.195, 'pad'), rect(-.19, -.6, -.15, -.195, 'pad'), rect(.0, -.195, .04, 0)]
side('LEG_EXT', [K((0, -.27), 185, leg(85, -90, 90), arm=arm(15, 50), rest=.1),
                 K((0, -.27), 185, leg(85, -8, 90), arm=arm(15, 50), beats=1.1, rest=.25)],
     [FLOOR, ('pad', 'knee', 'ankle', .82, 1, .04, 'pad')] + SEAT)
# Lying leg curl: face down, hips pinned, heels toward the glutes.
PRONE = (0, -.30)
side('LEG_CURL', [K(PRONE, 90, leg(0, -5, 100), arm=arm(160, 60), rest=.1),
                  K(PRONE, 90, leg(0, -125, 100), arm=arm(160, 60), beats=1.2, rest=.2)],
     [FLOOR, ('pad', 'knee', 'ankle', .85, -1, .04, 'pad')] + bench(-.3, .42, -.245))
SEAT_F = [rect(-.2, -.23, .22, -.19, 'pad'), rect(-.0, -.19, .04, 0)]
side('ROW_SEATED', [K((0, -.27), 168, leg(75, -12, 100), arm=trel(.30, -.02), rest=.1),
                    K((0, -.27), 188, leg(75, -12, 100), arm=trel(.06, -.13), beats=1.1, rest=.25)],
     [FLOOR, pulley(.72, -.26), rect(.47, -.36, .51, 0)] + SEAT_F)
side('PULLDOWN', [K((0, -.27), 182, leg(90, -85, 90), arm=trel(.06, .30), rest=.1),
                  K((0, -.27), 196, leg(90, -85, 90), arm=trel(.11, .06), beats=1.2, rest=.2)],
     [FLOOR, pulley(.1, -1.32), ('pad', 'hip', 'knee', .85, 1, .035, 'pad')] + SEAT)
front('PEC_DECK', [F((0, -.30), upper=90, fore=178, thigh=-5, shin=0, zt=80, rest=.1),
                   F((0, -.30), upper=40, fore=178, zu=72, thigh=-5, shin=0, zt=80, beats=1.1, rest=.25)],
      [FLOOR, rect(-.13, -.88, .13, -.26, 'pad'), rect(-.17, -.30, .17, -.25, 'pad'), rect(-.02, -.25, .02, 0)])
# Hip thrust: shoulder blades on the bench edge, chin tucked; at the top the shins are vertical,
# knees ~90°, and torso and thighs form one line.
HT_SH = (-.30, -.27)
def ht(drop):
    hy = HT_SH[1] + drop; dx = math.sqrt(max(L['torso'] ** 2 - drop ** 2, 0)); hp = (HT_SH[0] + dx, hy)
    return hp, math.degrees(math.atan2(HT_SH[0] - hp[0], HT_SH[1] - hp[1]))
(h1, t1), (h2, t2) = ht(.18), ht(0)
side('HIP_THRUST', [K(h1, t1, flat(.23), arm=trel(.07, -.25), rest=.1),
                    K(h2, t2, flat(.23), arm=trel(.07, -.25), beats=1.1, rest=.25)], [FLOOR] + bench(-.55, -.27, -.24))
BR_SH = (-.33, -.075)
def br(drop):
    hy = -.08 - drop; dx = math.sqrt(L['torso'] ** 2 - (hy - BR_SH[1]) ** 2); hp = (BR_SH[0] + dx, hy)
    return hp, math.degrees(math.atan2(BR_SH[0] - hp[0], BR_SH[1] - hp[1]))
(h1, t1), (h2, t2) = br(0), br(.17)
side('BRIDGE', [K(h1, t1, flat(.17), arm=hand(.0, -.03), rest=.1),
                K(h2, t2, flat(.17), arm=hand(-.0, -.03), beats=1.1, rest=.25)], [FLOOR])
# Crunch / sit-up: feet flat, knees bent, shoulder blades curl off the floor.
FLOORHIP = (0, -.08)
side('CRUNCH', [K(FLOORHIP, 270, flat(.24), arm=trel(.0, .14), rest=.1),
                K(FLOORHIP, 238, flat(.24), arm=trel(.0, .14), beats=1.0, rest=.2)], [FLOOR])
side('SITUP', [K(FLOORHIP, 270, flat(.24), arm=arm(25, 140), rest=.1),
               K(FLOORHIP, 188, flat(.24), arm=arm(25, 140), beats=1.3, rest=.1)], [FLOOR])
side('VUP', [K(FLOORHIP, 268, leg(2, 0, 150), arm=arm(178, 0), rest=.15),
             K((0, -.085), 222, leg(88, 0, 150), arm=arm(95, 0), beats=1.1, rest=.1)], [FLOOR])
side('LYING_LEG_RAISE', [K(FLOORHIP, 270, leg(2, 0, 150), arm=arm(5, 0), rest=.15),
                         K(FLOORHIP, 270, leg(88, 0, 150), arm=arm(5, 0), beats=1.3, rest=.1)], [FLOOR])
side('HOLLOW', [K(FLOORHIP, 248, leg(25, 0, 150), arm=arm(160, 0), rest=.6),
                K(FLOORHIP, 250, leg(27, 0, 150), arm=arm(162, 0), beats=1.2, rest=.6)], [FLOOR], hold=True)
side('SUPERMAN', [K((0, -.085), 90, leg(0, 0, 150), arm=arm(175, 0), rest=.1),
                  K((0, -.095), 106, leg(-22, 0, 150), arm=arm(180, 0), beats=1.0, rest=.4)], [FLOOR])
side('CABLE_CRUNCH', [K((-.02, -.27), 168, dict(ankle=(-.22, -.04), foot=-60), arm=trel(.05, .1), rest=.1),
                      K((-.10, -.25), 100, dict(ankle=(-.22, -.04), foot=-60), arm=trel(.05, .1), beats=1.1, rest=.25)],
     [FLOOR, pulley(.12, -1.0)])

# ============================================================== standing upper body
side('PRESS_OVERHEAD', [K((0, Y0), 180, flat(0), arm=trel(.08, .015), rest=.15),
                        K((0, Y0), 180, flat(0), arm=trel(.0, .305), beats=1.1, rest=.2)], [FLOOR])
side('CURL', [K((0, Y0), 180, flat(0), arm=arm(4, 3), rest=.1),
              K((0, Y0), 180, flat(0), arm=arm(12, 140), beats=1.0, rest=.2)], [FLOOR])
side('CABLE_CURL', [K((0, Y0), 180, flat(0), arm=arm(4, 3), rest=.1),
                    K((0, Y0), 180, flat(0), arm=arm(12, 140), beats=1.0, rest=.2)], [FLOOR, pulley(.3, -.03)])
side('PUSHDOWN', [K((0, Y0), 172, flat(0), arm=arm(8, 105), rest=.15),
                  K((0, Y0), 172, flat(0), arm=arm(4, 2), beats=1.0, rest=.2)], [FLOOR, pulley(.2, -1.1)])
side('STRAIGHT_ARM', [K((-.03, Y0 + .02), 158, flat(0), arm=arm(115, 8), rest=.1),
                      K((-.03, Y0 + .02), 158, flat(0), arm=arm(5, 8), beats=1.1, rest=.2)], [FLOOR, pulley(.5, -1.1)])
side('OH_EXT', [K((0, Y0), 180, flat(0), arm=arm(170, 140), rest=.1),
                K((0, Y0), 180, flat(0), arm=arm(175, 4), beats=1.0, rest=.2)], [FLOOR])
side('RAISE_FRONT', [K((0, Y0), 180, flat(0), arm=arm(5, 6), rest=.1),
                     K((0, Y0), 180, flat(0), arm=arm(90, 6), beats=1.0, rest=.2)], [FLOOR])
side('CABLE_FRONT_RAISE', [K((0, Y0), 180, flat(-.05), flat(.08), arm=arm(5, 6), rest=.1),
                           K((0, Y0), 180, flat(-.05), flat(.08), arm=arm(90, 6), beats=1.0, rest=.2)], [FLOOR, pulley(-.45, -.03)])
# Bent-over row: trunk ~35° above horizontal, pull to the lower chest / upper belly, elbows back.
ROWHIP = (-.1, -.435)
side('ROW', [K(ROWHIP, 125, flat(0), arm=hand(.055, -.30), rest=.1),
             K(ROWHIP, 125, flat(0), arm=hand(.08, -.47), beats=1.0, rest=.25)], [FLOOR])
side('CABLE_ROW_STAND', [K((0, Y0 + .02), 168, flat(.13), toes(-.2, 50), arm=arm(85, 3), arm2=arm(0, 10), rest=.1),
                         K((0, Y0 + .02), 172, flat(.13), toes(-.2, 50), arm=trel(.05, -.13), arm2=arm(0, 10), beats=1.0, rest=.25)],
     [FLOOR, pulley(.62, -.72)])
side('REAR_FLY', [K((-.11, -.44), 112, flat(0), arm=arm(68, 12), rest=.1),
                  K((-.11, -.44), 112, flat(0), arm=arm(68, 12), z=dict(upper=82, fore=82), beats=1.0, rest=.25)], [FLOOR])
side('KICKBACK_ARM', [K((-.11, -.44), 115, flat(0), arm=arm(-12, 105), rest=.1),
                      K((-.11, -.44), 115, flat(0), arm=arm(-12, 3), beats=.9, rest=.3)], [FLOOR])
side('FACE_PULL', [K((-.02, Y0 + .01), 186, flat(.1), flat(-.1), arm=arm(88, 2), rest=.1),
                   K((-.02, Y0 + .01), 186, flat(.1), flat(-.1), arm=arm(85, 150), z=dict(upper=72), beats=1.0, rest=.25)],
     [FLOOR, pulley(.62, -.86)])
side('WALK', [K((0, Y0 + .01), 180, leg(22, -8, 98), leg(-18, -10, 100), arm=arm(-6, 5), arm2=arm(10, 5)),
              K((0, Y0 + .025), 180, leg(2, -35, 105), leg(2, -2, 92), arm=arm(2, 5), beats=.5),
              K((0, Y0 + .01), 180, leg(-18, -10, 100), leg(22, -8, 98), arm=arm(10, 5), arm2=arm(-6, 5), beats=.5),
              K((0, Y0 + .025), 180, leg(2, -2, 92), leg(2, -35, 105), arm=arm(2, 5), beats=.5)],
     [FLOOR], loop='cycle')

# ============================================================== floor & bar bodyweight
# Push-up: hands under the shoulders, one straight line from head to heels, chest to the floor
# with elbows ~45° back, then press away.
def plank_from_shoulder(sh, ankle):
    vx, vy = sh[0] - ankle[0], sh[1] - ankle[1]; n = math.hypot(vx, vy)
    torso = math.degrees(math.atan2(vx, vy)); hip = (sh[0] - vx / n * L['torso'], sh[1] - vy / n * L['torso'])
    return hip, torso
PU_ANK = dict(ankle=(-.73, -.075), foot=12)
h1, t1 = plank_from_shoulder((0, -.31), PU_ANK['ankle']); h2, t2 = plank_from_shoulder((.04, -.11), PU_ANK['ankle'])
side('PUSHUP', [K(h1, t1, PU_ANK, arm=hand(.0, -.012), rest=.15),
                K(h2, t2, PU_ANK, arm=hand(.0, -.012), beats=1.1, rest=.05)], [FLOOR])
side('PIKE_PU', [K((-.29, -.50), 40, dict(ankle=(-.44, -.065), foot=25), arm=hand(0, -.012), rest=.15),
                 K((-.25, -.47), 30, dict(ankle=(-.44, -.065), foot=25), arm=hand(0, -.012), beats=1.1, rest=.05)], [FLOOR])
side('HSPU', [K((0, -.61), 0, leg(0, 0, 150), arm=hand(0, -.012), rest=.15),
              K((-.01, -.475), 0, leg(0, 0, 150), arm=hand(0, -.012), beats=1.2, rest=.05)], [FLOOR, rect(.075, -1.2, .1, 0, 'prop')])
side('HANDSTAND', [K((0, -.61), 0, leg(0, 0, 150), arm=hand(0, -.012), rest=.5),
                   K((-.012, -.605), 2, leg(-3, 0, 150), arm=hand(0, -.012), beats=1.5, rest=.5)], [FLOOR], hold=True)
PL_ANK = dict(ankle=(-.76, -.075), foot=12)
h1, t1 = plank_from_shoulder((0, -.195), PL_ANK['ankle'])
side('PLANK', [K(h1, t1, PL_ANK, arm=hand(.15, -.02), rest=.6),
               K((h1[0], h1[1] - .01), t1 + 1.5, PL_ANK, arm=hand(.15, -.02), beats=1.5, rest=.6)], [FLOOR], hold=True)
MC_ANK = dict(ankle=(-.72, -.075), foot=12)
h1, t1 = plank_from_shoulder((0, -.31), MC_ANK['ankle']); h1 = (h1[0], h1[1] - .02)
DRIVE = leg(122, -140, 90)
HOP = dict(ankle=(-.47, -.13), foot=25); hh = (h1[0], h1[1] - .03)
side('MOUNTAIN', [K(h1, t1, DRIVE, MC_ANK, arm=hand(0, -.012), beats=.3, rest=.05),
                  K(hh, t1 + 2, HOP, HOP, arm=hand(0, -.012), beats=.25),
                  K(h1, t1, MC_ANK, DRIVE, arm=hand(0, -.012), beats=.25, rest=.05),
                  K(hh, t1 + 2, HOP, HOP, arm=hand(0, -.012), beats=.3)], [FLOOR], loop='cycle')
def abw(th, torso, hand_x):
    hp = (0 - math.sin(math.radians(th)) * .24, -.03 - math.cos(math.radians(th)) * .24)
    return K(hp, torso, dict(ankle=(-.23, -.04), foot=-60), arm=hand(hand_x, -.06))
a1, a2, a3 = abw(25, 115, .19), abw(-20, 106, .5), abw(-58, 100, .78)
a1.rest = .15; a2.beats = .7; a3.beats = .7; a3.rest = .1
side('AB_WHEEL', [a1, a2, a3], [FLOOR, ('jdisc', 'hand', .02, .05, 'metal')])
# Dips: slight forward lean, lower until the shoulders dip just below the elbows.
DH = (0, -.62)
side('DIP', [K(hip_below((-.015, -.925), 172), 172, leg(-10, -75, 110), arm=hand(*DH), rest=.15),
             K(hip_below((.045, -.73), 158), 158, leg(-5, -80, 110), arm=hand(*DH), beats=1.2, rest=.05)],
     [FLOOR, rect(-.25, -.62, .25, -.595), rect(-.22, -.595, -.195, 0), rect(.195, -.595, .22, 0)])
BD = (-.17, -.30)
side('BENCH_DIP', [K(hip_below((-.15, -.61), 180), 180, flat(.28), arm=hand(*BD), rest=.15),
                   K(hip_below((-.115, -.45), 178), 178, flat(.28), arm=hand(*BD), beats=1.1, rest=.05)],
     [FLOOR] + bench(-.55, -.14, -.28))
# Pull-up: dead hang → drive the elbows down to the ribs until the chin clears the bar.
BAR = (0, -1.28)
side('PULLUP', [K(hip_below((-.02, -.975), 180), 180, leg(8, -35, 110), arm=hand(*BAR), rest=.15),
                K(hip_below((-.09, -1.19), 190), 190, leg(15, -45, 110), arm=hand(*BAR), beats=1.2, rest=.15)],
     [FLOOR, bar(0, -1.29)])
side('MUSCLE_UP', [K(hip_below((-.02, -.975), 180), 180, leg(5, -10, 110), arm=hand(*BAR), rest=.1),
                   K(hip_below((-.10, -1.18), 195), 195, leg(30, -20, 110), arm=hand(*BAR), beats=.7),
                   K(hip_below((-.11, -1.34), 172), 172, leg(35, -25, 110), arm=hand(*BAR), beats=.4),
                   K(hip_below((.06, -1.38), 155), 155, leg(40, -30, 110), arm=hand(*BAR), beats=.6),
                   K(hip_below((.0, -1.585), 172), 172, leg(10, -10, 110), arm=hand(*BAR), beats=.8, rest=.2)],
     [FLOOR, bar(0, -1.29)])
IR_ANK = dict(ankle=(.80, -.06), foot=175)
def ir(sh):
    ax, ay = IR_ANK['ankle']; vx, vy = ax - sh[0], ay - sh[1]; n = math.hypot(vx, vy)
    hp = (sh[0] + vx / n * L['torso'], sh[1] + vy / n * L['torso'])
    return hp, math.degrees(math.atan2(sh[0] - hp[0], sh[1] - hp[1])) % 360
(h1, t1), (h2, t2) = ir((0.0, -.15)), ir((-.04, -.37))
side('INV_ROW', [K(h1, t1, IR_ANK, arm=hand(0, -.46), rest=.15),
                 K(h2, t2, IR_ANK, arm=hand(0, -.46), beats=1.1, rest=.15)],
     [FLOOR, ('rect', -.2, -.475, .2, -.455, 'metal'), rect(-.19, -.455, -.17, 0)])
HSH = (-.02, -.975)
side('HANG_LEG_RAISE', [K(hip_below(HSH, 180), 180, leg(0, 0, 140), arm=hand(*BAR), rest=.15),
                        K(hip_below(HSH, 196), 196, leg(100, -5, 140), arm=hand(*BAR), beats=1.3, rest=.15)],
     [FLOOR, bar(0, -1.29)])
side('HANG_KNEE_RAISE', [K(hip_below(HSH, 180), 180, leg(0, -5, 140), arm=hand(*BAR), rest=.15),
                         K(hip_below(HSH, 192), 192, leg(115, -110, 140), arm=hand(*BAR), beats=1.1, rest=.15)],
     [FLOOR, bar(0, -1.29)])
LS_H = (0, -.115)
side('LSIT', [K(hip_below((-.02, -.425), 176), 176, leg(90, 0, 150), arm=hand(*LS_H), rest=.6),
              K(hip_below((-.02, -.43), 176), 176, leg(92, 0, 150), arm=hand(*LS_H), beats=1.5, rest=.6)],
     [FLOOR, rect(-.1, -.115, .1, -.095), rect(-.0, -.095, .02, 0)], hold=True)
FL_SH = (-.2, -1.04)
side('FRONT_LEVER', [K((FL_SH[0] + .3, FL_SH[1]), 270, leg(0, 0, 150), arm=hand(*BAR), rest=.6),
                     K((FL_SH[0] + .3, FL_SH[1] - .01), 268, leg(1, 0, 150), arm=hand(*BAR), beats=1.5, rest=.6)],
     [FLOOR, bar(0, -1.29)], hold=True)
# Burpee: squat and plant the hands → jump the feet back to a high plank → push-up →
# jump the feet back in → jump up with the arms overhead → land.
BH = hand(.21, -.012)
PL_A = dict(ankle=(-.52, -.08), foot=12)
hp1, tp1 = plank_from_shoulder((.21, -.315), PL_A['ankle']); hp2, tp2 = plank_from_shoulder((.245, -.11), PL_A['ankle'])
side('BURPEE', [
    K((0, Y0 + .005), 180, flat(0), arm=arm(5, 8), rest=.15),
    K((-.12, -.29), 106, flat(0), arm=BH, beats=.8),
    K((-.05, -.30), 112, dict(ankle=(-.25, -.16), foot=20), arm=BH, beats=.35),
    K(hp1, tp1, PL_A, arm=BH, beats=.35, rest=.05),
    K(hp2, tp2, PL_A, arm=BH, beats=.6),
    K(hp1, tp1, PL_A, arm=BH, beats=.6),
    K((-.05, -.30), 112, dict(ankle=(-.25, -.16), foot=20), arm=BH, beats=.35),
    K((-.12, -.29), 106, flat(0), arm=BH, beats=.35, rest=.05),
    K((0, Y0 - .13), 180, leg(0, -5, 140), arm=arm(172, 5), beats=.7),
    K((0, Y0 + .005), 180, flat(0), arm=arm(120, 10), beats=.45),
], [FLOOR], loop='cycle')

# ============================================================== front views
FY = Y0
FL = dict(thigh=3, shin=0)
front('RAISE_SIDE', [F((0, FY), upper=8, fore=10, rest=.1, **FL), F((0, FY), upper=88, fore=95, beats=1.0, rest=.25, **FL)], [FLOOR])
front('CABLE_RAISE_SIDE', [F((0, FY), upper=-12, fore=-6, rest=.1, **FL), F((0, FY), upper=88, fore=95, beats=1.0, rest=.25, **FL)],
      [FLOOR, pulley(-.42, -.03, 'hand'), pulley(.42, -.03, 'hand2')])
front('UPRIGHT_ROW', [F((0, FY), upper=8, fore=-12, rest=.1, **FL), F((0, FY), upper=98, fore=-118, beats=1.0, rest=.25, **FL)], [FLOOR])
front('CABLE_UPRIGHT', [F((0, FY), upper=8, fore=-12, rest=.1, **FL), F((0, FY), upper=98, fore=-118, beats=1.0, rest=.25, **FL)],
      [FLOOR, pulley(0, -.03, 'hand', 'hand2')])
front('SHRUG', [F((0, FY), upper=6, fore=4, rest=.1, **FL), F((0, FY), upper=6, fore=4, shrug=.045, beats=.8, rest=.4, **FL)], [FLOOR])
front('CABLE_FLY', [F((0, FY + .01), 178, upper=118, fore=128, thigh=8, shin=0, rest=.1),
                    F((0, FY + .01), 178, upper=22, fore=-25, zu=35, zf=30, thigh=8, shin=0, beats=1.1, rest=.25)],
      [FLOOR, pulley(.46, -1.05, 'hand'), pulley(-.46, -1.05, 'hand2')])
front('CABLE_FLY_LOW', [F((0, FY + .01), 180, upper=38, fore=50, thigh=8, shin=0, rest=.1),
                        F((0, FY + .01), 180, upper=165, fore=-150, zu=55, zf=45, thigh=8, shin=0, beats=1.1, rest=.25)],
      [FLOOR, pulley(.46, -.03, 'hand'), pulley(-.46, -.03, 'hand2')])
front('Y_RAISE', [F((0, FY), upper=-18, fore=-22, rest=.1, **FL), F((0, FY), upper=148, fore=150, beats=1.1, rest=.25, **FL)],
      [FLOOR, pulley(-.42, -.03, 'hand'), pulley(.42, -.03, 'hand2')])
front('WOODCHOP', [F((.0, FY + .02), 172, upper=132, fore=128, upper2=-128, fore2=-124, thigh=10, shin=0, rest=.1),
                   F((-.03, FY + .03), 188, upper=-48, fore=-40, upper2=40, fore2=34, thigh=10, shin=0, beats=1.0, rest=.25)],
      [FLOOR, pulley(.46, -1.05, 'hand', 'hand2')])
front('JUMPING_JACK', [F((0, FY), upper=10, fore=8, thigh=3, shin=0, rest=.05),
                       F((0, FY - .05), upper=165, fore=170, thigh=22, shin=20, beats=.6, rest=.05)], [FLOOR])
front('TWIST', [F((0, -.07), 185, upper=25, fore=-60, upper2=-15, fore2=-80, thigh=150, shin=10, zt=70, zs=72, zu=40, zf=30, rest=.1),
                F((0, -.07), 175, upper=15, fore=80, upper2=-25, fore2=60, thigh=150, shin=10, zt=70, zs=72, zu=40, zf=30, beats=1.0, rest=.1)], [FLOOR])
front('SIDE_PLANK', [F((.0, -.2), 105, upper=-2, fore=-20, zf=75, upper2=178, fore2=176, thigh=-75, shin=-75, thigh2=75, shin2=75, rest=.6),
                     F((.0, -.212), 106, upper=-2, fore=-20, zf=75, upper2=178, fore2=176, thigh=-74, shin=-74, thigh2=74, shin2=74, beats=1.5, rest=.6)],
      [FLOOR], hold=True)

# ============================================================== hip abduction / adduction (inner / outer thigh)
# Seated hip abduction / adduction machine: back on the pad, knees bent ~90° with shins on the pads; the
# knees press apart (abduction, glute medius) or squeeze together (adduction, inner thigh) in an arc.
SEAT_HIP = [FLOOR, rect(-.13, -.88, .13, -.26, 'pad'), rect(-.20, -.30, .20, -.25, 'pad'), rect(-.02, -.25, .02, 0)]
HIP_ARMS = dict(upper=14, fore=4)
KNEES_IN = dict(thigh=-3, zt=80, shin=0, **HIP_ARMS)
KNEES_OUT = dict(thigh=86, zt=45, shin=2, **HIP_ARMS)
front('HIP_ABDUCT', [F((0, -.30), rest=.15, **KNEES_IN), F((0, -.30), beats=1.1, rest=.3, **KNEES_OUT)], SEAT_HIP)
front('HIP_ADDUCT', [F((0, -.30), rest=.15, **KNEES_OUT), F((0, -.30), beats=1.1, rest=.3, **KNEES_IN)], SEAT_HIP)
# Standing cable hip abduction: ankle strap on the far-side leg, stand tall holding the frame, lift the leg
# out to the side ~30-40° without leaning, lower slowly. Cable crosses in front from the low pulley on the other side.
CAB_STAND = dict(upper=8, fore=4, upper2=28, fore2=20)
front('CABLE_ABDUCT', [F((0, FY), 181, thigh=2, shin=0, thigh2=3, shin2=0, rest=.15, **CAB_STAND),
                       F((-.01, FY), 184, thigh=36, shin=36, thigh2=3, shin2=0, beats=1.0, rest=.3, **CAB_STAND)],
      [FLOOR, pulley(-.46, -.03, 'ankle'), rect(-.52, -1.0, -.48, 0)])
# Standing cable hip adduction: strap on the near leg, pulley low on the same side; start with the leg out,
# sweep it across just past the standing leg, return slowly.
CAB_STAND2 = dict(upper=8, fore=4, upper2=28, fore2=20)
front('CABLE_ADDUCT', [F((0, FY), 181, thigh=30, shin=30, thigh2=3, shin2=0, rest=.15, **CAB_STAND2),
                       F((0, FY), 179, thigh=-12, shin=-12, thigh2=3, shin2=0, beats=1.0, rest=.3, **CAB_STAND2)],
      [FLOOR, pulley(.50, -.03, 'ankle'), rect(-.52, -1.0, -.48, 0)])
# Lateral band walk: quarter squat, band above the knees; step out sideways, bring the other foot in
# only part way so the band stays tight.
WALK_ARMS = dict(upper=10, fore=-60, zu=20, zf=60)
front('BAND_WALK', [F((0, FY + .05), 180, thigh=12, shin=-4, rest=.1, **WALK_ARMS),
                    F((.04, FY + .055), 180, thigh=26, shin=16, thigh2=8, shin2=-2, beats=.8, rest=.1, **WALK_ARMS)], [FLOOR])
# Side-lying leg raise: lie on your side, head on your arm, legs straight; lift the top leg ~35-45°
# with the toes forward, lower slowly. Bottom leg stays on the floor.
LY = -.075
front('SIDE_LEG_RAISE', [F((-.14, LY), 270, upper=84, fore=84, upper2=150, fore2=-150, thigh=93, shin=93, thigh2=-93, shin2=-93, rest=.15),
                         F((-.14, LY), 270, upper=84, fore=84, upper2=150, fore2=-150, thigh=131, shin=131, thigh2=-93, shin2=-93, beats=1.0, rest=.3)],
      [FLOOR])
# Copenhagen plank: side plank on the forearm with the top leg's inner foot/shin on a bench; the bottom leg
# hangs under the bench (or lifts up to it). Inner thigh of the top leg holds the hips up.
front('COPENHAGEN', [F((0, -.27), 103, upper=-2, fore=-20, zf=75, upper2=178, fore2=176, thigh=-70, shin=-55, thigh2=89, shin2=89, rest=.6),
                     F((0, -.28), 104, upper=-2, fore=-20, zf=75, upper2=178, fore2=176, thigh=-71, shin=-56, thigh2=88, shin2=88, beats=1.5, rest=.6)],
      [FLOOR, rect(-.64, -.31, -.38, -.27, 'pad'), rect(-.62, -.27, -.60, 0), rect(-.42, -.27, -.40, 0)], hold=True)

# Cable chest fly (pulleys at chest height): arms open wide with a soft bend, hug them together in front of
# the chest at chest height, squeeze, open slowly.
front('CABLE_FLY_MID', [F((0, FY + .01), 179, upper=94, fore=100, thigh=8, shin=0, rest=.1),
                        F((0, FY + .01), 179, upper=93, fore=93, zu=78, zf=80, thigh=8, shin=0, beats=1.1, rest=.25)],
      [FLOOR, pulley(.50, -.80, 'hand'), pulley(-.50, -.80, 'hand2')])

# ============================================================== cable delts
# Reverse cable crossover (rear delt fly): pulleys at shoulder height, cables crossed (right hand holds the
# left cable). Arms slightly bent, sweep from crossed in front out to a T, squeeze the rear delts.
front('CABLE_REAR_FLY', [F((0, FY), 180, upper=95, fore=-105, zu=58, zf=45, thigh=6, shin=0, rest=.1),
                         F((0, FY), 180, upper=92, fore=97, thigh=6, shin=0, beats=1.0, rest=.3)],
      [FLOOR, pulley(-.50, -1.18, 'hand'), pulley(.50, -1.18, 'hand2')])
# Cable shoulder press: low pulleys just behind, handles at the shoulders, press straight up.
side('CABLE_PRESS', [K((0, Y0), 180, flat(0), arm=trel(.08, .015), rest=.15),
                     K((0, Y0), 180, flat(0), arm=trel(.0, .305), beats=1.1, rest=.2)], [FLOOR, pulley(-.24, -.03)])
# Cable external rotation (rotator cuff): elbow pinned at your side, bent 90°, pulley at elbow height on the
# other side; rotate the forearm out away from your belly, keep the elbow still.
front('CABLE_EXT_ROT', [F((0, FY), 180, upper=4, fore=-88, zf=35, upper2=6, fore2=4, rest=.1),
                        F((0, FY), 180, upper=6, fore=72, zf=35, upper2=6, fore2=4, beats=1.0, rest=.3)],
      [FLOOR, pulley(-.52, -.80, 'hand')])

# ============================================================== gymnastic rings
# Same body positions as the bar / floor versions; the rings and straps are drawn by the app (Equip.RINGS).
def ring(name, base, props=None):
    m = dict(M[base]); m['props'] = list(props) if props is not None else [FLOOR]; M[name] = m
ring('RING_DIP', 'DIP')
ring('RING_PUSHUP', 'PUSHUP')
ring('RING_ROW', 'INV_ROW')
ring('RING_PULLUP', 'PULLUP')
ring('RING_MUSCLE_UP', 'MUSCLE_UP')
ring('RING_FRONT_LEVER', 'FRONT_LEVER')
ring('RING_HANG_KNEE', 'HANG_KNEE_RAISE')
ring('RING_HANG_LEG', 'HANG_LEG_RAISE')
# Support hold: top of a dip, arms locked, rings turned out a little, body straight.
side('RING_SUPPORT', [K(hip_below((-.015, -.925), 176), 176, leg(-4, -6, 110), arm=hand(*DH), rest=.6),
                      K(hip_below((-.015, -.93), 176), 176, leg(-4, -6, 110), arm=hand(*DH), beats=1.5, rest=.6)], [FLOOR], hold=True)
# L-sit on rings: in support, legs straight out level with the hips.
side('RING_LSIT', [K(hip_below((-.02, -.925), 178), 178, leg(90, 0, 150), arm=hand(*DH), rest=.6),
                   K(hip_below((-.02, -.93), 178), 178, leg(92, 0, 150), arm=hand(*DH), beats=1.5, rest=.6)], [FLOOR], hold=True)

if __name__ == '__main__':
    for n, m in M.items():
        bad = check(m['frames']) if m['view'] == 'side' else []
        js = [(joints_side if m['view'] == 'side' else joints_front)(f) for f in m['frames']]
        under = [(i, k, round(v[1], 3)) for i, j in enumerate(js) for k, v in j.items() if v[1] > .012 and k != 'head']
        print(f"{n:16s} frames={len(m['frames']):3d} bad={len(bad):3d} {bad[:4]} under={under[:3]}")
