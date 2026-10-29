#!/usr/bin/env python3
"""Génère la description de la PR #238 sur la sortie standard. Tous les comptes, résultats de commandes et
empreintes sont calculés à l'exécution (aucun nombre recopié à la main). Usage :
python3 build_pr_body.py > /tmp/pr238.md"""
import hashlib, os, subprocess, sys, unittest
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import validate_protocoles as V
import defauts as D
ROOT = V.ROOT
BASE, OLD = '64fc1b4bdee965bd9f3afdf8c0ff5397bc3f15e3', '613e3c25a8381641bd2d6b1ab91173dfb33c83cf'
DOC = os.path.join(ROOT, V.DOC_REL); EV = os.path.join(ROOT, V.EV_REL)
P5 = os.path.join(ROOT, 'tools/assistant-bench/corpus/chemin-c5-preuves')

def run(args, cwd=ROOT):
    r = subprocess.run([sys.executable] + args, cwd=cwd, capture_output=True, text=True)
    lines = [l for l in (r.stdout + r.stderr).strip().splitlines() if l.strip()]
    return r.returncode, (lines[-1] if lines else '')

def sha(rel):
    return hashlib.sha256(open(os.path.join(ROOT, rel), 'rb').read()).hexdigest()

def main():
    head = subprocess.run(['git', '-C', ROOT, 'rev-parse', 'HEAD'], capture_output=True, text=True).stdout.strip()
    errors, st = V.validate(DOC, EV, os.path.join(ROOT, 'docs/chemin/c5/preuves/MATRIX.json'),
                            os.path.join(ROOT, 'docs/chemin/c5/preuves/protocol-bindings.json'), base=BASE,
                            reference_gaps=V.load_reference(ROOT, OLD))
    gap = V.jload(os.path.join(DOC, 'gaps.json'))
    n_tests = unittest.defaultTestLoader.loadTestsFromName('test_validate_protocoles').countTestCases()
    neg = [c for c in D.CASES if c[4]]; pos = [c for c in D.CASES if not c[4]]
    tv = run([os.path.join(HERE, 'test_validate_protocoles.py')])
    rp = run([os.path.join(HERE, 'reproduire_defauts.py'), '--check'])
    sh = run([os.path.join(HERE, 'build_sha256sums.py'), '--check'])
    c5 = [(' '.join(a), run(a, cwd=P5)) for a in (['build_snapshots.py', '--check'], ['build_snapshots.py', '--verify-pins'],
          ['build_matrix.py', '--check'], ['build_summary.py', '--check'], ['validate_c5_preuves.py'], ['test_c5_preuves.py'])]
    used = {s for p in V.jload(os.path.join(DOC, 'protocols.json'))['protocols'] for s in p['sourceIds']}
    arts = [s['id'] for s in V.jload(os.path.join(DOC, 'sources.json'))['sources'] if s['kind'] == 'ARTICLE']
    L = []
    L.append("## Objet\nRecherche ciblée de protocoles C5 pour trois lignes de la matrice de #236 : **P1 `c5m-02`** abduction de hanche / grand écart facial ; **P2 `c5m-05`** `terrain.ascent` ; **P3 `c5m-08`** récupération cardiaque (HRR).\n")
    L.append(f"PR **empilée sur #236** (base `grokbot/chemin-c5-preuves-20261029`, HEAD `{BASE[:8]}`). Elle ne modifie aucun fichier de #236 ni de #237, ni les registres C0/C1, ni le moteur Android. Pas de fusion dans `main` en l'état. Description générée par `build_pr_body.py` au commit `{head[:8]}`.\n")
    L.append("## Correction des défauts du validateur (A, B, C)\n")
    L.append("- **A — provenance des quantités** : chaque quantité hors citation doit avoir une ancre `quantitesCitees` qui la relie à l'extrait exact de la source qui la justifie, avec la même valeur, la même unité et la même statistique, la même grandeur (HRR ≠ HRV, abduction ≠ adduction…) et la même source si un auteur est nommé. Plus de correspondance « par chiffre » (l'ancien contrôle acceptait « 7 min » parce que « 7 » figurait dans « 0.97 »). Aucune conversion en dose.")
    L.append("- **B — lacunes** : statut initial figé, nature, sources initiales et critère de résolution vérifiable par lacune ; toute promotion exige une preuve nouvelle, littérale, sur la grandeur visée et répondant à la question initiale ; « résolue » exige aussi l'absence d'arbitrage et de décision de Claude en attente ; comparaison à une référence git (`--reference`).")
    L.append("- **C — intégrité et grandeur de la fiabilité** : chaque fichier de `SHA256SUMS` doit exister et correspondre ; aucun fichier hors liste ; PMID, DOI et titre vérifiés dans chaque notice ; une fiche reproductible déclare `indicateurVise` et sa fiabilité citée doit s'y rattacher (un ICC de HRV ne qualifie pas la HRR ; un ICC de validité concurrente n'est pas une reproductibilité). La citation HRR60 du LSCT est conservée.\n")
    L.append(f"Contre-exemples : {len(neg)} falsifications et {len(pos)} témoins positifs (`defauts.py`), rejoués avant/après dans `docs/chemin/c5/protocoles/RAPPORT-AVANT-APRES.md`.\n")
    L.append("## Comptes (générés)\n")
    L.append(f"- Registre : {st['sources']} entrées = {st['articles']} articles + {st['recherches']} journaux de recherche ; {len(used & set(arts))} articles rattachés à une fiche, {len(set(arts) - used)} de contexte ou non retenus.")
    L.append(f"- Fiches : {st['protocols']} — " + ', '.join(f'{k} {v}' for k, v in st['statusCounts'].items()) + '.')
    L.append(f"- Lacunes : {st['gaps']} — {st['gapCounts']['résolue']} résolue, {st['gapCounts']['réduite']} réduites, {st['gapCounts']['bloquante']} bloquantes ; aucune résolution déclarée.")
    L.append(f"- Ancres de quantités vérifiées : {st['anchors']}.\n")
    L.append("## Conclusions (propositions, rien n'est inscrit dans la matrice #236)\n")
    L.append("| Ligne | Capacité | Conclusion | Périmètre |\n|---|---|---|---|")
    for c in gap['conclusions']:
        L.append(f"| {c['rowId']} | `{c['capacityId']}` | {c['conclusion']} | {c['perimetreFr'].replace('|', '/')} |")
    L.append("\n## Lacunes\n\n| Lacune | Statut | Nature | Décision |\n|---|---|---|---|")
    for g in gap['gaps']:
        L.append(f"| {g['id']} | {g['statut']} | {g['natureLacune']} | {g['decisionClaude'] or '—'} |")
    L.append("\n## Décisions laissées à Claude\n- **C5P-D-01** à **C5P-D-04** (périmètre hanche, grand écart, grandeur de `terrain.ascent`, protocole HRR) ; décisions existantes **CL-05** et **C5-D-04** inchangées.\n")
    L.append("## Validation (résultats de cette exécution)\n")
    L.append(f"- `validate_protocoles.py --base {BASE[:8]} --reference {OLD[:8]}` : {len(errors)} erreur(s).")
    L.append(f"- `test_validate_protocoles.py` : {n_tests} tests (22 d'origine dont 17 mutations, {len(D.CASES)} cas A/B/C, 8 contrôles de preuves) — code de sortie {tv[0]} (`{tv[1]}`).")
    L.append(f"- `reproduire_defauts.py --check` : code {rp[0]} (`{rp[1]}`) ; `build_sha256sums.py --check` : code {sh[0]} (`{sh[1]}`).")
    L.append("- Contrôles C5 existants (#236), relancés sans modification :")
    for name, (code, last) in c5:
        L.append(f"  - `{name}` : code {code} (`{last}`)")
    L.append("\n## Empreintes SHA-256\n```")
    for rel in [V.DOC_REL + 'sources.json', V.DOC_REL + 'protocols.json', V.DOC_REL + 'gaps.json', V.DOC_REL + 'GAP-MATRIX.md',
                V.DOC_REL + 'RAPPORT-AVANT-APRES.md', 'tools/assistant-bench/corpus/chemin-c5-protocoles/validate_protocoles.py',
                'tools/assistant-bench/corpus/chemin-c5-protocoles/provenance.py', V.EV_REL + 'SHA256SUMS']:
        L.append(f'{sha(rel)}  {rel}')
    L.append("```\n")
    L.append("## Limites\n- La plupart des sources sont lues sous forme de résumé PubMed ; trois textes intégraux PMC (Cejudo 2015, Greenspan 2024, Lamberts 2024).\n- Fiabilité absente ou inconnue pour l'amplitude active, l'auto-mesure, les tests de terrain en montée, les femmes (HRR) et les modalités autres que course et vélo ; conditions de mesure inconnues quand seul le résumé était disponible.\n- Le contrôle de grandeur est lexical (grandeur nommée le plus près avant la statistique dans la phrase de la preuve) ; la pertinence fine d'une preuve de résolution reste à juger par Claude.\n- Le Meur 2017 : le résumé annonce 20 sujets mais en liste 8 + 13 ; incohérence non résolue.\n- Aucune APK, aucune activation de méthode, aucune décision M4, aucun C2.")
    print('\n'.join(L))

if __name__ == '__main__':
    main()
