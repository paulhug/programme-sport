# Programme Sport — reprise Experience 2027

Android natif Kotlin/Compose, données Room/SQLCipher et moteur sportif déterministe. Local/offline par défaut. La **0.46.0 / code 56** est un socle fonctionnel, **pas la cible UX** ; la recette physique signale des défauts. Aucun score, mesure ou raccord fictif.

## Reprise en cinq minutes

Lire [AGENTS](AGENTS.md), [PROJECT-LAWS](PROJECT-LAWS.md), [HANDOFF](HANDOFF.md), [DECISIONS](DECISIONS.md), [KNOWN_ISSUES](KNOWN_ISSUES.md), puis l’aperçu de [BOUNDARIES-2027](docs/BOUNDARIES-2027.md). Ces fichiers indiquent quoi protéger, remplacer et inventer. L’inventaire détaillé de BOUNDARIES est une référence par contrat, pas un rituel de relecture intégrale avant chaque petit lot.

Conception : [EXPERIENCE-2027](docs/EXPERIENCE-2027.md), [VISUAL-DIRECTION-2027](docs/VISUAL-DIRECTION-2027.md). Les intentions Figma/Samsung deviennent interactions vivantes et inspirations sans plafond. Aucun écran ancien, wrapper, flow, renderer ou test structurel n’est intangible.

Work : `chatgpt/samsung-health-android-043` ; Claude : `claude/v2-specialized-systems`. HEAD vérifiés dans HANDOFF, revue sélective dans [la revue Claude](docs/REVUE-INTEGRATION-CLAUDE-V2.md). Ne pas recommencer Run57 ni un lot déjà réalisé.

## Produit et preuves

APK Run57 issue de `a5616c75f26888676e8d61477f66e70edfdee46c`, 2 015 tests CI verts et contrôles/signature ; artefact exact récupéré. [Index des preuves](docs/GATE-V2-RUN53.md), [missions physiques](docs/RECETTE-V2-GALAXY.md). Source documentaire plus récente ≠ nouvelle candidate produit. Une suite verte ne ferme pas les défauts Galaxy.

[Architecture actuelle](docs/ARCHITECTURE.md), [modèle de menace](docs/MODELE-DE-MENACE.md), [historique intégral archivé](docs/archive/pre-experience-2027/README.md), [CHANGELOG](CHANGELOG.md). Les contrats/versionnements historiques restent consultables ; leurs UI, priorités de cycle et gels sont **SUPERSEDED**.

## Travail technique

Tests locaux/ciblés pendant développement, Actions lorsqu’une preuve utile ne peut raisonnablement être obtenue localement, gate complet seulement sur une vraie candidate consolidée. Pas de micro-bêta. Aucun gate/build pour la présente réorganisation documentaire.

Outillage : [banc JVM local](tools/local-jvm-harness/README.md), [restauration Android](docs/RESTAURATION-BANC-0.22.md), [workflow Git](docs/GIT-WORKFLOW.md), `tools/build_isolated.py`, `tools/check_*.py`, workflows explicitement bornés. Leur fonctionnement réel/configuration prime sur les numéros de tests ou versions d’un ancien README. Les contrôles de noms/structure s’adaptent à une refonte légitime tout en gardant la preuve de capacité.

Secrets/keystore/SDK privé/données personnelles hors dépôt et artefacts. Clé historique conservée ; installation de recette en mise à jour sans effacement. Canal Samsung privé actuel, aucun tag/Release créé par ce checkpoint.
