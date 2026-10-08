# Plateforme 2027 — lot Work n°3 : preuves locales

Base Work local/distant **2a8ad9ff830b7c14f4a543f04182897f2d95e2f2**, workspace propre
à la reprise ; lot 2 conservé. `git fetch origin` essayé d'abord : authentification native
absente, refs/commits/arbre réel lus via la connexion GitHub autorisée. Aucun reset, perte de
travail, écriture Claude, fusion Experience, gate complet, APK ou Release.

Claude observé au début et à mi-lot :
**be496c88fc0a6d2fd4d3f16acb6169a0d58a9f39**. Depuis l'alignement `98708d2` :
`3e4d3e31bef06978d6ee45efd4a81192e58197e0` ajoute Editorial, puis `be496c8` fusionne
Work `2a8ad9f` dans Claude. Les 15 commits Work dans le compare sont déjà acquis : seulement
deux nouveaux commits first-parent Claude. Contrat Editorial et alignement relus ; Anatomy /
Exercise relus pour budget. Les **89 blobs des cinq modules précédents sont identiques**.
Snapshot exact : 21 nouveaux blobs Editorial + 89 anciens + 20 contrats = **130 blobs vérifiés**,
tree `7e894b8578e3b63ebaa8531a45253f5ce94b3360`, arbre API récursif non tronqué (2 321 entrées).
Aucun corpus réel copié dans Work ; les modules restent uniquement inclus par init de test.

**Avancée pendant la consolidation :** `125f1e0c970a0e7105e26ba723cdece47fa11ed1`, parent
be496c8, ajoute `experience-2027`, Today Compose et `NativeDrawOps`. Contrat TODAY,
modifications Editorial/alignement et frontières Android relus. Snapshot final : **147 blobs**,
21 contrats, sept modules connus, quatre sources Android Today et deux configs ; tree
`c336a1c1b22dab73e27d284220ada3d027a42fa8`, 2 352 entrées non tronquées. Les sources Editorial,
Anatomy/Exercise/map/nav/safety restent identiques : leurs mesures ne sont pas relancées.
14 nouveaux tests Experience verts contre Work. Quatre sources exactes Claude remplacent
temporairement leurs équivalents dans un overlay externe de 122 fichiers Kotlin main Work :
`compileDebugKotlin` vert, aucune correction Claude, fusion, modification du produit ou APK.
Cette preuve est une compilation **Work + frontière Today**, pas toute la branche Claude ni
une suite UI complète. Le contrat Claude mentionne CI/full Robolectric ; le mandat de ce lot
les exclut, et la compilation locale apporte la preuve ciblée disponible.
Une probe séparée rejoue le **nouveau NativeDrawOps exact**, face/dos du développé couché,
deux thèmes, 162 ops, bitmap 360×438 = 630 720 octets. Médianes des trois replays chauds :
8,59 ms clair / 4,58 ms sombre. Première compilation 3 493,6 ms puis 15,3 ms sur l'autre thème :
la première peut comprendre instrumentation/initialisation JNI-Skia du banc ; pas un coût
isolé du renderer ni un cold start Android/Galaxy. Aucune scène/path non fini injecté : la
garde dimensions/bounds de ce nouveau pont reste à préparer à l'intégration. [Mesure](evidence/platform-2027-lot3/today-native.json).

## Editorial : taille, recherche, allocation

Fixture générée OWN, explicitement SYNTHETIC, 10 000 puis 25 000 entrées ; aucun extrait
protégé multiplié. Exactitude de tous champs après JSONL, recherche français/anglais,
accents décomposés, œ/æ, apostrophes droites/typographiques, Unicode 東京, auteur/personnage/
œuvre/catégorie/tags. Historique/favoris, unicité, dates et rejet d'IDs dupliqués testés.

| Mesure descriptive | 10 000 | 25 000 |
| --- | ---: | ---: |
| JSONL généré, octets | 4 419 699 | 11 190 871 |
| Parsing + corpus/by-ID froid, ms | 111,43 | 169,37 |
| Lookup ID du corpus déjà chargé, ms | 0,0076 | 0,0125 |
| Première recherche construisant l'index, ms | 655,14 | 1 043,08 |
| Allocations parsing, Mo décimaux approximatifs | 56,71 | 138,44 |
| Allocations construction index, Mo décimaux approximatifs | 207,71 | 510,20 |
| Delta heap après GC, Mo décimaux approximatifs | 36,28 | 91,33 |
| Première sélection quotidienne, ms | 55,02 | 56,24 |

