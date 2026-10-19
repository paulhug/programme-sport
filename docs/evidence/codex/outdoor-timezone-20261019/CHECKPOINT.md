# Checkpoint Codex — CV-JOURNAL-3

Mission : conserver le fuseau de départ et la date civile Outdoor, sans altérer les traces, associations, sauvegardes, provenance ou qualification. Base vérifiée #106 `82461af4a587ba1b3bebe72b944c81dd36d7b124` ; #107 `8eab4968ee14b1dfc4b4ce64618a8166c06fe003` ; #108 `3e701cc75116fc841e4e5fb6abc93ec0b74e0bf7`. Ces trois branches sont intactes. Le SHA exact de cette livraison et ce chemin sont indiqués dans la PR indépendante ; le commit portant ce fichier identifie le snapshot livré.

## Produit réalisé

Champ source nullable `departureZone`, capture au départ volontaire, validation IANA, empreinte historique conservée par omission du seul nouveau null, fuseau propagé au journal. Provenance temporelle conservée après fusion. Règle de présentation partagée et repli historique honnête, appliqués au journal, mois/recherche, Aujourd'hui, Progrès/rythme, calendrier, fiche et liste Outdoor. Aucun deuxième enregistrement, GPS ou journal. Aucune migration/réécriture d'ancienne trace. Correction de note via `ActivityFormCorrection` inchangé.

Contrat détaillé, compatibilité et matrice des dix scénarios : `docs/contracts/OUTDOOR-FUSEAU-CODEX-20261019.md`.

Fichiers : `OutingStore.kt`, `OutdoorJournal.kt`, nouveau `OutdoorSourceIdentity.kt`, nouveau `ActivityCivilTime.kt`, `ActivityFusion.kt` ; adaptateurs/présentation `OutdoorRecordingRuntime`, `OutdoorRecordingPanel`, `OutdoorPresentation`, `ProductActivityVisuals`, `ProductHomeScreens`, `Screens`, `Forms`, `Today2027`, `SignatureV2`, `ExerciseProgressScreen`, `GlobalSearchHost`, `AssistantContextPicker`, `ProgressUniverse`, `ProgressRhythm`. Contre-épreuves, oracle et banc `tools/outdoor-timezone/` sont livrés avec les sources. Aucun fichier Planning/FirstPullup/Santé corrigé par Oki n'est touché.

## Contrôles réellement exécutés

Commande reproductible (sortie `RESULTATS.txt`, diagnostics `COMPILATION.txt`) :

```sh
python3 tools/outdoor-timezone/verify.py \
  --gradle-home /workspace/sport-toolchain/gradle-9.6.0 \
  --java /workspace/work/integration-20261018/java17/bin/java \
  --out /workspace/work/outdoor-timezone-20261019/proof
```

Compilateur autonome Kotlin 2.3.21 et bibliothèques déjà livrés avec Gradle 9.6.0, JDK17. Ce n'est **pas** la compilation Gradle du produit (ses dépendances ne sont pas changées). Le banc compile les vrais helpers de dates, empreinte, fusion, correction, chiffrement et limites ; il extrait `ActivityWhen` et les déclarations Source/Activity/RawActivityObservation sans annotations de sérialisation. `SetResult` et `Step` y sont des types opaques sans comportement, jamais exercés. Aucun sérialiseur généré ni Android simulé n'est présenté comme qualifié.

Le hachage historique est extrait du source à la base ; seuls ses paramètres sont adaptés en chaînes déjà sérialisées. L'oracle a été figé avant l'ajout du champ. Le banc démontre aussi que l'ajout naïf de null changerait l'ancienne empreinte. Le vrai `EncryptedBackup` chiffre/déchiffre les métadonnées synthétiques anciennes et nouvelles et refuse leur altération, avec PBKDF2 inchangé. **Ce résultat n'est pas une exécution de `OutdoorTraceBackup`, du dépôt ou du stockage Android.**

Analyse PSI des fichiers Kotlin livrés : commande `javac -cp '<gradle>/lib/*' ... ParseKotlin.java`, puis `java -cp '<preuve>:<gradle>/lib/*' ParseKotlin <fichiers Kotlin du diff>`. Résultat dans `SYNTAXE.txt`. Contrôle de syntaxe uniquement, sans résolution de types Android. `git diff --cached --check` : réussi.

Résultat final : **43 contre-épreuves réussies**, compilation autonome code 0 (aucun diagnostic), analyse PSI **26 fichiers Kotlin** sans erreur, contrôle du diff réussi.

## Non exécuté, limites et risques

12 nouvelles méthodes JUnit/Robolectric écrites, **non exécutées sous JUnit**. Aucun build Gradle Android, Robolectric, ART, fournisseur GPS, Galaxy ou restauration complète de trace exécuté. Le cache produit incomplet et le réseau shell limité à corretto.aws empêchent toujours la résolution stricte Gradle ; aucune nouvelle installation ni répétition Maven/HTTP403 tentée. Aucun résultat Oki d'un autre SHA n'est attribué au présent HEAD.

La compatibilité des préimages est démontrée dans le banc autonome ; le passage par les sérialiseurs Kotlin générés, les anciennes associations du dépôt réel et le cycle complet `OutdoorTraceBackup` reste à exécuter. Les tests correspondants sont écrits sans tolérance d'empreinte alternative. Une ancienne trace n'obtient jamais un fuseau mesuré rétrospectivement ; son affichage peut donc changer après un voyage, avec avertissement. Les offsets fixes sans identifiant IANA restent inconnus. Pas de promesse de lecture des nouvelles traces sur une ancienne version de l'application.

## État et relais

Code et contre-épreuves prêts à la revue et à une **qualification ciblée**, PR en brouillon, pas prêts à fusionner sans cette réception. Oki intervient après ses missions #106/#107/#108 : compiler strictement ce SHA, exécuter les classes listées dans le contrat et les contre-épreuves existantes de sauvegarde/association/correction et de dates. Ne pas recommencer ses campagnes actuelles et ne pas concurrencer ses corrections. Claude peut revoir les libellés français dans le cadre CV-JOURNAL-3 ; aucun écran redessiné.

Aucune APK, Release, clé, signature Preview, permission, dépendance, CI ou modèle Activity persistant modifié. Enveloppe et algorithmes de sauvegarde inchangés. Prochaine action : réception croisée sur le SHA publié puis correction des seuls défauts démontrés, avant convergence sélective.
