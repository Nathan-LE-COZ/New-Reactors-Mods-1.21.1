#!/usr/bin/env python3
"""Audit statique des assets/data du mod (1.21.1). Lancer depuis la racine : python3 tools/check_assets.py
Sortie : liste des problèmes, code retour 1 si au moins une erreur."""
import json, os, re, sys, glob

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, 'src/main/java')
RES = os.path.join(ROOT, 'src/main/resources')
A = os.path.join(RES, 'assets/newreactors')
D = os.path.join(RES, 'data')
MC_ASSETS = os.environ.get('MC_ASSETS')  # dossier assets/minecraft extrait du jar client (optionnel)

errors, warns = [], []
def err(m): errors.append(m)
def warn(m): warns.append(m)

def jload(p):
    try:
        with open(p, encoding='utf8') as f: return json.load(f)
    except Exception as e:
        err(f'JSON invalide {os.path.relpath(p, ROOT)} : {e}'); return None

src = ''
for p in glob.glob(JAVA + '/**/*.java', recursive=True):
    src += open(p, encoding='utf8').read() + '\n'

# ---- registres déduits du code ----
blocks = re.findall(r'block\(h, "([a-z0-9_]+)"', src)
mtypes = re.findall(r'^\s+[A-Z_]+\("([a-z_]+)", \d+\)', open(os.path.join(JAVA, 'com/newreactors/sim/chem/MachineType.java')).read(), re.M)
tiers = re.findall(r'^\s+MK\d\("(mk\d)"', open(os.path.join(JAVA, 'com/newreactors/sim/chem/Tier.java')).read(), re.M)
blocks += [m + '_' + t for m in mtypes for t in tiers]
items = re.findall(r'item\(h, "([a-z0-9_]+)"', src)
fluids = re.findall(r'new NRFluid\("([a-z0-9_]+)"', src)
block_items = set(blocks)
all_items = set(items) | block_items | {f + '_bucket' for f in fluids}
all_blocks = set(blocks) | set(fluids)
ids = {'newreactors:' + x for x in all_items | all_blocks}

lang = {l: jload(os.path.join(A, 'lang', l + '.json')) or {} for l in ('en_us', 'fr_fr')}

# ---- lang ----
for l, m in lang.items():
    for b in all_blocks:
        if f'block.newreactors.{b}' not in m: err(f'[{l}] clé manquante block.newreactors.{b}')
    for i in set(items) | {f + '_bucket' for f in fluids}:
        if f'item.newreactors.{i}' not in m: err(f'[{l}] clé manquante item.newreactors.{i}')
    for f in fluids:
        if f'fluid_type.newreactors.{f}' not in m: err(f'[{l}] clé manquante fluid_type.newreactors.{f}')
a, b = set(lang['en_us']), set(lang['fr_fr'])
for k in sorted(a - b): err(f'[fr_fr] clé absente (présente en en_us) : {k}')
for k in sorted(b - a): err(f'[en_us] clé absente (présente en fr_fr) : {k}')
used = set(re.findall(r'(?:translatable|I18n\.get|tr|t)\(\s*"([a-z][a-zA-Z0-9_.]+)"', src))
for k in sorted(used):
    if k.count('.') >= 1 and k not in lang['en_us'] and not k.endswith('.') and k not in ('container.inventory',):
        warn(f'clé utilisée dans le code, absente de en_us : {k}')

# ---- textures / modèles ----
def tex_exists(ref):
    ns, path = ref.split(':', 1) if ':' in ref else ('minecraft', ref)
    if ns == 'newreactors':
        if os.path.isfile(os.path.join(A, 'textures', path + '.png')): return True
        return path.startswith('item/') and path[5:] in generated
    if ns == 'minecraft':
        return MC_ASSETS is None or os.path.isfile(os.path.join(MC_ASSETS, 'textures', path + '.png'))
    return True

generated = set(re.findall(r'(?:ingot|dust)\("([a-z0-9_]+)"', src))
generated = {g + ('_ingot' if re.search(rf'ingot\("{g}"', src) else '') for g in generated}
generated |= {f + '_bucket' for f in fluids}

checked_models = {}
def model(ref, chain=()):
    ns, path = ref.split(':', 1) if ':' in ref else ('minecraft', ref)
    if ref in checked_models: return checked_models[ref]
    if ns != 'newreactors':
        checked_models[ref] = ({}, True); return checked_models[ref]
    p = os.path.join(A, 'models', path + '.json')
    if not os.path.isfile(p):
        err(f'modèle manquant {ref} (via {" > ".join(chain) or "?"})'); checked_models[ref] = ({}, False); return checked_models[ref]
    j = jload(p) or {}
    tex = dict(j.get('textures', {}))
    if 'parent' in j and not j['parent'].startswith('builtin/'):
        ptex, _ = model(j['parent'] if ':' in j['parent'] else 'minecraft:' + j['parent'], chain + (ref,))
        tex = {**ptex, **tex}
    for k, v in j.get('textures', {}).items():
        if not v.startswith('#') and not tex_exists(v):
            err(f'texture manquante {v} (modèle {ref}, clé {k})')
    checked_models[ref] = (tex, True)
    return checked_models[ref]

