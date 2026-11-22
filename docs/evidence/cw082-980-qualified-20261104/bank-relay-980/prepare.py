from pathlib import Path
import json,hashlib
r=Path('/tmp/cw082-map-and-style-relay');old=Path('/tmp/cw080-map-only-relay')
p=json.loads((old/'invocations.json').read_text());p.update(physicalGroups=2,instrumentationTargets=3,qualificationState='CW082 amendment e6597 merged e241; candidate980fd149 qualification28/native/Lint pending. No GO. Exact future SHA/tree must be pinned by root after qualification.')
p['excluded']=[x for x in p['excluded'] if x!='CW0818+2']
p['instructions'].append({'label':'cw081-style','selector':'com.programmesport.adaptive.NativeCw081TargetedCaptureDeviceTest#collectEightTargetedMapsAndTwoProductAttributionFrames','arguments':{'nativePlatformFixture':'true','nativeD20IsolatedFixture':'true','nativeSourceSha':'PENDING','nativeMapRealOsmNetwork':'true','nativeCw081Capture':'cw081-v1','nativeCw081Run':'UNIQUE_CW081_RUN'},'sourceFile':'app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeCw081TargetedCaptureDeviceTest.kt','preparedFileSha256':'PENDING_EXACT_QUALIFIED_SOURCE'})
(r/'invocations.json').write_text(json.dumps(p,indent=2)+'\n')
s=(old/'collect-map-only.ps1').read_text().replace('Pending map-only recipe','Pending CW082 map-and-style recipe').replace("$MapRun = $Run + '-map'","$MapRun = $Run + '-map'\n$StyleRun = $Run + '-style'")
s=s.replace("        $arguments += @('-e',[string]$property.Name,$value)","        elseif ($value -eq 'UNIQUE_CW081_RUN') { $value = $StyleRun; $actualRun = $value }\n        $arguments += @('-e',[string]$property.Name,$value)")
(r/'collect-map-and-style.ps1').write_text(s)
text=(old/'RELAY.md').read_text();text=text.replace('# Prochaine campagne CW080 — carte seule, NON GO','# CW082 — carte puis style CW081, NON GO');cut=text.index('## Ordre');text=text[:cut]+'''## Ordre — deux groupes, trois cibles JUnit

Amendement Claude e6597 reçu et fusionné e241 : candidate980fd149 en qualification28/native/Lint au moment de cette préparation. SHA/arbre/statut restent PENDING jusqu’au résultat et au GO root, sans déduire une qualification de cette mention abrégée.

1. Carte writer : `com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest#coldProcessReopenBaselineWithPixels`.
2. Carte reader : `com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest#reopenAfterActualProcessDeathWithPixels`.
3. Style : `com.programmesport.adaptive.NativeCw081TargetedCaptureDeviceTest#collectEightTargetedMapsAndTwoProductAttributionFrames`.

Après admission de la future paire et GO seulement :

```powershell
. .\\collect-map-and-style.ps1 -Adb $Adb -OutputDirectory $FreshOutputDirectory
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

Validateur CW081 distinct, strict8+2 ; ne pas utiliser ni affaiblir le validateur CW07632. Un export incomplet reste incomplet. Après collecte, déposer les vraies images et leur manifeste dans GitHub privé pour la relecture Claude, avec source/run et empreintes ; aucune publication de ce dossier préparatoire, aucun visa automatique. Les pixels acquis sont nécessaires au visa de style/contraste/collision. Un échec carte ne doit pas bloquer cette acquisition utile et tous les verdicts restent visibles.

C18 est strictement exclu : acquis sur834 (163,4ms/10000activités,430rapports,0perte, nettoyage complet), pas de rejeu. Aucun P4, suivi, C14, KeyInfo ou32captures. Ni FPS physique ni validation de performance ne sont déduits des PNG ou du manifeste.
''';(r/'RELAY.md').write_text(text)
manifest={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(r.iterdir()) if p.name in ['RELAY.md','invocations.json','collect-map-and-style.ps1']};(r/'MANIFEST.json').write_text(json.dumps(manifest,indent=2)+'\n')
assert p if False else True
plan=json.loads((r/'invocations.json').read_text());assert len(plan['instructions'])==3 and plan['physicalGroups']==2;assert plan['newSource']==plan['newTree']=='PENDING';assert all('Chapters' not in x['selector'] for x in plan['instructions']);assert 'UNIQUE_CW081_RUN' in s and 'UNIQUE_RUN_C18' not in s
print(json.dumps(manifest,indent=2))
