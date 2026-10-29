#!/usr/bin/env python3
"""Validateur des fiches de protocoles C5 (docs/chemin/c5/protocoles).

Contrôles (version 2, clôture des défauts A, B, C de la PR #238) :
- fiches : sources existantes, date ISO, statut autorisé, aucune valeur numérique JSON, aucune clé de
  seuil/cible/prescription/runtime, aucun terme médical hors négation explicite ;
- citations : chaque citation est retrouvée mot pour mot (espaces normalisés) dans la preuve brute de sa source ;
- A. provenance des quantités : toute quantité vérifiable d'un texte libre (fiche, source, lacune, conclusion,
  dossier) doit correspondre à une ancre « quantitesCitees » qui la relie à une citation précise de la bonne
  source, avec la même valeur, la même unité et la même statistique, sans conversion ; la grandeur
  physiologique (famille) mentionnée près de la quantité doit être celle de la citation ; une source nommée
  dans la phrase doit être celle de l'ancre ; les citations entre « » dans un texte libre doivent figurer dans
  la preuve ;
- C. fiabilité : une fiche PROTOCOLE_REPRODUCTIBLE doit avoir un énoncé de fiabilité rattaché à la grandeur
  visée (indicateurVise) et non à une grandeur voisine (ex. ICC de la HRV pour une fiche HRR) ;
- C. intégrité : SHA256SUMS recense tous les fichiers de preuve et du dossier, et chaque empreinte correspond ;
  chaque référence consultée (PMID, DOI, titre, PMC) se retrouve dans la preuve brute archivée ;
- B. lacunes : statuts autorisés ; toute amélioration de statut par rapport au statut initial (ou à la
  référence --reference) exige une preuve de résolution nouvelle, vérifiable, en rapport avec la question
  initiale ; « résolue » exige en plus l'absence de décision ou d'arbitrage en attente ; le tableau
  GAP-MATRIX.md doit refléter chaque statut ;
- rattachements : propositions conformes au catalogue C0 de la ligne MATRIX #236, absentes de la matrice et
  des bindings #236, aucune facette pour terrain.ascent (CL-05) ;
- option --base REF : le diff depuis REF ne touche que les chemins autorisés de cette recherche.
"""
import argparse, hashlib, json, os, re, subprocess, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import provenance as PV

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..', '..'))
DOC_REL = 'docs/chemin/c5/protocoles/'
EV_REL = 'docs/evidence/chemin-c5-protocoles-20261029/'
TOOLS_REL = 'tools/assistant-bench/corpus/chemin-c5-protocoles/'
ALLOWED_STATUSES = {"PROTOCOLE_ETUDIE", "PROTOCOLE_REPRODUCTIBLE", "PROPOSITION_NON_VERIFIEE", "ABSENCE_DE_PREUVE"}
ALLOWED_GAP = {"résolue", "réduite", "bloquante"}
GAP_RANK = {"bloquante": 0, "réduite": 1, "résolue": 2}
GAP_NATURES = {"FIABILITE", "PROTOCOLE", "MODALITE", "DECISION", "INTERPRETATION", "POPULATION", "CAPTEUR", "POSTURE"}
NATURES_SANS_RESOLUTION_DOCUMENTAIRE = {"DECISION", "INTERPRETATION"}
ALLOWED_CONCL = {"CANDIDAT_SUFFISAMMENT_DECRIT", "ENCORE_INCOMPLET", "PREUVE_INSUFFISANTE"}
ROWS = {"c5m-02", "c5m-05", "c5m-08"}
REQUIRED = ["id", "rowId", "capacityProposal", "nomFr", "dimension", "modaliteEtudiee", "status", "sourceIds", "verifiedAt",
            "natureEtude", "population", "grandeur", "unite", "equipement", "conditions", "fiabilite", "limites", "inconnues",
            "prerequisAvantUsageApp"]
