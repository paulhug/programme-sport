GO technique publié : https://github.com/paulhug/programme-sport/pull/285#issuecomment-6631753292

Source 83415aad58f67e2031fcca7975827b9fa2c6917f, arbre 858d53f3eeaa1a760fe49f8e209efafb61326e15. Enfant12BodyPASS/native/Lint0 ;31autrescas parent retenus, pas43frais. Les mentions de préparation ci-dessous décrivent la construction de ce plan. Aucun nouvel APK ni résultatphysique83415 reçu.

# CW080 — brouillon banc Windows, deux groupes seulement

**PAS DE GO, pas de SHA candidat fixé.** Source et arbre restent `83415aad58f67e2031fcca7975827b9fa2c6917f` / `858d53f3eeaa1a760fe49f8e209efafb61326e15`. Parent0e43 a41PASS+2BodyFAIL avec compilation native/LintPASS ; enfant `83415aad58f67e2031fcca7975827b9fa2c6917f` (résumé Corps visible et synchronisation du test) a12Body+native/Lint encore en qualification au moment de préparation. Aucun verdict anticipé ; parent0e43 n'est pas le GO. Le helper refuse le brouillon avant toute commande.

Après réception de la source exacte qualifiée, le banc Windows prépare et admet la paire avec sa clé/certificat historiques et les recettes D20 existantes. Aucune clé créée/copée/exportée, substitution Preview, nouvelle permission, suppression du journal ou des caches. Aucun ADB, Gradle, assemblage/signature ou téléphone n'a été exécuté pour ce brouillon.

## Départ installé exact

Source `360724beba80846e8218faf033e9fc95668f2eac`, arbre `710b8cd994373dd5c3996354c7ce32c16bb13d74`, reçue par Test Local :

- App `.d20` :197237554octets, SHA256 `efb3b7670116e4fc1d2ed76afecbb92a138f03d8ad30ffbd58aa9178a1ca4274`.
- AndroidTest `.d20.test` :4510161octets, SHA256 `9d2a6697ba8f890991640f7f8528d1a87d8aeee4ab25ef6a13170a8c3bc66983`.
- Certificat commun `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd` ; provider documentaire existant `com.programmesport.adaptive.d20.test.native-test-documents` / `NativeDocumentProvider`, metadata `isolated-documents-v1`.

Les huit baselines et leurs gardes sont reçues (267tests Python déjà acquis, pas à relancer pour ce relais). Préflight **ancienne paire complète360 + vraie nouvelle paire** par `d20_upgrade.py`, puis supplément APK existant ; code/Room18, manifestes, UID/permissions/autorités et marqueur exact restent contrôlés selon `D20-CONTROLLED-UPGRADE.md`. Les SHA de nouveaux APK n'existent pas encore dans ce brouillon. Un reçu d'assemblage ne remplace pas les identités réellement installées.

Références : [session5](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6629307563), [demande de deux groupes](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6629358846). KeyInfo v2 acquis n'est pas rejoué physiquement. Aucun rejeu de suivi carte acquis970/973ms, P4 acquis,32styles ou C14. Le correctif Corps est qualifié sur hôte en parallèle, pas ajouté au téléphone sans demande. La recette CW0818+2 est un lot futur distinct, pas un préalable au GO CW080.

## Trois JUnit exacts et ordre

`invocations.json` contient uniquement :

1. `com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest#coldProcessReopenBaselineWithPixels`
2. `com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest#reopenAfterActualProcessDeathWithPixels`
3. `com.programmesport.adaptive.NativeChaptersPerformanceDeviceTest#collectFiveYearBookAndThreeHundredSignatureGalleryWithoutClaimingQualification`

