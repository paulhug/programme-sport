# Contrat EXERCISE-MEDIA-V2 — médias et fiches d'instruction d'exercice

> Statut : **contrat v1, écrit avant implémentation** (2026-10-07), contre le HEAD Work
> `b77170725bca1198281431e742ede1fe4397c86a`. Révisions datées en fin de document.
> Module : `:exercise-media-v2` (Kotlin/JVM pur), paquet `com.programmesport.media`.

## 1. Rôle et frontières

Permettre à Work d'afficher **n'importe quel média d'exercice sans connaître sa source**, et une
fiche d'instruction structurée, sans jamais rendre une case vide ni substituer une pose sans
rapport. Le module :

- décrit chaque média (schéma de métadonnées, rendus, licence, provenance, accessibilité) ;
- valide un manifeste et ses fichiers (licence, budget de poids, dimensions, texte alternatif,
  sécurité SVG, empreinte) ;
- résout un média pour un usage donné (vignette, héros, étapes, boucle, erreurs, muscles), selon
  la largeur cible, le thème, la réduction des animations et la connectivité ;
- replie proprement : média exact → média d'une **variante déclarée** → storyboard legacy →
  carte musculaire générée par ANATOMY-V2 → texte seul — chaque repli est nommé ;
- construit une fiche d'instruction : posture initiale, mouvement, posture finale, trajectoire,
  amplitude, respiration, tempo **s'il est prescrit**, vigilance, erreurs, muscles, matériel,
  mode de charge (« poids du corps » explicite), variantes, sources.

Il ne fait pas : écran, lecteur vidéo, téléchargement réseau, prescription (séries, charges,
tempo restent au moteur). Un champ absent du catalogue reste absent : **rien n'est inventé**.

## 2. Types exposés (Kotlin)

| Type | Rôle |
| --- | --- |
| `MediaAsset` | un média logique : exercices couverts, `variantOf`, type, rôle, vue, rendus, licence, provenance, accessibilité, superposition anatomique |
| `MediaKind` | `VECTOR_ILLUSTRATION`, `RASTER_IMAGE`, `ANIMATION`, `VIDEO`, `STORYBOARD`, `MUSCLE_MAP` |
| `MediaRole` | `HERO`, `START_POSTURE`, `END_POSTURE`, `MOVEMENT`, `KEY_POINT`, `COMMON_ERROR`, `SETUP`, `MUSCLES`, `THUMBNAIL` |
| `MediaFormat` | `SVG`, `ANDROID_VECTOR`, `WEBP`, `AVIF`, `PNG`, `JPEG`, `MP4_H264`, `WEBM_VP9`, `LOTTIE_JSON` (+ type MIME, animé ou non) |
| `MediaRendition` | emplacement, format, dimensions, octets, SHA-256, variante de thème, durée |
| `MediaLocation` | `Bundled(path)`, `Generated(generator)`, `LegacyStoryboard(exerciseId)`, `Downloadable(url, packId)` |
| `MediaLicense`, `LicensePolicy`, `LicenseVerdict` | licence déclarée et décision : accepté / accepté avec attribution / **décision du propriétaire requise** / refusé |
| `MediaProvenance` | origine (`ORIGINAL`, `GENERATED`, `THIRD_PARTY`), auteur, outil, date |
| `MediaAccessibility` | texte alternatif FR obligatoire, légende/transcription pour la vidéo |
| `MediaManifest`, `MediaCatalog` | manifeste versionné et index par exercice |
| `MediaValidator`, `MediaIssue` | contrôles bloquants (`ERROR`) et avertissements (`WARNING`) |
| `MediaRequest`, `MediaPurpose`, `Connectivity` | besoin d'affichage |
| `ResolvedMedia` (scellé) | `Asset`, `LegacyStoryboard`, `MuscleMap`, `TextOnly` — chacun porte texte alternatif et attribution |
| `MediaResolution` | résultat + étapes de repli essayées (diagnostic) |
| `ExerciseInstructionSheet`, `InstructionSection`, `FieldProvenance` | fiche structurée ; chaque champ dit d'où il vient (`CATALOGUE`, `ANATOMY_V2`, `PRESCRIPTION`, `DERIVED`) |
| `LoadMode` | `EXTERNAL_LOAD`, `BODYWEIGHT`, `MACHINE`, `CARDIO_MACHINE`, `ASSISTED_OR_BAND` |
| `TempoSpec` | lecture et explication FR d'un tempo prescrit (`3-1-1-0`) |
| `InstructionBuilder` | assemble la fiche depuis `Exercise`, `Pack.equipment`, ANATOMY-V2, le catalogue média et une `DoseReference` facultative |
| `SimilarExercises` | exercices proches (même schéma moteur, muscles principaux communs) — navigation, jamais repli média |

