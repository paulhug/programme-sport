# Relais exécutable — rejeu ciblé CW078 / D48 / D49

GO technique de test reçu sur `360724beba80846e8218faf033e9fc95668f2eac`, arbre `710b8cd994373dd5c3996354c7ce32c16bb13d74` : [instruction Windows exacte](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6628926651). Qualification ciblée18PASS, compilation AndroidTest exécutée, Lint0erreur/105warnings, source/SDK inchangés. Le parent rouge et les observations antérieures gardent leur provenance. Aucun nouveau binaire ni résultat physique revendiqué. Le helper PowerShell est optionnel et relu statiquement, non exécuté dans Work ; Codex Test Local garde ses outils et accès existants.

## 1. Départ réel, assemblage Windows existant, admission sans effacement

Départ effectivement reçu par Test Local, pas inspecté localement par Work :

| Élément | Valeur exacte |
|---|---|
| Source installée | `7a434f8f5808093b8e28a5d55e3da5f7b967a6f4` |
| Arbre7a | `6d2b7ada414193098754fc309c03b5c54005debc` |
| App `.d20` | 195355686octets, SHA256 `6707ebd41bb172bdfd56f595e7753bb3c17483765f10f98fc0388058c8aa373b` |
| Test `.d20.test` | 4482125octets, SHA256 `8b6c9d96f9b965b2f71c019b556a8ab108e5f4c1e39508f64933015e35f2f2e3` |
| Certificat historique commun | `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd` |
| Propriétaire documentaire test | `com.programmesport.adaptive.d20.test.native-test-documents`, classe `NativeDocumentProvider`, metadata `com.programmesport.d20.documents=isolated-documents-v1` |

Reçus : [physique7a6624898653](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6624898653), [demande Test Local6627341493](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6627341493), [D49 Claude6627783477](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6627783477).

Après GO root uniquement : checkout QA neuf/propre du SHA exact, worktrees/WIP conservés ; SDK/AAR Samsung officiel et vérification stricte ; assemblage app/test depuis la même source avec la **clé historique déjà présente sur Windows**, pas une nouvelle clé/Preview. Utiliser la recette D20 existante et sa vérification de certificat. Les deux APK nouveaux doivent être de vrais fichiers avec tailles/SHA256/source/packages/certificat publiés dans le reçu.

Avant installation : `tools/native-durability/d20_upgrade.py` sur **ancienne paire complète7a + nouvelle paire**, puis `verify-d20-keystore-v2-artifact.py` sur la vraie nouvelle paire. L'embarquement KeyInfo v2 reste vérifié statiquement, mais **le JUnit physique KeyInfo v2 acquis n'est pas rejoué**. Préserver Room18, journal, UID/permissions, surfaces manifestes, autorités et marqueur privé exact `d20-fixture-v1:<NOUVEAU_SHA>` (sans BOM/retour ligne), selon `docs/operations/D20-CONTROLLED-UPGRADE.md`. Ni `pm clear`, désinstallation, reset, purge cache, nouvelle permission, clé/API exportée ou modification des données pour réparer un refus. Toute incohérence d'admission bloque et se rapporte.

La nouvelle paire doit inclure **D48** : palette/contours et vrais noms Noto Regular/Bold/Italic, glyphes PBF/TTF locaux et licences déjà reçus dans `docs/evidence/d48-received-20261104`, `d48-qualified-20261104`, `d48-canvas-roles-20261104`. Le futur reçu des32images appartient à cette source nouvelle : aucun ancien visa/capture7a n'est réutilisé comme preuve D48.

## 2. Sept invocations ciblées pour cinq groupes d'échecs

`invocations.json` donne les **sept méthodes exactes** relues dans les sources actuelles, avec arguments. Ce sont cinq groupes rouges historiques ; le groupe carte comporte trois invocations indépendantes (suivi/traversées, baselinewriter, reader). Pas de classe entière ni sélection générale. Aucun cas cellulaire ajouté si le banc ne dispose pas réellement du profil externe nécessaire.

Le helper n'installe rien, ne choisit aucun appareil, ne change aucune radio, ne signe pas, ne génère aucun XML JUnit et n'accorde aucun visa. Après qualification/admission, Test Local peut dot-sourcer le helper avec ses chemins réels :

```powershell
. ./collect-targets.ps1 -Adb CHEMIN_ADB_EXISTANT -OutputDirectory DOSSIER_PREUVES_NEUF
```

Puis exécuter manuellement la séquence suivante ; **pas de `&&`** et aucune dépendance de reader au PASS temporel du writer :

```powershell
# 1. Carte : réseau du banc réellement validé, opt-in public OFM explicite.
# Garder ce même profil entre ouverture, baseline et reader ; aucun cache reset.
Invoke-Cw078Target 'map-following'
Invoke-Cw078Target 'map-baseline'
# Après terminal writer, même s'il est FAILED1s, si baseline visible valide présente :
Invoke-Cw078IndependentMapReader
# 2. Le banc établit réellement le profil hors ligne : mode avion ON, Wi-Fi OFF,
# aucune connexion Internet. Le helper ne modifie aucune radio.
Invoke-Cw078Target 'p4-marathon'
# 3. C14 sans opt-in réseau, profil hors ligne maintenu.
Invoke-Cw078Target 'body-c14'
# 4. Le banc rétablit et vérifie réellement le réseau avant les32styles OFM.
# Ne pas substituer une déclaration d'opt-in à une connexion valide.
Invoke-Cw078Target 'styles-cw076'
# 5. C18 n'utilise pas de réseau : aucune permission/commutation supplémentaire requise.
Invoke-Cw078Target 'chapters-c18'
```

