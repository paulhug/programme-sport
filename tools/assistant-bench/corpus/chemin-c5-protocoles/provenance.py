#!/usr/bin/env python3
"""Analyse de provenance des quantités et des énoncés de fiabilité (C5 protocoles).

Ce module ne convertit jamais une valeur : il compare des quantités (valeur, unité,
statistique) telles qu'écrites. Deux quantités qui partagent une valeur mais pas l'unité,
la statistique ou la grandeur physiologique (famille) ne sont jamais considérées
comme identiques. Aucune valeur n'est transformée en consigne.
"""
import re

def norm(s):
    return re.sub(r'\s+', ' ', s or '').strip()

# ---------------------------------------------------------------- nombres écrits
_UNITS_W = {w: i for i, w in enumerate('zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen'.split())}
_TENS_W = {'twenty': 20, 'thirty': 30, 'forty': 40, 'fifty': 50, 'sixty': 60, 'seventy': 70, 'eighty': 80, 'ninety': 90}
WORDNUM = re.compile(r'\b(?:(' + '|'.join(_TENS_W) + r')(?:[- ](' + '|'.join(list(_UNITS_W)[1:10]) + r'))?|(' + '|'.join(_UNITS_W) + r'))\b', re.I)

def _wordnum_value(m):
    if m.group(1):
        return str(_TENS_W[m.group(1).lower()] + (_UNITS_W[m.group(2).lower()] if m.group(2) else 0))
    return str(_UNITS_W[m.group(3).lower()])

# ---------------------------------------------------------------- unités
_COUNT_FR_EN = (r"participants?|sujets?|subjects?|personnes?|individus?|individuals?|volunteers?|volontaires?|"
                r"athl[eè]tes?|coureurs?|runners?|cyclistes?|cyclists?|triathl\w+|non-danseu\w+|nondancers?|non-dancers?|danseu\w+|dancers?|"
                r"artistes?|artists?|sportifs?|patients?|t[ée]moins?|controls?|adultes?|adults?|jeunes|sp[ée]cialistes?|specialists?|"
                r"ski-alpinistes?|mountaineers?|skiers?|students?|[ée]tudiants?|participantes?|athletes?")
UNITS = [
    ('°', r'°|degr[ée]s?\b|degrees?\b'),
    ('%', r'%'),
    ('km/h', r'km\s*/\s*h|km·h(?:-1|⁻¹)?'),
    ('m/h', r'm\s*/\s*h\b|m·h(?:-1|⁻¹)?'),
    ('bpm', r'bpm\b|battements?(?:\s*/\s*min)?|beats?(?:\s*/\s*min|\s*·\s*min-1)?\b'),
    ('kg', r'kg\b'),
    ('km', r'km\b|kilom[eè]tres?\b|kilomet(?:er|re)s?\b'),
    ('cm', r'cm\b'),
    ('ms', r'ms\b'),
    ('mL', r'm[lL]\b'),
    ('mmol', r'mmol'),
    ('Hz', r'Hz\b'),
    ('min', r'min\b|minutes?\b'),
    ('m', r'm\b|m[eè]tres?\b|meters?\b|metres?\b'),
    ('s', r's\b|sec\b|secondes?\b|seconds?\b'),
    ('h', r'h\b|heures?\b|hours?\b'),
    ('jour', r'jours?\b|days?\b'),
    ('semaine', r'semaines?\b|weeks?\b|wk\b'),
    ('an', r'ans\b|ann[ée]es?\b|years?\b|yrs?\b|y\b'),
    ('g', r'g\b'),
    ('W', r'W\b'),
    ('etudes', r'[ée]tudes\b|studies\b'),
    ('conditions', r'conditions\b'),
    ('sessions', r'sessions\b|s[ée]ances\b'),
    ('derivations', r'd[ée]rivations\b|leads?\b'),
    ('paliers', r'paliers\b|stages\b'),
]
_COUNT_NOUNS = [('effectif', _COUNT_FR_EN), ('etudes', r'[ée]tudes|studies'), ('conditions', r'conditions'),
                ('sessions', r'sessions|s[ée]ances|occasions'), ('derivations', r'd[ée]rivations|leads?'), ('paliers', r'paliers|stages')]
