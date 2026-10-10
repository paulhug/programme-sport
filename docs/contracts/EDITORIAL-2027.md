# Contrat EDITORIAL-2027 — bibliothèque éditoriale (phrase du jour, titres de semaine)

> Branche `claude/v2-specialized-systems`, nouveau module pur Kotlin `:editorial-2027` (paquet
> `com.programmesport.editorial`), sans dépendance Android ; seule dépendance :
> `kotlinx-serialization-json` 1.9.0 (déjà utilisée par Work). HEAD Work observé : `fa68e0a`.
>
> Niveaux (loi IV) : codé, compilé, **testé localement** (14 tests). Corpus initial de **563
> entrées** relues une à une. Les attributions viennent de références connues et documentées ;
> **aucune source primaire n'a pu être ouverte depuis cet environnement** (Wikisource et les
> bibles en ligne sont refusés par la politique réseau). « Source précise » veut donc dire
> « référence précise indiquée », pas « vérifiée sur l'édition imprimée » : relecture à faire,
> voir §9. Rien n'est mesuré sur Galaxy.
>
> **Mise à jour 2026-10-10** : l'accès à Wikisource est ouvert. Les citations sont désormais
> vérifiées mot pour mot sur une révision précise (§11) : 141 nouvelles citations sourcées, et
> 75 entrées existantes confirmées, dont 4 corrigées.

## 1. Ce que la bibliothèque est, et n'est pas

Une phrase par jour, un titre par semaine, tirés d'un fonds **éclectique** : Bible et textes
spirituels, stoïciens, littérature, histoire, exploration et sciences, sport et combat,
bodybuilding, discours de motivation, cinéma, séries, animation, comics et BD, jeux vidéo,
musique, proverbes du monde, humour, absurde, et des textes écrits par Programme Sport.

Ce n'est pas une base « motivation sport » : sur un an simulé, moins de 40 % des phrases
viennent du sport, du combat, du militaire ou des discours de motivation (test
`aYearOfDailyPicksStaysVariedWithoutVisibleRepetition`). Une séance lourde peut tomber sur Dory,
une récupération sur un guerrier, un mardi sur « L'hiver vient ». **La raison d'un choix n'est
jamais affichée**, et l'API ne la renvoie pas : `pick()` rend une entrée, rien d'autre.

## 2. Provenance : la seule chose qui ne doit jamais être ambiguë

Chaque entrée a une **nature** (`EntryKind`) et une **fiabilité** (`Reliability`), affichées telles
quelles dans la fiche.

| Nature | Sens | Attribution affichée |
| --- | --- | --- |
| `REAL_QUOTE` (Citation) | propos réel d'une personne réelle | « Sénèque, Lettres à Lucilius, 1, 3 » |
| `FICTION_QUOTE` (Réplique) | réplique prononcée dans une œuvre | « Eddard Stark — Game of Thrones (2011) » |
| `SCRIPTURE` (Texte sacré) | verset, avec référence et traduction | « Ésaïe 6:8, trad. Louis Segond 1910 » |
| `PROVERB` (Proverbe) | sans auteur | « Proverbe japonais » |
| `ORIGINAL` (Phrase originale) | écrite par Programme Sport | « Programme Sport » (+ « — inspiration X » le cas échéant) |
| `FICTIONAL_DIALOGUE` (Dialogue fictif) | inventé « à la manière de » | « Dialogue fictif — inspiration Sicario » |

| Fiabilité | Sens | Effet |
| --- | --- | --- |
| `SOURCED` | référence précise : livre et chapitre, verset, épisode, discours daté | — |
| `ATTRIBUTED` | attribution courante et constante, source primaire non localisée | — |
| `UNCERTAIN` | apocryphe, déformée ou disputée | « (attribution incertaine) » ajouté **partout** où l'attribution s'affiche ; la fiche explique d'où vient le doute |
| `ORIGINAL` | texte de Programme Sport | réservée aux textes inventés |

