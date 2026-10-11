# Reprise Work — registre d'intégration, 11 octobre 2026

Base au début de cette reprise : H `578e299`. Périmètre permanent :
[Work intégrateur](WORK-INTEGRATOR-2027.md). Les comptes annoncés par les laboratoires ne sont pas
des preuves Work ; les contre-épreuves et leurs reçus sont publiés séparément.

## Travaux conservés

| Classe | Chantier | État réel | Action |
| --- | --- | --- | --- |
| C | A/B : huit relais Experience/Android | Publiés, 459 cas ciblés et compilation Samsung ; physique ouvert | Conserver les reçus, ne pas refaire |
| C | C : annulation/identité Assistant, Santé dense | Publié ; preuves JVM/Robolectric, pas Gemma réel/Galaxy | Conserver ; qualification ART restante |
| C | D : génération imports GPX et banc Outdoor | Publié ; rappels obsolètes invalidés, quatre défauts candidats prouvés | Requalifier seulement les correctifs nouveaux |
| C | E/F : pédagogie 3D, fautes et GPS volontaire | Publié ; 69 puis 119 cas ciblés, 160 scènes CPU ; physique ouvert | Conserver |
| A | G/H : muscles Claude et infrastructure KVM | Code publié ; défaut H corrigé et exécuté I ; K terminé : 9 bibliothèque ART + 1 lecteur après arrêt forcé verts ; plateforme partielle | Terminer ART ciblé |
| A | Contrats SPORT/GEO vers Experience | Candidats lus, incompatibilités identifiées | Banc isolé et adaptateurs seulement après acceptation |
| A | Banc SPORT/Outdoor préparé avant coupure | Non récupéré ; reconstitué, exécuté et publié J/L | Conserver les reçus ; vérifier les correctifs propriétaires |
| B | Extensions métier Santé/Assistant/moteurs | Aucun nouveau développement lourd lancé | Préparer transfert, conserver interfaces existantes |

Les sources A–F et preuves sont dans [le cycle](WORK-CYCLE-2027-20261011.md) et
[la reprise G](evidence/resume-2027-20261011/G-REPRISE.md). Les recettes Galaxy publiées restent disponibles.

## Lots candidats vérifiés

| Propriétaire | Dépôt / branche | PR | HEAD vérifié | Preuves annoncées | Statut Work |
| --- | --- | --- | --- | --- | --- |
| Mistral | programme-sport-lab / mistral/sport-2027 | #4, ouverte, brouillon | `4fdfc507456f1790282ae7d38deef9e4769dfd5b` | Ancienne annonce à 76ff971 : 1 150 JVM, 17 Robolectric ; 4 instrumentés compilés, non exécutés | NON ADOPTÉ ; J exécuté, J : 23 violations au candidat ancien ; correctif 4fdfc507 reçu, requalification attendue |
| Grok | programme-sport-lab / grok/outdoor-2027 | #3, ouverte, brouillon | `6a23db1b245e9edca48c0ae6d4fc53e3122eb106` | Nouvelle annonce : 1 394 JVM, 44 Robolectric ; instrumentés compilés, non exécutés | NON ADOPTÉ ; CE1–4 qualifiés J, stockage bloqué au candidat L ; correctif 6a23db1 reçu, façade v3 candidate |
| Claude | programme-sport / claude/v2-specialized-systems | relais canoniques | `a6a2326ce1470191ca8ff53cc1d2c601983d3831` | CW-PEDAGOGY-004, CW-ENGINES-001 complété, CW-A11Y-001 | Muscles reportés G ; grand texte reporté M, 16 JVM verts ; Android à qualifier ; décisions globales candidates |

Mistral : identités répétées, digest, dates/preuves, latéralité, protection et stagnation
reproduits J : 23 violations ; aucun de ces trois blobs changé dans les 13 nouveaux commits.
Grok : `898250b` porte le correctif solaire autorisé par son propriétaire ; la réserve de propriété
ancienne ne doit pas bloquer sa revue. Le moteur solaire actuellement raccordé reste conservé
jusqu'à un choix compatible, sans ajout automatique d'un second calcul.

