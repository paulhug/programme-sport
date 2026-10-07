# CLAUDE ↔ WORK — registre d'alignement

> Registre tenu par Claude sur la branche `claude/v2-specialized-systems`, en application du
> protocole de [docs/CLAUDE-PARALLEL-V2.md](../CLAUDE-PARALLEL-V2.md). Il dit, à chaque lot, quel
> HEAD de Work a été lu, quels fichiers de Work fixent les « dimensions » des sous-systèmes
> Claude, et ce qui a dû être adapté **dans la branche Claude**.
>
> Claude ne pousse jamais sur `chatgpt/samsung-health-android-043`, ne fusionne rien dans cette
> branche et ne corrige pas les fichiers de Work. Un problème vu chez Work est consigné ici.

## Surface de contrat surveillée chez Work

Un changement de l'un de ces fichiers chez Work peut rendre un sous-système Claude incompatible.
`tools/v2/alignment_check.py` liste mécaniquement ceux qui ont changé entre le dernier HEAD observé
et le HEAD courant (lecture seule, aucun effet sur la branche Work).

| Fichier Work | Ce qu'il fixe pour Claude | Sous-système |
| --- | --- | --- |
| `domain-model/.../BodyLocation.kt` | zones legacy (`epaule`…`avant_bras`, `other`), côtés, vues, `affects`, `restrictionScope` | A — pont legacy |
| `domain-model/.../Model.kt` (`Pain`, `Exercise`, `Technique`, `GuideSource`, `DoseReference`) | champs persistés d'une douleur ; fiche technique ; tempo prescrit | A, B |
| `content/src/main/resources/base-fr.json` | 201 identifiants d'exercices, `zones`, `equipment`, `type`, `technique`, `illustration` | A (mapping), B |
| `engine-core/.../PainPhrases.kt`, `PainTriage.kt` | vocabulaire texte → zone legacy, triage | A — lexique |
| `engine-core/.../AnatomicalLoad.kt` | charge logicielle par zone legacy | A — surbrillance |
| `app-ui/.../BodyMap.kt` | sélection actuelle (repères ronds), testTags `body-*` | A — remplacement futur |
| `app-ui/.../CatalogueSketches.kt`, `MoreSketches.kt`, `SketchEquipment.kt` | storyboards vectoriels legacy par identifiant d'exercice | B — repli |
| `domain-model/.../Routes.kt`, `OfflineMaps.kt` | `GeoPoint`, `RunningRoute`, `RouteWaypoint`, `RouteShape`, `MapBounds`, `OfflineMapLayer`, `OfflineMapFeature`, limites | C |
| `engine-core/.../RouteMath.kt` | distance haversine, D+ avec hystérésis 3 m, validation des routes | C — profil |
| `app-ui/.../NativeMap.kt` (`MapLayer`), `OfflineMapDrawing.kt` | couches IGN/OSM, attributions, ordre de dessin hors ligne, budget de libellés | C — style |
| `connectors/.../MapNetworkPolicy.kt` | hôtes réseau autorisés (`data.geopf.fr`, `tile.openstreetmap.org`, `brouter.de`) | C — sources |
| `app-ui/src/main/AndroidManifest.xml` | permissions (aucune localisation) | C — dépendance MapLibre |
| `settings.gradle.kts`, `gradle/verification-metadata.xml`, `*/gradle.lockfile` | modules et verrouillage | tous (intégration) |
| `app-ui/.../DesignSystem.kt`, `DesignTokens.kt` | rôles de couleur et composants communs (en reconstruction par Work) | A, B, C — rendu |

## Journal des observations

| Date (UTC) | HEAD Work observé | Sujet du commit | Écart avec la base Claude | Impact sur les contrats |
| --- | --- | --- | --- | --- |
| 2026-10-07 14:36 | `b77170725bca1198281431e742ede1fe4397c86a` | docs: figer la direction V2 et ses references visuelles | aucun : la branche Claude = ce HEAD + `a67655f` (cadrage documentaire) | aucun ; contrats A/B/C écrits contre ce HEAD |
| 2026-10-07 15:05 | `2fa8e60db40933e42c00d8c04753448934d29014` | feat(v2): reconstruire le socle visuel et les premiers parcours | 1 commit, 10 fichiers ; surface touchée : `DesignSystem.kt` (rayons/espacements), `SportColors.kt` (nouvelle palette lilas/menthe/lumière chaude) | palettes d'aperçu A/B réalignées sur les rôles du `ColorScheme` V2 ; aucun type partagé modifié. Le HANDOFF de Work annonce aussi « évaluation MapLibre » et « reconstruction des illustrations » **en cours hors checkpoint** : recouvrement possible avec les chantiers B et C, à arbitrer à l'intégration (voir §Recouvrements) |

