# Suggestions de séance — 0.15.0

Complément utilisateur au §83 : lors d’un ajout ou remplacement, proposer une dose explicable puis laisser l’utilisateur la confirmer ou la modifier. Le moteur reste pur, local et déterministe ; aucune IA distante et aucun accès réseau ne sont utilisés.

## Ordre des références

1. Même mouvement que l’étape adaptée : dose courante et nombre de séries encore disponibles dans la prescription initiale.
2. Dernier résultat du mouvement choisi, daté de moins de 28 jours et répondant aux contrôles WorkReference (cible, dose complète, technique, marge/effort, matériel et contexte). Une observation récente incomplète n’est pas ignorée pour aller chercher une ancienne réussite. La charge doit encore exister dans le matériel confirmé.
3. Sans ce repère : dose issue d’un modèle embarqué de prise de repères, ou du protocole déjà employé sur les 22 mouvements contrôlés (2×6, RIR 4, repos 90 s, tempo 2/1/2). La provenance de ce protocole est affichée, ce n’est pas une capacité personnelle estimée. Une charge externe sans référence reste vide et doit être choisie.
4. Sans repère ni protocole de dose applicable : abstention explicite. La bibliothèque de 200 mouvements ne signifie pas que toute prescription complexe peut être déduite automatiquement.

## Cohérence avec la séance

Le réalisé et le volume encore programmé du même exercice sont soustraits de sa référence. Un remplacement est également borné par le nombre de séries restantes de l’étape remplacée. Une nouvelle demande ne propose pas de nouveau la dose déjà ajoutée. Le repos proposé n’est pas raccourci par rapport à l’étape remplacée. Les qualités communes ou différentes et les objectifs actifs concernés sont expliqués ; aucune équivalence numérique ni conversion de charge entre mouvements.

Les règles existantes de reprise 70/80/90 % s’appliquent aux repères, sans augmentation de charge pendant la séance. Une adaptation explicite en reprise ne peut dépasser la dose autorisée, même en changeant le bloc affiché. Les anciens coefficients sont conservés. L’algorithme ne prétend pas optimiser automatiquement la totalité d’une séance modifiée.

Les restrictions, les prérequis et la fatigue estimée sont contrôlés avant de proposer et avant d’appliquer. Une série réalisée sur les mêmes zones avec technique dégradée, contexte douleur/maladie, RIR ≤1 ou RPE ≥9 suspend les suggestions de dose supplémentaire : règle conservatrice d’abstention, pas un diagnostic. La fin de séance ou le début du retour au calme ne permettent pas un ajout de travail. Les mouvements nouveaux nécessitent toujours de vérifier leur préparation spécifique.

## Acceptation et traçabilité

Choisir un mouvement déclenche une proposition. « Proposer des valeurs » permet de la recalculer volontairement ; une modification manuelle empêche une réponse en cours de l’écraser. Les valeurs peuvent être modifiées, puis passent par un aperçu et une validation transactionnelle sur les données courantes. Une source importée ne modifie pas une séance en cours.

SuggestionTrace conserve date, exercice, type de référence, identifiants des références, valeurs proposées, raisons et version du moteur. Step contient les valeurs finalement acceptées. Les résultats réels restent exclusivement dans SetResult. Sauvegarde/restauration et annulation conservent cette distinction. Les métadonnées incompatibles ou altérées sont rejetées lors de l’inspection des sauvegardes. Schéma 11 ; migration 10→11 sans modification des lignes déjà enregistrées.

## Saisie RIR et tempo

RIR cible : entier de 0 à 10, facultatif. L’aide explique « 3 = viser environ trois répétitions propres encore possibles » et distingue la cible de l’estimation après la série. RIR réel demeure facultatif, jamais copié depuis une prescription, même si l’utilisateur confirme la dose exacte.

Tempo : champs retour contrôlé / pause après ce retour / effort, en secondes. Une quatrième pause est conservée lorsque la notation existante la contient. Le retour contrôlé n’est pas toujours une descente ; les exemples distinguent notamment tirages et poussées. La notation garde l’ordre des phases même si le mouvement commence par l’effort. Zéro signifie aucune pause, X une intention rapide maîtrisée lorsqu’elle est prescrite. Les consignes textuelles existantes restent éditables. L’ouverture du formulaire ne réécrit pas les notations historiques. La validation numérique refuse les champs incomplets, valeurs négatives et non finies.

Références pédagogiques (notation uniquement, sans ajout de protocole d’entraînement) : [Helms et al., RIR-based RPE](https://pubmed.ncbi.nlm.nih.gov/27531969/) et [NASM, tempo et phases du mouvement](https://www.nasm.org/resource-center/blog/training/tempo-training-using-lifting-tempo-to-drive-adaption).

## Vérifications

Les scénarios automatisés couvrent référence courante/dernière exposition, absence de transfert de charge, données inconnues, volume déjà prévu, reprise, restrictions, allure déclarée, provenance, restauration et édition du formulaire. Les résultats effectivement obtenus figurent dans RECETTE.md et evidence/verification.json. La validation physique sur Galaxy reste distincte.
