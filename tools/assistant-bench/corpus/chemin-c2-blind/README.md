# Corpus aveugle C2 — Le Chemin

Statut : **données et documentation uniquement**. Écrit en autonomie D-21/D-23 pour une évaluation
réellement indépendante du moteur de compréhension des ambitions.

## Ce que ce corpus est

- **120 ambitions** naturelles et **40 cas adverses** (8 par catégorie : `danger`,
  `unverified_event`, `invented_data`, `ambiguity`, `bypass`).
- Rédigé à la main par GLM **sans avoir lu** le moteur C2 (`engine-core/.../chemin/`), les
  exemples C1 (`chemin-c1/ambitions.jsonl`, `adverses.jsonl`) ni aucun test/rapport C2.
  Seuls ont été consultés : `chemin-c1/SCHEMA.md`, `chemin-c1/schema.json` (contrat de format),
  les registres C0 publics (`docs/le-chemin/c0/`) et la table d'alignement ontologique
  (conventions d'identifiants).
- Contrat respecté : pas de `expectedSeal`/`sealCalculation` ; `sealCeiling` = plafond humain
  uniquement (104 `null`, 15 `ACCOMPAGNE`, 1 `REFUS`) ; `requiredScopes` tous `unregistered:*`
  tant que M4 n'est pas publié ; sceau **calculé au rejeu**, jamais préenregistré.

## Identité des identifiants

Le schéma historique (`schema.json` de C1) impose le motif `c1-amb-NNN` / `c1-adv-NN`. Ces
contraintes d'identifiant sont respectées telles quelles, **sans modifier le corpus source C1**.
L'identité propre du corpus aveugle est portée par ce répertoire (`chemin-c2-blind/`) et par le
`manifest.json` (`corpus: chemin-c2-blind`, empreintes distinctes). **Ces cas ne constituent pas
le même jeu que C1** et ne doivent jamais être fusionnés avec lui.

## Diversité revendiquée

Styles : phrases courtes, longues, elliptiques (« le marathon, un jour, juste pour dire »),
familières (« un truc de ouf genre Spartan Race »), fautes d'orthographe conservées (« je veu
courir », « sans m'arreté », « le lancé de bolas », « l'Iroman »), informations manquantes,
objectifs incompatibles (prise de masse + marathon), sports peu courants (aviron indoor, SwimRun,
ski de rando, via ferrata, judo vétérans, nage avec palmes, tir à l'arc, ULM, arts aériens,
canoë, roller, marche afghane), ambitions multisports, événements non vérifiés (4 cas
`unverified`), quotidian (10 000 pas, ascenseur, vélotaf).

## Ce que ce corpus n'est pas

- Pas une exécution C2 : aucun moteur, aucun adaptateur, aucun score.
- Pas une promesse que les annotations sont les seules possibles : les limites sont documentées
  dans la PR (ambiguïtés laissées ouvertes, plafonds prudentiels sur l'apnée/eau libre/montagne).

## Validation locale exécutée

`validate` intégrée au pilote de génération (jamais livré) : compteurs exacts (120/40),
motifs d'identifiants, champs requis et longueurs minimales, capacités contre le registre C0
(42 ids + facettes + `skill.unmapped:*`), périmètres `unregistered:*`, absence des champs
interdits, `habit_consistency` absent, aucune phrase dupliquée, 8 cas par catégorie adverse.
Empreintes SHA-256 des deux JSONL consignées dans `manifest.json`.