FORBIDDEN_KEY = re.compile(r'(seuil|threshold|cible|target|objectif|progression|pace|allure|runtime|prescri|enabled|wired|engine|dosage|healthscore|score)', re.I)
NEGATIONS = ["aucun diagnostic", "aucun score de santé", "aucune règle médicale", "ni règle médicale", "ni score de santé"]
FORBIDDEN_TERMS = ["diagnostic", "diagnose", "score de santé", "health score", "règle médicale", "medical rule", "pathologique", "maladie", "risque cardiovasculaire"]
RELIAB = re.compile(r'(ICC|SEM|TEM|MDC|CV|reliab|reproducib|typical error)', re.I)
ALLOWED_PATHS = (DOC_REL, EV_REL, TOOLS_REL)
DATE = re.compile(r'^\d{4}-\d{2}-\d{2}$')
SKIP_TEXT_KEYS = {'quotes', 'quantitesCitees', 'id', 'rowId', 'sourceIds', 'verifiedAt', 'protocolIds', 'candidatsPrincipaux',
                  'decisionClaude', 'statut', 'statutInitial', 'sourcesInitiales', 'status', 'urls', 'evidenceFiles', 'citation',
                  'crossRef236', 'rows', 'kind', 'consultation', 'verificationStatus', 'capacityId', 'portee', 'resolution',
                  'critereResolution', 'natureLacune', 'indicateurVise', 'dimension', 'conclusion', 'parDimension', 'facets'}

def jload(p):
    with open(p, encoding='utf-8') as fh:
        return json.load(fh)

def rtext(p):
    with open(p, encoding='utf-8', errors='ignore') as fh:
        return fh.read()

norm = PV.norm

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

def text_fields(obj, path=''):
    """Textes libres (hors citations, ancres, identifiants et énumérations)."""
    if isinstance(obj, dict):
        for k, v in obj.items():
            if k in SKIP_TEXT_KEYS:
                continue
            yield from text_fields(v, f'{path}.{k}')
    elif isinstance(obj, list):
        for i, v in enumerate(obj):
            yield from text_fields(v, f'{path}[{i}]')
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

def sha256(path):
    h = hashlib.sha256()
    with open(path, 'rb') as fh:
        for b in iter(lambda: fh.read(65536), b''):
            h.update(b)
    return h.hexdigest()

def source_label(s):
    c = s.get('citation') or {}
    first = (c.get('authors') or '').split(',')[0].strip().split(' ')
    a = ' '.join(first[:-1]) if len(first) > 1 else first[0]
    return f"{a} {c.get('year')}" if a else None

class Ctx:
    def __init__(self, S, evidence_dir):
        self.S = S
        self.evidence_dir = evidence_dir
        self._ev = {}
        self.labels = {}
        for sid, s in S.items():
            if s.get('kind') == 'ARTICLE':
                lab = source_label(s)
                if lab:
                    self.labels.setdefault(lab, set()).add(sid)

    def evidence(self, sid):
        if sid not in self._ev:
            s = self.S.get(sid) or {}
            parts = []
            for f in s.get('evidenceFiles', []):
                p = os.path.join(self.evidence_dir, f)
                if os.path.exists(p):
                    parts.append(norm(rtext(p)))
            self._ev[sid] = ' \n\n '.join(parts)
        return self._ev[sid]

