# Contrat EXERCISE-MEDIA-V2 — médias et fiches d'instruction d'exercice

> Statut : **implémenté, testé localement (banc JVM), non intégré** — contrat v1 écrit avant
> implémentation contre `b771707`, révisé après implémentation (§15) contre `2fa8e60`.
> Niveau de vérification (loi IV) : **codé, compilé, testé localement**. Aucun média tiers ajouté.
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
- replie proprement : média exact → média d'une **variante déclarée** → séquence de postures
  dessinée depuis les poses de Work (figure volumique V2) → carte musculaire générée par
  ANATOMY-V2 → texte seul — chaque repli est nommé ;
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
| `MediaLocation` | `Bundled(path)`, `Generated(generator)`, `Downloadable(url, packId)` |
| `MediaLicense`, `LicensePolicy`, `LicenseVerdict` | licence déclarée et décision : accepté / accepté avec attribution / **décision du propriétaire requise** / refusé |
| `MediaProvenance` | origine (`ORIGINAL`, `GENERATED`, `THIRD_PARTY`), auteur, outil, date |
| `MediaAccessibility` | texte alternatif FR obligatoire, légende/transcription pour la vidéo |
| `MediaManifest`, `MediaCatalog` | manifeste versionné et index par exercice |
| `MediaValidator`, `MediaIssue` | contrôles bloquants (`ERROR`) et avertissements (`WARNING`) |
| `MediaRequest`, `MediaPurpose`, `Connectivity` | besoin d'affichage |
| `ResolvedMedia` (scellé) | `Asset`, `PoseStoryboard`, `MuscleMap`, `TextOnly` — chacun porte texte alternatif et attribution |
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
| 2026-10-07 | `2fa8e60` | implémentation (§15) ; `LegacyStoryboard` devient `PoseStoryboard` (rendu volumique des poses de Work) ; figure posée V2 ajoutée |
| 2026-10-07 | `eb058ea` | aucune interface touchée (`SketchPose`, croquis, `Technique`, `base-fr.json` inchangés) ; module recompilé et testé contre ce HEAD : vert |

## 15. Ce qui est livré (révision 1)

![Figures posées volumiques depuis les poses de Work : squat, pompes, pont, tirage — sombre et clair](previews/media-v2-posed-figures.png)

| Élément | Fichier | Rôle |
| --- | --- | --- |
| Schéma | `MediaModel.kt` | `MediaAsset`, rendus, emplacements, licence, provenance, accessibilité, manifeste |
| Politique, budgets, validation | `MediaValidation.kt` | `LicensePolicy`, `MediaBudgets`, `MediaValidator` (36 codes, dont 1 avertissement), `SvgSafety`, `MediaProbe` (PNG, JPEG, WebP, AVIF, MP4 + détection de piste son, WebM, SVG, VectorDrawable, JSON) |
| Résolution | `MediaResolver.kt` | `MediaCatalog.resolve(MediaRequest, nom)` → `MediaResolution` (média + refus motivés) |
| Fiche | `ExerciseInstruction.kt` | `InstructionBuilder`, `ExerciseInstructionSheet`, `LoadMode`, `TempoSpec`, `PatternGuides` (35 schémas), `SimilarExercises` |
| Figure posée | `figure/PosedFigure.kt`, `figure/FigureSvg.kt` | mannequin volumique depuis les 11 points de `SketchPose`, faces avant/arrière, surbrillance musculaire, départ fantôme + arrivée + flèche de trajectoire |
| Manifeste embarqué | `resources/media/exercise-media-v2.json` | schéma 1, **aucun média** : aucun asset sous licence n'a été produit ni acquis dans ce lot |

### Branchement côté Work (non compilé ici)

