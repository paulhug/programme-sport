# Convergence Preview — Work, 17 octobre 2026

Statut : candidate 0.48.0 / code 58 figée après qualification locale consolidée. Gate distant et signature encore à acquérir. Aucune nouvelle APK à ce checkpoint. Les mentions antérieures transférant l'intégration finale à Cursor sont supersédées par le mandat explicite du propriétaire du 17 octobre.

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

## Qualification consolidée locale

Neuf modules : 3 144 tests distincts après consolidation des reçus, 0 échec/erreur résiduel, 2 captures optionnelles ignorées faute de variable d'export. Ce bilan combine les suites complètes et la reprise des classes corrigées, et ne prétend pas être une exécution unique sur le futur SHA signé.

| Module | Tests | Échecs / erreurs | Ignorés |
|---|---:|---:|---:|
| domain-model | 96 | 0 / 0 | 0 |
| engine-core | 1168 | 0 / 0 | 0 |
| content | 3 | 0 / 0 | 0 |
| experience-2027 | 232 | 0 / 0 | 0 |
| exercise-visual-2027 | 63 | 0 / 0 | 0 |
| editorial-2027 | 40 | 0 / 0 | 0 |
| connectors | 148 | 0 / 0 | 0 |
| data-local | 35 | 0 / 0 | 0 |
| app-ui | 1359 | 0 / 0 après reprise | 2 |

Le passage complet app-ui a initialement produit 18 échecs sur 8 classes : assertions d'entrée de l'ancien panneau Outdoor et attentes d'illustrations désormais retirées ou rédigées. Adaptation des seuls accès/attentes, en conservant les garanties d'export GPX, de saved state, de navigation, de dose et de persistance. Reprise de 11 classes, 97 tests : 0 échec/erreur/ignoré. Deux captures non demandées (`AUDIT_DIR`, `CAPTURES_DIR`) restent explicitement ignorées. Les anciens défauts de banc (fixtures absentes du snapshot) ont été résolus en rétablissant les blobs canoniques de #88, sans changer les produits ou leurs assertions de provenance.

Le registre et les 36 fichiers de postures sont vérifiés identiques aux blobs Claude. L'entrée 3D des fiches respecte aussi les retraits, sans réexposer les anciens guides. Le code de ces corrections est poussé à partir de `f1d8e3279d437d513299de2a691e01b1f8eac245` ; les derniers accès de test sont inclus dans la candidate suivante. Reçu chiffré : [LOCAL-QUALIFICATION-20261017.json](LOCAL-QUALIFICATION-20261017.json).

Contrôles statiques : imports Compose, sealed when, destinations, routes modales, scripts Gradle, exposition internal, doublons de types, kinds journal, activation cloud, claviers, références et auto-déclenchement des workflows réussis ; V2 strict 0 erreur / 0 avertissement (121 fichiers), tests Python 28 dont 4 ignorés ; supply chain 13 workflows, aucun finding. Compilation avec l'AAR Samsung officiel et `SAMSUNG_HEALTH_SDK=true`.

## Limites et prochaine action

Lint Preview final réussi : 0 erreur, 47 avertissements et 3 hints ; reprise Gradle réussie en 7 min 54 s. Aucun test instrumenté de cette convergence, aucune signature, recette Galaxy, inférence Gemma réelle ou acceptation utilisateur acquis. Le Canvas Robolectric ne prouve pas MapLibre/GPU/GPS physique. Les anciens reçus natifs restent historiques. Les tests de stockage locaux utilisent le banc SQLite de test ; ils ne prouvent pas SQLCipher/Keystore sur ART.

Sources préparées localement depuis des blobs GitHub vérifiés : les 3 574 blobs du socle #88 ont été contrôlés, puis les modifications de convergence appliquées. Historique Git local incomplet ; le contrôle d'historique complet appartient à la CI distante sur checkout complet. Le SHA du snapshot local n'est jamais présenté comme celui d'une APK.

Candidate 0.48.0 / code 58 figée : publier les preuves, relire les HEAD, intégrer sur Samsung sans force-push et lancer build-preview.yml sur cette branche avec source_ref égal au HEAD exact, diagnostic=none, publish_release=false. Le gate distant complet du même run conditionne la construction et l'accès à la clé Preview historique. Aucune Release publique.

## Livraison partenaire arrivée après gel du périmètre

Cursor #91 `cursor/health-backfill-bf5f`, SHA `7578a941235cfac5e328ff0ca63bf1e015caad7e`, relue le 17 octobre : rattrapage par tranches après longue absence. Auteur : 25 tests JVM HealthSync et compilations avec/sans SDK ; aucun parcours Room/Robolectric/SQLCipher/ART/Galaxy de ce rattrapage, centre de synchronisation pas encore raccordé aux nouvelles phrases. Hors de cette Preview figée ; elle ne bloque pas la livraison. La consultation multi-années de #87 est incluse ; l'ouverture automatique reste bornée à 28 jours, et ne prétend pas rattraper toute une absence ancienne. Aucune donnée manquante n'est inventée.

## Raccord du contrat de signature, après les reçus locaux

Le gate historique refuse tout test ignoré. Les deux exporteurs de captures L-CL-22 s'ignoraient sans variables de destination ; Gradle fournit maintenant des répertoires par défaut dans build/reports (destinations explicites de revue toujours respectées). Les deux exporteurs ont réellement exécuté : 2 tests, zéro échec/erreur/ignoré, 924 PNG d'illustrations et 8 PNG Outdoor synthétiques. Aucun test exclu, aucune règle de receipt assouplie, aucune donnée graphique modifiée. Le bilan local final après remplacement de ces deux classes est donc 3 144 tests / zéro échec, erreur ou ignoré, toujours consolidé à partir de plusieurs passages.

PR #90 fusionnée sur Samsung : `77b2b75c334a19b993f9d838819180304e34ccb6`. Run88 `39047683983` : provenance/historique verts, transport SDK secret indisponible ; aucune compilation/signature. Run89 `39047950676` : objet SDK privé existant `cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`, taille/empreinte officielles vérifiées, provenance/historique/statiques verts. Annulation volontaire avant assemblage dès identification des captures ignorées incompatibles avec le receipt. Aucune APK produite. Le correctif de destination doit être intégré normalement sur Samsung avant un nouveau gate complet ; version inchangée 0.48.0/58.
