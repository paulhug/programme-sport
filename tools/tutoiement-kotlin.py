"""Conversion vous -> tu dans les littéraux de chaîne Kotlin (outil de travail de Claude, non livré)."""
import re

IRR_IMP = {  # impératif vous -> tu
    'faites': 'fais', 'prenez': 'prends', 'reprenez': 'reprends', 'apprenez': 'apprends', 'mettez': 'mets', 'remettez': 'remets',
    'attendez': 'attends', 'revenez': 'reviens', 'venez': 'viens', 'dites': 'dis', 'soyez': 'sois', 'ayez': 'aie', 'allez': 'va',
    'suivez': 'suis', 'rejoignez': 'rejoins', 'interrompez': 'interromps', 'lisez': 'lis', 'écrivez': 'écris', 'buvez': 'bois',
    'sortez': 'sors', 'partez': 'pars', 'descendez': 'descends', 'répondez': 'réponds', 'rendez': 'rends', 'tenez': 'tiens',
    'maintenez': 'maintiens', 'retenez': 'retiens', 'obtenez': 'obtiens', 'relisez': 'relis', 'refaites': 'refais',
    'éteignez': 'éteins', 'joignez': 'joins', 'entendez': 'entends', 'détendez': 'détends', 'étendez': 'étends',
    'battez': 'bats', 'courez': 'cours', 'parcourez': 'parcours', 'ouvrez': 'ouvre', 'rouvrez': 'rouvre', 'offrez': 'offre',
    'découvrez': 'découvre', 'couvrez': 'couvre', 'cueillez': 'cueille', 'accueillez': 'accueille', 'recueillez': 'recueille',
    'dormez': 'dors', 'sentez': 'sens', 'ressentez': 'ressens', 'servez': 'sers', 'conduisez': 'conduis', 'réduisez': 'réduis',
    'produisez': 'produis', 'introduisez': 'introduis', 'traduisez': 'traduis', 'construisez': 'construis', 'détruisez': 'détruis',
    'connaissez': 'connais', 'reconnaissez': 'reconnais', 'vivez': 'vis', 'voyez': 'vois', 'revoyez': 'revois', 'prévoyez': 'prévois',
    'pouvez': 'peux', 'voulez': 'veux', 'devez': 'dois', 'savez': 'sais', 'avez': 'as', 'êtes': 'es', 'recevez': 'reçois',
    'apercevez': 'aperçois', 'tordez': 'tords', 'perdez': 'perds', 'vendez': 'vends', 'défendez': 'défends', 'dépendez': 'dépends',
    'asseyez': 'assieds', 'résolvez': 'résous', 'choisissez': 'choisis',
}
NOT_VERBS = {'assez', 'chez', 'nez', 'rez', 'lez', 'ez'}
FEMININE = {'allure', 'séance', 'séances', 'préférence', 'décision', 'charge', 'course', 'sortie', 'marche', 'vitesse', 'journée',
            'histoire', 'capacité', 'forme', 'réserve', 'technique', 'récupération', 'respiration', 'progression', 'dernière',
            'première', 'semaine', 'saisie', 'demande', 'durée', 'distance', 'cible', 'zone', 'main', 'position', 'confirmation',
            'disponibilité', 'pratique', 'tête', 'jambe', 'épaule', 'hanche', 'nuque', 'colonne', 'douleur', 'blessure', 'santé',
            'montre', 'application', 'trace', 'référence', 'mesure', 'fréquence', 'valeur', 'prochaine', 'propre', 'plus',
            'réponse', 'question', 'priorité', 'échéance', 'batterie', 'épreuve', 'barre', 'série', 'phase', 'étape', 'planification',
            'liste', 'fiche', 'note', 'idée', 'raison', 'situation', 'condition', 'consigne', 'piscine', 'bouteille', 'reprise', 'fatigue'}
VOWEL = re.compile(r'^[aeiouyhâàéèêëîïôöûüœAEIOUYHÉÈÊÂÎÔÛ]')


def imperative(word: str) -> str:
    low = word.lower()
    if low in NOT_VERBS:
        return word
    if low in IRR_IMP:
        out = IRR_IMP[low]
    elif low.endswith('issez'):
        out = low[:-5] + 'is'
    elif low.endswith(('endez', 'ondez', 'erdez', 'ordez')):
        out = low[:-2] + 's'
    elif low.endswith('ez'):
        out = low[:-2] + 'e'
        # lever -> lève, compléter -> complète, régler -> règle (une consonne, ou consonne + r/l, avant le e final)
        out = re.sub(r'[eé]((?:[bcdfgjklmnpqstvz]|[bcdfgptv][rl]))e$', lambda m: 'è' + m.group(1) + 'e', out)
    else:
        return word
    return out[0].upper() + out[1:] if word[0].isupper() else out


def present(word: str) -> str:
    """Verbe conjugué avec « vous » -> forme « tu »."""
    low = word.lower()
    if low in IRR_IMP and low in ('pouvez', 'voulez', 'devez', 'savez', 'avez', 'êtes', 'faites', 'dites', 'prenez', 'venez',
                                   'revenez', 'reprenez', 'tenez', 'mettez', 'attendez', 'connaissez', 'voyez', 'recevez', 'suivez',
                                   'rejoignez', 'sentez', 'ressentez', 'courez', 'vivez', 'choisissez', 'interrompez', 'rendez',
                                   'perdez', 'descendez', 'répondez', 'dormez', 'servez', 'réduisez', 'conduisez', 'maintenez'):
        return IRR_IMP[low]
    if low.endswith('issez'):
        return low[:-5] + 'is'
    if low.endswith('ez'):
        return low[:-2] + 'es'
    return word


