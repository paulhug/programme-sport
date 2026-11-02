# B5 — une source choisie périmée ne reste pas STABLE

Complément au contrat « profil inutilisé neutre ». Source C7 : `1c8f075ed554cf3ac75ec18dfcb9b576f28bdf7e`. Dépendances authentiques : Journal C3 `73bc8b163`, lecteur C5 `26c0b00f0` + correctif test `367ce0a3a`, reçus sans les modifier.

Contre-épreuve réelle `selected/red/` : un plan HYROX personnel C4 est effectivement admis depuis une Entry `ambition_configuration`, choisie par la configuration d'un Goal utilisateur. Après amendement de cette Entry, le lecteur refuse l'ancienne référence mais C7 retournait STABLE au lieu d'UNAVAILABLE. Le Goal et sa référence étaient inchangés.

Correction : seules les Entry metadata non référencées sont exclues de l'empreinte sportive. C7 vérifie aussi l'identité, la révision, la version et le champ source choisis ; une source modifiée, absente, supprimée ou invalide produit SOURCE_BECAME_UNKNOWN, avec la vraie tête canonique et sa date lorsqu'elles existent. Aucun choix automatique de la nouvelle révision ni fallback vers un autre kind. Le motif reste explicite dans UNAVAILABLE. Aucune tête brute ni guard P4 masqués.

**Six cas ciblés verts, zéro ignoré, 1 min 5 s** : les trois invariants unused sont rejoués car directement touchés ; les trois nouveaux cas prouvent sélection périmée/tombstone, neutralité d'un autre profil de même périmètre et changement explicite du Goal vers une nouvelle référence exacte avant recomposition. Données SYNTHETIC, vrais solveurs C4, aucun nouveau Goal-profil ou TestResult produit par le lecteur.

```sh
flock /tmp/experience2027-gradle.lock /tmp/ambition-placement-ui-gradle.sh :engine-core:test --tests com.programmesport.chemin.c7.SelectedAmbitionConfigurationRevisionTest.amendedOrDeletedSelectedSourceIsUnavailableWithTheOldGoalReferenceUnchanged
flock /tmp/experience2027-gradle.lock /tmp/ambition-placement-ui-gradle.sh :engine-core:test --tests com.programmesport.chemin.c7.SelectedAmbitionConfigurationRevisionTest --tests com.programmesport.chemin.c7.UnusedAmbitionConfigurationFingerprintTest
```

Java17/test21, Gradle9.6, vérification stricte, un worker, verrou partagé. XML et terminaux exacts dans `selected/red/` et `selected/green/`, empreintes des quatre sources dans `selected/SOURCES-SHA256SUMS`. Aucun autre test ni suite générale exécutés.