def check_anchor(ctx, a, quotes, owner, sid_default, E):
    """Valide une ancre {texte, sourceId, citation, indicateur?} ; renvoie un dict ancre résolue ou None."""
    sid = a.get('sourceId') or sid_default
    txt = a.get('texte', '')
    cit = norm(a.get('citation', ''))
    qs = PV.quantities(txt)
    if len(qs) != 1:
        E('E_ANCHOR_TEXTE', f'{owner}: « {txt} » doit contenir exactement une quantité')
        return None
    q = qs[0]
    if sid not in ctx.S:
        E('E_ANCHOR_SOURCE', f'{owner}: source inconnue {sid}')
        return None
    if quotes is not None:
        ok_same = [x for x in quotes if x.get('sourceId') == sid and cit and cit in norm(x.get('text', ''))]
        if not ok_same:
            other = [x.get('sourceId') for x in quotes if cit and cit in norm(x.get('text', ''))]
            if other:
                E('E_ANCHOR_SOURCE', f'{owner}: « {txt} » attribué à {sid} mais l\'extrait vient de {sorted(set(other))}')
            else:
                E('E_ANCHOR_NOT_IN_QUOTE', f'{owner}: extrait « {cit[:60]} » absent des citations de {sid}')
            return None
    ev = ctx.evidence(sid)
    loc = PV.locate(ev, cit) if cit else None
    if not loc:
        E('E_ANCHOR_NOT_IN_EVIDENCE', f'{owner}: extrait « {cit[:60]} » absent de la preuve de {sid}')
        return None
    found = None
    for cq in PV.quantities(ev[loc[0]:loc[1]]):
        if (cq['value'], cq['unit'], cq['stat']) == (q['value'], q['unit'], q['stat']) and (q['sex'] is None or cq['sex'] == q['sex']):
            found = cq
            break
    if not found:
        E('E_ANCHOR_VALUE_NOT_IN_CITATION', f'{owner}: {q["value"]} {q["unit"] or ""} {q["stat"] or ""} absent (même valeur, unité et statistique) de « {cit[:60]} »')
        return None
    fam = PV.family_before(ev, loc[0] + found['start'])
    ind = a.get('indicateur')
    if ind is not None:
        if ind not in PV.FAMILY_KEYS:
            E('E_ANCHOR_INDICATEUR', f'{owner}: indicateur inconnu {ind}')
        elif fam != ind:
            E('E_ANCHOR_OTHER_QUANTITY', f'{owner}: « {txt} » déclaré {ind} mais la citation le rattache à {fam or "aucune grandeur"}')
            return None
    return {'value': q['value'], 'unit': q['unit'], 'stat': q['stat'], 'sex': q['sex'] or found['sex'], 'family': fam, 'sourceId': sid, 'texte': txt}

def check_claims(ctx, text, anchors, sids, owner, E):
    """Quantités d'un texte libre : chaque quantité doit correspondre à une ancre (valeur, unité, statistique),
    à la même grandeur et à la même source si une source est nommée dans la phrase."""
    masked = text
    for m in PV.INLINE_QUOTE.finditer(text):
        inner = norm(m.group(1))
        if not any(inner in ctx.evidence(s) for s in sids):
            E('E_INLINE_QUOTE_NOT_IN_EVIDENCE', f'{owner}: « {inner[:60]} »')
        masked = masked[:m.start()] + ' ' * (m.end() - m.start()) + masked[m.end():]
    for q in PV.quantities(masked):
        key = (q['value'], q['unit'], q['stat'])
        cands = [a for a in anchors if (a['value'], a['unit'], a['stat']) == key and (q['sex'] is None or a['sex'] == q['sex'])]
        label = f'{owner}: "{masked[max(0, q["start"] - 15):q["end"] + 6].strip()}"'
        if not cands:
            E('E_UNQUOTED_NUMBER', f'{label} — aucune ancre de même valeur, unité et statistique')
            continue
        # effectifs, nombres d'études/sessions et âges décrivent le plan d'étude, pas une grandeur mesurée
        fam = None if q['unit'] in PV.DESIGN_UNITS else PV.family_before(masked, q['start'])
        if fam and not any(a['family'] == fam for a in cands):
            E('E_QUANTITY_OTHER_FAMILY', f'{label} — grandeur {fam} ≠ {sorted({str(a["family"]) for a in cands})}')
            continue
        s0, s1 = PV.sentence_bounds(masked, q['start'])
        named = set()
        for lab, ids in ctx.labels.items():
            if lab in masked[s0:s1]:
                named |= ids
        if named and not any(a['sourceId'] in named for a in cands):
            E('E_QUANTITY_SOURCE_MISMATCH', f'{label} — source nommée {sorted(named)} ≠ ancre {sorted({a["sourceId"] for a in cands})}')

