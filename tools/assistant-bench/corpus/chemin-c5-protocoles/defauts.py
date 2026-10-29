#!/usr/bin/env python3
"""Cas de reproduction des défauts A, B et C du validateur (PR #238).

Chaque cas modifie une COPIE temporaire des données (doc_dir, evidence_dir) ; rien n'est écrit dans le dépôt.
Les mêmes cas servent aux tests unitaires (test_validate_protocoles.py) et au rapport avant/après
(reproduire_defauts.py), qui les rejoue sur le validateur de 613e3c25 (avant) et sur le validateur actuel (après).
Les valeurs fautives introduites ici sont des falsifications délibérées de test, jamais des données."""
import json, os

LSCT = 'proto:hrr-lsct'
STRT = 'proto:asc-strt-sous-max'
ETS = 'proto:hip-abd-passive-goniometre-ets'
HIP02 = 'GAP-P-HIP-02'
HRR_QUOTE = 'which was similar to HRR 60 s (ICC = 0.97, TEM% = 4.3%)'
HRV_SENTENCE = 'The highest reliability was found in LnRMSSD 60 s (ICC = 0.97, TEM% = 5.8%)'
HRV_FRAGMENT = '(ICC = 0.97, TEM% = 5.8%)'
SYNTH_ID = 'src:synthetique-test'
SYNTH_TEXT = ('Synthetic test record. PMID: 99999999\nInter-rater reliability of passive hip abduction was excellent '
              '(ICC = 0.91) between two examiners.\n')

def _load(d, f):
    with open(os.path.join(d, f), encoding='utf-8') as fh:
        return json.load(fh)

def _save(d, f, obj):
    with open(os.path.join(d, f), 'w', encoding='utf-8') as fh:
        json.dump(obj, fh, ensure_ascii=False, indent=2)

def _proto(doc, pid, fn):
    pro = _load(doc, 'protocols.json')
    p = [x for x in pro['protocols'] if x['id'] == pid][0]
    fn(p)
    _save(doc, 'protocols.json', pro)

def _gap(doc, gid, fn, md_status=None):
    gap = _load(doc, 'gaps.json')
    g = [x for x in gap['gaps'] if x['id'] == gid][0]
    fn(g)
    _save(doc, 'gaps.json', gap)
    if md_status:
        # mise à jour cohérente du tableau ET du total, sans aucune source supplémentaire
        p = os.path.join(doc, 'GAP-MATRIX.md')
        md = open(p, encoding='utf-8').read()
        lines = []
        for line in md.splitlines():
            if line.startswith(f'| {gid} |'):
                cells = line.split(' | ')
                if cells[2] == g.get('statutInitial', 'bloquante') or cells[2] in ('bloquante', 'réduite', 'résolue'):
                    cells[2] = md_status
                line = ' | '.join(cells)
            lines.append(line)
        md = '\n'.join(lines) + '\n'
        cnt = {k: sum(1 for x in gap['gaps'] if x['statut'] == k) for k in ('résolue', 'réduite', 'bloquante')}
        import re
        md = re.sub(r'Total : \d+ résolue\(s\), \d+ réduite\(s\), \d+ bloquante\(s\)\.',
                    f"Total : {cnt['résolue']} résolue(s), {cnt['réduite']} réduite(s), {cnt['bloquante']} bloquante(s).", md)
        open(p, 'w', encoding='utf-8').write(md)

def _quote(sid, text, loc='Texte intégral PMC, Results'):
    return {'sourceId': sid, 'locator': loc, 'text': text}

def _anchor(texte, sid, citation, ind=None):
    a = {'texte': texte, 'sourceId': sid, 'citation': citation}
    if ind:
        a['indicateur'] = ind
    return a

def _add_synthetic_source(doc, ev):
    src = _load(doc, 'sources.json')
    src['sources'].append({'id': SYNTH_ID, 'kind': 'ARTICLE', 'verificationStatus': 'VERIFIE', 'verifiedAt': '2026-10-29',
                           'consultation': 'RESUME_PUBMED', 'urls': ['https://example.invalid/synthetique'],
                           'citation': {'authors': 'Synthetique T', 'year': 2099, 'title': 'Synthetic test record', 'pmid': '99999999'},
                           'evidenceFiles': ['abstracts/99999999.txt'], 'rows': []})
    _save(doc, 'sources.json', src)
    open(os.path.join(ev, 'abstracts/99999999.txt'), 'w', encoding='utf-8').write(SYNTH_TEXT)

