#!/usr/bin/env python3
"""Rejoue les cas de defauts.py sur le validateur AVANT correction (613e3c25, données de 613e3c25)
et APRÈS correction (validateur et données de la copie de travail), puis écrit
docs/chemin/c5/protocoles/RAPPORT-AVANT-APRES.md. Option --check : vérifie que le rapport est à jour.
Tous les comptes du rapport sont calculés, aucun n'est recopié à la main."""
import collections, importlib.util, io, json, os, subprocess, sys, tarfile, tempfile, shutil
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import defauts as D
import validate_protocoles as V
OLD = '613e3c25a8381641bd2d6b1ab91173dfb33c83cf'
ROOT = V.ROOT
DOC = os.path.join(ROOT, V.DOC_REL)
EV = os.path.join(ROOT, V.EV_REL)
MATRIX = os.path.join(ROOT, 'docs/chemin/c5/preuves/MATRIX.json')
BIND = os.path.join(ROOT, 'docs/chemin/c5/preuves/protocol-bindings.json')
OUT = os.path.join(DOC, 'RAPPORT-AVANT-APRES.md')
TOOLS_REL = 'tools/assistant-bench/corpus/chemin-c5-protocoles'

def extract_old(tmp):
    data = subprocess.run(['git', '-C', ROOT, 'archive', OLD, V.DOC_REL.rstrip('/'), V.EV_REL.rstrip('/'), TOOLS_REL],
                          capture_output=True, check=True).stdout
    tarfile.open(fileobj=io.BytesIO(data)).extractall(tmp, filter='data')
    spec = importlib.util.spec_from_file_location('old_validate', os.path.join(tmp, TOOLS_REL, 'validate_protocoles.py'))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod, os.path.join(tmp, V.DOC_REL), os.path.join(tmp, V.EV_REL)

def codes(errors):
    return sorted({e.split(':')[0] for e in errors})

def fmt(errors):
    return 'acceptée (0 erreur)' if not errors else ', '.join(codes(errors))

