# B5 — frontière metadata / empreinte sportive C7

> Validation initiale du profil inutilisé. Le complément nécessaire pour une source sélectionnée périmée et les six cas finaux sont dans [SELECTED-SOURCES.md](SELECTED-SOURCES.md).

Source : `0816d97f03e29b8ac004209b71e1dffc0adf157e`, base `0d05bf6c0cd353fe77080676eb1046711a71a4ac`. Seuls `RevisionChange.kt` et un nouveau test moteur sont modifiés.

`JournalFingerprint.of` ignore exactement `AmbitionDeclarationDrafts.SOURCE_KIND` (`ambition_configuration`). Les Entry restent dans les faits et la révision brute conserve toutes les têtes. La configuration d’un Goal sélectionné reste hashée. Aucun guard P4, Goal, activité, capacité, dose ou lecteur n’est modifié.

Contre-épreuve rouge réelle : l’ajout d’un profil non sélectionné changeait l’empreinte sportive. Après le hunk, **3 tests ciblés verts, zéro ignoré, 43 s** : création/amendement/tombstone metadata sans changement de prescriptions hang réellement admises, exigences ou intentions ; révision brute distincte ; douleur/activité/Goal/configuration sélectionnée et kind voisin toujours discriminants. Contrat pur C7 : le writer et la validation stricte Journal relèvent des preuves de C3.

Commandes exactes, wrapper Java17/test21, Gradle9.6, dépendances strictes et un worker :

```sh
flock /tmp/experience2027-gradle.lock /tmp/ambition-placement-ui-gradle.sh :engine-core:test --tests com.programmesport.chemin.c7.UnusedAmbitionConfigurationFingerprintTest.unusedProfileCreationAmendmentAndTombstoneKeepTheSportingPathButNotTheRawRevision
flock /tmp/experience2027-gradle.lock /tmp/ambition-placement-ui-gradle.sh :engine-core:test --tests com.programmesport.chemin.c7.UnusedAmbitionConfigurationFingerprintTest
```

XML exacts et terminaux dans `red/` et `green/`, empreintes des deux sources dans `SOURCES-SHA256SUMS`. Aucun autre test rejoué ni qualification Android revendiquée.