_SEX = [('H', r'hommes|men|males?|masculins?'), ('F', r'femmes|women|females?|f[ée]minines?')]
_UNIT_RE = [(u, re.compile(r'(?:\s*-\s*|\s*)(?:' + rx + r')', re.I)) for u, rx in UNITS]
# adjectifs tolérés entre un effectif et son nom (« 20 experienced male triathletes »)
_ADJ = re.compile(r'(?:\s+(?!(?:and|et|or|ou|to|à)\b)[A-Za-zÀ-ÿ\-]+){0,3}?\s+', re.I)
DESIGN_UNITS = {'effectif', 'etudes', 'conditions', 'sessions', 'derivations', 'paliers', 'an'}
_COUNT_UNITS = {'effectif', 'etudes', 'conditions', 'sessions', 'derivations', 'paliers'}

STATS = [
    ('ICC', r'intraclass correlation coefficients?(?:\s*\(ICCs?\))?|ICCs?'),
    ('TEM', r'TEM\s*%?|typical error(?: of measurement)?'),
    ('SEM', r'%\s*SEM|SEM'),
    ('MDC', r'MDC\s*95|MDC'),
    ('CV', r'CV\s*%?|coefficients? of variation'),
    ('r', r'\br'),
    ('niveau_preuve', r'niveau de preuve|level of evidence'),
]
_STAT_PREFIX = [(s, re.compile(r'(?:' + rx + r')(?:\s*(?:scores?|values?|of|de|was|were|ranged from|higher than|lower than|higher|lower|[=:<>≤≥~,]))*\s*$', re.I)) for s, rx in STATS]
_STAT_SUFFIX = re.compile(r'^\s*[<>≤≥]\s*(ICC|TEM|SEM|MDC|CV|r)\b')

NUM = re.compile(r'(?<![\w.,/])(?<![A-Za-z]-)[+±]?(\d+(?:[.,]\d+)?)(?![\d])|(?<=[A-Za-z])(\d+)(?=\s*°)')
CHAIN = re.compile(r'\s*(?:-|–|—|à|to|and|et|,|;|/|\+|vs\.?|or|ou|<|>|≤|≥)\s*[+±]?', re.I)

def _canon_value(v):
    return v.replace(',', '.')

def numbers(text):
    """Liste des nombres (valeur, début, fin) en chiffres et en toutes lettres (anglais)."""
    out = []
    for m in NUM.finditer(text):
        g = 1 if m.group(1) is not None else 2
        out.append((_canon_value(m.group(g)), m.start(g), m.end(g)))
    for m in WORDNUM.finditer(text):
        out.append((_wordnum_value(m), m.start(), m.end()))
    out.sort(key=lambda x: x[1])
    return out

def _unit_after(text, end):
    """(unité, sexe) de la quantité qui se termine en end. Les effectifs portent l'unité « effectif » et,
    si le texte le précise, le sexe (H/F) ; aucun sexe n'est déduit d'un nom épicène."""
    rest = text[end:]
    for u, rx in _UNIT_RE:
        if u in _COUNT_UNITS:
            continue
        m = rx.match(rest)
        if m:
            return u, None
    rest = re.sub(r'^\s*\([^()]{0,80}\)', ' ', rest)
    rest = re.sub(r'^\s+[A-Za-z]+-\s+(?:and|et)\s+', ' ', rest)  # « sex- and age-matched »
    words = re.match(r'((?:\s*-\s*|\s+)[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ\-]*(?:\s+[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ\-]*){0,3})', rest)
    if not words:
        return None, None
    toks = words.group(1).replace('-', ' - ', 1).split() if words.group(1).lstrip().startswith('-') else words.group(1).split()
    toks = [t for t in toks if t != '-']
    stop = {'and', 'et', 'or', 'ou', 'to', 'à', 'of', 'de', 'in', 'en', 'for', 'pour', 'with', 'avec', 'at', 'the', 'were', 'was', 'per', 'par'}
    sex = None
    for k, t in enumerate(toks):
        if k > 0 and toks[k - 1].lower() in stop:
            break
        for sx, rx in _SEX:
            if sex is None and re.fullmatch(rx, t, re.I):
                sex = sx
        for u, rx in _COUNT_NOUNS:
            if re.fullmatch(r'(?:' + rx + r')', t, re.I):
                return u, (sex if u == 'effectif' else None)
    if sex:
        return 'effectif', sex
    return None, None

