#!/usr/bin/env python3
"""
Turns the flat layer pieces from slice_gods.py into detailed 3D item models.

For every piece:
 1. a depth map is made from the piece's silhouette: thickness follows a round profile of the distance
    from the edge (thin chains become thin rods, big masses become thick bodies), softened, plus a little
    relief taken from the artwork's own light and dark;
 2. the depth map is turned into boxes on a fine grid (cells of 3-8 texture pixels); neighbouring cells
    of equal depth are merged into one box;
 3. lighting is baked into the piece's texture from the depth map (light from the upper left), plus a
    slightly darker rim, so surfaces look sculpted instead of flat.

    python3 tools/build_3d.py <GodPack dir> <plugin resources dir> [quality]
quality: low | medium | high (default high)

Run tools/slice_gods.py first: this script shades the textures it writes, so don't run it twice in a row.
Rewrites <pack>/assets/godplugin/models/item/<god>/<piece>.json, the piece textures and layers/<god>.yml.
"""
import json, os, sys
import numpy as np
import yaml
from PIL import Image
from scipy import ndimage as ndi

PACK, RES = sys.argv[1], sys.argv[2]
QUALITY = sys.argv[3] if len(sys.argv) > 3 else 'high'
GODS = ['envy', 'greed', 'wrath', 'lust', 'gluttony', 'pride', 'sloth']
OPAQUE_FRAC = 0.30
Q = {'low':    dict(body=64,  wing=56,  obj=22, levels=8),
     'medium': dict(body=96,  wing=84,  obj=32, levels=12),
     'high':   dict(body=130, wing=110, obj=44, levels=16)}[QUALITY]
LEVELS = Q['levels']          # depth steps; half thickness = q/LEVELS of the piece's thickness
LIGHT = np.array([-0.45, 0.55, 0.70]); LIGHT /= np.linalg.norm(LIGHT)   # from upper left, in front
SHADE_STRENGTH = 0.55
RIM = 0.16                     # how much darker the very edge gets

def params(kind, w, h):
    """cells on the long side, thickness (fraction of god width), rounding radius (cells), minimum depth"""
    longest = max(w, h)
    if kind == 'BODY':               return Q['body'], 0.11, 0.30 * Q['body'] / 2, 0.22
    if kind in ('WING_L', 'WING_R'): return Q['wing'], 0.035, 0.12 * Q['wing'], 0.40
    cells = int(min(Q['obj'], max(10, longest / 3)))
    thick_px = min(46.0, max(12.0, 0.30 * min(w, h)))
    return cells, thick_px / 1024.0, max(3.0, cells * 0.16), 0.35

def best_line(lines):
    best, score = 0, -1
    for i, l in enumerate(lines):
        sc = (l > 40).sum()
        if sc > score: best, score = i, sc
    return best

