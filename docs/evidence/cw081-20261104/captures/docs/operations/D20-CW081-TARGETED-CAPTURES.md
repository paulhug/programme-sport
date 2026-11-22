# CW081 — recette ciblée après les trois corrections du visa CW076

**Préparation postérieure à la candidate CW080 ; elle ne retarde pas son GO.** Le visa Claude `c67d0cfe7e395f5c37ac7f37a94179406452ba7d` accepte les32images source360 avec trois corrections et demande seulement Lyon/Chamonix, z15/17, deux modes, plus deux vues d'attribution. Aucun rejeu32 complet n'est demandé ici. Aucun Gradle, appareil, nouvelle APK ou nouvelle image physique n'est acquis par cet ajout.

## Profil autonome, pas un CW076 partiel

Sélecteur exact :

`com.programmesport.adaptive.NativeCw081TargetedCaptureDeviceTest#collectEightTargetedMapsAndTwoProductAttributionFrames`

Arguments additionnels, après réception et admission D20 de la **future source corrigée** contenant ce sélecteur :

```sh
adb shell am instrument -w -r \
  -e class com.programmesport.adaptive.NativeCw081TargetedCaptureDeviceTest#collectEightTargetedMapsAndTwoProductAttributionFrames \
  -e nativePlatformFixture true \
  -e nativeD20IsolatedFixture true \
  -e nativeSourceSha SHA40_EXACT_DE_LA_FUTURE_PAIRE_ADMISE \
  -e nativeMapRealOsmNetwork true \
  -e nativeCw081Capture cw081-v1 \
  -e nativeCw081Run cw081-IDENTIFIANT_UNIQUE \
  com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner
```

Le run est neuf `[a-z0-9][a-z0-9-]{7,39}` ; l'exemple contient un placeholder à remplacer. Nouvelle paire réelle, mêmes gardes/certificat/UID/marqueur/provider du banc D20 existant, source exacte app/test ; pas de reset, purge, nouvelle permission ou clé. Vérifier que la nouvelle classe/méthode est effectivement embarquée : le supplément APK historique couvre CW076, pas automatiquement cette nouvelle classe CW081. Aucun retour Debug ou changement de transport. Test Local garde les opérations physiques.

Contrat `cw081-native-targeted-captures-v1`, profil `lyon-chamonix-z15-z17-attribution-v1`. Sortie privée neuve :

`no_backup/cw081-v1/<SHA40>/<RUN>/`

- **8PNG finaux** : Lyon(45.7640,4.8357) et Chamonix(45.9237,6.8694), z15 puis17, clair/sombre ; noms `<site>-z<zoom>-<light|dark>.png`.
- **8petits témoins du fond**, mêmes cellules, suffixe `-basemap-witness.png`, gardant le protocole CW076 sans overlays pour prouver la géographie.
- **2PNG additionnels d'attribution**, mêmes scènes Lyon z17 clair/sombre : `attribution-lyon-z17-<light|dark>.png`. Ce sont des **frames PixelCopy complètes réelles**, sans crop, retouche, mise à l'échelle ou texte redessiné. Les bounds du vrai bandeau dans l'image sont conservées pour lecture, pas pour fabriquer un PNG.
- `manifest.json` : exactement8captures et2attributions, compteurs séparés, source/run, heures et contexte, caméra/style/source géographique et géométrie avant/après, provenance des frames et absence de visa.

Soit **18PNG +1manifeste**, pas32captures ni10réponses artificiellement promues. `collection_complete=true` exige les8cellules et les2vues d'attribution. Échec/partial reste conservé et JUnit échoue ; aucune omission silencieuse. La sélection historique CW076, son contrat32 et son validateur32 restent stricts ; ce nouveau manifeste est refusé par ce validateur.

## Vrai pipeline, vrai bandeau produit

Le nouveau collecteur réutilise la scène, les gardes SDK, PixelCopy de la vraie fenêtre, requêtes natives `experience-vector`, positions/route/trace synthétiques, vérification du fond et deux handshakes repaint/full-frame de CW076. La méthode JUnit CW07632 n'est jamais appelée par ce scénario. Pas d'URI de police fictive ni tuile de substitution, pas de journal sportif. Chaque scène est fermée et le témoin retiré.

Dans les8images et les2vues supplémentaires, le bandeau est le **composable de production existant** `OutdoorAttribution2027(VectorBasemapSource.ATTRIBUTION)`, tag `outdoor-attribution`, corrigé par le lot attribution CW081. L'ancien `Text` de fixtureCW076 n'est pas utilisé pour ce profil. Son texte sémantique réel est exigé avant capture ; ses bounds viennent de son layout réel. Le composant est rendu dans les mêmes scènes MaterialTheme clair/sombre que le protocole CW076. Le collecteur ne réimplémente pas ses couleurs/fond et ne prétend pas qu'un texte sémantique prouve sa lisibilité.

Pour les2frames d'attribution, deux nouveaux handshakes natifs complets sont attendus après l'image parente Lyon17 ; nouvelle requête PixelCopy réelle, caméra/style/window inchangés, bounds du bandeau stables et entièrement à l'intérieur du rectangle capturé. Aucun contournement de FLAG_SECURE. Le manifeste conserve le nom de l'image parente et les temps monotoniques. Aucun numéro de fenêtre, identifiant matériel privé ou URL de transport n'est exporté.

Seuils de stockage conservateurs : au moins256Mio disponibles avant le lot, plafond d'export192Mio hérité du sauvegardeur existant. Aucune suppression globale ou nettoyage de preuve précédente. Le script conserve les cas suivants après une cellule échouée et écrit le manifeste progressivement.

## Réception hôte et visa

Exporter seulement le dossier neuf via les moyens D20 déjà autorisés, avec stdout/terminaux originaux. Le statut instrumentation `native_cw081_manifest` donne le chemin relatif. Sur la copie :

```sh
python3 tools/native-durability/cw081_capture_receipt.py DOSSIER_EXPORT \
  --source SHA40_EXACT_ATTENDU --run IDENTIFIANT_EXACT_ATTENDU
```

Le validateur spécifique exige les groupes/noms8+2,19fichiers exacts, fichiers réguliers sans traversée/symlink, SHA/tailles/CRC/flux PNG/dimensions, témoins natifs/caméra/style/bounds/provenance/chronologie cohérents et les deux vrais noms de composant/tag déclarés. Il ne peut pas authentifier un appareil ni prouver depuis un JSON que le composant a réellement été rendu ; les pixels et l'admission du banc restent nécessaires. Il ne calcule pas un faux visa de contraste ou collision depuis les seules métadonnées. La contre-revue des8images/2vues revient à Claude ; `claude_style_visa=false`, `physical_origin_authenticated=false`, `fps_gpu_measured=false` restent explicites.

Tests Python : uniquement fixtures PNG/JSON **synthétiques**, aucune image S21 fabriquée, négatifs pour mélange CW076/CW081, matrice incomplète/dupliquée, attribution manquante/clone de test/bounds hors image/parent ou horloge incohérents, altération et traversée. Aucun JUnit AndroidTest, Gradle ou ADB exécuté pour cette préparation.
