"""Thèmes, motifs et voisins : la diversité de **ce que disent** les entrées, pas seulement d'où elles viennent
(EDITORIAL-2027 §12). Trois instruments, tous d'observation ; la décision reste éditoriale.

- **Thèmes** (amour, argent, bureaucratie, mort, nourriture…) : un lexique de racines sur le texte français, plusieurs
  thèmes par entrée. Il montre les territoires riches et les territoires vides du corpus.
- **Motifs** : des *idées* précises qui reviennent sous mille habits (« tomber puis se relever », « petit à petit »,
  « la douleur passe, la victoire reste »…), reconnues en français et en anglais. Un motif au-delà de son seuil est
  **saturé** : une nouvelle variante n'entre que si sa formulation le justifie (`Shard.add(…, motif_ok=True)`) — changer
  d'auteur, de pays ou de siècle ne suffit pas.
- **Voisins** : les entrées les plus proches par le vocabulaire (TF-IDF sur des racines), pour repérer un quasi-doublon
  d'idée que les motifs ne connaissent pas encore.

    python3 -I tools/editorial/themes.py "texte candidat"   # thèmes, motifs (avec leur effectif) et voisins
    python3 -I tools/editorial/themes.py --motifs           # effectif de chaque motif, exemples
"""
import collections
import math
import os
import re
import sys
import unicodedata

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import verify  # noqa: E402


def fold(s):
    """Minuscules sans accents, apostrophes et tirets unifiés."""
    s = unicodedata.normalize("NFD", (s or "").lower().replace("’", "'").replace("œ", "oe").replace("æ", "ae"))
    return "".join(ch for ch in s if not unicodedata.combining(ch))