## 3. Règles de résolution

1. Un média n'est éligible que si sa licence est acceptée par `LicensePolicy` et que sa validation
   n'a aucune erreur.
2. Hors ligne : seuls les rendus `Bundled`, `Generated`, `LegacyStoryboard` ou déjà en cache.
3. Réduction des animations : un média animé n'est rendu que par son image fixe déclarée
   (`stillFallbackId`) ; sans image fixe, il est inéligible.
4. Rendu choisi : le plus léger dont la largeur couvre la largeur cible ; sinon le plus grand.
5. Thème : variante du thème demandé, sinon variante `ANY`.
6. Une variante n'est utilisée que si le média la déclare explicitement (`variantOf`) ; aucune
   ressemblance calculée ne déclenche une substitution d'image.
7. La carte musculaire n'est proposée que si ANATOMY-V2 connaît l'exercice.

## 4. Erreurs

Le résolveur ne lève pas : il rend toujours un `ResolvedMedia` (au pire `TextOnly`) et la liste
des étapes refusées avec leur raison (`LICENSE_REQUIRES_DECISION`, `OFFLINE`, `REDUCED_MOTION`,
`NO_ASSET`, `INVALID_ASSET`…). Le validateur rend des `MediaIssue` ; un manifeste avec une
erreur ne doit pas être embarqué.

## 5. Cycle de vie, threading

Manifeste immuable, chargé une fois (JSON), index construits à la création. Résolution pure,
synchrone, sans E/S : la lecture d'octets (validation d'empreinte, sécurité SVG) passe par une
fonction fournie par l'appelant, à exécuter hors fil principal.

## 6. Performance

Résolution < 0,1 ms ; fiche < 1 ms ; budgets de poids par type (voir `MediaBudgets`) pensés pour
un téléphone : vectoriel ≤ 96 Ko, image ≤ 350 Ko, animation ≤ 512 Ko, vidéo ≤ 6 Mo pour une
boucle courte 720p sans piste audio, vignette ≤ 60 Ko.

## 7. Persistance

Aucune. Le manifeste est un fichier du module (ou d'un paquet téléchargeable vérifié par
empreinte, futur). Aucun choix utilisateur n'est stocké ici.

## 8. Confidentialité et sécurité

Aucune donnée personnelle. Aucun téléchargement implicite : `Downloadable` n'est éligible que si
`MediaRequest.allowDownload` est vrai **et** la connectivité le permet ; le module ne fait aucune
requête lui-même. Les SVG sont refusés s'ils contiennent script, gestionnaire d'événement,
`foreignObject` ou référence externe.

## 9. Accessibilité

Texte alternatif FR obligatoire pour tout média non décoratif ; légende ou transcription pour
une vidéo avec contenu parlé (et pas de piste audio par défaut) ; fiche entièrement lisible sans
média ; réduction des animations respectée par construction (règle 3).

## 10. Dépendances

`:anatomy-v2`, `:domain-model`, kotlinx-serialization. Aucune bibliothèque de décodage d'image
ou de vidéo : le module manipule des métadonnées et des octets, Work choisit ses lecteurs.

## 11. Licences et provenance

Seuls sont acceptés sans décision du propriétaire : création originale Programme Sport, génération
par le projet, CC0 / domaine public. CC-BY 4.0 et CC-BY-SA 4.0 sont acceptés **avec attribution
affichée**. Toute autre licence (NC, ND, propriétaire, inconnue) exige une décision explicite du
propriétaire (loi VII, cas 8) et reste inéligible d'ici là. Aucun asset tiers n'est ajouté par ce
lot.

## 12. Points d'extension

Nouveaux formats (`MediaFormat`), nouveaux générateurs (`MediaLocation.Generated`), paquets
téléchargeables signés par empreinte, lecteur vidéo de Work branché sur `ResolvedMedia.Asset`.

## 13. Hypothèses

Les 201 identifiants du catalogue et la structure `Technique` restent ceux du HEAD observé ; les
storyboards legacy couvrent tous les identifiants (garantie de `CatalogueSketches.kt`, vérifiée
par Work).

## 14. Révisions

| Date | HEAD Work | Changement |
| --- | --- | --- |
| 2026-10-07 | `b771707` | contrat initial |