## Ordre d'exécution

1. Sauver reçus H, corriger la fixture et qualifier ART ciblé (indisponible localement).
2. Compiler séparément les fichiers candidats aux SHA exacts contre les sources Work vérifiées ;
   reproduire les incompatibilités avec contrôles positifs.
3. Renvoyer les défauts internes aux PR propriétaires ; préparer les interfaces reçues.
4. Intégrer sur Work les correctifs acceptables nécessaires au raccord, sans fusion des drafts.
5. Conserver les blocs et passer aux contrôles indépendants ; documenter transferts et future base de bêta.

## Défauts et responsables

| ID | Défaut / limite | Responsable | Preuve / suite |
| --- | --- | --- | --- |
| WORK-H-01 | Égalité d'identité VectorPath dans la fixture native | Work | FERMÉ Robolectric : H rouge, I correction exécutée, 40 scènes |
| WORK-NATIVE-01 | ART après précontrôles non encore exécuté | Work | H étape sautée ; campagne ciblée |
| SPORT-CONTRACT-01 | Identité de phase répétée et écart de types Claude/Mistral | Mistral + raccord Work/Claude | J exécuté ; 23 violations, retour PR4/6112054273 publié |
| SPORT-EVIDENCE-01 | Digest incomplet, preuve datée 0 et latéralité dérivée du RIR | Mistral | J exécuté ; 23 violations, retour PR4/6112054273 publié |
| SPORT-PROGRESSION-01 | Meilleure durée/stagnation non comparable, index filtré | Mistral | J exécuté ; 23 violations, retour PR4/6112054273 publié |
| GEO-CE1–4 | Horodatage GPX, locale des hashes, fin nocturne | Grok | J : les quatre corrigés + 6 JUnit verts ; adoption produit ouverte |
| GEO-ANDROID-01 | Index mmap/atomicité/cancellation : physique non qualifié | Grok interne / Work plateforme | L : 15 JUnit distincts verts, 3 violations stockage ; ART restant |
| PHYSICAL-01 | GPS réel, MapLibre/tuiles/GPU, santé privée dense, Gemma réel | Work recette ; données/appareil propriétaire | Aucune preuve physique disponible |
| SEC-O2 | Purge sans trace vs résurrection par ancien export | Décision propriétaire | Déjà ouvert, aucune rétention inventée |


## Checkpoint J — banc exécuté et proposition de transfert

[Qualification J](evidence/resume-2027-20261011/J-LAB-REVIEW.md) : 164 sources Work compilées, 19 JUnit candidats SPORT verts, 27 vérifications de raccord dont 23 violations ; 6 JUnit Outdoor verts et quatre contre-exemples corrigés. SPORT décisions/progression bloquées ; correctifs Outdoor acceptables techniquement sur leur périmètre JVM, non adoptés dans l’application. [Proposition de transfert](WORK-TRANSFER-PROPOSAL-20261011.md), aucune nouvelle affectation imposée.

## K — qualification Android et retours propriétaires

WORK-H-01 fermé au niveau Robolectric : I réussit le build strict et le test corrigé (40 scènes). WORK-NATIVE-01 reste ouvert : post-build disque insuffisant, zéro ART. Correction de provisioning, 30 Python verts, nouvelle preuve ciblée attendue. Défauts SPORT transmis PR4/6112054273 ; qualification CE1–4 transmise PR3/6112054409. [Reçus K/I](evidence/resume-2027-20261011/K-DISK-AND-I.md).

## L — stockage des lieux et nouveaux HEAD

[Preuves L](evidence/resume-2027-20261011/L-PLACE-REVIEW.md) : quatre invariants synthétiques, trois violations.
GEO-STORE-01 (schéma invalide provoque une exception), GEO-STORE-02 (entrée invalide masque un pack sain),
GEO-STORE-03 (rollback sort du répertoire à partir d’un manifeste altéré) → Grok, adoption bloquée.
Le code testé reste inchangé, aucune donnée personnelle ou branche partenaire touchée.
Les 15 JUnit d’origine sont qualifiés en deux tentatives : 13 verts puis deux seuls échecs du banc corrigés/rejoués.
Ne pas présenter les 17 exécutions comme 17 cas distincts ni comme preuve Android.

