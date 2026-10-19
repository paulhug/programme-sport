# install.py <decisions.json> <lot> : installe les postures ACCEPTED dans le dépôt, écrit la fiche de rédaction fusionnée.
import json, sys, os, glob, shutil
S = '/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad'
REPO = '/home/user/programme-sport'
dec = json.load(open(sys.argv[1])); lot = sys.argv[2]
famof = {}
for f in glob.glob(f'{S}/l24/batch*/*/brief.json'):
    fam = os.path.basename(os.path.dirname(f))
    for k in json.load(open(f)): famof.setdefault(k, fam)
src = lambda eid, tag: (f'{S}/l24/{tag}/final/{eid}.json' if tag.startswith('retouche') else
                        glob.glob(f'{S}/l24/batch{tag[3:]}/*/final/{eid}.json')[0])
red = json.load(open(f'{S}/merge/redaction.json'))
installed = []
for eid, d in sorted(dec.items()):
    if d['status'] != 'ACCEPTED': continue
    p = src(eid, d['source'])
    spec = json.load(open(p))
    assert spec['id'] == eid and 'free' not in json.dumps(spec) and '"extends"' not in json.dumps(spec), eid
    shutil.copy(p, f'{REPO}/exercise-visual-2027/src/main/resources/poses2027/{eid}.json')
    red[eid] = {'status': 'ACCEPTED', 'lot': lot, 'round': d['round'], 'verdicts': d['verdicts'], 'family': famof.get(eid), 'source': d['source']}
    if len(d['verdicts']) == 1: red[eid]['level'] = 1
    installed.append(eid)
json.dump(red, open(f'{S}/l24/redaction.json', 'w'), ensure_ascii=False, indent=1)
print(len(installed), 'installées :', ' '.join(installed))
