# AAPT2 Windows — correctif ciblé du 26 octobre 2026

Branche laboratoire `codex/android-shared-lab-20261025`, parent vérifié local/distant `57d01c070db0236ea2ce1fd493b5d716a6609b2e`. Incident propriétaire : après 68 tâches, `:app-ui:compileDebugNavigationResources` refuse le classifier Windows absent des métadonnées. Le JAR Linux et le POM étaient déjà approuvés. Il ne s’agit pas d’un désaccord sur une empreinte existante.

## Provenance et empreinte

Téléchargement neuf, indépendant du cache Gradle, en HTTPS avec validation TLS depuis Google Maven :

`https://dl.google.com/dl/android/maven2/com/android/tools/build/aapt2/9.4.0-15978811/aapt2-9.4.0-15978811-windows.jar`

- Taille : **2 165 877 octets**.
- SHA-256 calculé : **`5fe3c8ee5c6b3f47efd1fced1d6418084037f54f13290816c5db717e6b5c92aa`**.
- Recoupement avec le fichier officiel à la même URL suffixée `.sha1` : **`28ad916e37a5f428573f1b8fbd6aa05e34847d67`**, identique au calcul local. Le SHA-1 est un recoupement documentaire, **pas** l’algorithme d’approbation Gradle ; seul SHA-256 est ajouté.
- Archive ZIP intègre ; contient `aapt2.exe` (en-tête PE/DOS `MZ`), `NOTICE` et manifeste. Exécutable Windows non exécuté sur Linux.

`gradle/verification-metadata.xml` reçoit exclusivement une entrée `artifact` Windows et son SHA-256 (trois lignes). Comparaison textuelle : retirer ces trois lignes restitue exactement le fichier parent. Aucun remplacement d’empreinte, wildcard de confiance, désactivation de vérification ou génération générale de métadonnées.

## Contrôle des autres dépendances

Résolution réelle Gradle 9.6.0, `--dependency-verification strict`, sans construction d’APK ni campagne de tests :

| Configuration | Artefacts externes résolus |
| --- | ---: |
| AAPT2, classifier `windows` explicite | 1 |
| debugCompileClasspath | 66 |
| debugRuntimeClasspath | 105 |
| debugAndroidTestCompileClasspath | 79 |
| debugAndroidTestRuntimeClasspath | 75 |

Résultat : succès, aucune autre empreinte manquante dans ces graphes. Le classifier Windows est demandé explicitement, pas déduit de l’OS Linux du banc. Les graphes applicatifs sont résolus sur Linux : ce n’est pas une compilation Windows simulée.

Inspection complémentaire des archives natives déjà approuvées : `sqlite-jdbc:3.41.2.2` contient ses DLL Windows x86/x86_64/aarch64/armv7 ; `conscrypt-openjdk-uber:2.6.2` et `nativeruntime-dist-compat:1.0.19` contiennent leur DLL Windows x86_64 dans le JAR commun. Le SHA-256 de chaque archive inspectée correspond à l’empreinte **déjà présente** dans les métadonnées. Aucun classifier ni hash ajouté pour ces archives. Les deux dernières concernent les tests hôte et ne conditionnent pas à elles seules la construction des APK.

Le projet n’ajoute pas de build CMake/NDK ou de génération protoc native dans ces scripts de compilation. Les bibliothèques Android (SQLCipher, etc.) restent des AAR pour les ABI du téléphone, pas des DLL à sélectionner selon Windows. Les outils Windows installés par SDK Manager et Gradle ne sont pas de nouveaux artefacts Maven à approuver dans ce correctif.

[Reçu détaillé : source, empreintes, inventaires de résolution et DLL](aapt2-windows-receipt.json).

**Conclusion : le manque AAPT2 est corrigé et sa résolution stricte vérifiée ; aucun autre manque identifié dans le périmètre contrôlé. La réussite complète des deux APK Windows reste à confirmer par le propriétaire.** Aucun SDK Samsung fictif, APK, test applicatif, signature ou lancement CI effectué pendant ce correctif.

## Reprise exacte sur Windows / PowerShell

Dans le clone du propriétaire :

```powershell
git status --short
# Si des changements locaux apparaissent, les conserver et les examiner avant de continuer.
# Ne pas régénérer/écraser verification-metadata.xml et ne pas utiliser reset --hard.
git switch codex/android-shared-lab-20261025
if ($LASTEXITCODE -ne 0) { throw 'Changement de branche refusé' }
git pull --ff-only origin codex/android-shared-lab-20261025
if ($LASTEXITCODE -ne 0) { throw 'Mise à jour refusée : préserver les changements locaux' }
git log -1 --format="%H %s"
# Vérifier le SHA du correctif communiqué par Codex.
.\gradlew.bat --dependency-verification strict :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest
if ($LASTEXITCODE -ne 0) { throw 'Compilation échouée : transmettre le premier échec et son rapport' }
```

Cette reprise utilise la construction Debug locale **déjà autorisée** par le propriétaire et son certificat Debug dédié existant. Aucun changement de clé, de signature ou de permission. Aucun nettoyage de cache ni `--write-verification-metadata` nécessaire. Ne pas passer en `lenient`/`off` et ne pas ajouter `--dependency-verification off`.

En cas de nouvel échec, transmettre la première tâche et l’artefact exact du nouveau rapport, sans approuver son cache automatiquement. En cas de succès, conserver SHA source, version, hashes et certificat des deux APK pour le scellement du laboratoire ; le succès de compilation n’est pas encore une recette Galaxy.