def build_piece(god, e):
    path = f'{PACK}/assets/godplugin/textures/item/{god}/{e["id"]}.png'
    im = np.array(Image.open(path).convert('RGBA'))
    H, W = im.shape[:2]
    alpha = im[..., 3] > 40
    cells_long, thick, radius, min_d = params(e['kind'], W, H)
    cell = max(3, int(round(max(W, H) / cells_long)))
    nx, ny = (W + cell - 1) // cell, (H + cell - 1) // cell

    # cell solidity
    pad = np.zeros((ny * cell, nx * cell), float); pad[:H, :W] = alpha
    solid = pad.reshape(ny, cell, nx, cell).mean((1, 3)) >= OPAQUE_FRAC
    if not solid.any(): solid[ny // 2, nx // 2] = True

    # -- depth map at cell resolution
    dt = ndi.distance_transform_edt(np.pad(solid, 1))[1:-1, 1:-1]
    t = np.clip((dt - 0.5) / radius, 0, 1)
    round_profile = np.sqrt(1 - (1 - t) ** 2)              # circular cross-section
    frac = min_d + (1 - min_d) * round_profile
    # relief from the artwork: lighter = a little closer, darker = a little deeper
    lum = (0.30 * im[..., 0] + 0.59 * im[..., 1] + 0.11 * im[..., 2]) / 255.0
    lumpad = np.zeros_like(pad); lumpad[:H, :W] = lum * alpha
    cnt = np.maximum(pad.reshape(ny, cell, nx, cell).sum((1, 3)), 1)
    lum_c = lumpad.reshape(ny, cell, nx, cell).sum((1, 3)) / cnt
    local = ndi.gaussian_filter(lum_c, 3.0)
    relief = np.clip((lum_c - local) * 1.6, -0.15, 0.15)
    frac = np.where(solid, frac + relief * round_profile, 0)
    frac = np.where(solid, ndi.gaussian_filter(np.where(solid, frac, 0), 0.8) / np.maximum(ndi.gaussian_filter(solid.astype(float), 0.8), 1e-3), 0)
    frac = np.clip(frac, 0.08, 1.0)
    q = np.where(solid, np.clip(np.round(frac * LEVELS), 1, LEVELS), 0).astype(int)

    # -- baked lighting from the (smoothed) depth map, at pixel resolution
    depth_cells = np.where(solid, q / LEVELS, 0.0)
    depth_px = ndi.zoom(depth_cells, cell, order=1)[:H, :W]
    depth_px = ndi.gaussian_filter(depth_px, cell * 0.6)
    gy, gx = np.gradient(depth_px * max(W, H) * 0.35)      # scale: depth relative to size
    nrm = np.stack([-gx, gy, np.ones_like(gx)], -1)         # image y goes down, light y goes up
    nrm /= np.linalg.norm(nrm, axis=-1, keepdims=True)
    lam = nrm @ LIGHT
    factor = 1.0 + SHADE_STRENGTH * (lam - LIGHT[2])
    dt_px = ndi.distance_transform_edt(np.pad(alpha, 1))[1:-1, 1:-1]
    factor *= (1 - RIM) + RIM * np.clip(dt_px / (cell * 1.6), 0, 1)
    factor = np.clip(factor, 0.62, 1.22)
    shaded = im.copy()
    shaded[..., :3] = np.clip(im[..., :3].astype(float) * factor[..., None], 0, 255).astype(np.uint8)
    Image.fromarray(shaded, 'RGBA').save(path, optimize=True)
    im = shaded

    def uv(c0, r0, c1, r1):
        return [round(c0 * 16 / W, 4), round(r0 * 16 / H, 4), round(c1 * 16 / W, 4), round(r1 * 16 / H, 4)]
    def strip_col(c, r0, r1, side):
        cols = list(range(c, min(W, c + 3))) if side == 'l' else list(range(c - 1, max(-1, c - 4), -1))
        return cols[best_line([im[r0:r1, x, 3] for x in cols])]
    def strip_row(r, c0, c1, side):
        rows = list(range(r, min(H, r + 3))) if side == 't' else list(range(r - 1, max(-1, r - 4), -1))
        return rows[best_line([im[y, c0:c1, 3] for y in rows])]

    elements = []
    for r in range(ny):
        c = 0
        while c < nx:
            if q[r, c] == 0:
                c += 1; continue
            qq = int(q[r, c]); c_end = c
            while c_end + 1 < nx and q[r, c_end + 1] == qq: c_end += 1
            px0, px1 = c * cell, min(W, (c_end + 1) * cell)
            py0, py1 = r * cell, min(H, (r + 1) * cell)
            x0, x1 = px0 * 16 / W, px1 * 16 / W
            y1, y0 = 16 - py0 * 16 / H, 16 - py1 * 16 / H
            half = 8.0 * qq / LEVELS
            z0, z1 = round(8 - half, 3), round(8 + half, 3)
            faces = {'south': {'uv': uv(px0, py0, px1, py1), 'texture': '#0'},
                     'north': {'uv': uv(px1, py0, px0, py1), 'texture': '#0'}}
            left_q = q[r, c - 1] if c > 0 else 0
            right_q = q[r, c_end + 1] if c_end + 1 < nx else 0
            if left_q < qq:
                sx = strip_col(px0, py0, py1, 'l'); faces['west'] = {'uv': uv(sx, py0, sx + 1, py1), 'texture': '#0'}
            if right_q < qq:
                sx = strip_col(px1, py0, py1, 'r'); faces['east'] = {'uv': uv(sx, py0, sx + 1, py1), 'texture': '#0'}
            above = q[r - 1, c:c_end + 1] if r > 0 else np.zeros(c_end - c + 1, int)
            below = q[r + 1, c:c_end + 1] if r + 1 < ny else np.zeros(c_end - c + 1, int)
            if (above < qq).any():
                sy = strip_row(py0, px0, px1, 't'); faces['up'] = {'uv': uv(px0, sy, px1, sy + 1), 'texture': '#0'}
            if (below < qq).any():
                sy = strip_row(py1, px0, px1, 'b'); faces['down'] = {'uv': uv(px0, sy, px1, sy + 1), 'texture': '#0'}
            elements.append({'from': [round(x0, 4), round(y0, 4), z0], 'to': [round(x1, 4), round(y1, 4), z1], 'faces': faces})
            c = c_end + 1

    mid = f'{god}/{e["id"]}'
    model = {'ambientocclusion': False,
             'textures': {'0': f'godplugin:item/{mid}', 'particle': f'godplugin:item/{mid}'},
             'elements': elements}
    with open(f'{PACK}/assets/godplugin/models/item/{mid}.json', 'w') as f:
        json.dump(model, f, separators=(',', ':'))
    return thick, len(elements)

for god in GODS:
    ypath = f'{RES}/layers/{god}.yml'
    y = yaml.safe_load(open(ypath))
    body_half = 0.11 / 2
    total = 0
    lines = [f'god: {god}', f'size: {y["size"]}', f'seam_left: {y["seam_left"]}', f'seam_right: {y["seam_right"]}', 'pieces:']
    for e in y['pieces']:
        thick, n = build_piece(god, e)
        total += n
        half = thick / 2
        kind = e['kind']
        if kind == 'BODY':                z = 0.0
        elif kind in ('WING_L', 'WING_R'): z = -(body_half + half + 0.006)
        elif e.get('front') in (True, 'true'): z = body_half + half + 0.004
        else:                              z = max(-0.09, min(0.09, e.get('z', 0) * 1.8))
        e['z'] = round(z, 4); e['depth'] = round(thick, 4)
        lines.append(f'  - id: {e["id"]}')
        for key in ('kind', 'x', 'y', 'w', 'h', 'z', 'depth', 'phase', 'speed', 'bob'):
            if key in e: lines.append(f'    {key}: {e[key]}')
    open(ypath, 'w').write('\n'.join(lines) + '\n')
    sz = sum(os.path.getsize(f'{PACK}/assets/godplugin/models/item/{god}/{e["id"]}.json') for e in y['pieces'])
    print(f'{god}: {len(y["pieces"])} pieces, {total} boxes, models {sz/1e6:.2f} MB')
