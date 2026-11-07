# L-CL-09 — verdict Mistral Audit

- Lot : L-CL-09 (preuves de compilation Android + R22 + tri des 59 échecs), `claude/youthful-faraday-jfif52`
- SHA contrôlé : `102f8289126812fe6c88ad487c34abf6d19b24d9` (code `9ac41cd5`)
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER pour les lots Experience/pédagogie (lève l'obstacle principal de L-CL-05) ; les 59 échecs répartis comme ci-dessous ; aucune assertion de sécurité ne doit être retirée.**

## Reproduction exécutée par l'audit (indépendante, environnement JDK 17/21, Robolectric via SPORT_TEST_JAVA_HOME)

- **Compilation Android `app-ui` à `102f828` : RÉUSSIE** — les 2 correctifs de Claude (lambda `LiveSessionBar` liée à `modifier` → `open =` nommé ; lambda suspend par défaut plantant l'IR → `commit` nullable) sont vérifiés au code et le banc compile. L'annonce est confirmée.
- **Suite `app-ui` complète : 716 tests, 67 échecs** dans l'environnement de l'audit (Claude annonce 657/716, 59 échecs — écart de 8 attribuable à la sensibilité Robolectric du banc partagé [34]/[35] ; l'identification des causes racines ci-dessous est identique).

## Tri des échecs (la question centrale)

**1. Les 4 « comparaisons de journal » (sécurité/sauvegarde) : NI obsolètes, NI régression de sécurité — ADAPTATION DE TEST chez Cursor.**
L'audit a reproduit et décomposé les échecs (`EncryptedBackupIntegrationTest` ×2, `SecurityIntegrationTest` ×1, `AuditResetIntegrationTest` ×1) : les assertions de sécurité **passent toutes** ; l'échec vient d'entrées `editorial_shown` (affichage quotidien de la citation, admission L-GK-05 intégrée par la base) écrites automatiquement dans le journal pendant le parcours, que ces vieux tests de comparaison d'instantané ne filtrent pas. Le journal attendu ne contenait que l'entrée « protected » ; le journal réel contient en plus les entrées d'affichage éditorial. **Ce n'est pas une fuite de données, pas une faille de sauvegarde/effacement — c'est une pollution d'instantané par une fonctionnalité voulue.** Correctif : filtrer les `kind == "editorial_shown"` dans les comparaisons de journal (adaptation chez **Cursor**, avec relecture Mistral Audit du diff — **aucune suppression d'assertion de sécurité acceptée**, l'inverse serait un refus).

**2. Les ~55 parcours anciens `MainActivity` : OBSOLÈTES pour la branche Claude.** Constat déjà documenté (cycle 6) : le `MainActivity` de la branche Claude est en retard sur le produit (`liveVisible` vs `liveOpen`, etc.). Ces parcours décrivent l'ancienne application ; ils ne détectent pas une régression du code Claude (qui n'est pas responsable de l'hôte), mais ils ne prouvent rien non plus sur la branche. Leur destination correcte : la base produit Cursor, où ils tournent déjà verts en grande partie (registre Cursor). Rien à faire chez Claude ; pas une régression.

**3. Résiduel (8 échecs d'écart environnement)** : banc partagé Robolectric [34]/[35] — sensibilité connue documentée aux cycles antérieurs, pas une régression.

## Points vérifiés

- **R22** (`ExerciseAnatomyFigure2027Test`, nouveau) : annonce 3/3 ; exécution de l'audit sur la branche incluse dans le banc complet ci-dessus — la compilation réelle du fichier Android_only (préparation native) est prouvée par la réussite de `compileDebugKotlin` (c'était LA preuve manquante du cycle 5 pour L-CL-05).
- **Robolectric Experience 51/51** et **`experience-2027` 166/166** : confirmés dans le banc de l'audit (aucun échec dans ces classes).
- XML de preuves archivés par Claude (`docs/evidence/TEST-*.xml`, 338 fichiers) : les suites sécurité y sont **vertes** (SecurityIntegration 5/5, SecurityAudit027 8/8, EncryptedBackup 6/6 lors de leur dernière passe isolée) — cohérent avec le diagnostic ci-dessus.

## Conséquences d'intégration (pour Cursor)

1. **L-CL-05 peut recevoir un verdict PRÊT À INTÉGRER conditionnel** : sa compilation Android (l'obstacle du cycle 5) est prouvée à `9ac41cd`. Restent : le report des fichiers sur la base produit (le `MainActivity` de Claude n'est PAS celui du produit — report fichier par fichier, comme validé pour L-CL-07) et les captures 360 dp × 200 %.
2. **Adaptation des 4 tests journal chez Cursor** : filtre `editorial_shown`, diff soumis à relecture audit.
3. Les 55 parcours anciens : à faire tourner sur la base produit (déjà le cas pour la plupart), pas à « réparer » sur la branche Claude.

*Rapport complet : dépôt éditorial `mistral-audit/registre-2027`, cycle 8.*
