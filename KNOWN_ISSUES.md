# Limites et essais ouverts

## Retour physique 0.32 — blocants prioritaires

- **Assistant local Gemma instable sur appareil réel** : après téléchargement du modèle, un simple « bonjour » met l’application en difficulté ; une requête multi-intentions du type sommeil médiocre + douleur épaule gauche + besoin d’une séance tractions a chargé plus de 30 s puis provoqué la fermeture brutale de l’application. Ce point invalide toute conclusion de stabilité issue uniquement des tests JVM/CI. Diagnostiquer OOM/native crash/pression mémoire/runtime LiteRT, profiler RAM/CPU/température, ajouter timeout/cancellation/fallback et empêcher tout crash applicatif.
- **Téléchargement du modèle : problème d’ergonomie/layout** : pendant le téléchargement de Gemma, l’écran se compresse/squeeze. Revoir l’écran, la progression, les états d’erreur/reprise et garantir un layout stable sur téléphone.
- **Cloud IA non réellement activable** : l’écran permet seulement de saisir un plafond mensuel ; aucun bouton d’activation, fournisseur, transport, consentement ou état actif/inactif utilisable. La fonction cloud est donc non livrée côté utilisateur.
- **Synchronisation : aucun bouton de synchronisation visible** malgré l’exigence produit. Ajouter un accès clair « Synchroniser maintenant » avec état, dernière synchro, sources et erreurs.
- **UX/UI à reprendre largement** : l’ergonomie reste trop complexe et la refonte esthétique est jugée insuffisante (passage d’un vert dominant à un bleu sombre plutôt qu’une vraie identité visuelle). Une refonte de l’architecture de navigation et du design est désormais prioritaire afin de rendre l’application claire, désirable et motivante à ouvrir.
- Tant que ces points ne sont pas corrigés et éprouvés sur appareil réel, la 0.32 doit être considérée comme **bêta techniquement construite mais non stable en usage réel**. `release_go=false` reste inchangé.

Dernière bêta publiée : **0.31.0/code41**. Le cycle **`cycle/mega-beta-90`** est en développement, sans nouvelle Release ni nouvel APK. Les résultats d’un ancien gate ne valident pas les commits suivants. `release_go=false` : aucune déclaration de conformité V1 complète.

## Assistant et données

- Compréhension libre : runtime local LiteRT-LM et candidat Gemma 4 E4B, téléchargement/import vérifié de 3,66 Go. Comparaisons CPU réelles archivées ; latence, RAM, chauffe et batterie sur Galaxy restent à mesurer. Le parseur structuré de secours conserve ses limites et est annoncé comme tel.
- Les sorties du modèle ne sont jamais des reçus d’écriture. Certaines sorties réelles omettent une recherche composée ou ajoutent une navigation ; les gardes canoniques et le rejeu des corpus limitent ces erreurs, sans prouver une compréhension exhaustive.
- Programmes conversationnels : objectifs libres sans cible inventée et rattachements nommés. Pour des cibles détaillées ou déplacer un objectif déjà rattaché, le compositeur structuré reste nécessaire.
- Mémoire : conversations et résultats historiques paginés, recherche FTS et filtres structurés. La recherche n’est pas un index sémantique universel ; un vocabulaire non reconnu peut ne rien retrouver. Le moteur sportif traite encore les activités canoniques en mémoire ; aucune garantie chiffrée multi-années sur téléphone.
- Les refus/ambiguïtés empêchent les écritures concernées. Les affirmations médicales générées ne sont pas utilisées comme diagnostic ni prescription.

## Capacités externes non activées

- **Cloud IA : désactivé**, sans transport ni fournisseur payant configuré. Registre chiffré et passerelle testés ; les modes d’activation et l’envoi payant ne sont pas un service livré. Aucun compte ni abonnement créé.
- **Samsung direct : SDK non obtenu** ; le téléchargement officiel exige une connexion externe. Aucun accès direct simulé. Health Connect reste le chemin réel disponible ; permissions et fournisseur à éprouver sur appareil.
- **Strava OAuth : non configuré** ; aucun secret embarqué. Import TCX réel avec aperçu, provenance et rapprochement, sans prétendre à une synchronisation de compte.
- **Knowledge Packs :** 35 fiches documentaires embarquées, bibliothèque 1.1.0. Vérification de signature/installation/rollback testée, mais aucun éditeur ni canal distant de production configuré. Aucune mise à jour documentaire ne modifie le moteur.
- Synchronisation multi-appareils, calendrier Google/Samsung, accès médical et médicaments : non activés par ce cycle.

## Limites sportives et physiques

- Périodisation, arbitrages, charge anatomique et reprise s’appuient sur les faits et règles documentées. Ils ne constituent pas une modélisation physiologique exhaustive ou une validation clinique.
- Une dose commune « par côté » ne permet pas d’inventer une asymétrie. Calibrations spécialisées, catalogue exhaustif des annexes et tous les protocoles restent des exigences V1 ouvertes.
- Aucune nouvelle recette physique Galaxy, Doze/arrêt forcé, SQLCipher/Keystore natif, biométrie matérielle ou Play Protect. Les tests Robolectric ne remplacent pas ces essais.
- La continuité de signature devra être vérifiée sur le nouvel APK puis lors de son installation ; conserver impérativement le certificat historique.
- OSV, Lint, audit de l’historique Git, contrôle d’APK et gate doivent être rejoués sur le candidat exact avant livraison. Les preuves archivées portent leur source/date, jamais une garantie permanente de sécurité.

Références : `HANDOFF.md`, `docs/DIRECTIVE-MEGA-BETA-90.md`, `docs/COUVERTURE.md`, `docs/RECETTE.md` et `docs/evidence/assistant-benchmark/`.
