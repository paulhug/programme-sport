La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est réécrivable.

## Reprise Claude — Experience 2027 (12 octobre 2026)

Point d'entrée des livraisons : branche `handoff/experience-2027`, dossier `handoff/claude/` (index `HANDOFF.md`, fiches
L-CL-01 à L-CL-08, fusionnées par les PR #16 et #17). Le statut qui fait foi : `handoff/REGISTRE-GLOBAL.md`. Protocole :
`handoff/PROTOCOLE-LIVRAISON.md` (une PR documentaire par publication, uniquement dans `handoff/claude/`).

Sur cette branche : kit design / UX `docs/design/` (v1.5, `cf031a0`), arbitrages `docs/design/ARBITRAGES-UX-2027.md`,
revues `docs/design/REVUE-ESTHETIQUE-2027.md`, instructions Cursor `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md`, dossier
d'audit `docs/design/AUDIT-CLAUDE-2027.md`. Aucun lot postérieur à la v1.1 n'est audité ni intégré ; rien n'est validé
Android ni Galaxy. L'issue #7 n'est pas lisible par Cursor : la coordination passe par `handoff/experience-2027`.

Prochaines tâches de Claude : (1) suivre les verdicts de Mistral Audit sur L-CL-02 et L-CL-04 à L-CL-07 et corriger ce
qui est demandé, avec un nouveau SHA et une nouvelle fiche ; (2) passage 3 de la revue R10–R12 dès qu'un SHA Grok
corrige RV-13 et que Cursor a reporté L-CL-07 et fourni de nouvelles captures ; (3) revue esthétique des écrans de
Mistral Lab et de Grok à mesure que l'audit les qualifie ; (4) audit esthétique final après assemblage par Cursor.

## Checkpoint autonome plateforme

Work `chatgpt/samsung-health-android-043` : HEAD = commit contenant cette passation, base réelle
**7c90ff3e15325485e60062190c5f2f9ce7b5d2cd**. Fetch natif tenté en premier, auth Git absente ;
refs/objets vérifiés via connexion GitHub. Workspace initial propre, aucune modification perdue.
Claude début/avant code **125f1e0c970a0e7105e26ba723cdece47fa11ed1** ; dernière vérification
avant publication **e867ff28b1cb0e542cc848509cf9465ed451b741**. Deux merges Work et deux commits
Experience nouveaux lus, contrats relus ; aucun chevauchement des cinq sources plateforme de ce lot.
Aucune surface Experience touchée pendant son activité, aucun nouveau snapshot Android prétendu validé.
[Rapport/preuves](docs/PLATFORM-2027-AUTONOMOUS.md), [persistance](docs/PLATFORM-2027-PERSISTENCE-MATRIX.md).

Santé : session de pages limitée à une agrégation, deux pages/2 MiB encodés (pas une borne heap),
fermée en finally/effacement ; heads/manifeste relus. Jointure par clé + révision utilise l’index
existant, sans migration. Nouvelle fixture 6 000 heads/5 000 points, quatre fenêtres : médiane
**87,0→42,0 ms**, chunks **4→1**, octets relus **1 795 764→448 941**, résultats exacts.
40 queries heads seules : **183,2→2,0 ms**, cas typé sélectif ; aucun gain universel promis.
Ancien benchmark lot2 non refait ; projection/contextualisation fine reste coûteuse.

MapLibre : fin d’un ancien Job ne désinscrit plus sa remplaçante ; révocation l’annule bien.
MapView/AndroidView et lifecycle partagent Context/owner ; aucune vue détruite réutilisée,
callbacks tardifs/mémoire après destruction ignorés. Gestes/design/autorisations inchangés.

**27 exécutions locales ciblées vertes**, compilation Android/Compose réelle, pas de gate/CI/APK.
Rollback après writes réels, dépôts fichier neufs, backup AEAD/base indépendante, Santé portable
révisions/correction/tombstone, XML viewport hors cache prefs, propriétaires FLAG_SECURE vérifiés.
Editorial catégorie = tombstones/audit conservé ; reset global = journal vide après réouverture ;
conversation = toutes versions retirées. Pas de nouvelle politique d’effacement ni de schéma.
Brouillon/undo/viewport temporaires inchangés. Auto Backup désactivé, restore explicite seulement.
Planner Work par domaines disponible, mesure fine opt-in, sans exécution automatique.
Framework SQLite/Java AEAD/recréation simulée ≠ SQLCipher JNI, mort OS/power-loss ou Galaxy.
MapLibre JNI/GPU/mémoire physique, captures FLAG_SECURE et Keystore restent à valider sur appareil.

