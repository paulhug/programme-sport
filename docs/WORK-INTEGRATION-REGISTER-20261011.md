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
| A | G/H : muscles Claude et infrastructure KVM | Code publié ; H un test de fixture en échec ; zéro ART | Corriger la comparaison et terminer ART ciblé |
| A | Contrats SPORT/GEO vers Experience | Candidats lus, incompatibilités identifiées | Banc isolé et adaptateurs seulement après acceptation |
| A | Banc SPORT/Outdoor préparé avant coupure | Quatre textes en mémoire ; aucun fichier/commit/test récupéré | Reconstituer explicitement, qualifier et sauvegarder |
| B | Extensions métier Santé/Assistant/moteurs | Aucun nouveau développement lourd lancé | Préparer transfert, conserver interfaces existantes |

Les sources A–F et preuves sont dans [le cycle](WORK-CYCLE-2027-20261011.md) et
[la reprise G](evidence/resume-2027-20261011/G-REPRISE.md). Les recettes Galaxy publiées restent disponibles.

## Lots candidats vérifiés

| Propriétaire | Dépôt / branche | PR | HEAD vérifié | Preuves annoncées | Statut Work |
| --- | --- | --- | --- | --- | --- |
| Mistral | programme-sport-lab / mistral/sport-2027 | #4, ouverte, brouillon | `76ff971f7ae1f82de21acbf6332e0cf2e8f36f7c` | 1 150 JVM, 17 Robolectric ; 4 instrumentés compilés, non exécutés | NON ADOPTÉ ; contrats/décisions/progression à contre-éprouver |
| Grok | programme-sport-lab / grok/outdoor-2027 | #3, ouverte, brouillon | `898250b182d6eca743da22ed91353784ea2c120d` | 1 376 JVM, 42 exécutions Robolectric ; instrumentés non exécutés | NON ADOPTÉ ; correctifs CE1–4 à requalifier, façade/index à contrôler |
| Claude | programme-sport / claude/v2-specialized-systems | relais canoniques | `4665c91cb7113fa6698d7986a7571a0142cb5aa5` | CW-PEDAGOGY-004, CW-ENGINES-001 | Muscles reportés G ; décisions explicables candidates, pas de moteur concurrent |

Mistral : identités des doses répétées, digest des entrées, dates/preuves, latéralité et stagnation
sont des hypothèses de défaut issues de la lecture ; aucune réussite ou reproduction nouvelle anticipée.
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
| WORK-H-01 | Égalité d'identité VectorPath dans la fixture native | Work | H rouge ; correction I, exécution attendue |
| WORK-NATIVE-01 | ART après précontrôles non encore exécuté | Work | H étape sautée ; campagne ciblée |
| SPORT-CONTRACT-01 | Identité de phase répétée et écart de types Claude/Mistral | Mistral + raccord Work/Claude | J exécuté ; 23 violations de raccord, retour propriétaire requis |
| SPORT-EVIDENCE-01 | Digest incomplet, preuve datée 0 et latéralité dérivée du RIR | Mistral | J exécuté ; 23 violations de raccord, retour propriétaire requis |
| SPORT-PROGRESSION-01 | Meilleure durée/stagnation non comparable, index filtré | Mistral | J exécuté ; 23 violations de raccord, retour propriétaire requis |
| GEO-CE1–4 | Horodatage GPX, locale des hashes, fin nocturne | Grok | J : les quatre corrigés + 6 JUnit verts ; adoption produit ouverte |
| GEO-ANDROID-01 | Index mmap/atomicité/cancellation : physique non qualifié | Grok interne / Work plateforme | Analyse et banc ciblé requis |
| PHYSICAL-01 | GPS réel, MapLibre/tuiles/GPU, santé privée dense, Gemma réel | Work recette ; données/appareil propriétaire | Aucune preuve physique disponible |
| SEC-O2 | Purge sans trace vs résurrection par ancien export | Décision propriétaire | Déjà ouvert, aucune rétention inventée |


## Checkpoint J — banc exécuté et proposition de transfert

[Qualification J](evidence/resume-2027-20261011/J-LAB-REVIEW.md) : 164 sources Work compilées, 19 JUnit candidats SPORT verts, 27 vérifications de raccord dont 23 violations ; 6 JUnit Outdoor verts et quatre contre-exemples corrigés. SPORT décisions/progression bloquées ; correctifs Outdoor acceptables techniquement sur leur périmètre JVM, non adoptés dans l’application. [Proposition de transfert](WORK-TRANSFER-PROPOSAL-20261011.md), aucune nouvelle affectation imposée.

## K — qualification Android et retours propriétaires

WORK-H-01 fermé au niveau Robolectric : I réussit le build strict et le test corrigé (40 scènes). WORK-NATIVE-01 reste ouvert : post-build disque insuffisant, zéro ART. Correction de provisioning, 30 Python verts, nouvelle preuve ciblée attendue. Défauts SPORT transmis PR4/6112054273 ; qualification CE1–4 transmise PR3/6112054409. [Reçus K/I](evidence/resume-2027-20261011/K-DISK-AND-I.md).
