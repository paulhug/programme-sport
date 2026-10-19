# admit.py : verdicts du lot 1 (vagues + retouches) → décisions par exercice, preuves versées au dépôt.
#   python3 admit.py <sortie decisions.json> <dossier preuves>
import json, sys, os, glob
WF = '/root/.claude/projects/-home-user/fb2d86a7-fc43-5168-b276-9c6baf53da7a/subagents/workflows'
RUNS = {  # run → (tour, nom des preuves)
    'wf_91ea9064-c32': (1, 'lot1'), 'wf_8197717a-b71': (1, 'lot1'),
    'wf_43ff5208-e05': (2, 'retouche1'), 'wf_a14a7056-66d': (None, 'retouche2'),
    'wf_a88f9f45-92d': ('r3', 'retouche3'), 'wf_11497808-ddd': (2, 'retouche4'), 'wf_d1f5bbd0-06e': (2, 'retouche5'),
    'wf_5598a20f-ff9': (1, 'lot2'), 'wf_6ea91242-bf9': (3, 'retouche6'), 'wf_1e0d9d1c-7c3': (3, 'retouche7'),
    'wf_392336ad-f56': {'retouche10': (2, 'retouche10')},
    'wf_506f4c71-717': {'divers': (1, 'lot6')},
    'wf_0b3b68ad-cc0': {'retouche9': (2, 'retouche9')},
    'wf_8f6db218-3ce': {'machines_simples': (1, 'lot5')},
    'wf_ffd0c9df-b59': {'machines_jambes': (1, 'lot4')},
    'wf_44f67e1c-e9c': {f: (1, 'lot4') for f in ('halteres_bras', 'halteres_corps', 'barre_tirages', 'poulies_debout', 'poids_corps')},
    'wf_44ce0107-a45': {f: (1, 'lot4') for f in ('halteres_bras', 'halteres_corps', 'barre_tirages', 'poulies_debout', 'poids_corps')},
    'wf_04e885fd-df2': {f: (1, 'lot4') for f in ('halteres_bras', 'halteres_corps', 'barre_tirages', 'poulies_debout', 'poids_corps')},
    'wf_92ffe67d-d59': {f: (1, 'lot4') for f in ('halteres_bras', 'halteres_corps', 'barre_tirages', 'poulies_debout', 'poids_corps')},
    'wf_ee968f21-cd4': {'mur_inversion': (1, 'lot2')},
    'wf_e1a58b53-d42': {'poulies_bancs': (1, 'lot3')},
    'wf_8e21cf70-e3d': {'barre_dynamique': (1, 'lot2'), 'machines_assises': (1, 'lot3'), 'retouche8': (2, 'retouche8')},
}
OK = {'CORRECT', 'MINOR'}
# Niveau 1 (machines guidées simples) : un relecteur favorable et son contradicteur qui ne réfute pas suffisent.
TIER1 = {'machines_simples', 'machines_assises', 'machines_jambes', 'retouche10'}
out, evid = sys.argv[1], sys.argv[2]
os.makedirs(evid, exist_ok=True)
rounds = {}  # (id, tour) → {R: (verdict, upheld|None)}
tags = {}
fams = {}
for run, spec in RUNS.items():
    p = f'{WF}/{run}/journal.jsonl'
    if not os.path.exists(p): continue
    lab = {}
    for l in open(p):
        d = json.loads(l)
        if d['type'] == 'started': lab[d['key']] = d['label']
    for l in open(p):
        d = json.loads(l)
        if d['type'] != 'result': continue
        kind, fam, R = lab[d['key']].split(':')
        if kind not in ('relecture', 'contradicteur'): continue
        tour, tag = spec[fam] if isinstance(spec, dict) else spec
        v = d.get('value') or d.get('result') or {}
        json.dump(v, open(f'{evid}/{tag}-{fam}-{R}{"-contradicteur" if kind == "contradicteur" else ""}.json', 'w'), ensure_ascii=False, indent=1)
        for e in v.get('exercises', []):
            t = tour if isinstance(tour, int) else ((1 if e['id'] == 'chinup' else 2) if tour is None else (2 if e['id'] == 'chinup' else 3))
            tags.setdefault((e['id'], t), tag)
            slot = rounds.setdefault((e['id'], t), {}).setdefault(R, [None, None])
            if kind == 'relecture': slot[0] = e['verdict']; fams.setdefault(e['id'], fam)
            else: slot[1] = e['upheld']
dec = {}
for (eid, t), rs in sorted(rounds.items(), key=lambda x: (x[0][0], x[0][1])):
    verdicts = [rs.get(R, [None])[0] for R in ('R1', 'R2')]
    skeptics = [rs.get(R, [None, None])[1] for R in ('R1', 'R2')]
    fav = [v in OK for v in verdicts]
    if fams.get(eid) in TIER1:
        verdicts, skeptics, fav = verdicts[:1], skeptics[:1], fav[:1]
    if all(fav) and all(s is True for s in skeptics): status = 'ACCEPTED'
    elif any(v is None for v in verdicts) or (all(fav) and any(s is None for s in skeptics)): status = 'PENDING'
    else: status = 'REJECTED'
    prev = dec.get(eid)
    if prev is None or t > prev['round']:
        dec[eid] = {'status': status, 'lot': 'L-CL-24', 'round': t, 'verdicts': verdicts, 'skeptics': skeptics,
                    'source': tags[(eid, t)], 'family': fams.get(eid) if tags[(eid, t)] in ('lot1', 'lot2', 'lot3', 'lot4', 'lot5') else None}
json.dump(dec, open(out, 'w'), ensure_ascii=False, indent=1)
from collections import Counter
print(Counter(d['status'] for d in dec.values()))
for k, d in sorted(dec.items()):
    if d['status'] != 'ACCEPTED': print(k, d)