## Règle canonique permanente

**Toute préparation Work destinée à Claude est candidate et non normative jusqu’à adoption explicite
par Claude. Claude peut l’utiliser, la modifier ou la rejeter sans considération du coût déjà engagé.**
Primitives/interfaces/adaptateurs paramétrables tant que la solution est ouverte ; ne jamais figer
une hypothèse ni invoquer tests verts, finition, performances ou heures investies pour imposer adoption.
Statuts : CANDIDAT — NON INTÉGRÉ ; PRÉPARATION PLATEFORME — NON NORMATIVE ; VALIDÉ TECHNIQUEMENT —
DÉCISION PRODUIT OUVERTE ; ADOPTÉ PAR CLAUDE ; ADAPTÉ PAR CLAUDE ; REJETÉ / SUPERSEDED.

> Les éléments Work préparés pendant ta pause sont des capacités candidates et non des décisions déjà prises. Audite-les avant utilisation. Tu es libre de les adopter, adapter ou rejeter entièrement. Leur existence ne constitue pas une contrainte d’architecture.

À la reprise Claude : lire le nouveau HEAD Work, identifier les préparations, vérifier correspondance
à son architecture actuelle et absence d’hypothèse ouverte figée, accepter/adapter/rejeter librement,
documenter l’arbitrage. Aucun composant de ce lot n’est réputé adopté par sa seule présence.

## Arbitrage Claude observé à e867ff2, sans intégration Work

[Host 7c90](docs/PLATFORM-2027-EXPLORER-HOST.md) : **REJETÉ / SUPERSEDED comme écran**, mesures
historiques conservées. Saver sans scène et validation worker, Editorial durable/binding et dessin
natif : **ADOPTÉ PAR CLAUDE**. Runtime Explorer et patch Today : **ADAPTÉ PAR CLAUDE**. Bridge accessible,
selection policy et compensation viewport candidats : **REJETÉ / SUPERSEDED**, remplacés par ses
propres SelectTarget/cadre stable. Ce sont ses décisions explicites, pas une adoption Work du cycle.
Aucun module Claude fusionné dans Work ; aucun ancien écran remplacé dans Work.
Nouveaux relais Assistant : contexte temporel, retour à lecture et règle de journée ON_RESUME.
À préparer dans un lot explicitement consacré au nouveau contrat ; aucun seuil UX changé ici.
Nouveau Compose Claude à compiler/tester sur snapshot exact lors du prochain lot de frontière,
typographie/TalkBack/Galaxy encore ouverts. Contrat Exercise §10 : phrase finale Saver reconstruisant
une scène périmée ; code e867 et corps du contrat adoptent bien le decode sans scène.
[Pause 1e10499](docs/PLATFORM-2027-CLAUDE-PAUSE.md) : diagnostic workflow/attentes Today acquis.
[Lot3](docs/PLATFORM-2027-LOT3-VALIDATION.md) et [lot2](docs/PLATFORM-2027-LOT2-VALIDATION.md) acquis,
leurs benchmarks non recommencés. Les [P46-01…10](KNOWN_ISSUES.md) restent ouverts physiquement.

## Reprise suivante

Lot arrêté après un checkpoint cohérent poussé. Fetch et deux refs réelles, préserver local,
lire les nouveaux deltas avant code. Claude garde Experience/produit/visuels/pédagogie/éditorial,
Work Android/données/sécurité/performance. Ne pas travailler sur ses surfaces tant qu’il avance,
sauf relais nouveau explicite. Réévaluer tout candidat sans sunk cost ; tests des seules frontières
modifiées. Pas de candidate/Release/CI complète lancée par ce checkpoint.

## Dernière APK réelle

0.46.0/code56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests),
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`.
[Preuves](docs/GATE-V2-RUN53.md). Ce checkpoint n’y figure pas. Version/signature inchangées.
