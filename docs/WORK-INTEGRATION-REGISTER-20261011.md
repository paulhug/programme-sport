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
| A | G/H : muscles Claude et infrastructure KVM | Code publié ; défaut H corrigé et exécuté I ; K en cours, zéro ART acquis | Terminer ART ciblé |
| A | Contrats SPORT/GEO vers Experience | Candidats lus, incompatibilités identifiées | Banc isolé et adaptateurs seulement après acceptation |
| A | Banc SPORT/Outdoor préparé avant coupure | Non récupéré ; reconstitué, exécuté et publié J/L | Conserver les reçus ; vérifier les correctifs propriétaires |
| B | Extensions métier Santé/Assistant/moteurs | Aucun nouveau développement lourd lancé | Préparer transfert, conserver interfaces existantes |

Les sources A–F et preuves sont dans [le cycle](WORK-CYCLE-2027-20261011.md) et
[la reprise G](evidence/resume-2027-20261011/G-REPRISE.md). Les recettes Galaxy publiées restent disponibles.

## Lots candidats vérifiés

| Propriétaire | Dépôt / branche | PR | HEAD vérifié | Preuves annoncées | Statut Work |
| --- | --- | --- | --- | --- | --- |
| Mistral | programme-sport-lab / mistral/sport-2027 | #4, ouverte, brouillon | `c38bbfbddd53b3683e62fd4f272fd0188ac2b70b` | Ancienne annonce à 76ff971 : 1 150 JVM, 17 Robolectric ; 4 instrumentés compilés, non exécutés | NON ADOPTÉ ; J exécuté, 23 violations toujours présentes dans les mêmes blobs |
| Grok | programme-sport-lab / grok/outdoor-2027 | #3, ouverte, brouillon | `241a9839d8717c3674d9f440bd3e6814845ba57e` | Nouvelle annonce : 1 394 JVM, 44 Robolectric ; instrumentés compilés, non exécutés | NON ADOPTÉ ; CE1–4 qualifiés J, stockage bloqué L, façade v2 candidate |
| Claude | programme-sport / claude/v2-specialized-systems | relais canoniques | `c77522bf974d77082d023e3a4a40779c5135365d` | CW-PEDAGOGY-004, CW-ENGINES-001 complété, CW-A11Y-001 | Muscles reportés G ; grand texte à converger, décisions candidates |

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