Les apocryphes célèbres sont **gardés et signalés** plutôt que retirés : « Le succès n'est pas
définitif… » (Churchill, jamais trouvée dans ses écrits), « Et pourtant elle tourne » (apparue en
1757), l'annonce de Shackleton (jamais retrouvée), « Mieux vaut se taire… » (1906, Maurice
Switzer, pas Lincoln). Une formule populaire déformée renvoie au texte réel : « Impossible n'est
pas français » → la lettre de Napoléon à Lemarois ; « aucun plan ne survit… » → Moltke, 1871.

Source primaire et réemploi sont distingués : Ésaïe 6:8 a sa fiche (texte, traduction, contexte),
la réplique de Boyd « Bible » Swan dans *Fury* a la sienne, qui y renvoie. Même chose pour
Tennyson dans *Skyfall*, Dylan Thomas dans *Interstellar*, Horace dans *Le Cercle des poètes
disparus*, Plutarque dans *300*, Nietzsche chez Kanye West.

### Règles vérifiées par `EditorialCorpus.validate()` (test `corpusIsCleanAndCoversEveryCategory`)

- identifiant unique et stable (minuscules, chiffres, tirets) ; l'historique et les favoris s'y
  réfèrent, il n'est **jamais réattribué** ;
- œuvre protégée (`SHORT_EXCERPT`) : **45 mots au plus**, une réplique, jamais une scène ;
- texte non français : original obligatoire (sauf texte inventé) et traducteur indiqué ;
- texte inventé : fiabilité `ORIGINAL`, usage `OWN`, **ni auteur ni personnage ni œuvre réels** ;
  un dialogue fictif **déclare son inspiration** ;
- réplique : œuvre et personnage ; citation : auteur ; verset : référence ;
- « source précise » sans source ni œuvre refusée ; catégorie et ton obligatoires ;
- titre de semaine : 8 mots au plus, jamais « Rise. Grind. Conquer. Repeat. » ni ses cousins ;
- phrase du jour : 420 caractères au plus ; une entrée sert au moins à l'un des deux usages.

Le test `inventedTextIsNeverPresentedAsAQuote` vérifie en plus que **tout langage cru vient
d'une œuvre réelle** (South Park, *La Classe américaine*, *Seul sur Mars*) : aucun texte choquant
n'est inventé et prêté à une œuvre. Le cru est filtrable (`DayContext.allowCrude`).

## 3. Format et architecture (prête pour 10 000+)

- **JSONL** à clés courtes, une entrée par ligne, un fichier par grand thème
  (`resources/editorial/<thème>.jsonl`, liste ordonnée dans `shards.txt`, lignes `//` = commentaires).
  Un ajout, une correction ou un retrait se relit en une ligne de diff.
