# Convergence Preview — Work, 17 octobre 2026

Statut : intégration fonctionnelle publiée, qualification consolidée en cours. Aucune nouvelle APK à ce checkpoint. Les mentions antérieures transférant l'intégration finale à Cursor sont supersédées par le mandat explicite du propriétaire du 17 octobre.

## Références contrôlées

| Livraison | SHA |
|---|---|
| Samsung | `4ea29a54d0c8e1d97bb1565d6cbb7b9a6e5c328f` |
| Cursor #88, socle | `db30753da6d82567301aea5432688b591fdbfe44` |
| Work #86, final A/B/C | `917d44a376060361adb01f34a6813e85342ee49b` |
| Sport 47B, laboratoire | `1085cd208bab39832d1c3eb372c9b1d52d2a91e0` |
| Claude L-CL-22, branche actualisée | `e99f13f260098161be10b0769b4ceae2035f74db` |
| Grok, branche actualisée dans programme-sport-lab | `d5c3f0d3b2730ddcbe3687cb676b8de731df9ba5` |

Branche exclusive : `work/convergence-preview-20261017`, PR #90. Socle #88 vérifié : ouvert, fusionnable. #86 change 78 fichiers par rapport à l'ancêtre #84 ; aucun de ces fichiers ne recoupe le delta #88. Fusion à deux parents `bb37afe60b354dacc5a7ebae352e12c9a32520a6`. #84 n'a pas été réappliquée ; #87 et ses compléments de pagination/progression sont conservés.

## Périmètre intégré

- Moteur Sport 47B : `SessionFocus`, sélection par matériel de séance, priorité aux exercices équipés réellement disponibles, durées 10..180 transmises au moteur et refus honnête si les blocs complets ne tiennent pas. Correctifs Work46 d'historique de charge et de sérialisation conservés par rapprochement à trois sources depuis Lab46.
- Android : focus distinct de la discipline, `dumbbells` dans les choix rapides (tous les identifiants rapides existent au catalogue), matériel et focus dans la proposition, la demande affichée et la revalidation avant écriture. Aucune confirmation permanente de matériel fabriquée ; kg inconnus restent null, jamais zéro.
- Assistant : la demande « Je veux travailler le haut du corps avec des haltères pendant 45 minutes » atteint le moteur déterministe. L'action ouvre le formulaire avec type, durée et matériel, puis le départ est revalidé. Les explications générales et les demandes de sécurité gardent leurs routes.
- Illustrations L-CL-22 : registre des 201 exercices et 36 postures repris sans modification de données graphiques. 2 guides, 41 planches, 122 retraits ; toutes les vignettes et fiches utilisent le registre. Revue visuelle Claude, pas validation biomécanique professionnelle.
- Outdoor : `OutdoorMap2027` reçoit le vrai sous-arbre MapLibre conservé, nu, plein écran ; ancien cadre et commandes internes retirés de cet hôte. Zoom, orientation/remise au nord, suivi, fonds/couches, consentements, crédits et placement du départ sont reliés au runtime existant. Panneau à la demande ; recherche de lieux reliée au contrôleur courant. La consultation détaillée et les formulaires existants restent accessibles dans le panneau.
- Grok : `RouteDuration`, `OutingFigures`, complément `RouteSegments` portés sélectivement. L'allure de plat ne produit plus une durée de course de montagne non justifiée. Les notes disent les limites ; les données source ne sont pas requalifiées en praticabilité.
- Santé et contrôle des données : conservation des capacités #84/#87 et de la synchronisation Samsung, tests de non-régression ; aucun schéma, clé, secret, consentement ou identifiant applicatif modifié.

## Frontière G47 explicite

`osm-topology-lab` n'est pas inclus par settings.gradle.kts et ne devient pas une dépendance de l'APK. `OutingCycle`, `PlanAlignment`, `GpxExchange`, leurs enregistreurs et stores restent dans ce module laboratoire ; aucune fonction d'enregistrement GPS, restauration de sortie ou import réalisé automatique n'est annoncée dans le produit. Le produit conserve la progression locale volontaire existante, sans GPS de fond ni trace live persistée.