def main():
    tmp = tempfile.mkdtemp(prefix='c5old-')
    try:
        old, odoc, oev = extract_old(tmp)
        rows = []
        failures = []
        for c in D.CASES:
            before = D.run_case(c, old.validate, odoc, oev, MATRIX, BIND, new=False)
            after = D.run_case(c, V.validate, DOC, EV, MATRIX, BIND, new=True)
            expected = c[4]
            ok = (not expected and not after) or (expected and all(k in codes(after) for k in expected))
            if not ok:
                failures.append(c[0])
            reproduit = (not expected) or (not before)
            rows.append((c, before, after, ok, reproduit))
        old_on_old, _ = old.validate(odoc, oev, MATRIX, BIND)
        new_on_old, _ = V.validate(odoc, oev, MATRIX, BIND, check_hashes=False)
    finally:
        shutil.rmtree(tmp)
    new_errors, st = V.validate(DOC, EV, MATRIX, BIND, reference_gaps=V.load_reference(ROOT, OLD), check_hashes=False)
    src = V.jload(os.path.join(DOC, 'sources.json'))['sources']
    pro = V.jload(os.path.join(DOC, 'protocols.json'))['protocols']
    gap = V.jload(os.path.join(DOC, 'gaps.json'))
    arts = [s for s in src if s['kind'] == 'ARTICLE']
    used = {sid for p in pro for sid in p['sourceIds']}
    nonrat = sorted(s['id'] for s in arts if s['id'] not in used)
    cnt_old = collections.Counter(e.split(':')[0] for e in new_on_old)
    L = []
    L.append('# Rapport avant/après — défauts A, B et C du validateur des protocoles C5 (PR #238)\n')
    L.append(f'> Généré par `{TOOLS_REL}/reproduire_defauts.py`. « Avant » = validateur ET données de `{OLD[:8]}` ; '
             '« après » = validateur et données de cette branche. Chaque cas falsifie une copie temporaire ; aucune donnée '
             'du dépôt n\'est modifiée par le script. Les valeurs fautives ci-dessous sont des falsifications de test.\n')
    L.append('## Comptes générés\n')
    L.append(f"- Registre : {len(src)} entrées = {len(arts)} articles + {sum(1 for s in src if s['kind'] == 'RECHERCHE')} journaux de recherche "
             f"(les 37 « sources » de la PR initiale comptaient aussi les 3 journaux ; les 34 « articles » n'en comptaient que les articles).")
    L.append(f"- Articles rattachés à au moins une fiche : {len(used & {s['id'] for s in arts})} ; articles de contexte non rattachés à une fiche : {len(nonrat)} ({', '.join(f'`{x}`' for x in nonrat)}).")
    L.append(f"- Fiches : {len(pro)} — " + ', '.join(f'{k} {v}' for k, v in st['statusCounts'].items()) + '.')
    L.append(f"- Lacunes : {st['gaps']} — {st['gapCounts']['résolue']} résolue, {st['gapCounts']['réduite']} réduites, {st['gapCounts']['bloquante']} bloquantes ; "
             f"résolutions déclarées : {sum(1 for g in gap['gaps'] if g.get('resolution'))}.")
    L.append('- Conclusions : ' + ' ; '.join(f"`{c['rowId']}` {c['conclusion']}" for c in gap['conclusions']) + '.')
    L.append(f"- Ancres de quantités vérifiées : {st['anchors']}.")
    L.append(f"- Validateur actuel sur les données actuelles (avec `--reference {OLD[:8]}`, empreintes exclues car ce rapport en fait partie ; elles sont vérifiées par `build_sha256sums.py --check` et par le validateur en ligne de commande) : {len(new_errors)} erreur(s).\n")
    L.append('## Reproduction des défauts et résultat après correction\n')
    L.append('| Cas | Défaut | Falsification | Avant (613e3c25) | Après | Conforme |')
    L.append('|---|---|---|---|---|---|')
    for c, before, after, ok, rep in rows:
        L.append(f"| {c[0]} | {c[1]} | {c[2]} | {fmt(before)} | {fmt(after)} | {'oui' if ok else 'NON'} |")
    n_rep = sum(1 for c, b, a, ok, rep in rows if c[4] and not b)
    n_neg = sum(1 for c in D.CASES if c[4])
    L.append(f"\n{n_rep} falsification(s) sur {n_neg} étaient acceptées par l'ancien validateur ; "
             f"{sum(1 for c, b, a, ok, rep in rows if c[4] and ok)} sur {n_neg} sont refusées après correction ; "
             f"{sum(1 for c, b, a, ok, rep in rows if not c[4] and ok)} témoin(s) positif(s) sur {sum(1 for c in D.CASES if not c[4])} passent.\n")
    L.append('## Données réelles de 613e3c25 face au validateur strict\n')
    L.append(f"Ancien validateur sur ses données : {len(old_on_old)} erreur(s). Nouveau validateur sur ces mêmes données (hors empreintes) : "
             f"{len(new_on_old)} erreur(s), par code :\n")
    for k, v in sorted(cnt_old.items()):
        L.append(f'- `{k}` : {v}')
    L.append('')
    L.append(open(os.path.join(HERE, 'fixtures/rapport-traitement.md'), encoding='utf-8').read().rstrip() + '\n')
    txt = '\n'.join(L) + '\n'
    if '--check' in sys.argv:
        cur = open(OUT, encoding='utf-8').read() if os.path.exists(OUT) else ''
        print('rapport à jour' if cur == txt else 'rapport périmé')
        sys.exit(0 if cur == txt and not failures else 1)
    open(OUT, 'w', encoding='utf-8').write(txt)
    print(f'{OUT} écrit ; cas non conformes : {failures or "aucun"}')
    sys.exit(1 if failures else 0)

if __name__ == '__main__':
    main()