# Thèmes : racines (début de mot), mots entiers (`$`) ou expressions (`_` pour l'espace), sur le texte français replié.
# Volontairement prudentes : un mot ambigu (« pouvoir », « été », « or », « mal », « sous », « pêche ») n'y figure pas.
_THEMES = {
    "amour": "amour amoureu t'aime m'aime l'aime aimee$ bien-aime baiser embrass mariage epous fiance coup_de_foudre",
    "désir et sexe": "desir sexe sexu sensu volupt caress nudite seins$ lit_conjugal",
    "amitié": "ami$ amis$ amie$ amies$ amitie camarad copain copine compagnon",
    "trahison": "trahi trahir trahison traitre perfid judas parjur",
    "famille": "famill pere$ peres$ mere$ meres$ papa maman fils$ fille$ filles$ frere soeur parents$ grand-mere grand-pere oncle tante cousin aieu ancetre",
    "enfance": "enfan bebe gamin gosse ecolier berceau jouet",
    "vieillesse": "vieil vieux$ vieill rides$ retraite cheveux_blancs grand_age",
    "mort et deuil": "mort mourir meurt$ meurent$ mourra mourant deuil sur_sa_tombe sur_ma_tombe tombeau cercueil funer cadavre enterr defunt trepas cimetiere",
    "solitude": "solitud isole$ isolee$ isolement tout_seul toute_seule seul_au_monde",
    "temps qui passe": "temps$ horloge siecle eternit sablier fugit",
    "mémoire et nostalgie": "souven memoire nostalg oubli autrefois jadis naguere",
    "argent": "argent riche$ riches$ richesse pauvre pauvrete dollar fortune payer paie$ paye$ dette banqu monnaie salaire acheter vendre achete vendu sou$ prix$ avare",
    "pouvoir et politique": "roi$ rois$ reine$ empereur tyran gouvern politi president ministre puissan prince regne couronne trone republique democrat dictat etat$ nation",
    "bureaucratie": "bureau administr fonctionnair formulaire paperass reglement guichet dossier tampon comite reunion procedure circulaire",
    "travail": "travail boulot metier ouvrier patron employe usine labeur besogne bosser corvee",
    "paresse et ennui": "paress ennui ennuy flemm oisiv sieste faineant ne_rien_faire canape",
    "ambition et succès": "ambition succes reussi reussite gloire celebr triomph",
    "échec": "echec echou faillite fiasco",
    "honte et ridicule": "honte honteu ridicul humili embarras rougir moquer moquerie",
    "peur": "peur crainte craindre craint$ effray terreur terrifi angoiss panique trouille frousse lache$ laches$ lachete",
    "colère et haine": "colere rage$ enrage furie furieu fureur haine hair$ hais$ hait$ enerv",
    "vengeance et pardon": "vengean venger vengeur pardon rancun represaille",
    "jalousie et envie": "jalou envie$ envieu convoit",
    "guerre": "guerre bataille soldat armee arme$ armes$ fusil epee canon$ tranchee regiment mitrailleu bombe guerrier",
    "paix": "paix$ paisibl treve",
    "survie": "surviv survie naufrag rescap",
    "voyage et exploration": "voyag explor horizon valise lointain etranger aventur expedition boussole carte_du_monde terre_inconnue",
    "sciences": "scien savant physique chimie atome theorie experiment laboratoire mathemat hypothes equation gravit evolution cellule",
    "cosmos": "etoile ciel$ cieux lune$ lunes$ soleil planete univers cosmos galaxie astronom",
    "bêtise": "stupid betise imbecil idiot sottise cretin abruti con$ cons$ connard andouille niais",
    "savoir et apprendre": "savoir apprend livre$ livres$ lire$ lecture etudi ignoran connaissance instruit",
    "folie": "fou$ folle fous$ folie demen insens cingl delire",
    "médecine et santé": "medec docteur malad sante hopital remede guerir medicament soign chirurg pharmac",
    "technique et machines": "machine ordinateur robot technolog telephone internet ecran electri moteur vapeur invention inventeur",
    "nature": "nature arbre foret fleur riviere fleuve montagne ocean vent$ vents$ pluie neige herbe jardin printemps hiver automne saison",
    "animaux": "chien chat$ chats$ cheval chevaux loup lion$ lions$ oiseau poisson singe ours$ vache cochon renard serpent ane$ anes$ mouton chevre cabri poule coq$ tigre elephant souris rat$ rats$ fourmi abeille aigle corbeau crapaud grenouille tortue lapin lievre boeuf canard",
    "ville": "ville$ villes$ rue$ rues$ metro$ immeuble paris londres new_york quartier voisin trottoir banlieue",
    "maison et foyer": "maison foyer$ chez_soi chez_moi toit$ cuisine$ porte$",
    "nuit": "nuit$ nuits$ obscur tenebre crepuscule minuit",
    "nourriture": "mange nourrit nourriture repas pain$ pains$ faim$ cuisin viande fromage soupe gateau dessert diner$ dejeun gourmand assiette fruit legume patate sucre beurre oeuf riz$",
    "alcool et ivresse": "vin$ vins$ biere alcool ivre$ ivress ivrogn whisky rhum saoul cuite$ bistrot cabaret buveur boire$",
    "sport et compétition": "sport match course$ courses$ courir coureur equipe joueur entraine champion medaille record stade ballon marathon boxe gymnase haltere velo$ nager natation ski$ tennis football rugby golf baseball arbitre",
    "corps": "corps$ muscl sang$ peau$ ventre jambe bras$ pied$ pieds$ visage poitrine sueur poumon squelette os$",
    "beauté": "beaute belle$ belles$ jolie joli$ laid$ laide laideur charme elegan",
    "douleur": "douleur souffr blessure plaie supplic tortur tourment",
    "religion et foi": "dieu$ dieux seigneur priere prier$ eglise ange$ anges$ diable demon enfer$ paradis saint$ sainte$ pretre moine croyan bouddha allah temple bible foi$",
    "vérité et mensonge": "verite mensonge menteur mentir illusion certitude doute$ douter hypocris",
    "rire et humour": "rire$ rires$ rit$ riant humour blague plaisant comique drole",
    "hasard et destin": "hasard chance$ destin fatalit providen loterie malchance coup_de_des",
    "risque et audace": "risque oser$ ose$ audace danger peril temerair",
    "joie et bonheur": "joie joyeu bonheur heureu fete$ fetes$ gaiete allegr plaisir rejou",
    "tristesse": "triste tristesse melancol larme pleur chagrin desespo spleen cafard",
    "émerveillement": "merveil emerveil mystere miracle etonn sublime",
    "orgueil et vanité": "orgueil vanit ego$ fierte fier$ fiere arrogan pretenti vantard modest humble humilit",
    "justice et crime": "justice juge$ juges$ tribunal loi$ lois$ crime criminel police prison voleur assassin meurtr coupable innocent avocat proces$",
    "liberté": "libert libre esclav chaine$ chaines$",
    "parole et silence": "parole parler mot$ mots$ silence bavard langue",
    "écriture et art": "ecrire ecrivain poete poesie roman$ romans$ peint artiste musique chanson chant$ danse theatre cinema film$ films$",
    "jeu": "jeu$ jeux$ jouer partie_de_cartes manette console",
    "quotidien et habitudes": "habitude routine quotidien lundi chaque_jour tous_les_jours reveil matin",
    "sommeil et rêve": "dormir dort$ sommeil reve$ reves$ rever cauchemar sieste",
    "mer": "mer$ mers$ ocean vague$ vagues$ marin$ marins$ bateau navire port$ plage ile$ iles$ naviguer",
    "école et transmission": "ecole maitre$ eleve professeur enseign lecon$ lecons$ examen disciple",
    "société et opinion": "opinion foule gens$ societe peuple public$ reputation regard_des_autres",
    "espoir": "espoir esper esperance",
    "persévérance et effort": "persever effort abandonn renonc tenir_bon patien endur obstin",
    "courage": "courage brave$ braves$ bravoure intrepid",
}