# ---------------------------------------------------------------- défaut A
def a1(doc, ev):
    _proto(doc, STRT, lambda p: p['limites'].append('Charge portée de 25 kg pendant les paliers'))
def a2(doc, ev):
    def f(p):
        p.setdefault('quantitesCitees', []).append(_anchor('TEM 4.3 %', 'src:lamberts2024', 'TEM% = 4.3%', 'HRR'))
        p['limites'].append('Lamberts 2011 rapporte pour la HRR 60 s un TEM 4.3 %')
    _proto(doc, LSCT, f)
def a2b(doc, ev):
    def f(p):
        p.setdefault('quantitesCitees', []).append(_anchor('TEM 4.3 %', 'src:lamberts2011', 'TEM% = 4.3%', 'HRR'))
        p['limites'].append('HRR 60 s : TEM 4.3 %')
    _proto(doc, LSCT, f)
def a3(doc, ev):
    def f(p):
        p['fiabilite']['quotes'].append(_quote('src:lamberts2024', HRV_SENTENCE))
        p.setdefault('quantitesCitees', []).append(_anchor('TEM 5.8 %', 'src:lamberts2024', 'TEM% = 5.8%', 'HRR'))
        p['limites'].append('HRR 60 s : TEM 5.8 %')
    _proto(doc, LSCT, f)
def a3b(doc, ev):
    def f(p):
        p['fiabilite']['quotes'].append(_quote('src:lamberts2024', HRV_SENTENCE))
        p.setdefault('quantitesCitees', []).append(_anchor('TEM 5.8 %', 'src:lamberts2024', 'TEM% = 5.8%'))
        p['limites'].append('HRR 60 s : TEM 5.8 %')
    _proto(doc, LSCT, f)
def a4(doc, ev):
    _proto(doc, LSCT, lambda p: p['conditions'].append('Récupération assise de 7 min avant la mesure'))
def a5_ok(doc, ev):
    def f(p):
        p.setdefault('quantitesCitees', []).append(_anchor('TEM 4.3 %', 'src:lamberts2024', 'TEM% = 4.3%', 'HRR'))
        p['limites'].append('Lamberts 2024 rapporte pour la HRR 60 s un TEM 4.3 % (erreur de mesure, pas une cible)')
    _proto(doc, LSCT, f)

# ---------------------------------------------------------------- défaut B
def b1(doc, ev):
    _gap(doc, HIP02, lambda g: g.update({'statut': 'résolue'}), md_status='résolue')
def b2(doc, ev):
    _gap(doc, HIP02, lambda g: g.update({'statut': 'résolue', 'statutInitial': 'résolue'}), md_status='résolue')
def b3(doc, ev):
    _gap(doc, HIP02, lambda g: g.update({'statut': 'réduite'}), md_status='réduite')
def b4(doc, ev):
    def f(g):
        g.update({'statut': 'réduite', 'resolution': {'repondA': g['sujetFr'], 'arbitrageRestant': True,
                  'preuves': [{'sourceId': 'src:prather2010', 'citation': 'Twenty-eight asymptomatic adults'}]}})
    _gap(doc, HIP02, f, md_status='réduite')
def b5(doc, ev):
    def f(g):
        g.update({'statut': 'réduite', 'resolution': {'repondA': g['sujetFr'], 'arbitrageRestant': True,
                  'preuves': [{'sourceId': 'src:bosquet2008', 'citation': 'Thirty healthy subjects'}]}})
    _gap(doc, HIP02, f, md_status='réduite')
def b6(doc, ev):
    _add_synthetic_source(doc, ev)
    def f(g):
        g.update({'statut': 'réduite', 'resolution': {'repondA': 'Autre question', 'arbitrageRestant': True,
                  'preuves': [{'sourceId': SYNTH_ID, 'citation': 'Inter-rater reliability of passive hip abduction was excellent'}]}})
    _gap(doc, HIP02, f, md_status='réduite')