def reliability_ok(ctx, p, E):
    pid = p['id']
    fia = p.get('fiabilite') or {}
    target = fia.get('indicateurVise')
    if target not in PV.FAMILY_KEYS:
        E('E_REPRO_NO_TARGET', f'{pid}: indicateurVise absent ou inconnu ({target})')
        return
    fams = {k for _, _, k in PV.family_mentions(p.get('nomFr', '') + ' ; ' + p.get('grandeur', ''))}
    if target not in fams:
        E('E_TARGET_NOT_IN_GRANDEUR', f'{pid}: {target} absent de nomFr/grandeur ({sorted(fams)})')
    quotes = fia.get('quotes', [])
    portee = fia.get('portee')
    portee_ok = False
    if portee:
        cit = norm(portee.get('citation', ''))
        same = [x for x in quotes if x.get('sourceId') == portee.get('sourceId') and cit and cit in norm(x.get('text', ''))]
        if not same:
            E('E_PORTEE_NOT_IN_QUOTE', f'{pid}: portée « {cit[:60]} » absente des citations de {portee.get("sourceId")}')
        elif target not in {k for _, _, k in PV.family_mentions(cit)}:
            E('E_PORTEE_OFF_TARGET', f'{pid}: la portée ne mentionne pas {target}')
        else:
            portee_ok = True
    attributed, other = False, set()
    any_rel = False
    for x in quotes:
        ev = ctx.evidence(x.get('sourceId'))
        loc = PV.locate(ev, x.get('text', ''))
        if not loc:
            continue
        for kind, fam, tok in PV.reliability_attributions(ev, loc):
            if kind == 'VALIDITE':
                continue
            any_rel = True
            if fam == target:
                attributed = True
            elif fam == 'GLOBAL' and portee_ok and x.get('sourceId') == portee.get('sourceId'):
                attributed = True
            else:
                other.add(fam)
    if not any_rel:
        E('E_REPRO_NO_RELIABILITY_QUOTE', pid)
    elif not attributed:
        E('E_REPRO_RELIABILITY_OTHER_QUANTITY', f'{pid}: fiabilité citée rattachée à {sorted(other)}, pas à {target}')

def check_integrity(doc_dir, evidence_dir, repo, S, E):
    sums = os.path.join(evidence_dir, 'SHA256SUMS')
    if not os.path.exists(sums):
        E('E_SHA_MISSING', 'SHA256SUMS absent')
        return
    listed = {}
    for line in rtext(sums).splitlines():
        if not line.strip():
            continue
        m = re.match(r'^([0-9a-f]{64})\s+\*?(.+)$', line.strip())
        if not m:
            E('E_SHA_FORMAT', line[:80])
            continue
        listed[m.group(2)] = m.group(1)
    def real(rel):
        if rel.startswith(EV_REL):
            return os.path.join(evidence_dir, rel[len(EV_REL):])
        if rel.startswith(DOC_REL):
            return os.path.join(doc_dir, rel[len(DOC_REL):])
        return os.path.join(repo, rel)
    for rel, h in sorted(listed.items()):
        p = real(rel)
        if not os.path.exists(p):
            E('E_SHA_LISTED_MISSING', rel)
        elif sha256(p) != h:
            E('E_SHA_MISMATCH', rel)
    for base, rel0 in ((evidence_dir, EV_REL), (doc_dir, DOC_REL)):
        for dp, dn, fn in os.walk(base):
            dn[:] = [d for d in dn if d != '__pycache__']
            for f in fn:
                rel = rel0 + os.path.relpath(os.path.join(dp, f), base).replace(os.sep, '/')
                if rel == EV_REL + 'SHA256SUMS':
                    continue
                if rel not in listed:
                    E('E_SHA_UNLISTED', rel)
    for sid, s in S.items():
        for f in s.get('evidenceFiles', []):
            if EV_REL + f not in listed:
                E('E_SHA_EVIDENCE_NOT_LISTED', f'{sid} -> {f}')

def _alnum(s):
    return re.sub(r'[^a-z0-9]+', '', (s or '').lower())

