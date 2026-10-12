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

## O — résultats N et sauvegarde

Grok24 JUnit+4 invariants acquis,2 temporaires rouges ; non adopté. SPORT N arrêté avant exécution par dépendance multisport absente ; retry des deux adaptateurs seuls, erreur de banc Work conservée. Grok64aaee4 ajoute PMTiles/style/privacy, encore candidats sans nouveaux consentements/permissions. Mistralcbd54a72/Claudea6a2326 inchangés.28 originaux K/M/N publiés à l'identique, ZIP SHA256 vérifiés ; terminal réinitialisé documenté. Voir N-CI-RESULTS et O-RECOVERY.

## P — frontière Android, candidats encore bloqués

O réellement exécuté : SPORT19 JUnit dont1 échec,27+11 invariants dont10 violations ; responsable moteur Mistral, aucun adaptateur accepté. HEAD82e4312 apporte ensuite un correctif douleur, non testé dans O. Grok64aaee4 conserve les2 écritures temporaires hors répertoire ; 24 JUnit/4 anciens invariants acquis. Retour Grok6113121401. Claudeff7987e ajoute les graphes Santé grand texte, report suivant.

Work corrige l'acquittement du second START d'un service déjà foreground, ajoute des phases typées et une campagne six cas K restants.15 tests hôte et3 gardes CI verts ; la compilation/ART attendent les reçus P. Données/notifications/permissions inchangées. OriginalO archivé avec SHA256 ; K/M/N également. Voir O-CI-RESULTS et P-NATIVE-PLAN.

## Q — P retrouvé

P s'est arrêté avant compilation au second contrôle disque (4143714304octets libres). Aucun test du service P exécuté. Correctif provisioning Q : chemin de données AVD explicite et reçu du nettoyage, cause de l'espace non attribuée.17Python et3gardes CI verts ; [originaux et résultats](evidence/resume-2027-20261011/Q-P-RESULTS.md). Claude023b590 lu, nouveaux compléments non reportés.

## Q/R/S/T — état de reprise du 12 octobre 2026

| Classe | Lot | État exact | Prochaine action |
| --- | --- | --- | --- |
| C | Q, service et frontières acquises | 6 exécutions Robolectric ; 4 cas ART verts, plus lecteur app-ui après arrêt forcé | Conserver ; aucun replay sans défaut nouveau |
| A | Archives Santé denses | Réouverture, corrections, original et cache vérifiés ART ; froid 38,567 s, cache 0,872 s | Dette de performance et Galaxy ouverts |
| C | R, Claude 023b590 | Compilation stricte et 25 exécutions Robolectric (21 méthodes) vertes | Galaxy, taille d'affichage et TalkBack ouverts |
| A | T, MapLibre | Révocation vs annulation SDK séparées ; fixture et phases affinées, 19 Python verts | Lire run 38184455208, Kotlin/ART encore attendus |
| A | S, SPORT | 23 JUnit verts ; 38 anciens contrôles corrigés ; 2 digests nouveaux rouges | Mistral, retour PR4/6115140265 |
| A | S, GEO | 24 JUnit, 4 anciens invariants et 2 temporaires verts ; fichier extérieur par .lock rouge | Grok, retour PR3/6115140375 |
| B | Développements fonctionnels lourds | Six passations proposées, code conservé | Pas de nouvelle affectation sans décision |

Grok HEAD 0a588e9 : documents/preuves supplémentaires seulement, sources de stockage S inchangées.
Son dossier rapporte 4/5 tests instrumentés sous TCG, localisation sans livraison applicative prouvée ;
ce n'est ni la campagne Work, ni du MapLibre, ni une validation physique. Work reste KVM.
Claude 023b590 et Mistral 881530f revérifiés. Aucune PR fusionnée ni moteur adopté.

[Q](evidence/resume-2027-20261011/Q-NATIVE-RESULTS.md),
[R](evidence/resume-2027-20261011/R-CI-RESULTS.md),
[S](evidence/resume-2027-20261011/S-CI-RESULTS.md),
[T](evidence/resume-2027-20261011/T-MAP-BOUNDARY.md).

## U — clôture du lot de stabilisation natif

U38186049124 vert, sourcecb3cb912 : compilation stricte, deux cartes ART vertes.
WORK-NATIVE-MAP/Raster sont fermés au niveau émulateur sur les scénarios synthétiques.
Les six cas restants Q/U et lecteur Q sont conservés, sans gate unique fictif.
R (25 exécutions), T (6 JVM) restent acquis séparément.
Disque résiduel non attribué ; pas de répétition des tests réussis.

Claude023b590, Mistral881530f, Grok0a588e9 revérifiés au checkpoint final.
Les trois défauts S et les validations physiques/données privées restent ouverts ;
aucun moteur adopté. [Preuve U](evidence/resume-2027-20261011/U-CI-RESULTS.md).
