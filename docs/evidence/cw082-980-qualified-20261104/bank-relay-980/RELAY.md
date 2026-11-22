# CW082 — GO carte et captures CW081

Source exacte `980fd149f591acd345a5bdc1fe7d1f59c6942fea`, arbre `5aded5e2ca933aa86712d4aad986157de521a51c`. Qualification root28PASS/0SKIP, compilation AndroidTest exécutée, Lint exécuté0erreur/106warnings,3314entrées/SDK inchangés, sortieOS0. Le plan est READY_AFTER_ROOT_QUALIFICATION ; trois cibles uniquement, dans l’ordre ci-dessous.

Départ installé reçu : paire83415, app197303094octets SHA256 `8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c`, AndroidTest4530001octets SHA256 `7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed`, certificat historique `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd`. Source `83415aad58f67e2031fcca7975827b9fa2c6917f`, arbre `858d53f3eeaa1a760fe49f8e209efafb61326e15`. Le banc rapporte installation, Room18, UID, permissions, autorités, même provider documentaire D20 et marqueur préservés [PR285/6633950724](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6633950724). L’admission exacte de la neuvième paire est intégrée ;300tests Python ont réussi sur la copie centrale. Le préflight doit lire les vrais fichiers, signature/source/manifeste/Room/provider/marqueur restent obligatoires.

La correction de fixture `e13aa760`, complétée par les diagnostics bornés `f9c53583`, retire `waitForIdleSync` après l’origine chronométrée pour éviter d’y retarder la première demande PixelCopy. Cela n’est pas une preuve de rapidité. Aucun seuil1000ms/300ms/10secondes, témoin géographique visible ou horloge incluant lookup de clé et lecture/déchiffrement n’est modifié. La source834 a réellement échoué à1088ms pour sa première demande ; son reader n’a pas été exécuté.

## Ordre — deux groupes, trois cibles JUnit

Amendement Claude e6597 reçu et fusionné e241. Le code980 est qualifié sur hôte ; aucun résultat physique nouveau n’est anticipé.

1. Carte writer : `com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest#coldProcessReopenBaselineWithPixels`.
2. Carte reader : `com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest#reopenAfterActualProcessDeathWithPixels`.
3. Style : `com.programmesport.adaptive.NativeCw081TargetedCaptureDeviceTest#collectEightTargetedMapsAndTwoProductAttributionFrames`.

Après assemblage depuis ce SHA, contrôles des vrais APK et admission de la paire :

```powershell
. .\collect-map-and-style.ps1 -Adb $Adb -OutputDirectory $FreshOutputDirectory
Invoke-Cw080Target 'map-baseline'
try { Invoke-Cw080IndependentMapReader } catch {
    # Préserver le refus/échec original. Reader absent/invalide = NON EXÉCUTÉ, jamais PASS.
    $_ | Out-String | Tee-Object -FilePath (Join-Path $OutputDirectory 'map-reader-precondition-error.txt')
}
# Indépendant des deux verdicts carte : aucune condition writer-PASS/reader-PASS.
Invoke-Cw080Target 'cw081-style'
```

Le writer conserve tout FAIL froid. Le reader est indépendant de ce FAIL si une baseline valide de la NOUVELLE source/run existe avec fenêtre complète10s et fond géographique visible ; sinon il reste NON EXÉCUTÉ. Aucun fichier ancien, neutre ou partiel ne peut l’autoriser. Même run carte, pose publique45.0007/6.0014/z14.25/cap37/tilt0, cinq valeurs réellement confirmées sauvegardées chiffrées puis restaurées exactement. Le helper conserve tous les contrôles existants de contrat, contexte et nombres finis. Force-stop du seul D20 après terminal writer, sans clear, réinstallation intermédiaire ni purge.

Le reader natif exige PID distinct, nouvelle naissance après writer, source/run/dimensions/ROI cohérents et vrais pixels/géographie. Le lookup de clé existante et le déchiffrement restent dans l’horloge avant premier MapView, sans préchauffage ; seuil strict inférieur300ms. Le seuil de première demande PixelCopy1000ms et la fenêtre10s sont inchangés par le retrait de waitForIdleSync. Aucun PASS déduit du code de sortie ADB ni d’un succès HTTP.

## Groupe style autonome CW081

Arguments réels : commons D20 `nativePlatformFixture=true`, `nativeD20IsolatedFixture=true`, `nativeSourceSha=<SHA exact>`, puis `nativeMapRealOsmNetwork=true`, `nativeCw081Capture=cw081-v1`, `nativeCw081Run=<run neuf>`. Le helper fournit un run distinct du run carte, conforme `[a-z0-9][a-z0-9-]{7,39}`. La vraie nouvelle classe doit être embarquée et admise : le supplément historique CW076 ne prouve pas automatiquement CW081.

Référence produit : `docs/operations/D20-CW081-TARGETED-CAPTURES.md`. Contrat `cw081-native-targeted-captures-v1`, profil `lyon-chamonix-z15-z17-attribution-v1`. Lyon/Chamonix × z15/17 × clair/sombre =8PNG carte,8PNG témoins du fond et2PNG additionnels du vrai bandeau produit clair/sombre :18PNG+manifest.json,19fichiers. Les deux attributions sont de vraies frames PixelCopy complètes, pas des crops ou textes recréés. Sortie `no_backup/cw081-v1/<SOURCE>/<RUN>/`, au moins256Mio disponibles et plafond192Mio ; aucune purge de preuves.

Après export D20 autorisé de ce dossier neuf et conservation des terminaux originaux :

```sh
python3 tools/native-durability/cw081_capture_receipt.py DOSSIER_EXPORT --source SHA40_EXACT --run RUN_STYLE_EXACT
```

Validateur CW081 distinct, strict8+2 ; ne pas utiliser ni affaiblir le validateur CW07632. Un export incomplet reste incomplet. Après collecte, déposer les vraies images et leur manifeste dans GitHub privé pour la relecture Claude, avec source/run et empreintes ; aucun visa automatique. Les pixels acquis sont nécessaires au visa de style/contraste/collision. Un échec carte ne doit pas bloquer cette acquisition utile et tous les verdicts restent visibles.

C18 est strictement exclu : acquis sur834 (163,4ms/10000activités,430rapports,0perte, nettoyage complet), pas de rejeu. Aucun P4, suivi, C14, KeyInfo ou32captures. Ni FPS physique ni validation de performance ne sont déduits des PNG ou du manifeste.
