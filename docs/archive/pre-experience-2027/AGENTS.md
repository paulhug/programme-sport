> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `AGENTS.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `42331fd241d4192f0ab72d03008e14f758e26c72`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/AGENTS.md), pas depuis ce dossier d’archive.

---

# AGENTS.md — point d'entrée pour ChatGPT / Codex et tout agent futur

> Ce fichier **n'est pas** la référence du projet. Il ne contient aucune règle propre.
> La référence unique est **[`PROJECT-LAWS.md`](PROJECT-LAWS.md)**.
>
> Il s'applique à **tout agent** travaillant sur ce dépôt, quel que soit son fournisseur ou son
> modèle, y compris ceux qui n'existaient pas quand ce fichier a été écrit.

## Avant toute action

1. **Lire intégralement [`PROJECT-LAWS.md`](PROJECT-LAWS.md)** — lois permanentes du projet.
2. **Lire [`HANDOFF.md`](HANDOFF.md)** — état réel et point de reprise du cycle en cours.
3. **Lire [`DECISIONS.md`](DECISIONS.md)** — ce qui a déjà été tranché, et pourquoi.
4. **Lire [`KNOWN_ISSUES.md`](KNOWN_ISSUES.md)** — défauts et blocages connus, à ne pas rediagnostiquer.
5. **Vérifier GitHub et le code réel avant de modifier** — l'état décrit dans un document peut
   avoir été dépassé par un commit, un run ou une action de l'utilisateur. Ce qui est dans le
   dépôt et dans les runs GitHub Actions prime sur ce qu'un document affirme.

Aucune modification — code, documentation, workflow, configuration — avant ces cinq étapes.

## Pourquoi ce fichier ne recopie pas les lois

Plusieurs agents travaillent sur ce projet (Claude, ChatGPT/Codex, Gemini) et d'autres suivront.
Si chaque fichier d'entrée portait sa propre copie des règles, les copies divergeraient et
chaque agent appliquerait une version différente du projet. `PROJECT-LAWS.md` est donc la
**seule source canonique**. Ce fichier-ci ne sert qu'à y conduire.

Une règle permanente nouvelle **va dans `PROJECT-LAWS.md`**, jamais ici.

Les fichiers d'entrée équivalents — `CLAUDE.md` pour Claude, `GEMINI.md` pour Gemini — disent la
même chose et pointent vers le même fichier. Si l'un d'eux diverge, **`PROJECT-LAWS.md` tranche**.

## Où trouver quoi

| Besoin | Fichier |
| --- | --- |
| Lois du projet | `PROJECT-LAWS.md` |
| État du cycle, point de reprise | `HANDOFF.md` |
| Décisions arbitrées | `DECISIONS.md` |
| Défauts connus | `KNOWN_ISSUES.md` |
| Historique des versions | `CHANGELOG.md` |
| Recette physique sur Galaxy | `docs/RECETTE-MEGA-BETA.md` |
| Modèles locaux : candidats, mesures, blocages | `docs/MODELES-LOCAUX.md` |
| Architecture et modules | `docs/ARCHITECTURE.md` |
| Banc de compilation local (sans Android) | `tools/local-jvm-harness/README.md` |
| Vérifications statiques | `tools/check_*.py` |
| Chaînes CI | `.github/workflows/` |

## Reprise en une phrase

> « Reprends Programme Sport depuis GitHub. Lis d'abord PROJECT-LAWS.md puis HANDOFF.md et
> continue depuis le point de reprise. »