Les arguments D20 communs restent `nativePlatformFixture=true`, `nativeD20IsolatedFixture=true`, `nativeSourceSha=<source exacte>`. Pour la carte : `nativeMapRealOsmNetwork=true`, `nativeMapDynamicScenario=cw065-v1`, `nativeMapPixelCapture=true`, `nativeMapDynamicRun=<même nouvel identifiant>`. **Aucun nouveau flag caméra n'est inventé** : le profil est fermé dans le code CW080. Pour C18 : `nativeChaptersPerformanceFixture=c18-v1`, `nativeChaptersPerformanceRun=<identifiant neuf>`. Carte et C18 ont des identifiants séparés ; l'identifiant carte `[a-z0-9][a-z0-9-]{7,39}` reste identique writer/reader.

Après qualification **et admission**, root peut mettre à jour le plan exact et son statut READY ; le banc peut dot-sourcer le helper avec ses chemins réels :

```powershell
. ./collect-two-groups.ps1 -Adb CHEMIN_ADB_EXISTANT -OutputDirectory DOSSIER_PREUVES_NEUF
# Connexion du banc réellement validée, même profil/réseau conservé entre les deux phases carte.
Invoke-Cw080Target 'map-baseline'
# Après terminal writer, même si froidFAIL, seulement avec baseline visible valide :
Invoke-Cw080IndependentMapReader
# C18 n'utilise aucun réseau et ne nécessite aucune autre commutation/permission.
Invoke-Cw080Target 'chapters-c18'
```

Pas de `&&`, de classe entière, de sélection follow, de répétition32images ou de KeyInfo. Chaque invocation conserve stdout et sortieOS ; ADBexit0 n'est jamais automatiquement un PASS JUnit. Si une commande indépendante échoue, garder son verdict et ses preuves puis poursuivre les autres groupes. Un helper lecteur qui refuse une baseline absente/invalide rend le reader **NOT_COMPLETED**, pas PASS ; poursuivre C18 séparément.

## CW080 : vraie dernière caméra, pas l'ancien défaut15

Le profil est `cw080-exact-last-camera-v1` et le classifieur pixel `omt-cw080-public-restored-camera-background-geography-v1`. La pose publique synthétique demandée au writer est **latitude45.0007, longitude6.0014, zoom14.25, bearing37°, tilt0**. Elle est volontairement différente du défaut45/6/z15/nord. Ne pas recadrer la carte à15 ou au nord, ni choisir une pose manuelle pour rendre le témoin vert.

Le writer attend une vraie fenêtre10s et une géographie visible vérifiée par pixels **et** features natives `experience-vector` sur exactement la même ROI avant/après PixelCopy, caméra/style/fond/dimensions cohérents. Seuls les pixels confirmés autorisent une caméra ; la caméra native à la fin doit encore correspondre. Pour son observation native, le matcher fermé exige Δlat/lon<1e-7°, Δzoom/bearing(normalisé)/tilt<1e-4. Il ne permet pas un retour approximatif au viewport par défaut.

La caméra **réellement confirmée** est enregistrée par les composants de production `EncryptedOutingPersistence` / `OutdoorUniverseStore` dans les seuls documents synthétiques isolés : `no_backup/cw080-camera-v1/<SHA>/<RUN>/`, contexte `d20-cw080:<SHA>:<RUN>`. Le provider lit seulement l'alias **déjà existant** `programme-sport-outdoor-journal-v1` ; alias manquant = refus, jamais création/réparation ni export de clé. Les données du produit, les autres contextes et tous les caches restent intacts. Le stockage est authentifié/chiffré ; une pose en clair dans un JSON de preuve n'est pas un remplacement du document chiffré.

Le writer relit le snapshot stocké et exige le roundtrip exact avant de publier `no_backup/cw065-v1/<SHA>/<RUN>/reopen-baseline.json`. Ce marqueur relie source/run/PID/naissance/fin à `camera_contract`, `camera_context`, `last_camera`(**les5nombres confirmés**) et à l'observation `encrypted_camera_snapshot_saved=true`. Ne jamais modifier ces nombres ni le document chiffré. La pose effective peut refléter les nombres natifs confirmés dans les tolérances fermées : on ne les remplace pas par des constantes arrondies.

### Reader indépendant d'un froid hors délai