def _stem_rx(stem):
    whole = stem.endswith("$")
    stem = re.escape(stem.rstrip("$").replace("_", " "))
    return stem + (r"(?![a-z])" if whole else "")


THEMES = {name: re.compile(r"(?<![a-z])(?:" + "|".join(_stem_rx(s) for s in sorted(stems.split(), key=len, reverse=True)) + ")")
          for name, stems in _THEMES.items()}

# Motifs : idées précises, FR et EN. Le seuil est le nombre d'entrées au-delà duquel une nouvelle variante doit se justifier.
MOTIFS = {
    "tomber puis se relever": (r"(tomb|chut|a terre|a genoux|fall|fell|knock\w* down).{0,60}(relev|debout|get up|got up|rise|stand)|"
                               r"(relev|get up|rise).{0,40}(tomb|chut|fall)|sept fois|seven times|se relev|se remet\w* debout|get back up|got back up|"
                               r"knocked down|tombe pas du premier", 6),
    "ne jamais abandonner": (r"(n'|ne |jamais |pas |sans |refus\w* d')(pas )?(abandonn|renonc)|"
                             r"jeter l'eponge|baisser les bras|tenir bon|tiens bon|ne lach|n'arrete jamais|"
                             r"perseve|jamais ceder|ne nous lassons|continue\w* (de|a) |en continuant|ne jamais (se )?rendre|ne nous rendrons|"
                             r"never give up|don't give up|never quit|don't quit|give up|keep (going|moving|swimming)|hold on|"
                             r"throw in the towel|never surrender|not to yield|must go on", 12),
    "petit à petit": (r"petit a petit|peu a peu|goutte a goutte|goutte d.eau (qui )?creuse|gutta cavat|pas a pas|un pas apres|premier pas|mille lieues|grain par grain|\bbrique|"
                      r"little by little|step by step|drop by drop|first step|single step|thousand miles|one brick", 10),
    "souffrir pour réussir": (r"(douleur|souffr|sueur|mal).{0,60}(gagn|reuss|victoire|champion|plus fort|temporaire|passe)|"
                              r"(gagn|victoire|champion).{0,60}(douleur|souffr|sueur)|no pain|pain is temporary|"
                              r"(pain|suffer|sweat).{0,60}(win|champion|glory|forever|temporary)", 10),
    "travail plutôt que talent": (r"talent.{0,80}(travail|effort|discipline|sueur|perseverance|patience)|"
                                  r"(travail|effort|discipline).{0,80}talent|genie.{0,40}(sueur|transpiration|patience)|"
                                  r"(hard work|work|effort|discipline).{0,60}talent|talent.{0,60}(hard work|work|effort)|genius.{0,40}(perspiration|patience)", 8),
    "vivre le présent": (r"\b(le|au|du|l'instant) present\b|present moment|carpe|cueill.{0,20}jour|instant present|ici et maintenant|vivre.{0,20}(jour|moment|instant)|"
                         r"demain.{0,40}(n'existe|incertain|jamais)|\btoday\b.{0,40}\b(gift|present|only)|seize the day|the present|here and now", 10),
    "se connaître soi-même": (r"connais-toi|te connaitre|se connaitre|connaitre soi|connaissance de soi|ses limites|tes limites|"
                              r"know thyself|know yourself|your limits|self-knowledge", 8),
    "connaître son ennemi": (r"ennemi.{0,40}(connai|connu)|connai\w*.{0,40}ennemi|know (the|your|thy) enemy|enemy.{0,30}know", 5),
    "accepter la mort": (r"(mort|mourir|meurt).{0,60}(accept|craind|peur|pret|sourire|attend)|(peur|craind).{0,30}(mort|mourir)|"
                         r"memento mori|tous mourir|nous mourrons|(death|die|dying).{0,40}(fear|afraid|accept|ready)|(fear|afraid).{0,30}(death|die)", 10),
    "croire en soi": (r"croire en (soi|toi|vous)|crois en toi|confiance en (soi|toi|vous)|impossible n'est|rien n'est impossible|"
                      r"believe in yourself|believe you can|nothing is impossible|impossible is nothing", 8),
    "se maîtriser": (r"maitrise de soi|maitre de soi|se maitriser|garder (son|ton) calme|vaincre (soi|lui-meme|toi-meme|soi-meme)|"
                     r"victoire sur soi|colere.{0,40}(maitr|domin|vaincre)|conquer (yourself|himself|oneself)|master (yourself|himself|oneself)|"
                     r"self-control|self-mastery|control (your|his) (anger|temper|emotions)", 10),
    "le courage malgré la peur": (r"courage.{0,60}peur|peur.{0,60}courage|courage.{0,40}(fear|afraid)|(fear|afraid).{0,40}courage|brave.{0,40}(fear|afraid)", 8),
    "l'échec enseigne": (r"(echec|echou|erreur|defaite|chute).{0,60}(appren|lecon|enseign|maitre|reussite|debut|instruit)|"
                         r"(appren|lecon|maitre).{0,40}(echec|erreur)|on apprend.{0,40}(tombant|echou|erreur)|"
                         r"(fail|failure|mistake|defeat).{0,60}(learn|lesson|teach|success|begin)|(learn|teacher).{0,40}(failure|mistake)", 10),
    "le chemin plutôt que le but": (r"chemin.{0,60}(but|destination|arrivee)|voyage.{0,60}(destination|arriv)|(but|arrivee).{0,60}chemin|"
                                    r"journey.{0,60}(destination|arriv)|(destination|arriv).{0,60}journey|the way is", 6),
    "commencer maintenant": (r"(commenc|debut|se lancer|s'y mettre|demarr).{0,40}(maintenant|aujourd'hui|tout de suite|des a present|jamais trop tard)|"
                             r"(start|begin).{0,30}(now|today|where you are)|never too late|jamais trop tard", 6),
    "la patience": (r"patience|patiemment|attendre.{0,40}(fruit|mur|saison)", 14),
    "la répétition fait le maître": (r"repetition|forgeant|forgeron|practice makes|10[ ,.]?000 (heures|hours)|(entrain\w*|exerce\w*|pratique\w*|repete\w*) (tous les jours|chaque jour)|(train|practi[cs]e)\w* every day", 12),
    "l'adversité forge": (r"(ne (me |te |nous |vous )?tue pas).{0,40}fort|adversit|epreuve.{0,40}(forge|fort|grandi)|mer calme|"
                          r"(tempete|orage).{0,40}(marin|pilote|fort)|what doesn't kill|doesn't kill.{0,20}strong|smooth sea|"
                          r"(storm|hardship|adversity).{0,40}(strong|forge|sailor)", 8),
    "la vie est brève": (r"vie est (courte|breve)|brievete|le temps (fuit|passe|file)|fugit|life is (short|brief)|time flies", 8),
    "discipline et liberté": (r"discipline.{0,60}(liberte|libre|freedom)|(liberte|freedom).{0,60}discipline", 4),
}
MOTIFS = {k: (re.compile(p), n) for k, (p, n) in MOTIFS.items()}