def _stat_before(text, start):
    head = text[max(0, start - 60):start]
    for s, rx in _STAT_PREFIX:
        if rx.search(head):
            return s
    return None

def quantities(text):
    """Quantités vérifiables d'un texte : dicts {value, unit, stat, start, end}.

    Une quantité n'est retenue que si elle porte une unité, une statistique ou un
    effectif. Dans une suite « 18 à 51 ans », « 0.80-0.89 », « 8 + 13 listés », l'unité et
    la statistique se propagent aux membres de la suite (sans conversion)."""
    nums = numbers(text)
    raw = []
    for v, s, e in nums:
        u, sx = _unit_after(text, e)
        if u is None and re.search(r'\bn\s*=\s*$', text[max(0, s - 6):s]):
            u = 'effectif'
        raw.append({'value': v, 'start': s, 'end': e, 'unit': u, 'sex': sx, 'stat': _stat_before(text, s)})
        m = _STAT_SUFFIX.match(text[e:])
        if m and not raw[-1]['stat']:
            raw[-1]['stat'] = {'ICC': 'ICC', 'TEM': 'TEM', 'SEM': 'SEM', 'MDC': 'MDC', 'CV': 'CV', 'r': 'r'}[m.group(1)]
    # chaînes
    groups, cur = [], []
    for i, q in enumerate(raw):
        if cur:
            prev = cur[-1]
            between = text[prev['end']:q['start']]
            if prev['unit'] is None and CHAIN.fullmatch(between) and len(between) <= 12:
                cur.append(q)
                continue
            if prev['unit'] in ('°', '%') and q['unit'] == prev['unit'] and CHAIN.fullmatch(between) and len(between) <= 12:
                cur.append(q)
                continue
            groups.append(cur)
        cur = [q]
    if cur:
        groups.append(cur)
    out = []
    for g in groups:
        unit = next((q['unit'] for q in reversed(g) if q['unit']), None)
        stat = next((q['stat'] for q in g if q['stat']), None)
        for q in g:
            u = q['unit'] or unit
            st = q['stat'] or stat
            if u is None and st is None:
                continue
            sx = q['sex'] if q['unit'] else next((x['sex'] for x in reversed(g) if x['unit']), None)
            out.append({'value': q['value'], 'unit': u, 'stat': st, 'sex': sx, 'start': q['start'], 'end': q['end'], 'text': text[q['start']:q['end']]})
    return out

# ---------------------------------------------------------------- grandeurs physiologiques
FAMILIES = [
    ('HRV', r'HRV|heart rate variability|variabilit[ée] de (?:la )?fr[ée]quence cardiaque|Ln ?rMSSD|RMSSD|HFnu|\bLF\b|\bHF\b|LF\+HF'),
    ('HRR', r'HRR\w*|heart[- ]rate[- ]recovery|HR recovery|r[ée]cup[ée]ration|[∆Δ] ?60|[∆Δ] ?HR|Delta HR|\bT30\b'),
    ('VO2', r'V̇?O2\w*|oxygen uptake|consommation d.oxyg[èe]ne'),
    ('RE', r'running economy|[ée]conomie de course|\bRE\b'),
    ('RPE', r'\bRPE\b|perceived exertion'),
    ('RER', r'\bRER\b'),
    ('HR', r'\bHR\b|(?i:heart rate|fr[ée]quence cardiaque)|\bFC\b'),
    ('HIP_ABD', r'abduction|PHA'),
    ('HIP_ADD', r'adduction'),
    ('HIP_ROT', r'rotation'),
    ('HIP_FLEX', r'\bflexion\b'),
    ('HIP_EXT', r'\bextension\b'),
    ('POWER', r'\bpower\b|puissance'),
    ('SPEED', r'\bspeed\b|vitesse'),
    ('SLOPE', r'\bslope|\bpente|incline|inclinaison|gradient'),
    ('TOLERANCE', r'stretch tolerance|tol[ée]rance'),
    ('SPLIT', r'grand [ée]cart|\bsplits?\b|straddle'),
    ('STAIRS', r'stairs?|stairways?|escaliers?'),
    ('ASCENT', r'uphill|mont[ée]e|ascent|vertical\w*|d[ée]nivel\w*|\bD\+'),
]
FAMILY_KEYS = {k for k, _ in FAMILIES}
_FAM_RE = [(k, re.compile(rx, re.I if k not in ('RE', 'HR', 'RER', 'RPE') else 0)) for k, rx in FAMILIES]