La cible froide reste **strictement<1000ms**, et le retour zone connue **strictement<300ms**. La fenêtre de collecte10s ne remplace pas ces limites. Un writer tardif garde son **FAILED froid**. S'il a néanmoins terminé la fenêtre et sauvegardé une baseline visible valide, ce rouge n'empêche pas le reader : le helper vérifie `pixel_observation_window_complete=true`, `basemap_visible_pixel_samples>0`, source/run, contrat/contexte exacts, cinq nombres et preuve de snapshot chiffré. Une fenêtre toute neutre/partielle, l'ancien marqueur fixe15 ou un JSON étranger ne deviennent jamais une baseline admissible.

Après le terminal du writer et sa sauvegarde des preuves : **vraie mort du seul processus `com.programmesport.adaptive.d20`** par la commande du banc déjà autorisée, sans `clear`, réinstallation, suppression ou purge. Le reader vérifie réellement PID distinct, naissance plus récente que le writer et postérieure à sa fin ; une recréation d'Activity ne suffit pas.

Son horloge d'ouverture commence **avant la lecture du marqueur, la recherche de la clé existante et le déchiffrement du snapshot**, tous hors Main, et avant toute première MapView. Pas d'échauffement préalable d'une carte par défaut, lecture tardive, remise du chrono à zéro après déchiffrement ou clic de consentement différé. Le reçu garde `camera_restore_read_in_opening_clock=true`, `camera_restore_read_ms` et `pixel_timing_origin=before_existing_key_lookup_encrypted_camera_read_and_first_map_view_no_warmup`.

Les **cinq nombres du snapshot authentifié doivent être exactement égaux** au `last_camera` de la baseline (sans epsilon entre ces deux données). Cette pose est passée au renderer avant la première MapView ; ensuite la caméra native observée doit correspondre dans les tolérances fermées ci-dessus. Pixels et features restent co-localisés dans la ROI ; même source/run, couches, dimensions, style et fenêtre. Succès reader ne renomme pas un froidFAIL en carte entièrement qualifiée. La suppression finale, seulement après assertions reader réussies, retire **uniquement** la caméra publique du lease/contexte de fixture ; elle conserve métriques/PNG/baseline, journal produit et caches. En cas de refus/échec, conserver l'état pour diagnostic, pas de nettoyage manuel.

## C18 : collecte et budget restent distincts

Le code courant attache l'écouteur FrameMetrics sur Main à la Window qui l'a accepté ; son retrait appartient à cet owner, avec état d'enregistrement puis cleanup/ON_DESTROY idempotents, HandlerThread drainé et joint. Le rejeu doit établir que l'exception de double retrait ne revient pas. Ne pas considérer ce changement de code comme preuve d'un cleanup appareil déjà réussi.

Conserver les3profils36/2000/10000 et **toutes les lectures brutes**, la projection initiale et ses lectures séparées. L'objectif reste **<250ms**, pas633ms tolérés ni une projection rapide substituée au premier calcul. Le monde galerie exige6années/61mois/300signatures,12gestes réels, changement visible, au moins2FrameMetrics positives, zéro callback perdu, fermeture/cleanup complets. Une collecte JUnitPASS n'attribue ni le budget250ms ni60FPS physique ; refresh déclaré≠FPS observé et `performance_qualified=false` reste explicite. Source360 avait déjà12gestes/421rapports/0perdu mais cleanupFAIL : ce rouge historique reste conservé.

## Retour de preuves

Nouveaux APK : deux tailles/SHA/certificat/packages/source, admission complète et état installé. Carte : tout `no_backup/cw065-v1/<SHA>/<RUN>/` (métriques/pixels/PNG/baseline et éventuel `camera-cleanup.json`) + terminaux distincts writer/reader ; pas besoin de lire/exporter la clé ou le journal utilisateur. C18 : terminal/statuts et JSON `native_chapters_c18`, y compris échecs/mesures brutes/cleanup. Les exports et reçus existants ne sont pas écrasés. Aucun résultat ni visa final/style/performance n'est revendiqué par ce brouillon.
