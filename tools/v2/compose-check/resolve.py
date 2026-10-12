"""Résout (POM, portée compile+runtime) et télécharge les jars Compose Multiplatform desktop depuis Maven Central."""
import os, re, sys, time, urllib.request, xml.etree.ElementTree as ET
OUT = sys.argv[1]; ROOTS = sys.argv[2:]
os.makedirs(OUT, exist_ok=True)
NS = '{http://maven.apache.org/POM/4.0.0}'
BASE = 'https://repo1.maven.org/maven2/'
def get(url):
    for i in range(5):
        try:
            with urllib.request.urlopen(url, timeout=60) as r: return r.read()
        except urllib.error.HTTPError as e:
            if e.code == 404: return None
            time.sleep(2 * (i + 1))
        except Exception: time.sleep(2 * (i + 1))
    return None
def vkey(v): return [int(x) if x.isdigit() else x for x in re.split(r'[.-]', v)]
best = {}; missing = set(); queue = [tuple(r.split(':')) for r in ROOTS]
seen = set()
while queue:
    g, a, v = queue.pop(0)
    if (g, a, v) in seen: continue
    seen.add((g, a, v))
    if (g, a) in best and vkey(best[(g, a)]) >= vkey(v): continue
    best[(g, a)] = v
    path = g.replace('.', '/') + f'/{a}/{v}/{a}-{v}'
    pom = get(BASE + path + '.pom')
    if pom is None: missing.add(f'{g}:{a}:{v}'); continue
    root = ET.fromstring(pom)
    deps = root.find(f'{NS}dependencies')
    for d in (deps if deps is not None else []):
        scope = (d.findtext(f'{NS}scope') or 'compile')
        if scope not in ('compile', 'runtime') or d.findtext(f'{NS}optional') == 'true': continue
        dg, da, dv = d.findtext(f'{NS}groupId'), d.findtext(f'{NS}artifactId'), d.findtext(f'{NS}version')
        if not dv or '$' in dv: continue
        dv = dv.strip('[]').split(',')[0]
        if dg.startswith('org.jetbrains.kotlin') and da.startswith('kotlin-stdlib'): continue
        queue.append((dg, da, dv))
for (g, a), v in sorted(best.items()):
    f = os.path.join(OUT, f'{a}-{v}.jar')
    if os.path.exists(f): continue
    data = get(BASE + g.replace('.', '/') + f'/{a}/{v}/{a}-{v}.jar')
    if data is None: missing.add(f'{g}:{a}:{v} (jar)'); continue
    open(f, 'wb').write(data)
print('jars:', len(os.listdir(OUT)))
print('missing:', *sorted(missing), sep='\n  ')
