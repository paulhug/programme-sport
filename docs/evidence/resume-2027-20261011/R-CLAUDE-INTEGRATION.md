# R — convergence sélective Claude, 12 octobre2026

Base Work Q1 0d7369e92fd6f3591e81ebafc333c7adab3b4269 ; Claude source figée023b59080614570f4e13e55ec57191ec62b5cd80, comparaison depuisa6a2326. Aucun moteur ni corpus éditorial ajouté.

CW-A11Y-001 : graphes Santé (marges et hauteur mesurées, étiquettes sans chevauchement, hypnogramme/régularité) et profil Outdoor (pied mesuré, altitudes dans le cadre, unités insécables). Aucun calcul/source/valeur métier modifié. Étiquettes omises en cas de collision ≠ données supprimées ; lecture exacte et actions sémantiques conservées.

CW-STATES-001 : Reading2027/Unavailable2027/depthTransition, attente explicite Santé/explorateur/bibliothèque, retry calcul Programmes/Progrès, état de défilement sauvegardé par lieu.

Deux adaptations Android indispensables : ExplorerKit garde codec.key et le pipeline préparé Work ; ProgressPlace garde la gestion d'objectif durable et calcule les faits d'un objectif devenu inactif dans son détail, sans le remettre dans l'accueil actif. Le calcul de l'accueil ne dépend plus de l'ouverture du détail, afin que la transition et son SaveableStateHolder survivent. Aucun effacement/migration/permission.

Tests ajoutés : retour depuis20objectifs synthétiques avec même position observée, sans rescroll au retour ; relance effective d'un calcul échoué via les primitives (ce test ne prouve pas seul le branchement de toutes les vues) ; graphe Santé qui grandit à200% en gardant faits/source/point exact sélectionnable. Les tests existants de pause/archivage et édition d'objectif doivent aussi passer. Compilation stricte et six classes ciblées sous Robolectric SDK34 ; aucun ART/physique/Galaxy dans cette campagne Experience.

Statut à publication : CODÉ, trois gardes CI verts ; nouveaux tests non exécutés localement (JDK17 sans checkout/build Android complet). Aucun résultat Robolectric R annoncé avant reçu. Q natif38181370533 continue sur sa source figéeQ1 ; aucune annulation.

PR laboratoire vérifiées : Grok#3 ebc86ba7eafa22b52d8e7361f0f7f065dd5ad8e7 et Mistral#4 881530f13a49f7563c0cc949b82688b51b01a980, toutes deux ouvertes en brouillon sur programme-sport-lab. Correctifs plus récents à requalifier séparément ; aucune adoption automatique.
