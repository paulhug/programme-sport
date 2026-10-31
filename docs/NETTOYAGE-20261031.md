# Nettoyage du dépôt — 31 octobre 2026

Autorisé par le propriétaire. Exécuté par Claude, sans réécriture d'historique ni perte de code.

## Fait

- **`main` = tronc 2027** : `6ee26673` → `4a042146` (avance rapide ; convergence Codex du 31/10 + ancienne `main` fusionnée + D-18). Ancienne `main` archivée en branche `archive/main-avant-nettoyage-20261031`.
- **27 PR fermées** (consultables, rouvrables) : contenu déjà dans `main` (#86, #95, #99, #102, #106, #107, #112, #209, #243, #246, #249), fichiers identiques dans `main` (#124, #234), anciens relais `handoff/` documentaires (#35, #42, #67, #68, #69, #70, #71, #75, #78, #82, #89, #96, #97, #103).

## À exécuter (refusé par le canal de cette session) : 46 branches sans aucun commit propre

Chacune a été vérifiée comme **entièrement contenue dans `main`** : sa suppression ne fait rien perdre. Commande, depuis un clone à jour :

```sh
git push origin --delete \
  chatgpt/samsung-health-android-043 \
  chatgpt/samsung-health-direct \
  claude/dreamy-ride-lzuhsy \
  claude/programme-sport-handoff-jjr9go \
  claude/ux-refonte-20261025 \
  codex/copilot-functional-convergence-20261027 \
  codex/editorial-export-fixture-20261013 \
  codex/experience-convergence-p4-20261027 \
  codex/health-multisource-ui-thread-20261013 \
  cursor/admission-pr61-pr62-bf5f \
  cursor/admit-ux-76-77-bf5f \
  cursor/android-convergence-2027 \
  cursor/android-convergence-bf5f \
  cursor/explorer-error-card-bf5f \
  cursor/gpx-import-stall-bf5f \
  cursor/health-freshness-oct5-bf5f \
  cursor/health-home-h1-h11-bf5f \
  cursor/health-home-restore-bf5f \
  cursor/health-multisource-compose-v2-bf5f \
  cursor/health-multiyear-history-bf5f \
  cursor/health-sync-dates-bf5f \
  cursor/journal-confirmation-state-bf5f \
  cursor/outdoor-departure-map-bf5f \
  cursor/preview-047-bf5f \
  cursor/preview-047-static-bf5f \
  cursor/route-outage-diagnostic-bf5f \
  cursor/search-route-back-bf5f \
  cursor/session-change-bf5f \
  cursor/session-change-guards-bf5f \
  cursor/session-recheck-clock-bf5f \
  cursor/shuttle-audio-close-bf5f \
  cursor/usability-data-control-bf5f \
  cursor/ux-beta-046-cl19-bf5f \
  cursor/ux-crosscheck-73007779-bf5f \
  cursor/ux-illustrations-cl17-bf5f \
  cursor/ux-outdoor-shell-bf5f \
  cursor/ux-session-switch-contract-bf5f \
  cycle/mega-beta-90 \
  grok/qualif-codex-pr99-22b3f3ab \
  integration/experience-2027 \
  lot/run52-physical-feedback-gate \
  work/convergence-preview-20261017 \
  work/fix-samsung-lint-indentation-20261013 \
  work/preview048-compose-owner-thread-20261017 \
  work/preview048-native-owner-barrier-20261017 \
  work/samsung-preview-prevalidation-20261013
```

Conservées : `beta/*` (références des bêtas), branches portant une PR ouverte, branches actives des agents, ~390 branches non fusionnées.

## PR encore ouvertes, à trier au cas par cas (contiennent du code absent de `main`)

| PR | Date | Fichiers différents de `main` | dont code | dont tests |
|---|---|---|---|---|
| #66 | 2026-10-14 | 6 | 2 | 0 |
| #57 | 2026-10-14 | 8 | 5 | 1 |
| #83 | 2026-10-17 | 21 | 3 | 3 |
| #91 | 2026-10-17 | 5 | 5 | 1 |
| #105 | 2026-10-18 | 17 | 11 | 1 |
| #100 | 2026-10-18 | 32 | 5 | 1 |
| #98 | 2026-10-18 | 46 | 4 | 0 |
| #114 | 2026-10-19 | 1 | 1 | 0 |
| #142 | 2026-10-19 | 1 | 1 | 1 |
| #122 | 2026-10-19 | 1 | 1 | 1 |
| #111 | 2026-10-19 | 110 | 3 | 2 |
| #118 | 2026-10-19 | 11 | 11 | 1 |
| #113 | 2026-10-19 | 5 | 5 | 3 |
| #108 | 2026-10-19 | 11 | 11 | 4 |
| #119 | 2026-10-19 | 3 | 2 | 1 |
| #134 | 2026-10-19 | 3 | 3 | 0 |
| #121 | 2026-10-19 | 12 | 12 | 2 |
| #117 | 2026-10-19 | 5 | 5 | 3 |
| #109 | 2026-10-19 | 16 | 16 | 2 |
| #126 | 2026-10-19 | 14 | 14 | 3 |
| #123 | 2026-10-19 | 3 | 3 | 3 |
| #130 | 2026-10-19 | 18 | 18 | 5 |
| #116 | 2026-10-19 | 30 | 3 | 0 |
| #138 | 2026-10-19 | 22 | 21 | 6 |
| #120 | 2026-10-19 | 34 | 7 | 0 |
| #110 | 2026-10-19 | 51 | 2 | 1 |
| #127 | 2026-10-19 | 36 | 8 | 2 |
| #131 | 2026-10-19 | 37 | 9 | 2 |
| #129 | 2026-10-19 | 3 | 2 | 1 |
| #133 | 2026-10-19 | 3 | 3 | 0 |
| #145 | 2026-10-20 | 18 | 17 | 4 |
| #146 | 2026-10-25 | 9 | 7 | 0 |
| #150 | 2026-10-25 | 25 | 24 | 8 |
| #151 | 2026-10-25 | 67 | 34 | 11 |
| #161 | 2026-10-26 | 18 | 7 | 3 |
| #164 | 2026-10-26 | 18 | 5 | 1 |
| #162 | 2026-10-26 | 7 | 5 | 1 |
| #154 | 2026-10-26 | 16 | 13 | 4 |
| #160 | 2026-10-26 | 30 | 6 | 3 |
| #163 | 2026-10-26 | 200 | 15 | 6 |
| #173 | 2026-10-27 | 78 | 8 | 3 |
| #178 | 2026-10-27 | 229 | 17 | 6 |
| #182 | 2026-10-27 | 329 | 16 | 6 |
| #188 | 2026-10-27 | 336 | 23 | 7 |
| #165 | 2026-10-27 | 31 | 26 | 6 |
| #197 | 2026-10-27 | 338 | 25 | 7 |
| #172 | 2026-10-27 | 243 | 16 | 7 |
| #211 | 2026-10-27 | 339 | 26 | 8 |
| #217 | 2026-10-27 | 341 | 28 | 11 |
| #230 | 2026-10-28 | 11 | 2 | 0 |
| #232 | 2026-10-28 | 120 | 8 | 1 |
| #226 | 2026-10-28 | 5 | 2 | 1 |
| #229 | 2026-10-28 | 6 | 2 | 2 |
| #225 | 2026-10-28 | 22 | 15 | 1 |
| #237 | 2026-10-29 | 13 | 3 | 1 |
| #233 | 2026-10-29 | 90 | 2 | 2 |
| #235 | 2026-10-29 | 16 | 12 | 1 |
| #240 | 2026-10-30 | 1 | 1 | 0 |
| #242 | 2026-10-30 | 6 | 2 | 1 |
| #244 | 2026-10-30 | 6 | 4 | 1 |
| #241 | 2026-10-30 | 7 | 5 | 2 |
| #239 | 2026-10-30 | 276 | 11 | 3 |
| #245 | 2026-10-30 | 79 | 6 | 2 |
| #248 | 2026-10-31 | 11 | 2 | 1 |
| #251 | 2026-10-31 | 14 | 11 | 5 |
| #250 | 2026-10-31 | 80 | 80 | 26 |

Règle de tri proposée : une PR antérieure au 25/10 dont le domaine a été refondu depuis (Experience 2027) est dépassée ; une PR récente du Chemin (#225-#239) attend la décision de Claude ; une PR d'agent actif (#242, #244, #245, #248, #250, #251) suit la directive D-17.

## Tri des PR avec code (31/10, second passage)

Méthode : fusion à blanc de chaque PR sur `main` (`git merge-tree`), puis part des lignes ajoutées déjà présentes dans `main`.

**Fermées (43), avec commentaire, réouvrables :**
- reçus, qualifications, documents de campagne (22) : #57, 66, 83, 98, 100, 110, 111, 113, 116, 117, 120, 123, 129, 131, 145, 146, 160, 162, 164, 165, 172, 240 ;
- code déjà dans `main` (≥ 90 % des lignes, ou correctif vérifié à la main) (15) : #91, 108, 109, 114, 118, 119, 121, 122, 126, 127, 130, 133, 134, 142, 241 ;
- croquis entièrement contenus dans #217 (6) : #173, 178, 182, 188, 197, 211.

**Gardées, à décider par leur porteur :**
- #105 (90 % dans `main`) et #138 (86 %) : reste réel mais en conflit, à reprendre seulement si utile ;
- croquis #150, 151, 154, 163, 217, 232 : chaîne visuelle encore non intégrée (#232 : 0 % dans `main`) ;
- #161 : test natif de retour système, absent de `main` (Codex) ;
- Le Chemin (#225–#239, dont #230) et agents actifs (#242, 244, 245, 248, 250, 251).
