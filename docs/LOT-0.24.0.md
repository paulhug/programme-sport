# Lot interne 0.24 — localisations corporelles détaillées

Version 0.24.0/code 32 ; moteur 0.24.0 ; Room 16 et pack 1.6.0 inchangés. Pas de nouvelle bêta envoyée.

## Localisations

La carte conserve ses huit zones historiques et ajoute onze choix : cuisse/quadriceps, intérieur de cuisse/adducteurs, arrière de cuisse/ischio-jambiers, fessiers, mollet, avant de jambe/tibia, thorax/pectoraux, abdomen, nuque/cou, bras et avant-bras. Vue générale et vue détaillée sont séparées pour conserver des cibles tactiles distinctes. Les listes du formulaire offrent les mêmes localisations. L’écran conserve la vue, le côté et le brouillon après recréation.

L’affichage est une aide à la saisie d’un signalement. Aucun diagnostic ou état de fatigue musculaire n’est déduit du point choisi. Une ancienne « hanche » reste une hanche ; aucun ancien signalement n’est automatiquement reclassé en adducteur ou en fessier.

## Raccordement aux restrictions

Le catalogue classe encore les exercices par sept zones larges. Les nouvelles localisations utilisent donc un rattachement conservateur, visible dans le formulaire : cuisse/ischios → hanche et genou ; adducteurs/fessiers → hanche ; mollet → genou et cheville ; tibia → cheville ; thorax → épaule ; abdomen → dos et hanche ; nuque → dos et épaule ; bras → épaule et coude ; avant-bras → coude et poignet.

Ces correspondances sont des catégories de filtrage du logiciel, pas une carte biomécanique exhaustive ni une règle médicale. Le côté du signalement est conservé ; les exercices n’ayant pas de description fiable du côté sollicité, le logiciel ne déclare pas automatiquement le côté opposé compatible.

Le même rapprochement est utilisé au démarrage, dans la validation en séance, les tests maximaux et les conseils de progression. Résolution, expiration explicitement enregistrée, règles choisies et signaux d’alerte gardent leur sens. Les tests maximaux conservent leur règle prudente de report sur douleur pertinente active, même sans règle « éviter la zone ».

## Vérifications

Tests métier : nouvelles localisations réellement bloquantes, mouvement sans rapport non bloqué, report des huit tests course pour adducteurs, résolution/expiration/règles, compatibilité des anciens identifiants, côtés et cibles tactiles distinctes.

Parcours Android API 34/36 : sélection adducteur gauche, saisie et recréation, enregistrement, sauvegarde/restauration, cuisse droite et ischio-jambiers droit sans créer de signalement par simple navigation. Suites antérieures et contrôles complets dans BILAN.md et les preuves de construction.

Limites : catalogue d’exercices encore zoné largement ; pas de diagnostic, asymétrie automatique ou fatigue musculaire calculée. Les programmes course progressifs restent ouverts.