« Chaud » désigne un index/corpus réutilisé, **pas** un second chargement de fichier. Temps
froids uniques ; cinq échantillons par recherche chaude, médianes ci-dessous. Pas d'objectif
de gain ni benchmark avant/après inventé : aucun algorithme Claude réécrit.

| Recherche chaude, médiane ms | 10 000 | 25 000 |
| --- | ---: | ---: |
| Token unique rare | 3,73 | 7,56 |
| Archive fréquente | 9,46 | 40,25 |
| Auteur + texte | 8,85 | 41,94 |
| Phrase exacte | 4,77 | 1,75 |
| Tags/catégorie | 6,07 | 8,87 |
| Anglais | 4,73 | 8,59 |
| Unicode 東京 | 2,35 | 1,33 |

25k révèle déjà un coût utile ; pas de 50k artificiel. L'architecture traite cette taille,
mais chargement/index doivent quitter le main thread et être réutilisés. La recherche fréquente
alloue environ 8,76 Mo à 25k ; auteur+texte 8,16 Mo, même avec limite de résultat. Le code parcourt
les candidats et trie avant de limiter. Le probe confirme aussi une **expansion de préfixe
limitée à 64 tokens distincts** : un grand vocabulaire peut donner une recherche non exhaustive.
À signaler à Claude avant contrat produit, sans réécrire sa recherche ici.

Le delta heap est une approximation JVM post-GC incluant variations/caches du banc, baseline
après génération de la fixture/oracle ; allocations thread cumulées ≠ mémoire retenue/peak.
Ce ne sont ni ART, ni SQLCipher, ni PSS/Galaxy. Les différences non monotones entre tailles
ne prouvent pas un meilleur algorithme. [Mesures détaillées](evidence/platform-2027-lot3/editorial-scale.json).

## Persistance et reprise

[Contrat indépendant du rendu](contracts/WORK-EDITORIAL-PERSISTENCE-2027.md) : deux kinds dans
le journal existant, format 1, aucun schéma/migration SQLCipher modifié. Historique même sans
favori, première sélection transactionnelle, favoris idempotents/retraits versionnés, pages et
snapshot cohérent. Catégorie d'effacement ajoutée, historique exclu du dashboard global.
Adapter Claude de test sur worker ; pas de module ni sélection UI ajouté au produit.

Fermeture/réouverture Room fichier, repository/adapter neufs, sélecteurs rejoués, transactions
concurrentes, 510 jours, export PSBACKUP réellement chiffré/déchiffré, restauration répétée,
export ancien et format futur refusé avant mutation. Voir [matrice](PLATFORM-2027-PERSISTENCE-MATRIX.md)
pour remplacement du snapshot, références corpus absentes, downgrade et backup système exclu.

Assistant : transcript engagé reconstruit depuis la base, marqueur court et longue absence
simulée, aucune phrase/contexte Santé en preferences. Backend annulé après un chunk : aucun
faux résultat durable ; arrêt volontaire retourné : résultat réel engagé/rejoué. La recréation
Activity et la lecture volontaire existantes sont contre-testées, sans réécrire le lot 2.
Outdoor : étapes confirmées et IDs relus, memento/undo conservés si SavedState fourni ; undo
périmé refusé, contrôleur neuf sans ancienne géométrie, invalidation après modification.
Santé : petit round-trip chiffré ciblé de série/correction, aucune reprise du benchmark 179/37 020.

**Niveaux distincts** : JVM pur, sérialisation/memento, repository fichier fermé/réouvert,
Activity Robolectric recréée. Aucune véritable mort du processus Android ni Galaxy physique.
Le store SharedPreferences neuf partage encore le runtime/cache Android du test ; il ne prouve
pas le flush de `apply` avant un kill. Aucun chunk non engagé/brouillon sans Bundle promis durable.