- 563 entrées = 248 Ko non compressés ; 10 000 entrées ≈ 4,5 Mo (compressées dans l'APK).
- Chargement paresseux unique (`EditorialCorpus.default`), à faire hors fil principal côté Android.
- Recherche : index inversé construit une fois, normalisations mémorisées.

| Clé | Champ | Clé | Champ |
| --- | --- | --- | --- |
| `id` | identifiant stable | `u` | univers (Batman, Star Wars, Bible, Stoïcisme…) |
| `t` | texte affiché (français) | `cat` | catégories (27) |
| `o` | texte original | `tone` | tons (14), le premier est le ton principal |
| `l` | langue de l'original | `tag` | mots-clés libres |
| `k` | nature | `tr` | traducteur |
| `r` | fiabilité | `src` | référence précise |
| `a` | auteur réel | `ctx` | contexte (résumé de scène pour une œuvre protégée) |
| `c` | personnage | `insp` | inspiration d'un texte inventé |
| `w` | œuvre `{title, year, medium, by}` | `use` | `SHORT_EXCERPT` / `PUBLIC_DOMAIN` / `OWN` |
| `wk` | peut être titre de semaine | `d` | peut être phrase du jour (défaut oui) |
| `crude` | langage cru d'origine | | |

### Corpus initial

| Fichier | Entrées | Titres possibles | Cru |
| --- | ---: | ---: | ---: |
| `scripture.jsonl` (Bible Segond 1910, Gita, Dhammapada, Tao, zen) | 25 | 0 | 0 |
| `philosophy.jsonl` (Sénèque, Marc Aurèle, Épictète, Confucius, Nietzsche, Pascal, Camus, Watts…) | 37 | 6 | 0 |
| `literature.jsonl` (Corneille, La Fontaine, Hugo, Kipling, Tolkien, Herbert, Hemingway…) | 23 | 6 | 0 |
| `history.jsonl` (César, Léonidas, Sun Tzu, Napoléon, Churchill, de Gaulle, Shackleton, Feynman, Sagan…) | 46 | 8 | 0 |
| `sport.jsonl` (Eric Thomas, Crawford, Ali, Tyson, Kobe, Jordan, Billie Jean King, Goggins, Arnold, Coleman, Hallyday au Dakar, JCVD…) | 54 | 10 | 0 |
| `screen.jsonl` (trilogie Batman, Sicario, Fury, The Wire, Peaky Blinders, GoT, Succession, Gomorra, Mr. Robot, Bourne, Bond, Troie, OSS 117, Kaamelott, Audiard, South Park, Pixar, Ghibli, True Detective, The Bear, Top Gun, Whiplash…) | 134 | 49 | 4 |
| `franchises.jsonl` (Marvel, WandaVision, X-Men, Invincible, Star Wars, Andor, Seigneur des anneaux, Watchmen, Astérix, Tintin…) | 39 | 15 | 0 |
| `games.jsonl` (Fallout, Zelda, Mario, Portal, BioShock, Dark Souls, Metal Gear, Half-Life, God of War, Skyrim…) | 30 | 16 | 0 |
| `proverbs.jsonl` (japonais, chinois, coréen, latin, grec, persan, swahili, nordique…) | 32 | 21 | 0 |
| `humor.jsonl` (Pierre Dac, Desproges, Allais, Renard, Vialatte, Wilde, Twain, Douglas Adams, Monty Python…) | 26 | 7 | 0 |
| `music.jsonl` (une ligne au plus : Eminem, Daft Punk, Queen, Piaf, IAM, Orelsan…) | 12 | 7 | 0 |
| `originals.jsonl` (45 phrases, 40 titres, 20 dialogues fictifs) | 105 | 41 | 0 |
| **Total** | **563** | **186** | **4** |

Natures : 214 répliques, 186 citations, 85 textes originaux, 34 proverbes, 24 versets, 20
dialogues fictifs. Fiabilité : 329 références précises, 105 attributions courantes, **24
incertaines signalées**, 105 textes originaux. 20 langues d'origine (dont latin, grec ancien,
chinois, japonais, persan, sanskrit, pali, napolitain). Toutes les catégories et tous les tons
sont représentés (testé).

