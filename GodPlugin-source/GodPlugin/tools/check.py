import json, sys, numpy as np, yaml
from PIL import Image
PACK, RES = sys.argv[1], sys.argv[2]
for god in ['envy','greed','wrath','lust','gluttony','pride','sloth']:
    L = yaml.safe_load(open(f'{RES}/layers/{god}.yml'))
    canvas = Image.new('RGBA', (1024, 1024), (0,0,0,0))
    for e in L['pieces']:
        im = Image.open(f'{PACK}/assets/godplugin/textures/item/{god}/{e["id"]}.png').convert('RGBA')
        assert im.size == (e['w'], e['h']), (god, e['id'], im.size, e)
        canvas.alpha_composite(im, (e['x'], e['y']))
    orig = Image.open(f'{PACK}/assets/godplugin/textures/item/{god}.png').convert('RGBA')
    a = np.array(canvas).astype(int); b = np.array(orig).astype(int)
    vis = (b[...,3] > 40)
    miss = vis & (a[...,3] <= 40)
    diff = (np.abs(a[...,:3]-b[...,:3]).sum(-1) > 60) & vis & (a[...,3] > 40)
    print(god, 'pixels', vis.sum(), 'missing', miss.sum(), f'({miss.mean()*100/vis.mean():.2f}%)', 'colour-diff', diff.sum())
    bg = Image.new('RGBA', (1024,1024), (70,70,85,255)); bg.alpha_composite(canvas)
    bg.convert('RGB').resize((512,512)).save(f'recomp_{god}.png')