## Anatomy / Exercise : budget Android descriptif

Sources créatives inchangées depuis `98708d2`. Replay Canvas CPU/Skia natif Robolectric SDK34,
JVM 21, pas un rendu GPU/ART/Galaxy. 134 scènes : atlas 24 (vues/couches/thèmes/détails),
exercices 60 (cinq exercices/deux thèmes/trois phases/détails), guides 50 (cinq guides/deux
thèmes/initial-playing-reduced-zoom-couche). Coordonnées non finies refusées à la frontière,
Play/tick refusés en reduced motion. Pixels peints, compile et replay séparés.

| Groupe | Scènes | Médianes replay chaud min / médiane / max, ms | Opérations | Allocation génération chaude médiane, octets approx. |
| --- | ---: | ---: | ---: | ---: |
| Atlas | 24 | 4,56 / 6,63 / 31,75 | 64…183 | 33 788 |
| Exercice | 60 | 1,47 / 5,11 / 14,94 | 116…293 | 911 008 |
| Guide | 50 | 1,58 / 9,28 / 17,81 | 136…402 | 940 080 |

Trois replays chauds mesurés après warmups par scène ; min/max portent sur les médianes des
scènes, pas sur des percentiles de frames. `Anatomy.default()` : premier accès 126,97 ms,
16,26 Mo d'allocations thread approx. ; accès chaud au même objet 0,025 ms / 2 696 octets.
Chargement d'atlas indépendant : 72,79 ms. Bitmap ARGB exact : 1 600 000 octets atlas
400×1000 ; 1 228 800 octets exercice/guide 640×480. Paths/Paints/shaders natifs retenus
ne sont pas mesurés. Le CSV conserve génération/compilation/premier replay/échantillons chauds.

Constat utile : cache d'atlas et scènes statiques recommandé ; environ 0,9 Mo d'allocation
JVM par génération exercice/guide invite à mesurer les régénérations pendant animation. Les
scènes en lecture réduisent opérations/coût sur les cinq guides, mais détail et fantômes
varient ensemble : aucune attribution isolée au modelé. Une géométrie changée exige nouvelle
compilation ; le replay d'une scène compilée n'est pas un budget de frame complète. Le zoom
ici applique le facteur à Canvas : pas une preuve de gestes/Compose/layout/TalkBack ou 60 fps.
[CSV](evidence/platform-2027-lot3/renderer-budget.csv), [résumé](evidence/platform-2027-lot3/renderer-summary.json).

## Contrôle rapide et périmètre vérifié

`claude_compat.py` compare sept modules connus, quatre sources Today, configs et contrats textuels, dépendances et
filtres Android ciblés, vérifie les hash du snapshot. Il refuse SHA incomplet/arbre tronqué/
identité commit-tree incohérente. Le contrôle est local, read-only et ne lance aucune CI/test/
fusion automatiquement. Sur ce delta : Editorial seul ; budget renderer lancé volontairement
pour le mandat lot 3, pas parce qu'un nouveau chat exigeait de tout refaire. Les nouveaux
modules Experience hors liste exigent toujours lecture manuelle des commits.

**19 cas Work** (8 engine, 11 Android), **14 cas Editorial upstream**, **14 Experience upstream** et **5 probes Claude**
sélectionnés, tous verts ; plus 4 tests Python du planner. Ne pas additionner anciens XML
du build, nombres historiques ou toutes classes compilées. Le premier banc a eu deux erreurs
de compilation dans les nouveaux tests Work (options renderer et construction JSON), corrigées ;
la suite Editorial upstream était déjà verte dans ce run. Les replays/stress ensuite verts
et la dernière sélection reprise/backup/migration est verte. [Cas et hashes](evidence/platform-2027-lot3/test-results.json).

Contrôles statiques ciblés et diff propres. Audit repository : seul ZIP historique illisible,
blob identique à la base ; échec global connu conservé, aucun finding sensible ajouté. Preuves
dans `docs/evidence/platform-2027-lot3/`, [matrice Claude](REVUE-INTEGRATION-CLAUDE-V2.md).
Dernière APK reste Run57 0.46 ; P46 physiques ouverts. Ce checkpoint clôt le lot, sans candidate.