```kotlin
// 1. Poses : Work garde ses données ; l'adaptateur ne fait que traduire SketchPose (Offsets 0–1).
fun SketchPose.toPose2D() = Pose2D(Point(head.x, head.y), Point(shoulder.x, shoulder.y), Point(hip.x, hip.y),
    Point(elbow.x, elbow.y), Point(hand.x, hand.y), Point(knee.x, knee.y), Point(foot.x, foot.y),
    Point(otherElbow.x, otherElbow.y), Point(otherHand.x, otherHand.y), Point(otherKnee.x, otherKnee.y), Point(otherFoot.x, otherFoot.y))
val scene = PosedFigure.build(frame.pose.toPose2D(), if (sketch.view.startsWith("Vue de face")) PosedFigure.View.FRONT else PosedFigure.View.PROFILE)
val paints = PosedFigure.paint(scene, anatomy, anatomy.exercises[exerciseId])   // index de partie → rôle
// Dessin : scene.parts dans l'ordre (côté éloigné d'abord), part.path.toComposePath() (voir ANATOMY-V2 §14),
// couleur selon paints[i]?.role, l'équipement restant dessiné par drawSketchEquipment de Work.

// 2. Résolution : Work fournit l'ensemble des exercices qui ont des poses.
val catalog = MediaCatalog(MediaCatalog.bundledManifest(), anatomy, poseExerciseIds = completeSketches(base).keys, catalogueIds = pack.exercises.map { it.id }.toSet())
when (val m = catalog.resolve(MediaRequest(id, MediaPurpose.DETAIL_HERO, widthPx, dark, reducedMotion), exercise.fr).media) {
    is ResolvedMedia.Asset -> /* image/vidéo/Lottie selon m.rendition.format ; afficher m.attributionFr et m.variantNoticeFr */
    is ResolvedMedia.PoseStoryboard -> /* séquence existante, rendue avec PosedFigure */
    is ResolvedMedia.MuscleMap -> /* AnatomyFigure de ANATOMY-V2, vues m.views */
    is ResolvedMedia.TextOnly -> /* rien à dessiner : la fiche se lit seule */
}
```

### Proposition de pipeline d'illustrations premium

1. **Socle immédiat, sans aucun asset** : les 201 séquences de Work passent du trait au volume
   avec `PosedFigure` (mêmes poses, même équipement), et chaque fiche gagne une carte musculaire
   ANATOMY-V2. C'est livrable dès l'intégration, sans licence ni production.
2. **Raffinement des poses** : les poses actuelles sont des croquis (11 points). Une passe de
   correction des angles (genoux, hanches, colonne) par schéma moteur, dans les données de Work,
   améliore toutes les figures d'un coup ; `PosedFigure` ne change pas.
3. **Illustrations héros originales** pour les exercices les plus fréquents : SVG vectoriels
   réalisés au style de la figure (mêmes proportions, palette par jetons, muscles en calques
   identifiés par `StructureId`), `LicenseRef-ProgrammeSport-Original`, validés par `MediaValidator`
   (budget 96 Ko, sûreté SVG, texte alternatif), convertis si besoin en VectorDrawable.
4. **Boucles animées** (Lottie ou séquences vectorielles) seulement si un gain mesuré le justifie
   (directive §25), toujours avec image fixe de réduction des animations.
5. **Vidéo** : uniquement des contenus dont la licence est claire (création du propriétaire ou
   licence acceptée par `LicensePolicy`) ; jamais d'extraction d'applications tierces ; 720p,
   ≤ 20 s, muette, ≤ 6 Mo, image fixe obligatoire.

### Mesures et tests

Construction d'une figure posée : **≈ 0,85 ms** sur JVM de développement (30 parties). Tests
(10 dans ce module, 38 avec ANATOMY-V2) : manifeste embarqué valide et sans tiers ; politique de
licence ; chaque défaut connu nommé (placeholder, exercice inconnu, licence NC, animation sans
image fixe, empreinte fausse, SVG avec script ou lien externe, variante d'elle-même, piste audio,
dimensions manquantes) ; sondes de format ; chaîne de repli complète ; licence en attente,
réduction des animations, hors ligne, cache, accord de téléchargement, thème et taille ; fiche
pour les 201 exercices sans tempo ni posture d'arrivée inventés ; « poids du corps » explicite et
libellé de charge de Work ; provenance, légendes, exercices proches ; orientation des faces de la
figure sur les poses réelles (debout, pompe face au sol, pont sur le dos) et surbrillance.

### Limites connues

- Aucun média réel n'est fourni : le manifeste est vide par honnêteté (loi IV). Les replis
  garantissent qu'aucune fiche n'est vide.
- La figure posée est un mannequin stylisé : pas de mains articulées, pieds simplifiés, vue de
  face approximative (épaules et hanches déduites). Les trajectoires viennent des points des
  croquis : elles sont **illustratives**, jamais une mesure d'amplitude.
- Les repères de trajectoire et d'amplitude sont généraux par schéma moteur et toujours
  étiquetés comme tels ; ils ne remplacent pas la fiche du catalogue.
- La posture d'arrivée n'existe dans la fiche que si Work fournit la légende de la séquence.
