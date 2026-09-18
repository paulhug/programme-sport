# Cycle cumulatif après la bêta 0.29

Ce cycle regroupe environ dix lots fonctionnels ou davantage avant de proposer une nouvelle bêta utilisateur. Un correctif isolé ne justifie pas une bêta. Chaque lot reste récupérable par commit sur la branche courante ; `main` conserve le dernier état stable validé tant que le cycle n'est pas fusionné.

## Lot 1 — sélection multi-objectifs du Coach

Le Coach permet de sélectionner simultanément plusieurs objectifs actifs de natures différentes, par exemple un objectif d'exercice **Tractions** et une qualité **Grip durable**. Les sélections alimentent une seule trajectoire ; les objectifs restent distincts dans le journal, leurs analyses et leur historique.

Compatibilité : un ancien journal sans sélection explicite continue d'utiliser tous les objectifs actifs. Une sélection vide demande seulement l'entretien général compatible. Mettre un objectif hors du focus ne le supprime, ne le met en pause et ne modifie aucune performance. La sélection est locale, persistante et incluse dans les sauvegardes existantes sans migration Room.

Validation ciblée exécutée : `CoachExtensionTest` et `CoachCycleJourneyTest`, vérification Gradle stricte hors ligne. La recette physique Android reste ouverte. Aucun APK ni changement de version.

## Lot 2 — périodisation conditionnelle par objectif

Chaque objectif suivi reçoit un état recalculé depuis son échéance civile, sans créer de semaines d'entraînement : horizon continu sans date, développement au-delà de 21 jours, spécifique à 8–21 jours, allègement conditionnel à 4–7 jours, fraîcheur/technique à 1–3 jours, échéance du jour, puis réexamen si la date est passée.

Les objectifs conservent des phases indépendantes dans la trajectoire commune. La phase spécifique augmente seulement le classement de prescriptions déjà complètes et compatibles. L'allègement dépriorise le travail difficile directement lié. À 0–3 jours, une proposition difficile servant directement l'objectif est écartée ; le moteur ne crée pas de séance de test, n'invente pas la récupération et ne déduit jamais un résultat d'une date passée. Les autres contraintes, la fatigue calculée, le matériel et les douleurs restent prioritaires.

La vue Coach affiche l'état et sa justification pour chaque objectif. Tests ciblés exécutés sur les frontières de phase, les échéances multiples, la conservation des faits et le parcours Compose. Aucun APK ni recette physique.

## Validation groupée des lots 1–2

- 317 tests moteur, 69 tests connecteurs et 317 tests Android/Robolectric réussis, soit 703 tests applicatifs.
- 26 tests Python et audit de l'index puis des 1 276 couples chemin/blob atteignables de l'historique réussis, sans secret détecté.
- Assemblage Debug local, Lint Debug et inventaire Gradle réussis hors ligne avec vérification stricte des dépendances ; zéro erreur Lint, trois avertissements historiques.
- Les parcours Coach ont été rendus déterministes face au bandeau temporaire « Pas aujourd'hui » et au choix de l'objectif analysé. Deux intermittences UI sans lien avec ces lots, apparues pendant un passage sous charge, ont réussi à la reproduction ciblée ; la suite Android complète a ensuite réussi en série.
- L'APK Debug sert seulement de preuve d'assemblage locale. Il n'est ni signé avec la clé historique, ni distribué, ni nommé bêta. Aucun essai physique n'est déduit de ces tests.

Point applicatif validé de ce cycle : commit `c6f88ed` sur `lot/coach-multi-objectifs-periodisation`. La version reste 0.29.1/code39 et aucune nouvelle bêta n'est créée.

## Lot 3 — arbitrage explicable entre échéances concurrentes

Le Coach distingue trois situations entre chaque paire d'objectifs sélectionnés : séance commune possible, ordre explicite entre propositions distinctes, ou alternance équilibrée lorsqu'aucun fait déclaré ne permet de départager. L'ordre s'appuie successivement sur la phase de périodisation, la priorité déclarée et la proximité de l'échéance. Il ne met jamais l'autre objectif en pause, ne crée aucune dette et ne déduit ni incompatibilité, ni récupération, ni réussite.

L'interface affiche l'arbitrage et son motif dans la trajectoire. Deux objectifs servis par la même prescription restent suivis séparément. Les cas d'échéance plus proche, séance partagée et égalité sans gagnant sont couverts par des tests déterministes.

Validation GitHub exécutée sur la branche : **319 tests moteur, 69 connecteurs et 317 Android/Robolectric réussis, soit 705 tests applicatifs** ; assemblage Debug, Lint Debug, audit complet de l'historique et 26 tests Python réussis. Durée : 18 min 34 s. L'APK Debug reste une preuve d'assemblage non distribuée ; aucun essai physique n'est déduit de ce résultat. Aucune nouvelle bêta ni modification de version.