Claude 3154a335 : registre relu, CW-A11Y-001 reçu ; grand texte Compose et contrat de trajectoire
à examiner dans un lot d’intégration distinct. Aucun adaptateur SPORT anticipé sur des faits incomplets.
K natif 38162987228 poursuit sa compilation à source K exacte ; les checkpoints documentaires ne le relancent pas.


## M — état actuel, supersède les attentes K/L ci-dessus

[Qualification Claude M](evidence/resume-2027-20261011/M-CLAUDE-INTEGRATION.md), [K natif](evidence/resume-2027-20261011/K-NATIVE-RESULTS.md).
Grok a répondu au retour L par PR3/6112507712 ; Mistral a publié e8cc230 puis 4fdfc507.
Aucune fermeture Work des violations J/L avant requalification des nouveaux blobs.

| ID | État / responsable | Suite |
| --- | --- | --- |
| WORK-NATIVE-01 | PARTIEL — Work ; bibliothèque 9 et lecteur 1 verts sous ART | Conserver ces acquis ; six cas plateforme échoués ou non terminés à isoler |
| WORK-NATIVE-SERVICE-01 | Échec réel 120 s, phase non attribuée — Work | Diagnostic de phase puis correction de raccord/service si prouvée |
| WORK-NATIVE-HEALTH-01 | Campagne interrompue pendant CORRECTED_READ — Work banc | Budget par cas ; ne pas annoncer un blocage produit à partir du timeout global |
| WORK-NATIVE-PERF-01 | Million de points fidèle sous ART, année froide 195,462 s — Work persistance/performance | Archive privée/Galaxy ouverte ; coût froid connu et progrès mesuré conservés |
| CW-A11Y-001 | Report M codé, 16 JVM verts — Work raccord / Claude interne UI | Compilation et Robolectric ciblés attendus ; Galaxy/TalkBack ouverts |
| SPORT-J-FIX | Correctif e8cc230/4fdfc507 reçu — Mistral | Fixture Work originale et contrôles positifs à rejouer sur ce HEAD |
| GEO-STORE-FIX | Correctif 6a23db1 reçu — Grok | Manifeste, confinement, liens, interruptions et témoin sain à requalifier |
| WORK-TERMINAL-01 | Terminal déconnecté après sauvegarde M — environnement | API GitHub disponible ; comparer les fichiers locaux, publier les 21 originaux K au retour |

Ordre courant : résultats M → contre-épreuves lab corrigées → phases et cas natifs restants → passation.
Aucun schéma SPORT parallèle, sidecar GPS, permission, clé ou bêta ajouté. Les six transferts restent des propositions.


## N — qualification M acquise, contre-épreuves lab en exécution

M run 38166999008/source d87c11bf : build strict et **33 Robolectric exécutés, verts**, dont trois 200 %. Aucun ART/Galaxy. [Reçu](evidence/resume-2027-20261011/M-CI-RESULTS.md). CW-A11Y-001 raccordé et qualifié hôte ; physique/TalkBack ouverts.

N gèle les correctifs J/L 4fdfc507 / 6a23db1 dans un banc hors produit, avec les fixtures Work originales et contrôles supplémentaires. Les HEAD cbd54a72 / f8d689dc ajoutent course/simulation et guidage ; aucune modification des blobs N concernés. Ces ajouts sont inventoriés, sans adoption ni exécution Work annoncée. [Plan de preuve N](evidence/resume-2027-20261011/N-LAB-REQUALIFICATION.md).

WORK-TERMINAL-01 reste ouvert ; publication contrôlée via API. Retours d'inspection : SPORT PR4/6112712968 (refus présenté comme protection), GEO PR3/6112713123 (temporaires liés non validés). L'exécution N déterminera les violations effectives : ne pas confondre ces inspections avec des cas exécutés.