def b7(doc, ev):
    _add_synthetic_source(doc, ev)
    def f(g):
        g.update({'statut': 'résolue', 'resolution': {'repondA': g['sujetFr'], 'arbitrageRestant': True,
                  'preuves': [{'sourceId': SYNTH_ID, 'citation': 'Inter-rater reliability of passive hip abduction was excellent'}]}})
    _gap(doc, HIP02, f, md_status='résolue')
def b8_ok(doc, ev):
    _add_synthetic_source(doc, ev)
    def f(g):
        g.update({'statut': 'réduite', 'resolution': {'repondA': g['sujetFr'], 'arbitrageRestant': True,
                  'preuves': [{'sourceId': SYNTH_ID, 'citation': 'Inter-rater reliability of passive hip abduction was excellent'}]}})
    _gap(doc, HIP02, f, md_status='réduite')

# ---------------------------------------------------------------- défaut C
def c1(doc, ev):
    p = os.path.join(ev, 'abstracts/26674136.txt')
    with open(p, 'a', encoding='utf-8') as fh:
        fh.write('\nTexte ajouté après archivage : la citation connue reste intacte.\n')
def c2(doc, ev):
    os.remove(os.path.join(ev, 'abstracts/22357753.txt'))
def c3(doc, ev):
    open(os.path.join(ev, 'abstracts/00000000.txt'), 'w').write('fichier non listé\n')
def c4(doc, ev):
    def f(p):
        p['fiabilite']['quotes'] = [x for x in p['fiabilite']['quotes'] if x['text'] != HRR_QUOTE] + [_quote('src:lamberts2024', HRV_SENTENCE)]
    _proto(doc, LSCT, f)
def c5(doc, ev):
    def f(p):
        p['fiabilite']['quotes'] = [x for x in p['fiabilite']['quotes'] if x['text'] != HRR_QUOTE] + [_quote('src:lamberts2024', HRV_FRAGMENT)]
    _proto(doc, LSCT, f)
def c6(doc, ev):
    _proto(doc, ETS, lambda p: p['fiabilite'].update({'quotes': [x for x in p['fiabilite']['quotes'] if not x['text'].startswith('Test-retest')]}))
def c7_ok(doc, ev):
    # LSCT réel : la citation HRR60 est conservée même si la même étude examine aussi la HRV
    _proto(doc, LSCT, lambda p: p['fiabilite']['quotes'].append(_quote('src:lamberts2024', HRV_SENTENCE)))