def check_references(ctx, E):
    for sid, s in ctx.S.items():
        if s.get('kind') != 'ARTICLE':
            continue
        c = s.get('citation', {})
        files = s.get('evidenceFiles', [])
        pmid = c.get('pmid')
        if pmid:
            f = f'abstracts/{pmid}.txt'
            p = os.path.join(ctx.evidence_dir, f)
            if f not in files or not os.path.exists(p):
                E('E_REF_ABSTRACT_MISSING', sid)
            else:
                t = rtext(p)
                if not re.search(r'PMID:\s*' + re.escape(pmid) + r'\b', t):
                    E('E_REF_PMID', f'{sid}: PMID {pmid} absent de la notice archivée')
                if c.get('doi') and c['doi'].lower() not in t.lower():
                    E('E_REF_DOI', f'{sid}: DOI {c["doi"]} absent de la notice archivée')
                if c.get('title') and _alnum(c['title']).rstrip() not in _alnum(t):
                    E('E_REF_TITLE', f'{sid}: titre absent de la notice archivée')
        if s.get('consultation') == 'TEXTE_INTEGRAL_PMC':
            pmc = c.get('pmcid')
            f = f'extraits/{pmc}.txt'
            p = os.path.join(ctx.evidence_dir, f)
            if not pmc or f not in files or not os.path.exists(p):
                E('E_REF_PMC', f'{sid}: extrait du texte intégral absent')
            else:
                head = rtext(p)[:400]
                if pmc not in head or f'https://pmc.ncbi.nlm.nih.gov/articles/{pmc}/' not in head:
                    E('E_REF_PMC', f'{sid}: en-tête de l\'extrait ne correspond pas à {pmc}')
                if not any(pmc in u for u in s.get('urls', [])):
                    E('E_REF_PMC', f'{sid}: URL PMC absente du registre')

def check_gaps(ctx, gap, byid, ref_gaps, doc_dir, E):
    refs = {g['id']: g for g in (ref_gaps or {}).get('gaps', [])}
    md = rtext(os.path.join(doc_dir, 'GAP-MATRIX.md')) if os.path.exists(os.path.join(doc_dir, 'GAP-MATRIX.md')) else ''
    for g in gap['gaps']:
        gid = g.get('id', '?')
        st = g.get('statut')
        if st not in ALLOWED_GAP:
            E('E_GAP_STATUT', gid)
            continue
        for x in g.get('protocolIds', []):
            if x not in byid:
                E('E_GAP_PROTO', f'{gid} -> {x}')
        init = g.get('statutInitial')
        if init not in ALLOWED_GAP:
            E('E_GAP_INITIAL', f'{gid}: statutInitial absent ou invalide')
            init = st
        if g.get('natureLacune') not in GAP_NATURES:
            E('E_GAP_NATURE', gid)
        crit = g.get('critereResolution') or {}
        if 'indicateurVise' not in crit or 'exigeFiabilite' not in crit or not crit.get('descriptionFr'):
            E('E_GAP_CRITERE', f'{gid}: critère de résolution incomplet')
        si = set(g.get('sourcesInitiales') or [])
        linked = {s for x in g.get('protocolIds', []) for s in byid.get(x, {}).get('sourceIds', [])}
        if not linked <= si:
            E('E_GAP_SOURCES_INITIALES', f'{gid}: sources des fiches liées absentes de sourcesInitiales {sorted(linked - si)}')
        r = refs.get(gid)
        if r is not None:
            for k in ('sujetFr', 'statutInitial', 'sourcesInitiales', 'critereResolution', 'natureLacune', 'rowId'):
                if k in r and r.get(k) != g.get(k):
                    E('E_GAP_BASELINE_ALTERED', f'{gid}.{k} diffère de la référence')
            if r.get('statut') in GAP_RANK and GAP_RANK[st] > GAP_RANK[r['statut']] and not (g.get('resolution') or {}).get('preuves'):
                E('E_GAP_PROMOTION_WITHOUT_PROOF', f'{gid}: {r["statut"]} (référence) -> {st} sans preuve')
        promoted = GAP_RANK[st] > GAP_RANK[init]
        res = g.get('resolution')
        if promoted or st == 'résolue':
            if not res or not res.get('preuves'):
                E('E_GAP_PROMOTION_WITHOUT_PROOF', f'{gid}: {init} -> {st} sans preuve de résolution')
            else:
                if res.get('repondA') != g.get('sujetFr'):
                    E('E_GAP_QUESTION_MISMATCH', f'{gid}: la résolution ne répond pas à la question initiale')
                for pr in res['preuves']:
                    sid = pr.get('sourceId')
                    s = ctx.S.get(sid)
                    if not s or s.get('kind') != 'ARTICLE' or s.get('verificationStatus') != 'VERIFIE':
                        E('E_GAP_PROOF_SOURCE', f'{gid}: {sid} n\'est pas un article vérifié du registre')
                        continue
                    if sid in si:
                        E('E_GAP_PROOF_NOT_NEW', f'{gid}: {sid} était déjà connue quand la lacune a été classée {init}')
                    ev = ctx.evidence(sid)
                    loc = PV.locate(ev, pr.get('citation', ''))
                    if not loc:
                        E('E_GAP_PROOF_NOT_IN_EVIDENCE', f'{gid}: citation absente de la preuve de {sid}')
                        continue
                    target = crit.get('indicateurVise')
                    fams = {k for _, _, k in PV.family_mentions(ev[loc[0]:loc[1]])}
                    if target is None or target not in fams:
                        E('E_GAP_PROOF_OFF_QUESTION', f'{gid}: la preuve ne porte pas sur {target}')
                    elif crit.get('exigeFiabilite') and not any(f == target and k != 'VALIDITE' for k, f, _ in PV.reliability_attributions(ev, loc)):
                        E('E_GAP_PROOF_NO_RELIABILITY', f'{gid}: aucune fiabilité rattachée à {target}')
        if st == 'résolue':
            if g.get('decisionClaude'):
                E('E_GAP_RESOLVED_PENDING', gid)
            if g.get('natureLacune') in NATURES_SANS_RESOLUTION_DOCUMENTAIRE:
                E('E_GAP_RESOLVED_NEEDS_ARBITRATION', f'{gid}: nature {g.get("natureLacune")} — arbitrage de Claude requis')
            if res is None or res.get('arbitrageRestant') is not False:
                E('E_GAP_RESOLVED_NEEDS_ARBITRATION', f'{gid}: arbitrageRestant doit valoir false')
            for x in g.get('protocolIds', []):
                if any('claude' in t.lower() for t in byid.get(x, {}).get('prerequisAvantUsageApp', [])):
                    E('E_GAP_RESOLVED_NEEDS_ARBITRATION', f'{gid}: la fiche {x} attend encore une décision de Claude')
        if md:
            row = re.search(r'^\| ' + re.escape(gid) + r' \|[^\n]*$', md, re.M)
            if not row:
                E('E_GAP_MD_ROW', f'{gid}: ligne absente de GAP-MATRIX.md')
            else:
                cells = [c.strip() for c in row.group(0).strip('|').split('|')]
                if len(cells) < 3 or cells[2] != st:
                    E('E_GAP_MD_ROW', f'{gid}: statut du tableau ≠ {st}')
    if md:
        cnt = {k: sum(1 for g in gap['gaps'] if g.get('statut') == k) for k in ALLOWED_GAP}
        want = f"Total : {cnt['résolue']} résolue(s), {cnt['réduite']} réduite(s), {cnt['bloquante']} bloquante(s)."
        if want not in md:
            E('E_GAP_MD_COUNTS', want)

