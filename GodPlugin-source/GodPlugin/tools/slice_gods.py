#!/usr/bin/env python3
"""
Slices each god's flat artwork into separate layers so the plugin can move them
independently (wings flap, coins and sand timers spin, ...). Run:

    python3 tools/slice_gods.py <GodPack dir> <plugin resources dir>

Needs: pillow numpy scipy scikit-image opencv-python
Writes: <pack>/assets/godplugin/{textures,models,items}/item/<god>/<piece>
        <resources>/layers/<god>.yml   (what the plugin reads)
"""
import json, os, sys, random
import numpy as np
from PIL import Image
from scipy import ndimage as ndi
from skimage.morphology import disk
import cv2

PACK, RES = sys.argv[1], sys.argv[2]
SIZE = 1024
GODS = ['envy', 'greed', 'wrath', 'lust', 'gluttony', 'pride', 'sloth']

# wing seams (left x, right x) in texture pixels, wing overlap under the body
SEAMS = {'envy': (300, 724), 'greed': (330, 694), 'wrath': (330, 694), 'lust': (300, 724),
         'gluttony': (280, 744), 'pride': (300, 724), 'sloth': (260, 764)}
OVERLAP = 44
MAX_OBJECTS = 34

# hand-picked pieces cut out of the body: (name, kind, (x0,y0,x1,y1))
MANUAL = {
    'sloth': [
        ('timer_big',   'SPIN', (492, 700, 552, 792)),
        ('timer_a',     'SPIN', (641, 416, 707, 514)),
        ('timer_b',     'SPIN', (653, 576, 702, 650)),
        ('timer_c',     'SPIN', (663, 191, 724, 284)),
        ('timer_d',     'SPIN', (33, 448, 92, 502)),
        ('card_right',  'SWAY', (874, 360, 959, 512)),
        ('card_left',   'SWAY', (211, 268, 274, 387)),
    ],
    'envy':   [('eye', 'PULSE', (436, 442, 590, 546))],
    'greed':  [('crown', 'SWAY', (398, 150, 632, 312))],
    'wrath':  [('halo', 'SPIN', (404, 150, 652, 292))],
}

def load(god):
    return np.array(Image.open(f'{PACK}/assets/godplugin/textures/item/{god}.png').convert('RGBA'))

def save_piece(god, name, rgba, box):
    x0, y0, x1, y1 = box
    crop = rgba[y0:y1, x0:x1]
    d = f'{PACK}/assets/godplugin/textures/item/{god}'
    os.makedirs(d, exist_ok=True)
    Image.fromarray(crop, 'RGBA').save(f'{d}/{name}.png', optimize=True)

def bbox_of(mask, pad=2):
    ys, xs = np.nonzero(mask)
    if len(xs) == 0: return None
    return (max(xs.min() - pad, 0), max(ys.min() - pad, 0),
            min(xs.max() + 1 + pad, SIZE), min(ys.max() + 1 + pad, SIZE))