def family_mentions(text):
    """Mentions de grandeurs, sans chevauchement (la première famille listée l'emporte)."""
    taken = [False] * (len(text) + 1)
    out = []
    for k, rx in _FAM_RE:
        for m in rx.finditer(text):
            if any(taken[m.start():m.end()]):
                continue
            for i in range(m.start(), m.end()):
                taken[i] = True
            out.append((m.start(), m.end(), k))
    out.sort()
    return out

_ABBR = re.compile(r'(?:\bvs|\be\.g|\bi\.e|\bal|\bapprox|\bFig|\bca|\bet al|\bresp|\bno)\.$', re.I)

def sentence_bounds(text, pos):
    """Début et fin de la phrase contenant pos (les points des abréviations et décimales ne coupent pas)."""
    start = 0
    for m in re.finditer(r'[.;!?](?=\s+[A-Z(“"«\[]|\s*$)|\n\s*\n|[A-Z]{4,}:\s', text[:pos]):
        if m.group(0)[0] == '.' and _ABBR.search(text[:m.end()]):
            continue
        start = m.end()
    end = len(text)
    for m in re.finditer(r'[.;!?](?=\s+[A-Z(“"«\[]|\s*$)', text[pos:]):
        if m.group(0) == '.' and _ABBR.search(text[:pos + m.end()]):
            continue
        end = pos + m.end()
        break
    return start, end

def family_before(text, pos, floor=0):
    """Grandeur mentionnée le plus près avant pos, dans la même phrase (et après floor)."""
    s, _ = sentence_bounds(text, pos)
    s = max(s, floor)
    fam = None
    for a, b, k in family_mentions(text[s:pos + 0]):
        fam = k
    return fam

RELIAB_WORD = re.compile(r'reliab\w*|reproducib\w*|fiabilit\w*|test-retest|reproductib\w*', re.I)
VALIDITY_WORD = re.compile(r'validit\w*|valid\b|accuracy|agreement with', re.I)
RELIAB_STAT = re.compile(r'\b(?:ICCs?|TEM|SEM|MDC\s*95|MDC|CV|typical error|intraclass correlation)\b', re.I)

def locate(evidence, quote):
    """Position (début, fin) de la citation normalisée dans la preuve normalisée, ou None."""
    q = norm(quote)
    i = evidence.find(q)
    return None if i < 0 else (i, i + len(q))

def reliability_attributions(evidence, span):
    """Pour une citation localisée dans la preuve, liste des énoncés de fiabilité et de la grandeur à laquelle
    chacun se rapporte : ('STAT'|'MOT', famille ou 'GLOBAL', extrait).
    - une statistique (ICC, TEM, SEM, MDC, CV) est rattachée à la grandeur mentionnée le plus près avant elle
      dans la même phrase de la preuve, y compris avant le début de la citation (fragment) ;
    - un mot de fiabilité est rattaché aux grandeurs mentionnées dans la citation elle-même et dans la même phrase."""
    a, b = span
    seg = evidence[a:b]
    out = []
    for m in RELIAB_STAT.finditer(seg):
        ss, se = sentence_bounds(evidence, a + m.start())
        sent = evidence[ss:se]
        fam = family_before(evidence, a + m.start())
        if VALIDITY_WORD.search(sent) and not RELIAB_WORD.search(sent):
            # coefficient de validité (accord avec une référence), pas une reproductibilité
            out.append(('VALIDITE', fam or 'GLOBAL', m.group(0)))
            continue
        out.append(('STAT', fam or 'GLOBAL', m.group(0)))
    for m in RELIAB_WORD.finditer(seg):
        ss, se = sentence_bounds(evidence, a + m.start())
        lo, hi = max(ss, a), min(se, b)
        fams = {k for _, _, k in family_mentions(evidence[lo:hi])}
        if fams:
            for f in sorted(fams):
                out.append(('MOT', f, m.group(0)))
        else:
            out.append(('MOT', 'GLOBAL', m.group(0)))
    return out

def quantity_family(evidence, pos, floor=0):
    return family_before(evidence, pos, floor)

INLINE_QUOTE = re.compile(r'«\s*([^»]+?)\s*»')