CASES = [
 # id, défaut, titre, fonction, codes attendus après correction (vide = doit passer), contrôle d'intégrité, référence
 ('A1', 'A', "nombre identique, unité différente : « 25 kg » alors que la citation porte « +25% » (pente)", a1, ['E_UNQUOTED_NUMBER'], False, False),
 ('A2', 'A', "unité identique, source différente : TEM 4.3 % attribué à Lamberts 2011 (la valeur vient de Lamberts 2024)", a2, ['E_QUANTITY_SOURCE_MISMATCH'], False, False),
 ('A2b', 'A', "ancre déclarée sur Lamberts 2011 avec un extrait de Lamberts 2024", a2b, ['E_ANCHOR_SOURCE'], False, False),
 ('A3', 'A', "quantité tirée d'une citation sur une autre grandeur : TEM 5.8 % (LnRMSSD, HRV) présenté comme HRR 60 s, ancre déclarée HRR", a3, ['E_ANCHOR_OTHER_QUANTITY'], False, False),
 ('A3b', 'A', "même falsification sans indicateur déclaré : la grandeur du texte (HRR) diffère de celle de la citation (HRV)", a3b, ['E_QUANTITY_OTHER_FAMILY'], False, False),
 ('A4', 'A', "nombre inventé dans les conditions du protocole : « 7 min » (l'ancien contrôle trouvait « 7 » dans « 0.97 »)", a4, ['E_UNQUOTED_NUMBER'], False, False),
 ('A5', 'A', "témoin positif : valeur correcte (TEM 4.3 % de la HRR 60 s, Lamberts 2024) avec ancre vérifiable", a5_ok, [], False, False),
 ('B1', 'B', "lacune bloquante sans décision Claude passée à résolue, tableau et total modifiés de façon cohérente, aucune source", b1, ['E_GAP_PROMOTION_WITHOUT_PROOF', 'E_GAP_RESOLVED_NEEDS_ARBITRATION'], False, True),
 ('B2', 'B', "même falsification avec statutInitial lui aussi réécrit en résolue", b2, ['E_GAP_PROMOTION_WITHOUT_PROOF', 'E_GAP_BASELINE_ALTERED'], False, True),
 ('B3', 'B', "bloquante → réduite sans preuve (tableau et total cohérents)", b3, ['E_GAP_PROMOTION_WITHOUT_PROOF'], False, True),
 ('B4', 'B', "« preuve » déjà connue lors du classement initial (Prather 2010)", b4, ['E_GAP_PROOF_NOT_NEW'], False, True),
 ('B5', 'B', "« preuve » hors sujet (Bosquet 2008, récupération cardiaque)", b5, ['E_GAP_PROOF_OFF_QUESTION'], False, True),
 ('B6', 'B', "preuve recevable mais réponse à une autre question que la question initiale", b6, ['E_GAP_QUESTION_MISMATCH'], False, True),
 ('B7', 'B', "preuve recevable mais arbitrage encore nécessaire, déclarée résolue", b7, ['E_GAP_RESOLVED_NEEDS_ARBITRATION'], False, True),
 ('B8', 'B', "témoin positif : source synthétique nouvelle, citée, sur la grandeur visée, statut réduite", b8_ok, [], False, True),
 ('C1', 'C', "texte ajouté à un résumé archivé, citation connue intacte", c1, ['E_SHA_MISMATCH'], True, False),
 ('C2', 'C', "fichier de preuve listé supprimé", c2, ['E_SHA_LISTED_MISSING'], True, False),
 ('C3', 'C', "fichier de preuve ajouté sans empreinte", c3, ['E_SHA_UNLISTED'], True, False),
 ('C4', 'C', "LSCT : citation HRR60 remplacée par la phrase LnRMSSD (ICC de la HRV)", c4, ['E_REPRO_RELIABILITY_OTHER_QUANTITY'], False, False),
 ('C5', 'C', "LSCT : seul le fragment « (ICC = 0.97, TEM% = 5.8%) » de la HRV est cité", c5, ['E_REPRO_RELIABILITY_OTHER_QUANTITY'], False, False),
 ('C6', 'C', "fiche reproductible ne gardant qu'un ICC de validité concurrente (Nussbaumer 2010)", c6, ['E_REPRO_NO_RELIABILITY_QUOTE'], False, False),
 ('C7', 'C', "témoin positif : LSCT avec la citation HRR60 ET la phrase HRV de la même étude", c7_ok, [], False, False),
]

def run_case(case, validate_fn, doc_src, ev_src, matrix, bindings, new=True):
    """Copie doc_src/ev_src dans un répertoire temporaire, applique le cas, lance validate_fn.
    new=True : validateur actuel (contrôle d'intégrité seulement pour les cas C d'intégrité ; référence git simulée
    par le gaps.json non modifié pour les cas B). new=False : signature du validateur de 613e3c25."""
    import shutil, tempfile
    cid, _, _, fn, _, integrity, reference = case
    tmp = tempfile.mkdtemp(prefix=f'c5def-{cid}-')
    try:
        doc, ev = os.path.join(tmp, 'doc'), os.path.join(tmp, 'ev')
        shutil.copytree(doc_src, doc)
        shutil.copytree(ev_src, ev)
        ref = _load(doc, 'gaps.json')
        fn(doc, ev)
        if new:
            errors, _ = validate_fn(doc, ev, matrix, bindings, reference_gaps=ref if reference else None, check_hashes=integrity)
        else:
            errors, _ = validate_fn(doc, ev, matrix, bindings)
        return errors
    finally:
        shutil.rmtree(tmp)