WORD = r"[A-Za-zÀ-ÿœŒ'’\-]+"


def convert(text: str) -> str:
    t = text
    # Impératif pronominal : « Installez-vous » -> « Installe-toi », « arrêtez-vous » -> « arrête-toi »
    # impératif seulement en tête de phrase (début, ou après . ; : — « ) ; sinon c'est une question inversée, traitée plus bas
    QUESTION = ('av', 'ê', 'pouv', 'voul', 'sav', 'dev')
    t = re.sub(r"(^|[.;:—«(,]\s*|\bet\s+|\bpuis\s+|\bou\s+|^\s+)([A-Za-zÀ-ÿ]+)ez-vous\b",
               lambda m: m.group(0) if m.group(2).lower().startswith(QUESTION) else m.group(1) + imperative(m.group(2) + 'ez') + '-toi', t)
    t = re.sub(r"\b(chez|pour|avec|sans|après|avant|selon|entre) vous\b", lambda m: m.group(1) + ' toi', t)
    t = re.sub(r"\b([Vv])ous-même\b", lambda m: 'Toi-même' if m.group(1) == 'V' else 'toi-même', t)
    t = re.sub(r"\b([A-Za-zÀ-ÿ]+)ez-le\b", lambda m: imperative(m.group(1) + 'ez') + '-le', t)
    t = re.sub(r"\b([A-Za-zÀ-ÿ]+)ez-la\b", lambda m: imperative(m.group(1) + 'ez') + '-la', t)
    t = re.sub(r"\b([A-Za-zÀ-ÿ]+)ez-les\b", lambda m: imperative(m.group(1) + 'ez') + '-les', t)
    t = re.sub(r"\b([A-Za-zÀ-ÿ]+)ez-y\b", lambda m: imperative(m.group(1) + 'ez') + 's-y' if not m.group(1).lower().endswith(('ss',)) else imperative(m.group(1) + 'ez') + '-y', t)
    t = re.sub(r"\b([A-Za-zÀ-ÿ]+)ez-en\b", lambda m: imperative(m.group(1) + 'ez') + 's-en', t)
    # « vous » sujet + verbe (avec une éventuelle négation ou un pronom intercalé)
    def subj(m):
        pre, mid, verb = m.group(1), m.group(2) or '', m.group(3)
        v = present(verb)
        mid2 = mid.replace("vous ", "te ").replace("vous", "te")
        pron = 'Tu' if pre == 'Vous' else 'tu'
        return f"{pron} {mid2}{v}"
    t = re.sub(r"\b(Vous|vous) ((?:ne |n['’]|y |en |l['’]|le |la |les |lui |leur |ne l['’]|ne le |ne la |ne les |vous )*)([A-Za-zÀ-ÿ]+(?:ez|tes))\b", subj, t)
    # « -vous » inversé : « Où nagez-vous » -> « Où nages-tu »
    t = re.sub(r"\b([A-Za-zÀ-ÿ]+(?:ez|tes))-vous\b", lambda m: present(m.group(1)) + '-tu', t)
    # possessifs
    t = re.sub(r"\b([Vv])os\b", lambda m: 'Tes' if m.group(1) == 'V' else 'tes', t)
    def poss(m):
        cap, nxt = m.group(1) == 'V', m.group(2)
        w = nxt.lower().strip("'’")
        if VOWEL.match(nxt):
            p = 'ton'
        elif w in FEMININE:
            p = 'ta'
        else:
            p = 'ton'
        return (p.capitalize() if cap else p) + ' ' + nxt
    t = re.sub(r"\b([Vv])otre (" + r"[A-Za-zÀ-ÿœ]+" + r")", poss, t)
    # pronom complément restant : « de vous acclimater » -> « de t'acclimater », « vous comparer » -> « te comparer »
    t = re.sub(r"\b([Vv])ous (?=[aeiouyhâàéèêëîïôöûüœ])", lambda m: "T’" if m.group(1) == 'V' else "t’", t)
    t = re.sub(r"\b([Vv])ous\b", lambda m: 'Te' if m.group(1) == 'V' else 'te', t)
    # « Faites » / « Dites » à l'impératif (hors « vous faites », déjà traité)
    t = re.sub(r"\b(Faites|faites|Dites|dites|Refaites|refaites)\b", lambda m: imperative(m.group(1)), t)
    # impératifs restants (mots en -ez)
    t = re.sub(r"\b([A-Za-zÀ-ÿ]{3,}ez)\b", lambda m: imperative(m.group(1)), t)
    return t


LITERAL = re.compile(r'"(?:[^"\\$]|\\.|\$(?!\{)|\$\{[^}]*\})*"')
TRIGGER = re.compile(r"\b([Vv]ous|[Vv]otre|[Vv]os|[Ff]aites|[Dd]ites)\b|\b(?!assez\b|chez\b|nez\b)[A-Za-zÀ-ÿ]{3,}ez\b")


def convert_literals(line: str) -> str:
    def rep(m):
        s = m.group(0)
        if not TRIGGER.search(s):
            return s
        # ne pas convertir l'intérieur des ${…}
        parts = re.split(r'(\$\{[^}]*\})', s)
        return ''.join(p if p.startswith('${') else convert(p) for p in parts)
    return LITERAL.sub(rep, line)
