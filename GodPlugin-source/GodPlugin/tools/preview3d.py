import json, sys, math, numpy as np, yaml
from PIL import Image
PACK, RES, god, out = sys.argv[1:5]
S = 11.0
y = yaml.safe_load(open(f'{RES}/layers/{god}.yml'))
SIZE = y['size']
def render(yaw_deg, pitch_deg=12, ppb=46, W=520, H=520):
    pts = []
    for e in y['pieces']:
        tex = np.array(Image.open(f'{PACK}/assets/godplugin/textures/item/{god}/{e["id"]}.png').convert('RGBA'))
        th, tw = tex.shape[:2]
        model = json.load(open(f'{PACK}/assets/godplugin/models/item/{god}/{e["id"]}.json'))
        sx, sy, sz = e['w']/SIZE*S, e['h']/SIZE*S, e['depth']*S
        cx, cy = ((e['x']+e['w']/2)/SIZE-.5)*S, (.5-(e['y']+e['h']/2)/SIZE)*S
        for el in model['elements']:
            (x0,y0,z0),(x1,y1,z1) = el['from'], el['to']
            for fname, f in el['faces'].items():
                u0,v0,u1,v1 = f['uv']
                a,b = sorted((u0*tw/16,u1*tw/16)); c,d = sorted((v0*th/16,v1*th/16))
                a,b,c,d = int(round(a)),int(round(b)),int(round(c)),int(round(d))
                if b<=a: b=a+1
                if d<=c: d=c+1
                sub = tex[c:d, a:b]
                ys_, xs_ = np.nonzero(sub[...,3]>40)
                if len(xs_)==0: continue
                col = sub[ys_, xs_, :3]
                fu = (xs_+.5)/(b-a); fv = (ys_+.5)/(d-c)
                if fname in ('south','north'):
                    X = x0+(x1-x0)*(fu if fname=='south' else 1-fu); Y = y1-(y1-y0)*fv; Z = np.full_like(X, z1 if fname=='south' else z0)
                elif fname in ('east','west'):
                    X = np.full_like(fu, x1 if fname=='east' else x0); Y = y1-(y1-y0)*fv; Z = z0+(z1-z0)*np.random.rand(len(fu))
                else:
                    X = x0+(x1-x0)*fu; Y = np.full_like(fu, y1 if fname=='up' else y0); Z = z0+(z1-z0)*np.random.rand(len(fu))
                wx = cx + (X/16-.5)*sx; wy = cy + (Y/16-.5)*sy; wz = e['z']*S + (Z-8)/16*sz
                shade = 1.0 if fname in ('south','north') else 0.7
                pts.append(np.stack([wx,wy,wz,col[:,0]*shade,col[:,1]*shade,col[:,2]*shade],1))
    P = np.concatenate(pts)
    ya, pa = math.radians(yaw_deg), math.radians(pitch_deg)
    x = P[:,0]*math.cos(ya) + P[:,2]*math.sin(ya)
    z = -P[:,0]*math.sin(ya) + P[:,2]*math.cos(ya)
    yy = P[:,1]*math.cos(pa) - z*math.sin(pa)
    zz = P[:,1]*math.sin(pa) + z*math.cos(pa)
    order = np.argsort(zz)
    img = np.full((H,W,3), (60,60,72), np.uint8)
    px = (W/2 + x*ppb).astype(int); py = (H/2 - yy*ppb).astype(int)
    for dx in (0,1):
        for dy in (0,1):
            ix, iy = np.clip(px+dx,0,W-1)[order], np.clip(py+dy,0,H-1)[order]
            img[iy, ix] = P[order,3:6].astype(np.uint8)
    return Image.fromarray(img)
views = [render(a) for a in (0, 40, 80)]
sheet = Image.new('RGB', (520*3, 520))
for i,v in enumerate(views): sheet.paste(v,(i*520,0))
sheet.save(out)