def validate(doc_dir, evidence_dir, matrix_path, bindings_path, base=None, repo=ROOT, reference_gaps=None, check_hashes=True):
    errors = []
    E = lambda code, msg: errors.append(f'{code}: {msg}')
    src = jload(os.path.join(doc_dir, 'sources.json'))
    pro = jload(os.path.join(doc_dir, 'protocols.json'))
    gap = jload(os.path.join(doc_dir, 'gaps.json'))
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
    ctx = Ctx(S, evidence_dir)
    if set(pro.get('allowedStatuses', [])) != ALLOWED_STATUSES: E('E_STATUS_SET', 'allowedStatuses modifié')
    matrix = jload(matrix_path)
    mrows = {r['rowId']: r for r in (matrix['rows'] if isinstance(matrix, dict) and 'rows' in matrix else matrix)}
    bindings_text = rtext(bindings_path)
    # ancres de sources
    src_anchors = {}
    for sid, s in S.items():
        al = []
        for a in s.get('quantitesCitees', []):
            r = check_anchor(ctx, a, None, sid, sid, E)
            if r: al.append(r)
        src_anchors[sid] = al
    for sid, s in S.items():
        for path, t in text_fields(s):
            check_claims(ctx, t, src_anchors[sid], [sid], f'{sid}{path}', E)
    ids = set()
    fiche_anchors = {}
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
        for kind, path, v in walk_keys_values(p):
            if kind == 'key' and FORBIDDEN_KEY.search(v): E('E_FORBIDDEN_KEY', f'{pid}{path}')
            if kind == 'value' and isinstance(v, (int, float)) and not isinstance(v, bool): E('E_NUMERIC_FIELD', f'{pid}{path}={v}')
        quotes = (p.get('fiabilite') or {}).get('quotes', [])
        for q in quotes:
            sid = q.get('sourceId')
            if sid not in sids: E('E_QUOTE_SOURCE', f'{pid}: {sid}')
            if not (q.get('locator') or '').strip(): E('E_QUOTE_LOCATOR', pid)
            if sid in S and norm(q.get('text', '')) not in ctx.evidence(sid):
                E('E_QUOTE_NOT_IN_EVIDENCE', f'{pid}: « {q.get("text","")[:60]}… »')
        qtext = ' '.join(norm(q.get('text', '')) for q in quotes)
        if p.get('status') == 'PROTOCOLE_REPRODUCTIBLE':
            if not RELIAB.search(qtext):
                E('E_REPRO_NO_RELIABILITY_QUOTE', pid)
            else:
                reliability_ok(ctx, p, E)
        al = []
        for a in p.get('quantitesCitees', []):
            if a.get('sourceId') not in sids:
                E('E_ANCHOR_SOURCE', f'{pid}: {a.get("sourceId")} hors des sources de la fiche')
                continue
            r = check_anchor(ctx, a, quotes, pid, None, E)
            if r: al.append(r)
        fiche_anchors[pid] = al
        pool = al + [x for s in sids for x in src_anchors.get(s, [])]
        for path, t in text_fields(p):
            check_claims(ctx, t, pool, sids, f'{pid}{path}', E)
        for path, s in strings(p):
            low = s.lower()
            for n in NEGATIONS: low = low.replace(n, '')
            for t in FORBIDDEN_TERMS:
                if t in low: E('E_MEDICAL_TERM', f'{pid}{path}: {t}')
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
    byid = {p['id']: p for p in pro['protocols']}
    def row_pool(row):
        ps = [p for p in pro['protocols'] if p.get('rowId') == row]
        sids = sorted({s for p in ps for s in p.get('sourceIds', [])} | {sid for sid, s in S.items() if row in (s.get('rows') or [])})
        return [a for p in ps for a in fiche_anchors.get(p['id'], [])] + [a for s in sids for a in src_anchors.get(s, [])], sids
    for g in gap['gaps']:
        pool, sids = row_pool(g.get('rowId'))
        for path, t in text_fields(g):
            check_claims(ctx, t, pool, sids, f'{g.get("id")}{path}', E)
    for c in gap['conclusions']:
        pool, sids = row_pool(c.get('rowId'))
        for path, t in text_fields(c):
            check_claims(ctx, t, pool, sids, f'conclusion {c.get("rowId")}{path}', E)
        if c.get('conclusion') not in ALLOWED_CONCL: E('E_CONCL', c['rowId'])
        if c.get('conclusion') == 'CANDIDAT_SUFFISAMMENT_DECRIT' and not any(byid.get(x, {}).get('status') == 'PROTOCOLE_REPRODUCTIBLE' for x in c.get('candidatsPrincipaux', [])):
            E('E_CONCL_INFLATED', c['rowId'])
    # dossiers : textes hors citations
    for fn in sorted(os.listdir(doc_dir)):
        if not (fn.startswith('DOSSIER-') and fn.endswith('.md')):
            continue
        txt = rtext(os.path.join(doc_dir, fn))
        m = re.search(r'`(c5m-\d\d)`', txt)
        rowid = m.group(1) if m else None
        pool, sids = row_pool(rowid)
        for i, line in enumerate(txt.splitlines(), 1):
            ms = re.match(r'^\| `(src:[\w-]+)` \|', line)
            if ms:
                sid = ms.group(1)
                title = ((S.get(sid) or {}).get('citation') or {}).get('title') or ''
                ref = ((S.get(sid) or {}).get('citation') or {}).get('ref') or ''
                masked = line.replace(title, ' ' * len(title)) if title else line
                masked = masked.replace(ref, ' ' * len(ref)) if ref else masked
                check_claims(ctx, masked, src_anchors.get(sid, []), [sid], f'{fn}:{i}', E)
                continue
            mp = re.search(r'`(proto:[\w-]+)`', line)
            if mp and mp.group(1) in byid:
                p = byid[mp.group(1)]
                lp = fiche_anchors.get(p['id'], []) + [x for s in p.get('sourceIds', []) for x in src_anchors.get(s, [])]
                check_claims(ctx, line, lp, p.get('sourceIds', []), f'{fn}:{i}', E)
            else:
                check_claims(ctx, line, pool, sids, f'{fn}:{i}', E)
    check_gaps(ctx, gap, byid, reference_gaps, doc_dir, E)
    if check_hashes:
        check_integrity(doc_dir, evidence_dir, repo, S, E)
    check_references(ctx, E)
    if base:
        out = subprocess.run(['git', '-C', repo, 'diff', '--name-only', base, '--'], capture_output=True, text=True, check=True).stdout.split()
        out += subprocess.run(['git', '-C', repo, 'ls-files', '--others', '--exclude-standard'], capture_output=True, text=True, check=True).stdout.split()
        for f in out:
            if not f.startswith(ALLOWED_PATHS): E('E_PATH_OUTSIDE_SCOPE', f)
    n_art = sum(1 for s in S.values() if s.get('kind') == 'ARTICLE')
    n_srch = sum(1 for s in S.values() if s.get('kind') == 'RECHERCHE')
    used = {sid for p in pro['protocols'] for sid in p.get('sourceIds', [])}
    stats = {'sources': len(S), 'articles': n_art, 'recherches': n_srch, 'articlesRattaches': len(used & {k for k, s in S.items() if s.get('kind') == 'ARTICLE'}),
             'protocols': len(ids), 'gaps': len(gap['gaps']),
             'anchors': sum(len(v) for v in fiche_anchors.values()) + sum(len(v) for v in src_anchors.values()),
             'gapCounts': {k: sum(1 for g in gap['gaps'] if g.get('statut') == k) for k in ('résolue', 'réduite', 'bloquante')},
             'statusCounts': {k: sum(1 for p in pro['protocols'] if p.get('status') == k) for k in sorted(ALLOWED_STATUSES)}}
    return errors, stats

