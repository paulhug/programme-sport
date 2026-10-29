#!/usr/bin/env python3
"""Validateur des fiches de protocoles C5 (docs/chemin/c5/protocoles).

Contrôles :
- chaque fiche a des sourceIds existants, une date de vérification ISO et un statut autorisé ;
- aucune valeur numérique JSON ni clé de seuil/cible/prescription/runtime dans les fiches ;
- un nombre suivi d'une unité dans un texte libre n'est admis que s'il figure dans une citation
  littérale de la fiche, et chaque citation est retrouvée dans les preuves brutes de sa source ;
- les rattachements capacité/facettes sont des propositions, cohérents avec le catalogue C0 de la
  ligne MATRIX #236, et absents de la matrice #236 ;
- aucun terme de diagnostic, score de santé ou règle médicale hors négation explicite ;
- matrice des lacunes : statuts autorisés, fiches existantes, « résolue » interdite si décision en attente ;
- option --base REF : le diff depuis REF ne touche que les chemins autorisés de cette recherche.
"""
import argparse, json, os, re, subprocess, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..', '..'))
ALLOWED_STATUSES = {"PROTOCOLE_ETUDIE", "PROTOCOLE_REPRODUCTIBLE", "PROPOSITION_NON_VERIFIEE", "ABSENCE_DE_PREUVE"}
ALLOWED_GAP = {"résolue", "réduite", "bloquante"}
ALLOWED_CONCL = {"CANDIDAT_SUFFISAMMENT_DECRIT", "ENCORE_INCOMPLET", "PREUVE_INSUFFISANTE"}
ROWS = {"c5m-02", "c5m-05", "c5m-08"}
REQUIRED = ["id", "rowId", "capacityProposal", "nomFr", "dimension", "modaliteEtudiee", "status", "sourceIds", "verifiedAt",
            "natureEtude", "population", "grandeur", "unite", "equipement", "conditions", "fiabilite", "limites", "inconnues",
            "prerequisAvantUsageApp"]
FORBIDDEN_KEY = re.compile(r'(seuil|threshold|cible|target|objectif|progression|pace|allure|runtime|prescri|enabled|wired|engine|dosage|healthscore|score)', re.I)
NUM_UNIT = re.compile(r'(?<![\w.])(\d+(?:[.,]\d+)?)\s*(°|%|bpm|battements|m·h|m/h|km·h|km/h|km|m\b|s\b|min\b|kg|J·|mL|mmol|Hz|ans|semaines|jours)')
NEGATIONS = ["aucun diagnostic", "aucun score de santé", "aucune règle médicale", "ni règle médicale", "ni score de santé"]
FORBIDDEN_TERMS = ["diagnostic", "diagnose", "score de santé", "health score", "règle médicale", "medical rule", "pathologique", "maladie", "risque cardiovasculaire"]
RELIAB = re.compile(r'(ICC|SEM|TEM|MDC|CV|reliab|reproducib|typical error)', re.I)
ALLOWED_PATHS = ("docs/chemin/c5/protocoles/", "docs/evidence/chemin-c5-protocoles-20261029/", "tools/assistant-bench/corpus/chemin-c5-protocoles/")
DATE = re.compile(r'^\d{4}-\d{2}-\d{2}$')

def jload(p):
    with open(p, encoding='utf-8') as fh:
        return json.load(fh)

def rtext(p):
    with open(p, encoding='utf-8', errors='ignore') as fh:
        return fh.read()

def norm(s): return re.sub(r'\s+', ' ', s).strip()

def strings(obj, skip_quotes=True, path=''):
    if isinstance(obj, dict):
        for k, v in obj.items():
            if skip_quotes and k == 'quotes':
                continue
            yield from strings(v, skip_quotes, f'{path}.{k}')
    elif isinstance(obj, list):
        for i, v in enumerate(obj):
            yield from strings(v, skip_quotes, f'{path}[{i}]')
    elif isinstance(obj, str):
        yield path, obj

def walk_keys_values(obj, path=''):
    if isinstance(obj, dict):
        for k, v in obj.items():
            yield 'key', f'{path}.{k}', k
            yield from walk_keys_values(v, f'{path}.{k}')
    elif isinstance(obj, list):
        for i, v in enumerate(obj):
            yield from walk_keys_values(v, f'{path}[{i}]')
    else:
        yield 'value', path, obj