def check_textures_resolved(ref):
    tex, _ = model(ref)
    for k, v in tex.items():
        seen = set()
        while v.startswith('#') and v[1:] in tex and v not in seen:
            seen.add(v); v = tex[v[1:]]
        if v.startswith('#'): err(f'référence texture non résolue {k}={v} (modèle {ref})')

for b in all_blocks:
    p = os.path.join(A, 'blockstates', b + '.json')
    if not os.path.isfile(p): err(f'blockstate manquant {b}'); continue
    j = jload(p) or {}
    vs = []
    for v in (j.get('variants') or {}).values(): vs += v if isinstance(v, list) else [v]
    for part in j.get('multipart', []):
        a_ = part['apply']; vs += a_ if isinstance(a_, list) else [a_]
    for v in vs:
        m = v['model']; m = m if ':' in m else 'minecraft:' + m
        model(m, ('blockstate ' + b,))
        if m.startswith('newreactors:') and b not in fluids: check_textures_resolved(m)

for i in all_items:
    ref = 'newreactors:item/' + i
    if not os.path.isfile(os.path.join(A, 'models/item', i + '.json')):
        err(f'modèle item manquant {i}'); continue
    model(ref); check_textures_resolved(ref)

for f in fluids:
    for s in ('still', 'flow'):
        if not os.path.isfile(os.path.join(A, f'textures/block/fluids/{f}_{s}.png')):
            err(f'texture fluide manquante block/fluids/{f}_{s}.png')

for t in set(re.findall(r'rl\("(textures/[a-z0-9_/]+\.png)"\)', src)):
    if not os.path.isfile(os.path.join(A, t)): err(f'texture codée en dur manquante {t}')
for m in mtypes:
        if not os.path.isfile(os.path.join(A, f'textures/gui/machine_{m}.png')): err(f'GUI machine manquante machine_{m}.png')

# textures PNG non utilisées (info)
used_tex = set()
for p in glob.glob(A + '/models/**/*.json', recursive=True):
    for v in (jload(p) or {}).get('textures', {}).values():
        if v.startswith('newreactors:'): used_tex.add(v.split(':', 1)[1])
for p in glob.glob(A + '/textures/**/*.png', recursive=True):
    r = os.path.relpath(p, A + '/textures')[:-4]
    if r.startswith(('block/', 'item/')) and r not in used_tex and not r.startswith('block/fluids/') \
            and f'"{r}' not in src and f'/{os.path.basename(r)}' not in src:
        warn(f'texture non référencée : textures/{r}.png')
    meta = p + '.mcmeta'
    if os.path.isfile(meta): jload(meta)
    with open(p, 'rb') as f:
        h = f.read(24)
    if h[:8] != b'\x89PNG\r\n\x1a\n': err(f'PNG invalide textures/{r}.png'); continue
    w, hh = int.from_bytes(h[16:20], 'big'), int.from_bytes(h[20:24], 'big')
    if r.startswith(('block/', 'item/')) and (w & (w - 1) or (hh % w and not os.path.isfile(meta))):
        warn(f'dimensions suspectes {w}x{hh} textures/{r}.png')

# ---- couche de rendu : texture à pixels transparents sur un cube plein sans render_type = trous noirs ----
try:
    from PIL import Image
except ImportError:
    Image = None
    warn('Pillow absent : contrôle render_type ignoré (pip install pillow)')
FULL_CUBES = {'minecraft:block/cube_all', 'minecraft:block/cube_column', 'minecraft:block/orientable',
              'minecraft:block/cube', 'minecraft:block/cube_bottom_top'}
def has_alpha(ref):
    if Image is None or not ref.startswith('newreactors:'): return False
    p = os.path.join(A, 'textures', ref.split(':', 1)[1] + '.png')
    if not os.path.isfile(p): return False
    im = Image.open(p).convert('RGBA')
    return im.getextrema()[3][0] < 255
def render_info(ref, depth=0):
    p = os.path.join(A, 'models', ref.split(':', 1)[1] + '.json')
    if depth > 8 or not os.path.isfile(p): return None, None, {}
    j = jload(p) or {}
    par = j.get('parent', '')
    par = par if ':' in par else 'minecraft:' + par
    rt, root, tex = (None, par, {})
    if par.startswith('newreactors:'): rt, root, tex = render_info(par, depth + 1)
    return j.get('render_type', rt), root, {**tex, **j.get('textures', {})}