_STOP = set(fold("""a à au aux avec ce ces cet cette c ça d de des du dans en et est être il ils elle elles je j l la le les leur leurs lui
ma mais me même mes moi mon n ne ni nos notre nous on ou où par pas pour qu que qui s sa se ses si son sont sur ta te tes toi ton tu un une
vos votre vous y plus moins tout tous toute toutes comme quand dont été était sont fait faire avoir a ont avait sera c'est n'est il y
the of and to in is it that you he she was for on are as with his her they i at be this have from or one had by not but what all were we
when your can said there an which do their if will up out so no my me him them than then its it's don't i'm""").split())


def _content_words(text):
    words = re.findall(r"[a-z]+", fold(text).replace("'", " "))
    return [w[:6] for w in words if w not in _STOP and len(w) > 2]


def entry_text(e):
    return " ".join(x for x in (e.get("t"), " ".join(e.get("tag") or []), e.get("ctx")) if x)


def themes_of(e):
    s = fold(entry_text(e))
    return sorted(name for name, rx in THEMES.items() if rx.search(s))


def motifs_of(text_fr, text_orig=None):
    s = fold(text_fr) + " || " + fold(text_orig or "")
    return sorted(name for name, (rx, _) in MOTIFS.items() if rx.search(s))


class Index:
    """Index du corpus : effectif des motifs, et voisins par TF-IDF de racines (texte français et original)."""

    def __init__(self, entries=None):
        self.entries = entries if entries is not None else [e for _, e in verify.corpus().values()]
        self.motif_members = collections.defaultdict(list)
        for e in self.entries:
            for m in motifs_of(e.get("t"), e.get("o")):
                self.motif_members[m].append(e["id"])
        self.docs = [collections.Counter(_content_words((e.get("t") or "") + " " + (e.get("o") or ""))) for e in self.entries]
        df = collections.Counter(w for d in self.docs for w in d)
        n = len(self.docs) or 1
        self.idf = {w: math.log((n + 1) / (c + 1)) + 1 for w, c in df.items()}
        self.vecs = [self._vec(d) for d in self.docs]
        self.post = collections.defaultdict(list)
        for i, v in enumerate(self.vecs):
            for w in v:
                self.post[w].append(i)

    def _vec(self, counter):
        v = {w: c * self.idf.get(w, math.log(len(self.docs) + 1) + 1) for w, c in counter.items()}
        norm = math.sqrt(sum(x * x for x in v.values())) or 1.0
        return {w: x / norm for w, x in v.items()}

    def add(self, e):
        self.entries.append(e)
        for m in motifs_of(e.get("t"), e.get("o")):
            self.motif_members[m].append(e["id"])
        v = self._vec(collections.Counter(_content_words((e.get("t") or "") + " " + (e.get("o") or ""))))
        self.vecs.append(v)
        for w in v:
            self.post[w].append(len(self.vecs) - 1)

    def neighbours(self, text, k=3, floor=0.3):
        q = self._vec(collections.Counter(_content_words(text)))
        scores = collections.Counter()
        for w, x in q.items():
            for i in self.post.get(w, ()):
                scores[i] += x * self.vecs[i][w]
        return [(round(s, 2), self.entries[i]["id"], self.entries[i].get("t", "")) for i, s in scores.most_common(k) if s >= floor]

    def saturated(self, text_fr, text_orig=None):
        """Motifs du texte déjà au-delà de leur seuil : [(motif, effectif, seuil)]."""
        out = []
        for m in motifs_of(text_fr, text_orig):
            n, limit = len(self.motif_members.get(m, ())), MOTIFS[m][1]
            if n >= limit:
                out.append((m, n, limit))
        return out


def main(argv):
    idx = Index()
    if "--motifs" in argv:
        for m, (rx, limit) in sorted(MOTIFS.items(), key=lambda kv: -len(idx.motif_members.get(kv[0], ()))):
            ids = idx.motif_members.get(m, [])
            flag = "SATURÉ" if len(ids) >= limit else ""
            print(f"{len(ids):4d} / {limit:<3d} {m:32s} {flag}  {', '.join(ids[:6])}")
        return 0
    text = " ".join(a for a in argv if not a.startswith("--"))
    print("thèmes :", ", ".join(themes_of({"t": text})) or "—")
    for m, n, limit in idx.saturated(text, text):
        print(f"MOTIF DÉJÀ TRÈS REPRÉSENTÉ : {m} ({n} entrées, seuil {limit})")
    for s, i, t in idx.neighbours(text, k=5):
        print(f"  {s:.2f} {i} — {t[:110]}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