def process(god):
    rgba = load(god)
    A = rgba[..., 3] > 40
    rnd = random.Random(god)
    pieces = []          # dicts for json
    work = rgba.copy()   # the "mass" after cut-outs

    def cut(mask):
        work[mask] = (0, 0, 0, 0)

    # ---- hand-picked pieces (inpaint the hole they leave in the body)
    for name, kind, (x0, y0, x1, y1) in MANUAL.get(god, []):
        m = np.zeros(A.shape, bool); m[y0:y1, x0:x1] = True
        m &= A
        if m.sum() < 100: continue
        piece = np.zeros_like(rgba); piece[m] = rgba[m]
        box = bbox_of(m, 0)
        save_piece(god, name, piece, box)
        pieces.append(dict(id=name, kind=kind, box=box, front=True, manual=True))
        # fill the hole behind it with the surrounding colour so nothing ghosts when it moves
        hole = ndi.binary_dilation(m, iterations=2)
        ring = ndi.binary_dilation(hole, iterations=7) & ~hole
        ring_op = ring & (work[..., 3] > 40)
        if ring_op.sum() > 0.5 * ring.sum():
            col = np.median(work[ring_op][:, :3], axis=0).astype(np.uint8)
            work[hole, :3] = col
            work[hole, 3] = 255
        else:
            work[hole] = (0, 0, 0, 0)
        A = work[..., 3] > 40

    taken = np.zeros(A.shape, bool)

    # ---- pass 1: pieces floating completely free
    dil = ndi.binary_dilation(A, structure=np.ones((3, 3)), iterations=3)
    lab, k = ndi.label(dil)
    areas = ndi.sum(A, lab, range(1, k + 1))
    main = int(np.argmax(areas)) + 1
    cands = []
    for i in range(1, k + 1):
        if i == main or areas[i - 1] < 120: continue
        m = (lab == i) & A
        cands.append((int(areas[i - 1]), m, False))

    # ---- pass 2: pieces hanging off the body by thin chains / strands
    op = ndi.binary_opening(A, structure=disk(5))
    lab2, k2 = ndi.label(ndi.binary_dilation(op, iterations=2)); lab2 = lab2 * op
    sl = ndi.find_objects(lab2)
    mass_op = np.zeros(A.shape, bool)
    for i, s in enumerate(sl, 1):
        if s is None: continue
        w = s[1].stop - s[1].start; h = s[0].stop - s[0].start
        a = int((lab2 == i).sum())
        if max(w, h) > 200 or a > 25000: mass_op |= (lab2 == i)
    mass_near = ndi.binary_dilation(mass_op, iterations=3)
    for i, s in enumerate(sl, 1):
        if s is None: continue
        w = s[1].stop - s[1].start; h = s[0].stop - s[0].start
        a = int((lab2 == i).sum())
        if a < 250 or max(w, h) > 150 or a > 25000: continue
        cx = (s[1].start + s[1].stop) / 2
        if SEAMS[god][0] <= cx <= SEAMS[god][1]: continue   # body detail, not a separate object
        if a / float(w * h) < 0.30: continue                # thin curve = part of a ring/tendril
        blob = lab2 == i
        m = ndi.binary_dilation(blob, iterations=7) & A & ~mass_near
        m |= blob
        cands.append((int(m.sum()), m, True))

    cands.sort(key=lambda t: -t[0])
    count = 0
    for area, m, attached in cands:
        if count >= MAX_OBJECTS: break
        m = m & ~taken
        if m.sum() < 120: continue
        # keep the single biggest connected chunk
        l, n = ndi.label(ndi.binary_dilation(m, iterations=2))
        if n > 1:
            sizes = ndi.sum(m, l, range(1, n + 1))
            m &= (l == (int(np.argmax(sizes)) + 1))
        box = bbox_of(m)
        if box is None: continue
        w, h = box[2] - box[0], box[3] - box[1]
        if max(w, h) > 220: continue
        taken |= m
        piece = np.zeros_like(rgba); piece[m] = work[m] if work[..., 3][m].any() else rgba[m]
        piece[m] = rgba[m]
        save_piece(god, f'obj{count}', piece, box)
        aspect = max(w, h) / max(1, min(w, h))
        kind = 'SPIN' if (max(w, h) <= 150 and aspect <= 2.4) else 'SWAY'
        pieces.append(dict(id=f'obj{count}', kind=kind, box=box, front=attached, manual=False))
        cut(m)
        count += 1

    # ---- the rest of the art is the mass: split into wings and body
    sl_x, sr_x = SEAMS[god]
    A = work[..., 3] > 40
    xs = np.arange(SIZE)[None, :].repeat(SIZE, 0)
    parts = {
        'wing_l': A & (xs < sl_x + OVERLAP),
        'wing_r': A & (xs >= sr_x - OVERLAP),
        'body':   A & (xs >= sl_x) & (xs < sr_x),
    }
    for name, m in parts.items():
        if m.sum() < 500: continue
        piece = np.zeros_like(rgba); piece[m] = work[m]
        box = bbox_of(m, 0)
        save_piece(god, name, piece, box)
        pieces.append(dict(id=name, kind={'wing_l': 'WING_L', 'wing_r': 'WING_R', 'body': 'BODY'}[name],
                           box=box, front=False, manual=False))

    # ---- json for the plugin
    out = []
    for i, p in enumerate(pieces):
        x0, y0, x1, y1 = [int(v) for v in p['box']]
        e = dict(id=p['id'], kind=p['kind'], x=x0, y=y0, w=x1 - x0, h=y1 - y0)
        k = p['kind']
        if k in ('SPIN', 'SWAY', 'PULSE'):
            e['z'] = round(rnd.uniform(0.01, 0.05) if p['front'] else rnd.uniform(-0.05, 0.05), 4)
            e['phase'] = round(rnd.uniform(0, 6.283), 3)
            e['speed'] = round(rnd.uniform(0.9, 1.8) * rnd.choice([-1, 1]), 3)
            e['bob'] = round(rnd.uniform(0.004, 0.012), 4)
        elif k in ('WING_L', 'WING_R'):
            e['z'] = -0.035
        else:
            e['z'] = 0.0
        e['front'] = 'true' if p['front'] else 'false'
        out.append(e)
    # draw order = list order; body first so everything else layers over it
    order = {'WING_L': 0, 'WING_R': 0, 'BODY': 1, 'PULSE': 3, 'SPIN': 2, 'SWAY': 2}
    out.sort(key=lambda e: order[e['kind']])
    os.makedirs(f'{RES}/layers', exist_ok=True)
    with open(f'{RES}/layers/{god}.yml', 'w') as f:
        f.write(f'god: {god}\nsize: {SIZE}\nseam_left: {sl_x}\nseam_right: {sr_x}\npieces:\n')
        for e in out:
            f.write(f'  - id: {e["id"]}\n')
            for key in ('kind', 'x', 'y', 'w', 'h', 'z', 'phase', 'speed', 'bob', 'front'):
                if key in e: f.write(f'    {key}: {e[key]}\n')

    # ---- pack: one item model + item definition per piece
    for e in out:
        mid = f'{god}/{e["id"]}'
        for sub in ('models/item', 'items'):
            os.makedirs(f'{PACK}/assets/godplugin/{sub}/{god}', exist_ok=True)
        with open(f'{PACK}/assets/godplugin/models/item/{mid}.json', 'w') as f:
            json.dump({"textures": {"0": f"godplugin:item/{mid}", "particle": f"godplugin:item/{mid}"},
                       "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "shade": False,
                                     "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#0"},
                                               "south": {"uv": [0, 0, 16, 16], "texture": "#0"}}}]}, f)
        with open(f'{PACK}/assets/godplugin/items/{mid}.json', 'w') as f:
            json.dump({"model": {"type": "minecraft:model", "model": f"godplugin:item/{mid}"}}, f)
    kinds = {}
    for e in out: kinds[e['kind']] = kinds.get(e['kind'], 0) + 1
    print(god, len(out), 'pieces', kinds)

for g in GODS: process(g)