Chaque invocation conserve stdout complet et sortieOS ; **une sortie ADB0 n'est pas une preuve JUnit PASS**. Lire les terminaux originaux/JSON et conserver toutes les erreurs. Un échec dans un groupe ne supprime ni ne renomme sa preuve et ne justifie pas de bloquer les groupes indépendants. Si baseline invalide/absente, le reader est NOT_COMPLETED avec raison ; conserver et poursuivre les autres groupes.

### Carte : baseline réelle et reader indépendants

Même source, même identifiant carte inédit, même viewport public45/6, zoom15, cap/inclinaison0, dimensions. Le nouveau profil vectoriel vérifie des pixels opaques/nonuniformes différents du fond effectif **et** des features natives `experience-vector` sur **la même ROI inspectée**, avant/après PixelCopy ; overlays exclus. HTTP/loader/callback seul ne vaut pas géographie visible.

Les cibles restent strictes **<1000ms** froid et **<300ms** retour zone connue, fenêtre10s inchangée. Un premier fond à1315ms reste **FAILED froid**, même si la suite est collectable. Le writer sauvegarde `no_backup/cw065-v1/<SHA>/<MAP_RUN>/reopen-baseline.json` **avant** l'assertion froide, seulement si fenêtre complète et au moins un témoin géographique visible. Une fenêtre toute neutre/partielle ne crée aucune baseline éligible.

Après le terminal writer, le helper relit cette baseline **du seul package D20**, exige source/run concordants et géographie visible puis fait seulement `am force-stop com.programmesport.adaptive.d20`, sans cache reset/reinstall/clear. Le reader s'exécute séparément. La garde native exige PID différent, naissance du nouveau processus postérieure à celle du writer et à sa fin, source/run exacts et dimensions identiques. Une recréation d'Activity ne suffit pas. Aucun `if writerPass` ni `writer && reader` n'est autorisé comme condition substitutive à la présence de la baseline.

Preuves : tout `no_backup/cw065-v1/<SHA>/<MAP_RUN>/` (metrics/pixels NDJSON, PNG, baseline). Conserver coldFAIL et readerPASS/FAIL comme **deux verdicts différents** ; pas de bilan « carte verte » si le froid reste rouge.

### P4 marathon / C14 / C18 /32styles : critères reçus

- **P4 marathon** : méthode `marathonFreePhraseP4UndoReadoptionAndActualCandidate`, avion/Wi-Fi off/aucun réseauInternet réellement observés par la garde. Elle doit produire au moins une vraie offre d'endurance générale existante/adoptable, protocolemarathon choisi explicitement, référence marathon **UNKNOWN visible**, aucun spécifique/allure marathon inféré du10km, provenance factuelle et vrai placement/undo/réadoption. D41/D43 (+15min sortie longue,4h,+10%volume,≤40%sortie longue) doivent rester prouvés sur la source qualifiée ; pas de nouveau solveur/dose pour forcer un candidat. Fixture sauvegarde/restaure le journal via ses gardes existantes. Un refus d'état se rapporte sans effacement d'Outdoor ni du journal. Reçu `files/native-five-ambitions-<RUN>-<METHOD>.json` et terminal.
- **C14** : trois étapes scene/layer/region ; délais150/250/100ms inchangés. Le polling de racine attend une hiérarchie existante, lifecycle/fermeture et reçu partiel conservés. `nativeBodyC14Receipt` reste **action→sémantique Compose prête**, pas temps photon/GPU ni visa C14 complet. Si absence de hiérarchie persiste, exporter le logcat borné de cette invocation en plus des statuts ; fermeture Activity ne suffit pas pour conclure crash ou cause exacte.
- **C18** : les trois profils36/2000/10000 et leurs temps bruts restent conservés ; projection initiale et lectures de projection sont rapportées **séparément**, jamais substituées aux lenteurs originales. Le monde a300signatures2021–2025, mais l'oracle produit comprend aussi janvier2026 vide : **années2026→2021,61mois,300signatures** (le nom historique de méthodeFiveYear reste exact). Galerie atteinte,12vraisgestes, signaturesvisibleschangées,≥2FrameMetrics positives dans fenêtre,0callbackperdu. Refresh déclaré ≠FPS observé ; aucune promesse250ms/60FPS acquise avant revue des nouvelles mesures. La correction documentaire C18 jointe ne change que l’oracle actuel de galerie6/61, sans réécrire les mesures historiques. Conserver JSON `native_chapters_c18` et terminal.
- **CW076** : init MapLibre de production sur Main avant premièreMapView, après admission/opt-in ; **32PNG finaux +32témoins de fond** et manifeste pour4sites×4zooms×2thèmes. Noms et source exacte D48. Export `no_backup/cw076-v1/<SHA>/<RUN_STYLES>/` ; utiliser le validateur hôte d'export32surcopie après collecte. 0/32/partiel reste refusé, pas de visa esthétique depuis compilation ou de scène factice pour remplacer des pixels.

## 3. Retour exigé et limites

Après chaque groupe : source/run, vrais terminaux JUnit et statuts JSON, échecs/témoins partiels, complétude/nettoyage, bornes/horloges. Vérificateurs hôte `cw076_capture_receipt.py` et `c14_c18_receipt.py` vérifient la cohérence/export, pas l'authenticité d'un appareil ni un visa de performance/style. Joindre les PNG source7a et logcat C14 originaux toujours demandés, **s'ils sont disponibles**, en archives distinctes des nouvelles preuves ; ne pas les reconstruire.

Les SHA des nouveaux APK restent à recevoir du banc. Ce relais ne déclenche pas à lui seul un build et ne revendique aucune livraison privée finale. La source de construction reste360724, même si la convergence continue ensuite.