`ItineraryHold` est relu mais non ajouté comme deuxième propriétaire de l'état Android : le contrôleur existant possède déjà génération, annulation et frontière atomique de publication. Les régressions d'édition, annulation, fichier importé et retour tardif sont requalifiées sur ce véritable contrôleur. La règle G47 « un fichier GPX n'est pas une performance réalisée » reste conservée. Pas d'intégration en bloc de G48 ni de moteur encore en développement.

## Preuves acquises avant campagne consolidée

- Compilation Kotlin Android principale et tests Debug réussie, Gradle 9.6.0, JDK17 : journal qualification-compile, 2 min 39 s.
- 102 tests engine-core ciblés, 0 échec/erreur/ignoré ; 63 tests exercise-visual-2027, 0 échec/erreur/ignoré. Ce ne sont pas les suites complètes du dépôt.
- Campagne Android suivante : 64 tests / 14 classes, 0 échec/erreur/ignoré, JDK21.0.12.1 et Robolectric SDK34/36. Inclut demande Assistant de 23 minutes avec haltères, départ et charge réelle, première évaluation de tractions, Santé multi-années et reçu stable, registre/figures retirées, carte plein écran et placement du départ, annulation et objectifs.
- Premier passage de 57 tests : 54 réussis ; trois erreurs de banc résolues (assertion sans substring, attente fautive d'acceptation de 10 min malgré un minimum moteur de 21 min, Java17 incompatible avec sandbox API36). Aucune dose moteur assouplie ; pas de modification de posture pour un test.
- V2 strict : 0 erreur, 0 avertissement, 121 fichiers. 28 tests Python de ce gate, 4 ignorés selon le banc disponible. Autres contrôles statiques à consigner avec le reçu final.
- AAR officiel local : 501608 octets, SHA256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`, hors Git. Le premier essai utilisait son nom fourni `.aar.zip`, non traité comme AAR par Gradle ; copie à extension `.aar`, octets inchangés, campagne relancée sans modification produit.

## Limites et prochaine action

Qualification élargie avec AAR Samsung, régressions Outdoor et lint Preview en cours. Aucun test instrumenté de cette convergence, aucune signature, recette Galaxy, inférence Gemma réelle ou acceptation utilisateur acquis. Le Canvas Robolectric ne prouve pas MapLibre/GPU/GPS physique. Les anciens reçus natifs restent historiques.

Sources préparées localement depuis des blobs GitHub vérifiés, snapshot de compilation incomplet en historique Git : le contrôle d'historique complet appartient à la CI distante sur checkout complet. Le SHA du snapshot local n'est jamais présenté comme celui d'une APK.

Une fois la qualification acquise : figer la candidate, avancer la version au-delà de 0.47.0/57, publier les preuves, relire les HEAD, intégrer sur Samsung sans force-push et lancer build-preview.yml sur cette branche avec source_ref égal au HEAD exact, diagnostic=none, publish_release=false. La signature reste subordonnée aux gates de la chaîne historique et à la clé Preview existante. Aucune Release publique.

## Livraison partenaire arrivée après gel du périmètre

Cursor #91 `cursor/health-backfill-bf5f`, SHA `7578a941235cfac5e328ff0ca63bf1e015caad7e`, relue le 17 octobre : rattrapage par tranches après longue absence. Auteur : 25 tests JVM HealthSync et compilations avec/sans SDK ; aucun parcours Room/Robolectric/SQLCipher/ART/Galaxy de ce rattrapage, centre de synchronisation pas encore raccordé aux nouvelles phrases. Hors de cette Preview figée ; elle ne bloque pas la livraison. La consultation multi-années de #87 est incluse ; l'ouverture automatique reste bornée à 28 jours, et ne prétend pas rattraper toute une absence ancienne. Aucune donnée manquante n'est inventée.