Les exemples du mandat sont présents avec leur vraie nature : Ésaïe 6:8 et sa reprise dans
*Fury*, Eric Thomas (« …until it's time to do what beasts do »), Terence Crawford, Johnny
Hallyday au Dakar, « Winter is coming », Vision (« What is grief, if not love persevering? »),
les deux dialogues fictifs (Sicario, thriller), Dory, et une phrase « inspiration Invincible
(Thragg) » marquée dialogue fictif — aucune réplique de Thragg n'a été retenue faute
d'attribution sûre. Makaveli Motivation est une **source de découverte**, jamais un auteur : les
discours qu'on y entend sont attribués à leurs orateurs.

## 4. Phrase du jour (`DailySelector`)

- **Déterministe** pour un jour et un historique donnés : rouvrir l'application montre la même
  phrase ; enregistrer deux fois le même jour ne double pas l'historique.
- **Presque aléatoire** : tirage pondéré, graine dérivée du jour (`salt` pour varier d'un
  appareil à l'autre si on le souhaite).
- **Règles d'alternance** (`SelectionRules`, valeurs par défaut) : pas de répétition avant 365
  jours ; même personne pas avant 10 jours, même œuvre pas avant 7, même univers pas avant 4 ;
  jamais trois jours de suite du même ton principal ; au plus 3 phrases « motivation » sur 14
  jours et 1 « militaire » sur 7. Les règles se relâchent, de la moins importante à la plus
  importante, seulement si plus rien ne passe (petit corpus, filtres) ; corpus épuisé → la moins
  récemment vue.
- **Contexte léger** (`DayContext`) : une journée lourde rend un peu plus probables les tons
  guerrier/motivant/sombre (×1,35), une récupération les tons contemplatif/mélancolique/
  philosophique/tendre. Mesuré sur 4 × 200 jours : la part de ces tons monte, sans dépasser 75 %
  (test `contextNudgesButNeverGoverns`).
- Répartition sur 10 ans simulés **fidèle au corpus** (nature, ton, fiabilité à ±1 point) :
  `tools/v2/harness.sh run com.programmesport.editorial.EditorialStats`.

## 5. Titre de semaine (`WeekTitleSelector`)

Stable du lundi au dimanche, jamais deux fois en 52 semaines, jamais deux semaines de suite du
même ton principal ni du même univers. 186 candidats : textes originaux (« Silence, on pousse »,
« Mode avion », « Semaine sans titre », « La patience des pierres »), répliques (« L'hiver vient »,
« Pas tout à fait mon tempo »), proverbes (« Tomber sept fois, se relever huit »), citations
(« Les conquérants de l'inutile »). Aucun lien affiché avec le programme.

## 6. Historique, favoris, recherche, fiche

- **Historique** : toute phrase affichée y entre (`show()` enregistre), favori ou non, avec jour,
  semaine ISO, emplacement (jour / semaine) et programme suivi ce jour-là.
  `EditorialHistory.items(store, corpus, sort, slot)` trie par date (récent/ancien), auteur ou
  œuvre. Une entrée **retirée** du corpus par une mise à jour reste listée (`Item.entry == null`,
  `retired`) : l'écran dit « phrase retirée de la bibliothèque », jamais une autre phrase à sa place,
  jamais un trou silencieux ; tri par auteur/œuvre : en fin de liste.
- **Favoris** : `setFavorite(id, on, at)` instantané et idempotent ; `EditorialHistory.favorites`
  liste du plus récent au plus ancien, entrées retirées comprises (`FavoriteItem.retired`).
- **Recherche** (`EditorialSearch`) : mots (ET), préfixe sur le dernier mot (pendant la frappe),
  sans accents ni casse, texte français **et** original, `"expression exacte"`, filtres
  `auteur:`, `perso:`, `oeuvre:`, `univers:`, `cat:`, `ton:`, `langue:`, `type:`, `tag:` ; portée
  bibliothèque, historique (avec intervalle de dates) ou favoris.
  Ex. `univers:"star wars" peur`, `type:proverbe langue:ja`, `ton:absurde`.
- **Fiche** (`QuoteSheet`) : texte, original, traduction, auteur, personnage, œuvre et année,
  nature, fiabilité, régime d'usage, référence, contexte, inspiration, favori, jours d'affichage.
  **Copier/partager** donne toujours la phrase **avec** son attribution complète (et l'original),
  jamais la phrase seule : un dialogue fictif partagé reste « Dialogue fictif — inspiration … ».

## 7. Performance (JVM de développement, pas un téléphone)

Corpus synthétique de 10 000 entrées : index + première requête 530 ms (une fois, hors fil
principal), requête suivante 4,8 ms, tirage du jour 5,2 ms. La première version de la recherche
prenait 59 ms par requête filtrée ; la normalisation mémorisée l'a divisée par 12. **À mesurer
sur Galaxy par Work** : chargement du corpus embarqué et construction de l'index.

## 8. Raccords Work (Android natif, persistance chiffrée)

Depuis Work `57467b9` (fusionné dans la branche Claude le 2026-10-09), la persistance est **durable** :
kinds de journal `editorial_shown` / `editorial_favorite` (format 1, Room 18 inchangé),
`EditorialPersonalStore` suspend, `JournalEditorialPersonalStore` hors fil principal, export,
restauration et effacement raccordés ([WORK-EDITORIAL-PERSISTENCE-2027](WORK-EDITORIAL-PERSISTENCE-2027.md)).

| Sujet | Décision Claude (2026-10-09) |
| --- | --- |
| Chemin produit | `ClaudeEditorialBinding.select` : les sélecteurs inchangés **choisissent** (`pick`), le journal **engage** (`commit`) et renvoie la sélection gagnante ; l'écran montre toujours la gagnante. `show()`/`record()` restent la sémantique de référence des tests et du prototype (un seul écrivain) ; l'interface `EditorialStore` n'est pas modifiée, pour ne pas casser les raccords de Work. |
| Lecture | `ClaudeEditorialSnapshot` : instantané immuable (`history`, `favorites`) ; toute mutation passe par le binding suspend. Fiche (`QuoteSheet`) et favoris calculés hors fil principal. |
| Stockage intérimaire | **arrêté** : `EditorialPreferencesStore` supprimé ; `EditorialInterimMigration` (Work) importe une éventuelle copie avant tout chargement. Aucun APK n'a porté l'intérim. |
| Référence retirée | jamais substituée (Work) ; Aujourd'hui l'indique sur la page du jour concerné (« La phrase montrée ce jour-là a depuis été retirée de la bibliothèque »), sans message répété ; historique et favoris la listent comme retirée (§6). |
| Titre de semaine | unicité par semaine ISO, date du premier affichage conservée ; pas de titres simultanés par programme. |
| Préférences | `DayContext(effort, programId, allowCrude)` : contexte neutre pour l'instant ; réglage « langage cru » à exposer (par défaut : oui, filtrable). |
| Partage | `QuoteSheet.shareText` ; intent de partage Android, copie presse-papiers (branchés). |

Le module ne lit ni n'envoie aucune donnée personnelle ; il n'a pas de dépendance réseau.

## 9. Limites connues et suite

1. **Relecture des sources primaires** : faite pour 75 entrées du domaine public (§11) ; restent
   celles que Wikisource ne porte pas (Nietzsche, Kierkegaard, Plutarque, discours modernes,
   presse) et toutes les répliques d'œuvres protégées (films, séries, jeux), qui n'ont pas de texte
   libre à confronter.
2. **Traductions** : toutes sont de Programme Sport (pas les doublages ni les traductions
   publiées, qui sont des œuvres à part entière), sauf la Bible (Segond 1910, domaine public).
3. **Vers 10 000** : même format, nouveaux fichiers par thème ; chaque lot passe `validate()` et
   le test d'un an simulé. Les règles d'alternance sont déjà dimensionnées pour un grand corpus ;
   la recherche aussi (§7).
4. Les répliques retenues sont celles dont l'attribution est sûre ; plusieurs univers demandés
   (Thragg, Conquest, Dune 2021/2024) restent minces pour cette raison plutôt que d'être remplis
   d'approximations.

## 10. Fichiers

- `editorial-2027/src/main/kotlin/com/programmesport/editorial/` : `EditorialModel.kt` (schéma,
  provenance, attribution), `EditorialCorpus.kt` (chargement, validation, `EditorialStore`),
  `EditorialSelector.kt` (phrase du jour, titre de semaine), `EditorialSearch.kt` (recherche,
  fiche, historique).
- `editorial-2027/src/main/resources/editorial/` : `shards.txt` et les fichiers JSONL (dont
  `sourced-moralistes.jsonl`, `sourced-philosophes.jsonl`).
- `tools/editorial/` : `wikisource.py` (lecture et correspondance), `verify.py` (rejeu),
  `verified.jsonl` (manifeste : entrée, page, révision, niveau, date).
- `editorial-2027/src/test/kotlin/com/programmesport/editorial/` : `EditorialTest.kt` (14 tests),
  `SourcedEntriesTest.kt` (lien corpus ↔ manifeste, sans réseau),
  `EditorialPreview.kt` (aperçu de quatre semaines, statistiques sur dix ans).

## 11. Sources vérifiées (Wikisource, 2026-10-10)

**Méthode.** `tools/editorial/wikisource.py` lit la page **rendue** (API `parse`, parce que les
textes sont transclus des pages scannées), sur une **révision épinglée** ; notes de l'éditeur,
en-têtes et texte caché (numéros de vers, répliques d'alignement) sont exclus, pour qu'une note
citant un autre auteur ne « vérifie » jamais une citation. Une citation n'entre au corpus que si
elle est retrouvée, avec l'un de ces niveaux, consignés par entrée dans `tools/editorial/verified.jsonl` :

| Niveau | Sens | Nombre |
| --- | --- | ---: |
| `exact` | même texte après normalisation typographique (apostrophes, guillemets, espaces, s long) | 151 |
| `mots` | mêmes mots dans le même ordre ; ponctuation et majuscules de vers ignorées | 50 |
| `mots, orthographe modernisée` | règles étroites et nommées : oi/oî → ai/aî (hors mots où « oi » est correct), -ans/-ens → -ants/-ents, tems → temps, sçay → sais | 10 |
| `mots, graphie latine` | longues/brèves, u/v et i/j confondus (conventions d'édition latines) | 2 |
| `lettres, espaces de la source manquants` | dernier recours, dit comme tel : la transcription colle deux mots (« τὸεὐδαιμόνως ») | 3 |

Une coupure se marque « […] » ; chaque segment est vérifié, et dans l'ordre. La vérification se
rejoue : `python3 -I tools/editorial/verify.py` (réseau, cache local) ; `--offline` pour la seule
cohérence ; `SourcedEntriesTest` garde le lien corpus ↔ manifeste sans réseau. L'agent HTTP se
nomme et donne le dépôt comme contact (politique Wikimedia), une requête toutes les 2 s,
`Retry-After` respecté.

**Nouveaux fragments.** `sourced-moralistes.jsonl` (96 : La Rochefoucauld 28, Vauvenargues 28,
Chamfort 19, La Bruyère 21) et `sourced-philosophes.jsonl` (45 : Pascal 15, Rousseau *Émile* 17,
Montaigne 8 dans l'orthographe de l'édition de Bordeaux, dite en contexte, Descartes 5). Choisis
pour le sujet (corps, effort, régularité, patience, repos, allure) sans dose ni promesse : trois
lignes de Rousseau à portée médicale (« la tempérance et le travail sont les deux vrais
médecins »…) et une qui peut blesser (« un corps débile affaiblit l'âme ») sont écartées, même
vérifiées.

**Audit de l'existant (75 confirmées).** Corneille, Molière, La Fontaine (éd. 1874), Boileau,
Voltaire, Hugo, Rimbaud, Baudelaire, Proust, Pascal, Montaigne, Pasteur, Danton, Rabelais, les 20
versets (Segond 1910), Sénèque, Horace, Juvénal, Ovide, Virgile, Végèce, Suétone, Spinoza,
Henley, Kipling, Tennyson, Wilde, Twain, Lincoln, Roosevelt, Kennedy, Confucius, Sun Tzu,
Lao-tseu, Marc Aurèle, Épictète. **Corrections, mêmes identifiants** (historique et favoris
intacts) :
- `marc-aurele-obstacle` : le grec stocké n'était **pas** de Marc Aurèle (rétroversion de la
  paraphrase moderne « ce qui se dresse sur le chemin devient le chemin ») ; remplacé par la
  phrase réelle (V, 20) et une traduction fidèle, la paraphrase dite en contexte.
- `rabelais-appetit` : réplique d'un buveur qui prête la formule à « Angest on Mans » (Gargantua,
  chap. 5) ; l'ancien contexte inversait la suite (« la soif s'en va en buvant »).
- `seneque-tempus` : vocatif « Lucili » rétabli dans l'original.
- `souvorov-ucheniye` : la maxime n'est pas dans *Наука побеждать* ; la référence ne l'y rattache
  plus (attribution courante, inchangée).
- `pasteur-hasard` : discours prononcé à Douai (installation de la faculté des sciences de Lille).

**Non vérifiables ici** : Suétone, Auguste 25 (le grec y est translittéré), Nietzsche, Moltke,
Kierkegaard, Héraclite, Plutarque, Jules Renard, discours et presse modernes. Elles gardent leur
niveau affiché ; aucune n'est présentée comme vérifiée.

## 12. Expansion 2027 : outillage, preuves, diversité (depuis 2026-10-10)

**Doctrine.** La bibliothèque vise 10 000+ entrées **de qualité** — un minimum d'ambition, jamais un
plafond, jamais un quota. Les noms cités par le propriétaire sont des exemples ; l'essentiel vient de
la curation. La facilité d'accès d'une source ne fait jamais la personnalité du corpus : une famille
qui domine parce qu'elle était facile à vérifier s'arrête là.

**Registre des sources** : `tools/editorial/sources.json` (domaine, primaire/secondaire, types,
régime de droits, méthode, cadence, agent). Wikisource et les sites institutionnels sont des sources
primaires ; **Wikiquote est une transcription secondaire** (preuve marquée `secondary: true`, sections
« Disputed », « Misattributed », « Attributed », « Quotes about » jamais retenues). Une preuve web
n'est acceptée que si son domaine est inscrit au registre (`build.py` la refuse, `verify.py` la
signale) ; elle porte `secondary: true` quand le registre dit la source secondaire. Quote
Investigator est une preuve **secondaire** : elle établit seulement que la formule figure dans
l'enquête ; la conclusion de l'enquête décide de la fiabilité (formule retrouvée chez l'auteur →
`SOURCED`, première trace de seconde main → `ATTRIBUTED`, attribution démentie ou non tranchée →
`UNCERTAIN`, histoire de la formule dans `ctx`). Les transcriptions tierces de séries et de films
(registre) vérifient une réplique courte, jamais le personnage, qui vient de la scène. Un texte
signé par un athlète dans le média qu'il a choisi (The Players' Tribune) est une source primaire ; une
parole qu'il y rapporte (sa mère, un entraîneur, un coéquipier) reste `ATTRIBUTED` à son auteur. Les
transcriptions de discours établies d'après l'enregistrement (American Rhetoric) sont secondaires, comme les
parties commentées de jeux vidéo archivées (lparchive.org), où seule une réplique connue du jeu est vérifiée,
jamais le commentaire du joueur. Gutenberg
seulement par son miroir officiel, un fichier par livre, en cache. Aucun fournisseur n'est un point
de blocage : quand Wikimedia répond 429, la récolte passe à d'autres familles de sources.

**Manifeste v2** (`tools/editorial/verified.jsonl`) : pour chaque champ vérifié — identifiant, `src`,
`wiki`/`page`/`revid` (Wikimedia), `url`, `sha256` du texte extrait de la source, `excerpt` (le
passage de la source qui a vérifié le texte), `lang`, `level` (normalisation, tableau du §11),
`checked`, et pour Wikiquote la section et la référence donnée. `verify.py --offline` rejoue sans
réseau : chaque texte doit se retrouver dans son extrait consigné au même niveau ; sans `--offline`,
la source épinglée est relue et une empreinte changée est signalée. `build.py` (classe `Shard`)
n'écrit une entrée prouvée qu'après sa vérification.

**Gardes de droits** (`EditorialCorpus.validate`) : par œuvre protégée, au plus 15 extraits et
400 mots au total ; une chanson protégée, un seul fragment de 15 mots au plus ; une réplique, 45 mots
au plus (§2).

**Métadonnées d'observation** : `y` (année du propos, approximative ; sinon celle de l'œuvre) et `geo`
(aire d'origine, code ISO 3166-1). Elles ne sont jamais affichées seules et ne gouvernent aucune
sélection ; elles nourrissent le **rapport de diversité** `docs/generated/editorial/DIVERSITY.md`
(`python3 -I tools/editorial/diversity.py`) : nature, fiabilité, preuve, registre, ton, langue,
époque, aire, continent, média, auteurs/personnages/œuvres/univers les plus présents. Il décrit,
il ne fixe aucune cible.

**Sélection à grande échelle** : un registre (catégorie principale) ne revient pas deux jours de
suite, et chaque entrée pèse 1/√(taille de son registre) dans le tirage — une famille abondante ne
domine pas l'année en proportion de sa taille. Toujours sans explication affichée.

**Audit en place** : `build.amend(id, changements, preuve)` corrige, surclasse ou rétrograde une entrée
existante sans changer son identifiant ni sa place ; un champ vérifié ne change jamais sans nouvelle
preuve, et `drop_proofs` retire les preuves d'une entrée rétrogradée.

**Écritures et éditions** : la comparaison ignore ce qui n'est pas du texte — appels de note « [2] »,
numéros de page « {44} » des éditions Gutenberg, tatwil arabe — et, au niveau « mots » seulement, les
voyelles facultatives de l'arabe et de l'hébreu, comme la casse. Un vers dont la source colle les
hémistiches est vérifié au niveau « lettres ».

**Proverbes** : seulement depuis un recueil daté et nommé (Hearn 1885 pour les créoles, Bohn 1857 pour
sept langues d'Europe, page de l'index quand elle existe) ; l'original est celui du recueil, graphie
d'époque comprise, et la langue ou le lieu sont ceux que donne le recueil. Une origine inconnue est dite
inconnue.

**Traductions de traductions** : un texte connu par une traduction ancienne (Ptahhotep par Gunn, Kabir
par Tagore) garde en `o` le texte de cette traduction, et `tr` le dit : « Programme Sport, d'après la
traduction anglaise de… ». L'année `y` d'un texte ancien est approximative et ne sert qu'au rapport.

**Récolte en lot** (`tools/editorial/harvest.py`, depuis la reprise du 2026-10-10) : une source (page Wikiquote d'une
œuvre, d'une personne ou d'un **thème**, page Wikisource, livre Gutenberg, fichier du registre) est lue une fois et
découpée en candidats numérotés ; ceux déjà au corpus, trop longs ou en section douteuse sont écartés d'office, les
autres s'affichent avec leurs signaux (motif saturé, voisin proche). Le curateur choisit ; `Batch.pick` reprend
l'original **tel que la source le donne**, déduit la référence, l'année et la fiabilité (référence précise → SOURCED,
« as quoted in » → ATTRIBUTED), et la preuve est la source même dont le candidat vient : plus d'enquête au cas par cas.
Un dialogue est repris ligne à ligne, dans l'ordre de la page ; un texte français l'est sous sa forme d'origine, noms
des personnages compris. Chaque lot est consigné dans `harvested.jsonl` (source, révision, candidats, retenus, écartés).

**Diversité de fond** (`tools/editorial/themes.py`) : changer d'auteur, de pays ou de siècle ne fait pas une idée
nouvelle. Trois instruments : les **thèmes** (lexique de racines sur le texte français : amour, argent, bureaucratie,
mort, nourriture…), les **motifs** (idées précises qui reviennent sous mille habits : « tomber puis se relever »,
« petit à petit », « ne jamais abandonner »…, reconnus en français et en anglais, chacun avec un seuil) et les
**voisins** (TF-IDF de racines). `Shard.add` refuse une entrée dont un motif est saturé, sauf décision explicite
(`motif_ok`) quand la formulation le mérite, par exemple une phrase qui *retourne* le motif (« Patience : forme
mineure du désespoir, déguisée en vertu »). Le rapport de diversité montre désormais thèmes, motifs, tons, degré de
sérieux, fonction de la phrase, forme (leçon ou non) et culture d'origine. Avant l'écriture, `Shard` vérifie aussi les
énumérations du modèle (catégorie, ton, nature, fiabilité, usage, média), la présence du texte et de l'original, et la
garde de droits par œuvre protégée.

## 13. Pause de la collecte massive (décision du propriétaire, 2026-10-10)

La collecte massive est **en pause** à 3 622 entrées : la priorité de Claude passe à l'application
(Experience 2027). Rien n'est supprimé ; contrats, gardes, outillage et manifeste restent en vigueur.

**Work 2** (dépôt privé `paulhug/programme-sport-editorial-collecte`) constitue une **réserve de
candidats** documentés. Elle n'est ni un corpus approuvé ni une source de preuve : à la reprise,
Claude y choisit des candidats, revérifie chacun à sa source primaire quand elle est accessible
(sinon la preuve reste secondaire et le dit), corrige attribution et traduction, et l'intègre par
`build.py` sous les mêmes gardes. Aucune intégration automatique, aucun lot accepté en bloc ; une
référence seulement trouvée ou suggérée n'est jamais présentée comme vérifiée.

**Pistes laissées ouvertes** (non engagées) : bande dessinée et manga, chansons françaises (fragments
courts), entretiens, Hafez et Kabir, séries encore absentes, essais The Players' Tribune restants ;
audit des 19 entrées en attente de relecture Wikiquote. Domaines sous-représentés au rapport de
diversité : `COMIC`, `INTERVIEW`, `SONG`, aires hors Europe et Amérique du Nord.
