# Contre-enquête Claude — échec du run 95 (Bêta Révélation)

Run [40102709138](https://github.com/paulhug/programme-sport/actions/runs/40102709138) (#95), `build-preview.yml`,
commit `e590de31`. Enquête indépendante de celle de Codex, menée dans des copies de travail séparées ; aucune écriture
sur la branche Codex, aucun lancement Actions. Artefacts téléchargés et vérifiés : tests
`e8488cd9…` (12562974218), lint `d69147fa…` (12563787535).

## Ce qui a échoué

| Job | Résultat | Cause |
| --- | --- | --- |
| Provenance, sécurité et SDK officiel | vert | — |
| Android Lint Preview | rouge | 2 erreurs `StateFlowValueCalledInComposition` |
| Campagne complète (JVM et Robolectric) | rouge | `app-ui` arrêté au **premier** échec : 125 tests sur ≈ 1 479 |
| Assembler, signer, vérifier | sauté | dépend des deux précédents |

Les huit autres modules ont été exécutés en entier et sont verts (engine-core 1 696, experience-2027 399,
connectors 163, domain-model 105, exercise-visual-2027 75, editorial-2027 40, data-local 36, content 3).

## Point que le premier diagnostic ne montre pas

La campagne `app-ui` s'arrête au premier échec : le « un seul échec » de la CI ne veut pas dire un seul défaut. Toute
la suite `app-ui` rejouée localement sur `e590de31` (avec la seule fixture Assistant corrigée) donne **1 479 tests,
5 échecs déterministes** (chacun reproduit seul) : il en restait quatre derrière le premier.

## Causes, datées par bissection

Aucune n'est un défaut du produit : quatre tests n'ont pas suivi des changements voulus du produit, deux lectures
de `StateFlow` en composition sont de vrais défauts (sans effet de données).

1. **Reçu de modèle Assistant au nouveau format** — `b63c21be` (23 oct. 22:50) exige `…:sha256-v2` pour le chemin
   rapide ; deux tests écrivaient l'ancien format. Test vert à `acad7e7e`, rouge depuis `b63c21be`.
   - `AssistantFileIdentityRecipeTest.rejectedDigest…` — corrigé par Codex `c4b3a6b5` (identique au correctif Claude).
   - `AssistantRuntimeEvidenceTest.filePresenceReceipt…` — **non vu** par la CI ; même correction, ligne 22.
2. **Position courante au démarrage d'une sortie** — `827f3155` (23 oct. 10:14) ajoute `getCurrentLocation` par
   fournisseur ; Robolectric y enregistre un second écouteur GPS temporaire, et `OutdoorNotificationServiceTest.emit`
   exigeait un seul écouteur (`.single()`). Trois cas rouges. En production, les deux livrent au même rappel et une
   position déjà retenue est ignorée : pas de doublon. Correction : livrer la position comme Android, à tous les
   écouteurs (`simulateLocation`), ce qui exerce le dédoublonnage du produit.
3. **Lecture Santé par tranches** — `4697263a` (23 oct. 09:23) lit les longues périodes par tranches du cache
   persistant ; une tranche vide signale un repère de progression. `HealthPlatformPerformanceTest.sparseFine…`
   comptait exactement 2 visites (49 à `4697263a`, 5 aujourd'hui). Vert à `1901349a`, rouge depuis `4697263a`.
   Aucune régression de performance (pas de parcours jour par jour). Correction : vérifier la propriété voulue — les
   jours mesurés sont visités, toute autre visite est un début de tranche, et au plus 60 visites pour 4 ans.
4. **Lint** — `NativeMap.kt:313` et `Screens.kt:738` lisaient `StateFlow.value` pendant la composition alors que l'état
   était déjà observé. Correction identique au patch proposé par Codex (`run95-production-proposal.diff`).

## Preuves (locales, sans SDK Samsung officiel ni signature)

- `app-ui` complet avec les corrections : **1 479 tests, 0 échec** (avant : 5 échecs).
- `lintPreview` avec les corrections : **0 erreur**, 55 avertissements (avant, en CI : 2 erreurs, mêmes avertissements).
- Sur la branche Claude (fixture Codex reçue) : classes touchées + Studio + carte Outdoor vertes.

## Avis Experience sur les deux corrections de production

Favorable : `Screens.kt` (école de natation du Studio, lot Claude) et `NativeMap.kt` affichent exactement les mêmes
valeurs ; ils suivent désormais les mises à jour au lieu de les lire une fois. Elles n'affectent aucun écran visé
par le visa Experience (`ce2dadaa`), qui s'étend à ces deux corrections telles que dans `run95-production-proposal.diff`.

## Ce qu'il reste à faire, hors Claude

Recevoir les fichiers (trois tests + deux corrections de production), puis relancer le run : la décision et le
lancement appartiennent au propriétaire et à Codex. Le lint et la campagne CI tournent avec le SDK officiel ; ce
point reste à confirmer par le run.

## Autorisation (24 octobre 2026)

Le propriétaire autorise l'intégration des deux corrections de production et la relance du run ; transmis à Codex
(relais `CW-RUN95-001`, PR #146), avec les trois corrections de test indispensables au passage de la campagne.