def validate(doc_dir, evidence_dir, matrix_path, bindings_path, base=None, repo=ROOT):
    errors = []
    E = lambda code, msg: errors.append(f'{code}: {msg}')
    src = jload((os.path.join(doc_dir, 'sources.json')))
    pro = jload((os.path.join(doc_dir, 'protocols.json')))
    gap = jload((os.path.join(doc_dir, 'gaps.json')))
    S = {}
    for s in src['sources']:
        if s['id'] in S: E('E_SRC_DUP', s['id'])
        S[s['id']] = s
        if not DATE.match(s.get('verifiedAt', '')): E('E_SRC_DATE', s['id'])
        if s.get('verificationStatus') not in {'VERIFIE', 'PARTIEL', 'NON_VERIFIE'}: E('E_SRC_STATUS', s['id'])
        for f in s.get('evidenceFiles', []):
            if not os.path.exists(os.path.join(evidence_dir, f)): E('E_SRC_EVIDENCE_MISSING', f'{s["id"]} -> {f}')
        if s.get('kind') == 'ARTICLE':
            c = s.get('citation', {})
            if not (c.get('pmid') or c.get('doi')): E('E_SRC_NO_ID', s['id'])
            if not s.get('urls'): E('E_SRC_NO_URL', s['id'])
    if set(pro.get('allowedStatuses', [])) != ALLOWED_STATUSES: E('E_STATUS_SET', 'allowedStatuses modifié')
    matrix = jload((matrix_path))
    mrows = {r['rowId']: r for r in (matrix['rows'] if isinstance(matrix, dict) and 'rows' in matrix else matrix)}
    bindings_text = rtext(bindings_path)
    ids = set()
    for p in pro['protocols']:
        pid = p.get('id', '?')
        for k in REQUIRED:
            if k not in p: E('E_FIELD_MISSING', f'{pid}.{k}')
        if pid in ids: E('E_DUP', pid)
        ids.add(pid)
        if p.get('status') not in ALLOWED_STATUSES: E('E_STATUS', f'{pid}: {p.get("status")}')
        if not DATE.match(str(p.get('verifiedAt', ''))): E('E_DATE', pid)
        sids = p.get('sourceIds') or []
        if not sids: E('E_NO_SOURCE', pid)
        for sid in sids:
            if sid not in S: E('E_SOURCE_UNKNOWN', f'{pid} -> {sid}')
        kinds = {S[s]['kind'] for s in sids if s in S}
        if p.get('status') != 'ABSENCE_DE_PREUVE' and 'ARTICLE' not in kinds: E('E_NO_ARTICLE', pid)
        if p.get('rowId') not in ROWS: E('E_ROW', pid)
        # numbers / forbidden keys
        for kind, path, v in walk_keys_values(p):
            if kind == 'key' and FORBIDDEN_KEY.search(v): E('E_FORBIDDEN_KEY', f'{pid}{path}')
            if kind == 'value' and isinstance(v, (int, float)) and not isinstance(v, bool): E('E_NUMERIC_FIELD', f'{pid}{path}={v}')
            if kind == 'value' and v is True and not path.endswith('inscritDansMatrice236'): pass
        # quotes
        quotes = (p.get('fiabilite') or {}).get('quotes', [])
        qtext = ' '.join(norm(q.get('text', '')) for q in quotes)
        for q in quotes:
            sid = q.get('sourceId')
            if sid not in sids: E('E_QUOTE_SOURCE', f'{pid}: {sid}')
            if not (q.get('locator') or '').strip(): E('E_QUOTE_LOCATOR', pid)
            if sid in S:
                ev = ' '.join(norm(rtext(os.path.join(evidence_dir, f))) for f in S[sid].get('evidenceFiles', []) if os.path.exists(os.path.join(evidence_dir, f)))
                if norm(q.get('text', '')) not in ev: E('E_QUOTE_NOT_IN_EVIDENCE', f'{pid}: « {q.get("text","")[:60]}… »')
        if p.get('status') == 'PROTOCOLE_REPRODUCTIBLE' and not RELIAB.search(qtext): E('E_REPRO_NO_RELIABILITY_QUOTE', pid)
        for path, s in strings(p):
            for m in NUM_UNIT.finditer(s):
                if m.group(1) not in qtext: E('E_UNQUOTED_NUMBER', f'{pid}{path}: "{m.group(0)}"')
            low = s.lower()
            for n in NEGATIONS: low = low.replace(n, '')
            for t in FORBIDDEN_TERMS:
                if t in low: E('E_MEDICAL_TERM', f'{pid}{path}: {t}')
        # capacity proposal
        cp = p.get('capacityProposal') or {}
        if cp.get('statut') != 'PROPOSITION': E('E_NOT_PROPOSAL', pid)
        if cp.get('inscritDansMatrice236') is not False: E('E_WIRED_FLAG', pid)
        row = mrows.get(p.get('rowId'))
        if row:
            if cp.get('capacityId') != row.get('c0CapacityId'): E('E_CAPACITY_MISMATCH', pid)
            cat = row.get('c0CapacityFacetCatalogue') or {}
            for fk, fv in (cp.get('facetsProposal') or {}).items():
                if fk not in cat or fv not in cat[fk]: E('E_FACET_NOT_IN_C0', f'{pid}: {fk}={fv}')
            if p['rowId'] == 'c5m-05' and cp.get('facetsProposal'): E('E_CL05_FACET', pid)
            if pid in (row.get('c5ProtocolIds') or []): E('E_WIRED_MATRIX', pid)
        if pid in bindings_text: E('E_WIRED_BINDINGS', pid)
    # gaps
    for g in gap['gaps']:
        if g.get('statut') not in ALLOWED_GAP: E('E_GAP_STATUT', g['id'])
        for x in g.get('protocolIds', []):
            if x not in ids: E('E_GAP_PROTO', f'{g["id"]} -> {x}')
        if g.get('statut') == 'résolue' and g.get('decisionClaude'): E('E_GAP_RESOLVED_PENDING', g['id'])
    byid = {p['id']: p for p in pro['protocols']}
    for c in gap['conclusions']:
        if c.get('conclusion') not in ALLOWED_CONCL: E('E_CONCL', c['rowId'])
        if c.get('conclusion') == 'CANDIDAT_SUFFISAMMENT_DECRIT' and not any(byid.get(x, {}).get('status') == 'PROTOCOLE_REPRODUCTIBLE' for x in c.get('candidatsPrincipaux', [])):
            E('E_CONCL_INFLATED', c['rowId'])
    gm = os.path.join(doc_dir, 'GAP-MATRIX.md')
    if os.path.exists(gm):
        cnt = {k: sum(1 for g in gap['gaps'] if g['statut'] == k) for k in ALLOWED_GAP}
        want = f"Total : {cnt['résolue']} résolue(s), {cnt['réduite']} réduite(s), {cnt['bloquante']} bloquante(s)."
        if want not in rtext(gm): E('E_GAP_MD_COUNTS', want)
    if base:
        out = subprocess.run(['git', '-C', repo, 'diff', '--name-only', base, '--'], capture_output=True, text=True, check=True).stdout.split()
        out += subprocess.run(['git', '-C', repo, 'ls-files', '--others', '--exclude-standard'], capture_output=True, text=True, check=True).stdout.split()
        for f in out:
            if not f.startswith(ALLOWED_PATHS): E('E_PATH_OUTSIDE_SCOPE', f)
    return errors, {'sources': len(S), 'protocols': len(ids), 'gaps': len(gap['gaps'])}

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--doc-dir', default=os.path.join(ROOT, 'docs/chemin/c5/protocoles'))
    ap.add_argument('--evidence-dir', default=os.path.join(ROOT, 'docs/evidence/chemin-c5-protocoles-20261029'))
    ap.add_argument('--matrix', default=os.path.join(ROOT, 'docs/chemin/c5/preuves/MATRIX.json'))
    ap.add_argument('--bindings', default=os.path.join(ROOT, 'docs/chemin/c5/preuves/protocol-bindings.json'))
    ap.add_argument('--base', default=None)
    a = ap.parse_args()
    errors, stats = validate(a.doc_dir, a.evidence_dir, a.matrix, a.bindings, a.base)
    for e in errors: print(e)
    print(f"{len(errors)} erreur(s) ; {stats['sources']} sources, {stats['protocols']} fiches, {stats['gaps']} lacunes")
    sys.exit(1 if errors else 0)

if __name__ == '__main__':
    main()