for b in all_blocks - set(fluids):
    p = os.path.join(A, 'blockstates', b + '.json')
    if not os.path.isfile(p): continue
    for m in set(re.findall(r'"model"\s*:\s*"(newreactors:[a-z0-9_/]+)"', open(p, encoding='utf8').read())):
        rt, root, tex = render_info(m)
        if rt or root not in FULL_CUBES: continue
        bad = [v for v in tex.values() if not v.startswith('#') and has_alpha(v)]
        if bad: err(f'render_type manquant (texture transparente sur cube plein) : {m} {bad[:2]}')

# ---- sons ----
snd = jload(os.path.join(A, 'sounds.json')) or {}
for ev, d in snd.items():
    for s in d.get('sounds', []):
        n = s if isinstance(s, str) else s['name']
        ns, path = n.split(':', 1) if ':' in n else ('newreactors', n)
        if ns == 'newreactors' and not os.path.isfile(os.path.join(A, 'sounds', path + '.ogg')):
            err(f'son manquant {n} ({ev})')
for s in re.findall(r'sound\(h, "([a-z0-9_.]+)"', src) + re.findall(r'SoundEvent\.createVariableRangeEvent\(rl\("([a-z0-9_.]+)"', src):
    if s not in snd: err(f'SoundEvent {s} absent de sounds.json')

# ---- data : tags ----
tags = {}
for p in glob.glob(D + '/*/tags/**/*.json', recursive=True):
    rel = os.path.relpath(p, D).split(os.sep)
    ns, kind, name = rel[0], rel[2], '/'.join(rel[3:])[:-5]
    tags[(kind, f'{ns}:{name}')] = (jload(p) or {}).get('values', [])
def known(id_, kind):
    if id_.startswith('#'):
        t = id_[1:]
        return (kind, t) in tags or not t.startswith('newreactors:')
    return not id_.startswith('newreactors:') or id_ in ids
for (kind, t), vals in tags.items():
    for v in vals:
        vid = v['id'] if isinstance(v, dict) else v
        req = not (isinstance(v, dict) and v.get('required') is False)
        if req and not known(vid, kind): err(f'tag {kind} {t} : entrée inconnue {vid}')

# ---- recettes ----
# tags communs fournis par NeoForge 21.1 (vérifiés dans le jar neoforge, data/c/tags/item)
NEOFORGE_TAGS = {'c:dusts/redstone', 'c:gems/quartz', 'c:glass_blocks', 'c:ingots/iron', 'c:ingots/gold',
                 'c:ingots/copper', 'c:ingots', 'c:dusts', 'c:gems/diamond', 'c:obsidians', 'c:stones', 'c:cobblestones'}
def ingr(x, where):
    if isinstance(x, list):
        for y in x: ingr(y, where)
        return
    if 'item' in x and not known(x['item'], 'item'): err(f'recette {where} : item inconnu {x["item"]}')
    if 'tag' in x:
        t = x['tag']
        if ('item', t) not in tags and not t.startswith('minecraft:') and t not in NEOFORGE_TAGS:
            warn(f'recette {where} : tag #{t} non défini dans le mod (doit exister côté NeoForge/vanilla)')
for p in glob.glob(D + '/newreactors/recipe/*.json'):
    n = os.path.basename(p); j = jload(p) or {}
    for x in (j.get('key') or {}).values(): ingr(x, n)
    for x in j.get('ingredients', []): ingr(x, n)
    if 'ingredient' in j: ingr(j['ingredient'], n)
    r = j.get('result')
    if isinstance(r, dict) and 'id' in r and not known(r['id'], 'item'): err(f'recette {n} : résultat inconnu {r["id"]}')
    if isinstance(r, dict) and 'item' in r: err(f'recette {n} : "result.item" (format 1.20) au lieu de "result.id"')

# ---- loot tables ----
for b in blocks:
    if not os.path.isfile(os.path.join(D, 'newreactors/loot_table/blocks', b + '.json')):
        warn(f'loot table absente : {b} (le bloc ne droppera rien)')
for p in glob.glob(D + '/newreactors/loot_table/**/*.json', recursive=True):
    for m in re.findall(r'"name"\s*:\s*"([a-z0-9_:]+)"', open(p, encoding='utf8').read()):
        if m.startswith('newreactors:') and m not in ids: err(f'loot {os.path.basename(p)} : item inconnu {m}')

for m in errors: print('ERREUR ', m)
for m in warns: print('AVERT  ', m)
print(f'-- {len(all_blocks)} blocs, {len(all_items)} items, {len(fluids)} fluides : {len(errors)} erreur(s), {len(warns)} avertissement(s)')
sys.exit(1 if errors else 0)