def load_reference(repo, ref):
    out = subprocess.run(['git', '-C', repo, 'show', f'{ref}:{DOC_REL}gaps.json'], capture_output=True, text=True)
    if out.returncode != 0:
        raise SystemExit(f'référence {ref} illisible : {out.stderr.strip()}')
    return json.loads(out.stdout)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--doc-dir', default=os.path.join(ROOT, DOC_REL))
    ap.add_argument('--evidence-dir', default=os.path.join(ROOT, EV_REL))
    ap.add_argument('--matrix', default=os.path.join(ROOT, 'docs/chemin/c5/preuves/MATRIX.json'))
    ap.add_argument('--bindings', default=os.path.join(ROOT, 'docs/chemin/c5/preuves/protocol-bindings.json'))
    ap.add_argument('--base', default=None)
    ap.add_argument('--reference', default=None, help='commit de référence des lacunes (statuts et questions initiales)')
    ap.add_argument('--json', action='store_true')
    a = ap.parse_args()
    ref = load_reference(ROOT, a.reference) if a.reference else None
    errors, stats = validate(a.doc_dir, a.evidence_dir, a.matrix, a.bindings, a.base, reference_gaps=ref)
    for e in errors: print(e)
    if a.json:
        print(json.dumps(stats, ensure_ascii=False))
    print(f"{len(errors)} erreur(s) ; {stats['sources']} entrées de registre = {stats['articles']} articles + {stats['recherches']} journaux de recherche ; "
          f"{stats['protocols']} fiches ; {stats['gaps']} lacunes ({stats['gapCounts']['résolue']} résolue, {stats['gapCounts']['réduite']} réduites, {stats['gapCounts']['bloquante']} bloquantes) ; {stats['anchors']} ancres de quantités")
    sys.exit(1 if errors else 0)

if __name__ == '__main__':
    main()