## Lot 4 — reprise prudente depuis le réalisé

Le Coach qualifie désormais la continuité de chaque objectif depuis la dernière activité réellement pertinente : continuité récente, reprise prudente, reprise progressive ou repères à renouveler. Les activités futures et les sports sans contribution au besoin sont ignorés. Après 7 à 27 jours, la première dose comparable est plafonnée à 70 %, puis les paliers existants restent conditionnés par le réalisé ; après 28 jours, le travail difficile ou spécifique attend un nouveau repère.

La course applique le plafond au dernier footing facile exploitable et suspend le spécifique pendant la reprise. La force continue d'utiliser la logique de dose par exercice déjà existante. Aucun rattrapage, résultat ou état de récupération n'est créé. Tests de régression ajoutés ; leur exécution locale est différée au gate cumulatif car la distribution Gradle n'est pas disponible dans cet environnement.

## Lot 5 — charge anatomique et asymétries explicites

Le Coach calcule un indicateur conservateur par zone depuis les séries réellement effectuées, leur effort déclaré et leur ancienneté. Une charge récente élevée écarte les propositions difficiles recouvrant la même zone. Les restrictions unilatérales conservent leur côté, mais l'autre côté n'est jamais déclaré sûr automatiquement. Les séries « par côté » restant enregistrées sous une dose commune, l'interface explique qu'aucune asymétrie gauche/droite ne peut être déduite sans résultats séparés. L'indicateur est présenté comme un modèle logiciel, jamais comme une mesure physiologique ou un diagnostic.

## Lot 6 — audit de complétude par objectif

Chaque objectif suivi affiche maintenant combien de prescriptions compatibles sont complètes. Le contrôle vérifie les cinq familles de blocs, la dose principale, l'allure chiffrée en course, l'effort cible pour la force et les charges totales connues. Une absence de candidat ou une prescription incomplète reste visible au lieu d'être masquée par un score opaque. Ce diagnostic ne fabrique ni séance, ni performance, ni capacité.

## Lot 7 — accessibilité et actions à une main

Les titres de pages et de panneaux sont maintenant exposés comme en-têtes aux lecteurs d'écran dans toute l'application. Les sélecteurs multi-objectifs annoncent explicitement « objectif suivi » ou « objectif non suivi » et respectent une cible tactile minimale de 48 dp. Les actions principales et secondaires du Coach restent pleine largeur, dans le flux vertical, pour ne pas imposer une rangée compacte difficile à atteindre.

## Lot 8 — historiques paginés

L'historique d'un objectif n'est plus arbitrairement tronqué aux 100 dernières révisions ni chargé en un seul bloc : la base fournit des pages ordonnées de 20 avec un événement de recouvrement pour calculer correctement le changement à la frontière. L'interface charge les pages à la demande et dédoublonne par identifiant d'événement. Les contributions multisports disposent du même affichage progressif par groupes de 20 ; les calculs restent effectués hors du fil d'interface et les résultats obsolètes sont annulés par la clé de vue existante.

## Lot 9 — état réel des connecteurs

Le diagnostic local distingue désormais la disponibilité effective du framework Health Connect sur l'appareil de la configuration des intégrations. Samsung Health direct et Strava sont affichés « non configurés » tant qu'aucun partenariat/backend OAuth réel n'existe. Aucun bouton, jeton ou succès factice n'est créé ; les imports manuels et Health Connect existants restent les seuls chemins annoncés comme utilisables.

## Lot 10 — preuve du pack actif et repli local

Le diagnostic relit les octets du pack embarqué, recalcule leur SHA-256, compare l'empreinte versionnée puis affiche l'identifiant et la version effectivement analysés. En l'absence d'infrastructure distante signée, le pack distant reste explicitement non configuré et l'application conserve le pack local vérifié. Aucun téléchargement silencieux ni clé de confiance improvisée n'est ajouté.

## Lot 11 — paliers de reprise confirmés

La reprise ne revient plus à 100 % dès la première activité post-interruption. Le Coach retrouve le dernier épisode de coupure et compte uniquement les expositions pertinentes effectivement enregistrées : 70 % avant la première, 80 % après une, 90 % après deux, puis retour normal après trois. Les activités futures, les autres sports sans contribution et les prévisions de trajectoire ne font pas avancer le palier.

Cette liste est un ordre de travail, pas un calendrier ni une promesse de contenu figé. Les contraintes, données réelles et découvertes de validation peuvent modifier l'ordre sans créer de dette de séance ni inventer une capacité.
