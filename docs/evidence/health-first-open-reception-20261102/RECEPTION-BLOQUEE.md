# #279 — réception suspendue, WIP non qualifié

Base reçue #278 : `b6b2cfc0e1b95046ccccf28ebcd8d344a9ba8803`. Source distante vérifiée : `glm/health-dense-first-open-20261102@8805f2bda72479c890fc31e2084105a0e3303a9c`, explicitement empilée sur #275 `e877c6c4f19a1c98ebbbd91ddd77330eb74e826f`.

Le delta complet `e877c6c4..8805f2bd` s’applique sans conflit : cinq fichiers reçus, identiques octet par octet à la source ; leurs bases attendues étaient identiques à #278. Aucun ancien historique ni code rejeté #269 reçu. Aucun lecteur GLM corrigé ici.

## Qualification limitée Linux

- `HealthDenseFirstOpenTest` : **4 réussis, 0 échec**.
- `HealthDenseRescueZoneReceptionTest` : **1 échec, 0 erreur**. L’ensemble des cinq cas reste rouge : cette branche est hors convergence.
- Robolectric SDK 34, Framework SQLite natif, Gradle 9.6.0, Java 17 / runner Java 21, dépendances vérifiées strictement. Aucun résultat Galaxy/ART ou SQLCipher JNI.
- Les 41 tests et le benchmark rapportés dans [la PR source #279](https://github.com/paulhug/programme-sport/pull/279) restent des preuves déclarées par GLM sur sa source. Ils ne sont pas réexécutés ni requalifiés ici.

## Contrepreuve reproductible

Méthode : `HealthDenseRescueZoneReceptionTest.changingZoneOnSameStoreMustMatchFreshScanBeyondOriginalInstantWindow`.

Même fixture synthétique que le test livré, plus une sieste déjà importée **avant toutes les lectures**, à `2026-10-01T03:00:00Z`. Refus du tableau de bord dans `Europe/Paris`, jusqu’au 30 septembre : le secours s’arrête à `2026-09-30T22:00:00Z`. Le même magasin reçoit ensuite une demande de résumé des mêmes jours civils dans `America/Los_Angeles`, finissant à `2026-10-01T07:00:00Z`.

La condition de couverture en `LocalDate` accepte à tort ce secours. Le résumé réutilisé renvoie **1 586** observations `sleep_duration`, contre **1 587** pour un `HealthDataStore` neuf qui balaie la même base et le même intervalle. Les deux annoncent `limited=false`. Aucun import ni correction n’intervient entre le secours et ces résumés.

`HealthDenseRescue` ne porte pas de fuseau ; sa consommation ne vérifie pas que la fenêtre d’Instants demandée est contenue dans la couverture réellement projetée. Le résultat omet donc une observation connue tout en se déclarant complet. Correction à traiter dans le lot GLM, puis preuves ciblées à reprendre.

Commande exacte exécutée depuis `/workspace/health-first-open-reception` (wrapper configurant les versions Java et la vérification stricte) :

```sh
bash /tmp/health-first-open-reception-gradle.sh :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.HealthDenseFirstOpenTest --tests com.programmesport.adaptive.HealthDenseRescueZoneReceptionTest
```

Le wrapper transmet `--dependency-verification=strict --no-daemon --console=plain --max-workers=2` et `--init-script /tmp/candidate-beta1-test-home.init.gradle`. Durée totale avec compilation du nouveau worktree : 4 min 58 s, sortie Gradle 1 attendue. Les XML et la ligne `SYNTHETIC_ZONE_RECEPTION` conservent l’échec et les valeurs observées. Aucun autre test, benchmark, APK, fusion ou PR supplémentaire.