## Recouvrements annoncés avec Work

| Domaine | Ce que Work annonce (HANDOFF `2fa8e60`) | Ce que Claude livre | Proposition d'arbitrage |
| --- | --- | --- | --- |
| Corps et exercices | « reconstruction des illustrations en cours, hors checkpoint » | moteur anatomique, carte du corps vectorielle, figure posée volumique, résolveur média | Work garde l'écran et le style ; il branche ses illustrations sur `MediaAsset`/`PosedFigure` ou remplace la géométrie en gardant les `StructureId`. Rien n'oblige à jeter son travail. |
| Outdoor | « évaluation MapLibre Native en cours, hors checkpoint » | contrat de moteur, style MapLibre v8 généré et validé, données de couches, profil synchronisé, mesures de la dépendance | Une seule évaluation devrait trancher : celle de Claude documente ce qui est mesurable hors appareil ; Work mesure GPU/mémoire sur Galaxy. |

## Problèmes constatés chez Work (consignés, non corrigés par Claude)

### 1. Les références visuelles V2 archivées sont tronquées et illisibles — constaté le 2026-10-07

Les quatre fichiers ajoutés par `b771707` dans `docs/design-v2/` ont tous une taille d'environ
7,5 Ko alors que leurs en-têtes annoncent des images 709 × 1536 :

| Fichier | Octets dans le dépôt | Constat |
| --- | --- | --- |
| `programme-sport-signature-today.jpeg` | 7 489 | en-tête JPEG 709×1536 ; décodage : « broken data stream » |
| `programme-sport-signature-sleep.jpeg` | 7 505 | idem |
| `samsung-health-reference-contact-sheet.jpg` | 7 513 | idem |
| `samsung-health-reference-originals.zip` | 7 506 | « End-of-central-directory signature not found » |

Vérification faite sur les blobs Git eux-mêmes (`git ls-tree -l b771707 docs/design-v2/`), pas
sur une copie locale. La décodification tolérante (Pillow, `LOAD_TRUNCATED_IMAGES`) ne restitue
qu'une image presque entièrement grise. **Les références « normatives » ne sont donc pas
consultables depuis GitHub** ; la directive écrite (`REFONTE-RADICALE-V2.md`) reste la seule
source lisible. Conséquence pour Claude : les palettes et styles proposés dans A/B/C dérivent du
texte de la directive (pastels, accents saturés, surfaces profondes, forêt sauge, eau lisible,
relief ombré, halo) et sont livrés comme **propositions remplaçables par les jetons de Work**,
jamais comme une interprétation des captures. Correction attendue côté Work : republier les
fichiers complets.

### 2. Conséquence : l'audit du dépôt de Work échoue déjà sur son propre HEAD — constaté le 2026-10-07

`python3 tools/check_repository.py` (exécuté par `validate-cycle.yml` et `build-preview.yml`, avec
`--history`) rend un constat sur le HEAD Work `b771707`, avant toute modification de Claude :

```json
{"path": "docs/design-v2/samsung-health-reference-originals.zip", "rule": "unreadable-archive"}
```

Le contrôle ouvre toute archive pour y chercher des secrets ; l'archive tronquée ne s'ouvre pas, il
échoue donc fermé (comportement voulu). **Le prochain gate complet de Work sera rouge à l'étape
« Audit du dépôt »** tant que l'archive n'est pas republiée entière ; avec `--history`, la version
tronquée reste dans l'historique et devra être traitée explicitement (liste d'exceptions motivée
ou réécriture, décision de Work). Claude ne modifie ni l'archive ni le contrôle.

## Règle de mise à jour

Avant chaque lot important : `git fetch origin`, puis
`python3 tools/v2/alignment_check.py --since <dernier HEAD observé>` ; ajouter une ligne au
journal, même quand rien n'a changé. Une interface modifiée chez Work est absorbée par un
adaptateur ou un contrat révisé **dans la branche Claude**, et la révision est datée ici.
