# Refonte UX — Codex build — 25 octobre 2026

Mandat actif : prompt du coordinateur (lots 1 à 5), sur `claude/ux-refonte-20261025`, base Code `cac04f18` et relais `d321689a` conservés. Codex écrit ce fichier et le registre des relais. Aucun merge ni force-push ; nouveaux commits auteur/committer Codex.

- Lot 1 `03346c61` : Carte en cinquième destination, Progrès en tête de Santé, chargement/échec/reprise des tuiles, parcours boucle jalonné. Grok `b411cd17` repris en `ba5fd9cb`. Compilation et 18 tests ciblés réussis.
- Lot 2 `49aad2d4` : état par période/famille, dernière synchro et reprise ; lecture au premier plan explicitement annoncée. Compilation et 3 tests ciblés réussis. AAR Samsung indisponible : fichier local vide, aucun transport privé configuré ; variante Samsung non compilée.
- Revert `59d50638` : retrait de la reprise Assistant `20e2ac27`, conformément au nouveau mandat. L’Assistant appartient à Code.
- Lot 3 : accès corrigé aux suppressions, confirmation et annulation temporaire avec contrôle des révisions. Limites : pas d’archivage existant pour séances/modèles, semaines calculées non persistantes. Détails et gestes de recette dans [le registre](docs/contracts/CLAUDE-WORK-RELAYS.md).

Les APK d’essai locaux sont non signés, sans Samsung, et ne sont pas des livraisons ni directement installables. Aucun changement de clé, signature du dépôt, permission, schéma, sauvegarde ou SEC-O2. Aujourd’hui inchangé. Les anciens visas Preview ne valident pas ces nouvelles sources.

Suite dans l’ordre demandé : recevoir le relais `CODE-RELAY-20261025.md` et les commits de `claude/assistant-figures-20261025` (lot 4), puis lot 5 avec les croquis Grokbot lorsqu’ils sont livrés. Grok `da66c47c` reçu en `52f24b09` (compilation et 16 tests ciblés réussis). Son état de chargement `cc749892` est reçu en `cb8b7e8d` et raccordé à la barre de progression, aux motifs d’échec et au bouton Réessayer (compilation et 9 tests ciblés réussis). Grokbot `10bfdef3` publié et lu : son admission dépend explicitement du branchement moteur de Code, donc non intégrée ni qualifiée à ce stade. Seule la branche Code manque encore. Incident de signature debug automatique corrigé et consigné dans le registre ; binaire et clé locale écartés, aucune clé historique touchée.

---

## Historique — les consignes de livraison ci-dessous ne sont plus actives

# Bêta Révélation — solution Claude reçue, dix tests ciblés réussis

## Reprise Codex n°2 — 25 octobre 2026

Mandat du propriétaire lu sur `claude/ux-refonte-20261025`, y compris son complément `04b853db`. Claude reste n°1. Branche de travail : `codex/studio-coach-20261020`, départ `df929cb`, sources nouvelles jusqu’à `20e2ac27`. Aucun merge Claude.

Trois lots : enchaînement des tranches Santé autorisées et progression/reprise visibles (`38b05110`), sauvegardes périmées refusées après suppression (`1719cf39`), lecture explicite des objectifs/programmes par l’Assistant (`20e2ac27`). Compilation Android locale et 55 tests ciblés distincts réussis. Détails, contrats pour Claude et limites dans [le relais du 25 octobre](docs/contracts/CLAUDE-WORK-RELAYS.md).

La lecture Santé reste au premier plan et se suspend à la fermeture de l’écran ; aucun service d’arrière-plan ajouté. Variante Samsung non compilée localement faute d’AAR privé authentique ; débit multi-années et Galaxy non qualifiés. Aucun workflow, nouvelle APK ou modification de signature. Le visa de livraison du run 102 porte sur `df929cb`, pas sur ces nouvelles sources.


Le correctif `bf0282b` est rejeté et ses changements de règles de test sont annulés. Source convergée `dd8b3997c4ebbc7132129851e30dcab9b112d05d` : trois blobs exacts Claude `c831f9ed`, sans fusion de son historique ; arbre complet app-ui identique. Visa favorable CW-RUN101-001 conservé par empreintes exactes, pas de nouvelle approbation inventée. Réception locale : 10/10 sans SDK Samsung, zéro échec/erreur/ignoré ; Claude rapporte 60/60 avec SDK officiel. Préparer un seul lancement du workflow historique Preview sur le HEAD final, avec SDK et certificat officiels, gates de sécurité inchangés. Aucune APK encore reçue pour cette candidate. [Preuves, portée et paramètres](docs/evidence/beta-revelation-20261024/RUN-101.md).

## État antérieur conservé — correctif rejeté, ne pas relancer

# Run101 — dix tests ciblés à recevoir avant toute nouvelle livraison

Préflight et lint réussis. Campagne complète :4248 exécutés,4245 réussites,3 échecs,aucun ignoré. Le guide combiné Claude passe11/11. Deux piles montrent une recomposition de test sur DefaultDispatcher au lieu du fil Android ; un test attend un résultat sans synchroniser l'interface. Correction d'ordonnancement préparée dans les seules trois classes concernées, mêmes assertions et délais, sans code produit modifié. Les dix tests de ces classes doivent être qualifiés avec le SDK officiel avant un nouveau run complet ; aucune APK, provenance binaire ou publication acquise. [Échecs, correction et commande ciblée](docs/evidence/beta-revelation-20261024/RUN-101.md).

## État antérieur conservé

# Run100 — tests reçus, audit APK aligné sur le manifeste approuvé

4248 tests réussis, aucun échec/erreur/ignoré, lint sans erreur, assemblage et contrôle du certificat historique réussis. Livraison bloquée ensuite par la liste de permissions de l'auditeur : VIBRATE, déjà dans le manifeste approuvé inchangé, était omis. Correction du seul outil, épinglée par chemin/SHA-256 ; égalité exacte et toutes les autres protections conservées. Le contrôle existant de manifeste passe désormais avant compilation.19 commandes de préflight réussies, aucune campagne Android locale supplémentaire. Aucun APK publié ; la candidate corrigée reste à qualifier et livrer par la chaîne historique. Le test combiné Claude ede11a76 et son visa CW-RUN100-001 sont conservés. [Réception et limites](docs/evidence/beta-revelation-20261024/RUN-100.md).

## État antérieur conservé

# Test de guide combiné reçu — source du run100 préservée

Fichier Claude a046007c repris par son blob555a600b :actions accessibles de bouton et attentes Codex conservées, onze tests, aucun code applicatif modifié. Les11 succès avec SDK sont rapportés par Claude via le propriétaire ; contrôles techniques Codex distincts. Le run100 reste lié à3f0ed741 et ne valide pas ce nouveau fichier. Pas de campagne supplémentaire lancée pendant sa réception ; son éventuelle APK gardera son vrai SHA. [Réception exacte, diagnostic précisé et limites](docs/evidence/beta-revelation-20261024/GUIDE-COMBINE.md).

## État antérieur conservé

# Run99 — synchronisation du test de guide corrigée, application inchangée

Campagne complète :4248 exécutés,4247 réussites,un échec,aucun ignoré ;signature refusée. Le helper de guide attend désormais les états ouvert/fermé après les clics, avec le même plafond15s et toutes les assertions conservées. Un seul fichier de test admis par blob/SHA256, visa et code de production inchangés. Aucun travail graphique rouvert. [Preuves et limites](docs/evidence/beta-revelation-20261024/RUN-99.md).

## État antérieur conservé

# Run98 — limite de temps corrigée, production inchangée

4212 terminaisons SUCCESS et aucun échec observé avant le plafond global de 48 minutes ; JUnit app-ui non finalisés, signature refusée et aucune APK. Budget full porté à 60 minutes, job tests à 70 ; bornes app-ui40min, test bloqué300s et refus de qualification partielle inchangés. Visa Claude et cinq blobs reçus préservés. [Preuves et correctif](docs/evidence/beta-revelation-20261024/RUN-98.md).

## État antérieur conservé

# Réception finale Claude — candidate prête pour qualification Actions

Cinq blobs exacts CW-RUN97-001 reçus dans 57110f14bd33f7eba238e118ea15882b41981639 ; visa favorable PR146#6388672085. Ouverture, confirmation et coroutine de correction Santé survivent à la relecture. Preuve Claude : 4248 tests avec SDK officiel sans échec/erreur/ignoré, lint vert et assemblage local à clé jetable. Clé Preview historique et APK restent à recevoir dans une unique qualification Actions finale ; aucun résultat local ne vaut signature officielle. [Réception](docs/evidence/beta-revelation-20261024/RECEPTION-RUN97-CLAUDE.md).

## État antérieur conservé

# Coordination contre-audit — chaîne de livraison prête, Claude en cours

Gate complet : collecte de tous les échecs possibles dans les tâches exécutables, sans arrêt au premier cas ; diagnostic reste court. Tout échec, test ignoré ou preuve incomplète refuse toujours la signature. Cinq outils techniques reçus par empreintes exactes, aucun code Santé/Experience modifié et aucun nouveau visa Claude inventé. 61 contrôles CI existants verts ; aucune Preview déclenchée. Attendre le lot final et son visa, recevoir sélectivement, puis une seule qualification Actions sur la source destinée à la signature. [Modification et garanties](docs/evidence/beta-revelation-20261024/COLLECTE-GATE.md).

## État antérieur conservé

# Run96 reçu — Lint vert, correction du test Samsung de période Santé

Source1cd518bd : préflight et Lint verts ; 2990 tests réussis, un échec de rapprochement de libellé de mois, un ignoré. Le helper Samsung attend désormais la majuscule déjà affichée, en gardant la comparaison stricte et toutes les garanties source/valeur/original/retour ; production inchangée. Ce source set était absent de la qualification Claude sans SDK officiel. Reçu technique épinglé ; signature non exécutée et aucune APK. [Preuves et limites](docs/evidence/beta-revelation-20261024/RUN-96.md).

## État antérieur conservé

# Réception CW-RUN95-001 — source et visa étendu reçus

Intégration c0ddb44 : les cinq blobs exacts de Claude 632b3cb1, base c4b3a6b5, reçus sans fusion d'historique. Deux corrections de production StateFlow et trois tests périmés corrigés, fixture Codex conservée. Autorisation propriétaire et visa ce2dadaa explicitement étendu dans PR146#6386805766 ; reçu APPROVED sur cette intégration exacte. Contrôles statiques Codex verts ; Claude rapporte 1479/1479 et lint0erreur sans SDK officiel/signature. Chaîne Preview finale encore à recevoir, aucune APK revendiquée. [Détails et limites](docs/evidence/beta-revelation-20261024/RECEPTION-RUN95-CLAUDE.md).

## État antérieur conservé

# Run Preview 95 — réception terminée, signature bloquée

Préflight vert sur e590de31 ; tests partiels : 2640 réussites, un échec de fixture de reçu legacy, un ignoré. Fixture alignée sur sha256-v2 sans changer les assertions ni le runtime ; admission exacte par blob revu/SHA256. Android Lint bloque sur deux lectures StateFlow en composition (NativeMap.kt et Screens.kt) : patch minimal proposé, non appliqué, autorisation et réception Experience nécessaires. Aucune APK signée ; aucun nouveau lancement à demander avant levée de ces deux blocages. [Preuves et suite précise](docs/evidence/beta-revelation-20261024/RUN-95.md).

## État antérieur conservé

# Préflight Preview consolidé — réception locale avant nouveau lancement

Les 18 commandes statiques du workflow réussissent ; imports et étiquettes when corrigés sans Kotlin modifié. Quatre fichiers techniques admis uniquement à leurs empreintes exactes ; visa Claude 733c0eb inchangé. La pastille de source Santé courante reste une réserve d'accessibilité non bloquante, visible INFO et bornée aux seuls octets/site admis. Quatre contrôles visuels historiques ignorés localement, aucune signature ou APK revendiquée. [Détails et limites](docs/evidence/beta-revelation-20261024/PREFLIGHT-94.md), [sorties réelles](docs/evidence/beta-revelation-20261024/preflight-94.json).

## État antérieur conservé

# Correctif borné du préflight Preview — valeurs de fixture synthétiques

Autorisation propriétaire explicite reçue : les cinq exceptions exactes et la reconnaissance de cette seule liste épinglée par SHA-256 dans le workflow sont approuvées. Aucun changement supplémentaire du scanner ou de l’application.

Le run [40096855647](https://github.com/paulhug/programme-sport/actions/runs/40096855647) a correctement arrêté la livraison avant SDK, compilation et signature : huit signalements `credential-literal` historiques, correspondant à cinq couples exacts chemin/empreinte de valeurs `SYNTHETIC…` dans les fixtures Outdoor. Aucun secret réel identifié. Les cinq entrées sont ajoutées au mécanisme existant `tools/secret-test-fixtures.json` ; aucun motif du scanner, aucune analyse historique ni détection de vraie clé n'est supprimé. Les copies historiques de TraceRestore ont la même empreinte revue.

Le visa Experience reste sur `733c0eb` (= `c6b9a253` + les deux seuls fichiers Claude admis). Aucun code d'application ni test Kotlin n'est modifié par ce correctif. La seule nouvelle donnée de livraison hors documents/workflow est la liste de fixtures ; le garde de correspondance ne l'accepte qu'à l'empreinte SHA256 exacte consignée dans le reçu technique. Pas d'exclusion générale des tests, pas de réécriture d'historique, pas de clé/secret modifié.

Contrôles locaux : structure de chaîne valide, empreintes des cinq fichiers actuels et des trois versions historiques de TraceRestore reçues. Quatorze contrôles existants du scanner réussissent ; un contrôle local ne s'exécute pas faute de l'ancien blob ZIP dans cet instantané partiel. Ce cas n'est pas déclaré vert localement ; la chaîne Actions dispose du checkout historique complet et garde ce contrôle obligatoire. Aucun nouveau banc. La compilation, les tests et la signature restent à exécuter sur le nouveau SHA de livraison, sans réutiliser le run rouge.

## État précédent conservé

# Visa final Claude reçu — livraison Preview autorisée

Le [visa favorable de Claude](https://github.com/paulhug/programme-sport/pull/146#issuecomment-6384351473), commit `ce2dadaa31de07de8509709b0f514f15e4b8313d`, couvre explicitement `c6b9a253` complété des deux fichiers désignés. Cette condition est satisfaite dans **`733c0eb507aff00b165edb1a2a7e0db15001f4df`** : `Today2027.kt` et `Run52ProductShellTest.kt` repris par leurs blobs exacts `ca06aa597a27949cf48806799dec44968d968c95` et `874cce79394399bebf06e8b84a1f7846075ba484`. La comparaison GitHub depuis `c6b9a253` contient exactement ces deux chemins, rien d'autre. Aucun historique Claude fusionné, R1–R4 inchangés.

`claude-review.json` est **APPROVED** sur cette source construite exactement selon le périmètre conditionnel du visa ; il cite le verdict, le commit Claude, la base et les deux blobs. Les changements suivants de ce lot ne concernent que le reçu et cette passation, aucun code supplémentaire. Cela ne transforme pas le visa Experience en recette physique Galaxy.

Livraison confiée directement à Codex, autorisation #148 déjà acquise. Exécuter uniquement le workflow historique `build-preview.yml`, branche Codex, `source_ref` égal au SHA final exact du run, `samsung_sdk_blob_sha=cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`, `diagnostic=none`, `validation_only=false`, `publish_release=false`. Conserver 0.48.0/code58, package Preview et certificat historique. Les contrôles de la chaîne restent obligatoires ; aucun rejeu autonome des campagnes historiques. Les commits de réception portent `[skip ci]` pour éviter un deuxième lancement automatique des tests ; le déclenchement manuel Preview garde ses propres gardes inchangées.

Aucune signature ou APK livrée revendiquée avant le reçu terminal du workflow. Les réserves physiques et techniques existantes, l'observation non bloquante de l'accès Outdoor et les citations reportées après bêta restent inchangées.

## Réception précédente conservée — état antérieur au visa favorable

# Bêta Révélation — convergence R1–R4 du 24 octobre 2026

Source candidate `5ed4e0fc548c53828cfb251c7bbf325978e98710`, branche Codex / PR #146. [Autorisation et relais #148](https://github.com/paulhug/programme-sport/issues/148#issuecomment-6383998486). Aucun APK signé ou livré ; **visa Claude PENDING**.

R1 : commandes Outdoor opaques et contrastées dans les deux thèmes. R2 : cinq destinations sur une seule rangée de 64 dp, noms TalkBack complets et seuls les libellés plafonnés à 130 %. R3/R4 : trois fichiers de production et le contrôle Progrès repris par les quatre blobs exacts de Claude `98781ac` ; leurs bases correspondent à la candidate. Bouton de changement de séance tonal, état vide en phrase, nombre de jours actifs issu des faits. Aucun historique Claude fusionné ni illustration reprise. [Code, critères et périmètre précis](docs/evidence/beta-revelation-20261024/RELAIS-CLAUDE.md).

SDK officiel retrouvé par le propriétaire : blob `cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`, 501608 octets et SHA256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654` vérifiés avant compilation sur les deux runners. Secret inchangé. Le constat d'indisponibilité sur `9adf4af`, sans ce paramètre, reste historique ; il n'est plus un blocage actuel. La Preview utilisera l'input existant `samsung_sdk_blob_sha` avec ce SHA.

Réception ciblée **réussie** sur `5ed4e0f` : [hôte40092425823](https://github.com/paulhug/programme-sport/actions/runs/40092425823), **21 cas / cinq suites**, zéro échec/erreur/ignoré ; archive [12559364021](https://github.com/paulhug/programme-sport/actions/runs/40092425823/artifacts/12559364021), SHA256 `22928d4340f4a792d26ac083b0f94ae4fdd702f9704569bb8679f590dcfac4d2`, source et XML téléchargés/vérifiés. [Android40092425884](https://github.com/paulhug/programme-sport/actions/runs/40092425884) : assemblage debug officiel et **un parcours réel**, sept captures, zéro échec/ignoré ; archive [12559303818](https://github.com/paulhug/programme-sport/actions/runs/40092425884/artifacts/12559303818), SHA256 `ae7c7884aa162ebc8cf7b437b241d0d6b771a824a96207e58e44b7b2a1ffbeed` vérifiée avec SHA source/workflow/événement et chaque PNG. APK debug effectivement installé SHA256 `81fcd0061c2b647493b8c2a1cee4605764837a0db73f299f596f2198886d5283`, non publié. SDK officiel présent vérifié par le code instrumenté. Aucune campagne historique rejouée, aucun audit complet de l'historique revendiqué par ce ciblé.

[25 captures de la vraie MainActivity sur l'ancienne source 9adf4af](https://github.com/paulhug/programme-sport/actions/runs/40090366600/artifacts/12559735225) : archive SHA256 `a95f5b3c973bf7084e811f2598b7db6feaefd4b2c84a0eb7386f869e513856d5` et chaque PNG vérifiés. APK debug effectivement installé SHA256 `c17c5c9e3f05953eab2f19c2e0d47d3854b57a1951f4cf3a7f46c65f40f10c10`, jamais publié. Certaines images montrent encore une préparation Santé/figure : pas de lecture terminée ni de dessin attesté. Elles ne qualifient pas R1–R4. Aucun `setContent` de substitution, données synthétiques en installation jetable gardée, protection de fenêtre restaurée après chaque capture.

Captures finales inspectées : `30` héros tonal ; `31` Progrès vide ; `33` Progrès avec un jour actif et navigation 360 dp/200 % ; `34` dernière entrée accessible au-dessus de la barre ; `35`/`36` Outdoor clair/sombre, fond désactivé. `32` montre encore le chargement après ajout, pas le résultat ; la vue avec donnée est `33`. Le test vérifie une seule rangée, hauteur ≤88 dp (surface réelle 64 dp), textes sur une ligne non tronquée, descriptions accessibles et contraste des couleurs texte/surface opaque ≥4,5:1. Aucune capture IGN réel/Galaxy inventée.

Observation propriétaire [6384192355](https://github.com/paulhug/programme-sport/issues/148#issuecomment-6384192355) : visibilité de l'accès Outdoor et pertinence des cinq destinations à observer pendant la bêta, **non bloquant**, aucun changement demandé avant la recette. Le nombre de cinq n'est pas normatif ; aucune réorganisation pré-bêta.

La revue Claude `d6d24ca8`, complétée par son patch `98781ac`, ne vaut pas visa de `5ed4e0f`. [Relais directement utilisable](docs/evidence/beta-revelation-20261024/RELAIS-CLAUDE.md) ; `claude-review.json` reste `PENDING` jusqu'au véritable verdict. Workflow historique ciblé sur la branche Codex, garde de source/workflow/historique, SDK obligatoire, lint/tests du même run, certificat et provenance conservés ; le visa manque donc la signature est refusée. Pas de nouvelle chaîne de signature.

Version 0.48.0/code58, package `com.programmesport.adaptive.preview`, certificat SHA256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Une fois les réceptions obtenues, APK et reçus uniquement en artefact Actions privé. Recette Galaxy : mise à jour sans désinstallation/effacement, historique conservé, séance/pause/reprise, Santé/détail/source/synchronisation consentie, Assistant/conversation/modèle, Outdoor/GPS/document/photo/import/annulation. Gemma réel, communication Samsung, GPS/GPU/voix, sélecteurs OEM et TalkBack physiques restent distincts de la compilation et de l'émulateur.

Corpus actuel conservé, citations après bêta et correction des retours ; PHANTOM-02 et SEC-O2 inchangés. Aucune Release, fusion main/Samsung, clé, secret, permission sensible, schéma ou sauvegarde modifiés. Les réceptions antérieures ci-dessous gardent leur source et leur portée.

# Candidate pré-bêta — lot essentiel figé

Rectificatif propriétaire du 24 octobre 2026 : seuls les défauts avérés de stabilité, sécurité, intégrité ou parcours essentiels appartiennent à ce lot. Aucun élargissement, aucune nouvelle campagne d’améliorations ou investigation historique. Le corpus éditorial actuel reste inchangé ; phrases/citations reportées après la Bêta Révélation et après correction de ses retours, avant sortie officielle.

Branche exclusive `codex/studio-coach-20261020`, PR #146 vers #112. Code candidat `5a589b5a5a060037b592fcb60c7923ebe634af5b`, commits de production `b4396d3`, `457e67a`, `5a589b5`.

Défauts corrigés :
- Santé : détails et chronologie de séance vérifiés contre les révisions/corrections courantes ; aucun ancien événement rendu comme repli après disparition de la source. Chargement affiché comme tel, anciennes mesures retirées à la relecture. Reprise des lectures Health Connect au premier plan après nettoyage d’une opération annulée, y compris plusieurs interruptions rapprochées et arrière-plan désactivé.
- Assistant : import de modèle indépendant de la navigation, identité capturée pour la bonne sélection, listing lu en entier dans sa limite, réponses HTTP partielles contrôlées avant publication. Un propriétaire d’installation et d’inférence par application plutôt qu’un écrivain par ViewModel. Conversation générale sans contexte personnel conservée à la révocation Santé ; contexte privé antérieur protégé dans les tours qui peuvent le réutiliser.
- Documents Outdoor : export du carnet document par document pour ne pas déchiffrer toutes les photos avant la borne existante ; enveloppe portable v1 inchangée. Doublons d’identité refusés avant import, documents vides ou mal identifiés non annoncés comme restaurés ; interruption et reprise additive expliquées. Ancienne vue d’un paquet cartographique refusée après remplacement, ouverture de carte hors mise à jour atomique d’état.
- Le premier commit conserve aussi une réduction locale des parsages ISO répétés des points Santé, déjà reçue par les contrôles ciblés ; aucune nouvelle vague de performances poursuivie après le rectificatif.

Code exécuté concerné : `HealthDataWorkspace.detail/sessionObservations`, `HealthDataStore.projectionStamp`, `HealthArchiveNavigation`, `HealthTimelineViews`, `HealthAutoController.readNow` ; `SportApplication.assistantRuntime`, `LocalAssistantRuntime.startImport/downloadModel`, `AssistantSession` et `AssistantModelPrivacy.history` ; `OutdoorUniverseStore.exportEncrypted/restoreEncrypted`, `OfflineRouteController.viewport/openSaved`. Aucun second moteur ni magasin.

Réception ciblée **réussie sur le code exact `5a589b5`** : [hôte 40086662233](https://github.com/paulhug/programme-sport/actions/runs/40086662233), 22 cas JVM et 113 cas Android/Robolectric (135 cas / 13 rapports), zéro échec/erreur/ignoré ; [natif 40086662230](https://github.com/paulhug/programme-sport/actions/runs/40086662230), trois parcours Android API 34/KVM réussis, zéro échec/ignoré. Assemblage debug interne et sources instrumentées compilés avec vérification stricte des dépendances. Variante 0.48.0 / 58 inchangée, sans SDK Samsung officiel ni poids Gemma. Aucun gate général ni nouvelle campagne historique.

Le natif couvre le même historique SQLCipher de 1 095 600 points / deux sources, les réouvertures, ajout et correction, l'original exact ; ContentResolver TCX/recréation/échec de remplacement sans import implicite ; restauration chiffrée Outdoor et conservation du journal aquatique sans doublon. Ni fournisseur distant réel, ni sélecteur OEM, ni Galaxy déduits de ces fixtures. APK interne éphémère SHA-256 `72b873c566d561f347b18556b761a5c4f2fcc020ebe2e9cbc4c78d9126f84e93`, non publiée.

Mesures du scénario existant : premier calcul cinq ans **24,974 s**, vue mensuelle **200 ms**, réouverture cinq ans **1,464 s**, année ciblée **631 ms**, jour **26 ms**, après ajout **1,922 s**, après exclusion personnelle **1,898 s**. La référence ancienne 36,895 s vient d'un autre runner ; aucun pourcentage causal ni garantie Galaxy. Le coût initial reste une limite visible, sans prolongation du lot par un nouveau chantier de performances.

Artefacts téléchargés, empreintes, SHA source, classes exécutées et absence d'APK/AAR/clé vérifiés : hôte **12557567538**, SHA-256 `2cae2f5f53a18ccb48816910545f510d78f78aa4c4e4fb7737ad17a241336dbb` ; natif **12556854510**, SHA-256 `bf6d8cbbdf0d6ad889423a8e436252970be092c86618133bedc46f5fe3c26c16`. Arbre compilé `80e0680e84cf00d0046c833ae1f090f3ccffe33f`.

Le premier lot seul avait 48 cas réussis sur `b4396d3` (40085303820), dont dates ISO et installation du modèle ; ils ne sont pas additionnés à la réception courante. Exécutions intermédiaires 40086496074/40086496135 sur `457e67a` remplacées avant réception, aucun résultat vert revendiqué.

Réserves à maintenir : aucune vraie inférence Gemma sans poids compatibles, aucun SDK Samsung officiel reçu ici, aucun constat physique Galaxy/GPS/GPU/TalkBack/voix. PHANTOM-02 reste ouvert sans cause démontrée ; aucune relance générale pour le reproduire. SEC-O2 reste réservé au propriétaire. Ces réserves ne rouvrent pas le lot ni ne repoussent automatiquement la bêta. Illustrations reçues closes : 174 postures, 5 guides, 7 anciennes planches, 15 absences motivées ; 201 identifiants et chaîne L-CL-24→25→30→31→32→33 conservés. N8 en pause, 2028 hors périmètre.

Aucune APK utilisateur, signature Preview, Release/Bêta Révélation, fusion main/Samsung, secret/clé, permission sensible, schéma ou politique de sauvegarde modifiés. La prochaine livraison utilisateur attend son autorisation explicite ; aucune sélection éditoriale attendue avant la bêta.

## Historique des réceptions antérieures — instructions remplacées dans les points précisés ci-dessus

# Illustrations 2027 closes — attente du seul corpus éditorial retenu

Code reçu **`a5111af6159dd1461d9a980a66d5f0ddb02f7394`**, branche `codex/studio-coach-20261020`, PR brouillon #146 vers #112. Réception sélective des seuls commits Claude `65954a6`, `f3ab463`, `2d8464d`, sans fusion d'historique. Registre final : **174 postures rédigées, 5 guides, 7 anciennes planches, 15 absences**, exactement 201 identifiants conservés. Chaîne SHA-256 L-CL-24 → L-CL-25 → L-CL-30 → L-CL-31 → L-CL-32 → L-CL-33 chargée dans l'ordre ; aucun verrou historique régénéré. Les 22 raisons D3 (7 planches/15 absences) sont documentées ; raccord minimal ajouté à la fiche pour lire la raison spécifique, sans changer les consignes ni prescriptions.

[Réception ciblée 40073859754](https://github.com/paulhug/programme-sport/actions/runs/40073859754) réussie sur `a5111af` : **11 cas dans quatre rapports JUnit**, zéro échec/erreur/ignoré. Les deux méthodes de verrou ont vérifié les rendus historiques et les admissions suivantes ; ressources, déclarations et couverture des 201 statuts contrôlées. Dix-huit captures synthétiques clair/sombre/grand texte reçues ; fiches complètes presse/mur/accessoire inspectées. Artefact 12552089611, SHA-256 `62867cdfcf835efafa380e510eccb06331f19a16c72e4f4bc4a1c7a9a1c44553`, source et contenu vérifiés, aucune APK/AAR/clé. Aucune campagne générale ni nouvel assemblage complet.

Les contrôles existants ouvrent les fiches complètes de `leg_press` (machine), `wall_ball` (mur), `sled_push` (accessoire). Les moteurs/consignes Santé, Sport, Outdoor, Coach et Assistant sont conservés. L'assemblage interne 0.48.0/58 de `37b4d4c` reste acquis et n'est pas répété ici. Revue visuelle Claude conservée comme provenance ; aucune nouvelle validation professionnelle ou recette Galaxy déduite. La passe Robolectric groupée rapportée par Claude n'est pas déclarée intégralement verte.

Chantier graphique clos : aucune figure supplémentaire ni extension de moteur prévue. Périmètre fonctionnel 2027 figé. Seul contenu restant : corpus éditorial **final sélectionné et vérifié**, à recevoir via le moteur, les identifiants, le journal, les historiques/favoris existants. Aucun des 2 642 candidats documentaires importé ; corpus actuel inchangé. Après réception du corpus : qualification finale de la candidate et Bêta Révélation uniquement sur autorisation explicite. Poids Gemma, SDK Samsung officiel et preuves physiques Galaxy non reçus ; PHANTOM-02 et coût initial Santé dense restent réservés, SEC-O2 propriétaire. Aucune APK utilisateur, Release/main fusion, clé, secret, permission sensible ou sauvegarde modifiés.

## Réceptions antérieures conservées

# Lot C visuel reçu — périmètre fonctionnel 2027 figé

Branche exclusive `codex/studio-coach-20261020`, code visuel **`d8bdd176ccbec1a8afa28a9531d3fabdb76ecaad`**, PR brouillon #146 vers #112. Réception sélective du seul commit Claude `fc8a4203ee0e40ca1f1b0ed51a29c1c5f4cd87d0` : 14 fichiers code/ressources/contrôles identiques au donneur ; lots Santé A/B, dernier routage Grok et assemblage acquis conservés.

Registre effectif : **139 postures rédigées, 5 guides complets, 21 anciennes planches, 36 fiches sans démonstration**, avec consignes écrites conservées. Nouveaux dessins : `neutral_pullup`, `sumo_squat`, `face_pull`, `back_extension`, `slam_ball`. Identifiants et catalogue inchangés. Admission L-CL-30 chaînée par SHA-256 à L-CL-25, elle-même liée au snapshot L-CL-24 ; registres et verrous historiques identiques entre branches. Verrou L-CL-30 séparé, cinq postures/21 images, références reçues dans `AuthoredRenderLock2027Test`. [Revue et limites Claude](https://github.com/paulhug/programme-sport/blob/fc8a4203ee0e40ca1f1b0ed51a29c1c5f4cd87d0/docs/contracts/EXPERIENCE-SANTE-PEDAGOGIE-2027-RECEPTION.md#lot-c--illustrations-pédagogiques-dexercices) conservées comme provenance, sans nouvelle revue biomécanique revendiquée.

Fiche : étapes selon répétition (Départ/Geste/Retour), tenue (Installer/Tenir/Relâcher), porté (Saisir/Marcher/Poser), effort continu (Position). Points clés tirés des contrôles de la position montrée ; schéma de positions clés dit comme tel, aucune vidéo/mouvement complet inventé. Guides existants et mouvement réduit conservés.

[Réception ciblée 40045715096](https://github.com/paulhug/programme-sport/actions/runs/40045715096) **réussie sur `d8bdd176`** : 11 cas dans quatre rapports JUnit, zéro échec/erreur/ignoré ; chaîne/verrous, compte effectif, libellés, fiche sans démonstration avec texte, rendu admis et grand texte. Neuf captures synthétiques clair/sombre/200 %, exemples face pull et tenue inspectés pour l'intégration ; aucune nouvelle revue biomécanique ni preuve Galaxy revendiquée. Artefact 12541955765, SHA-256 `aff91cb9b0f787bfdaf39714e9d969ef4c847432d3823f5e596da499f28efa71`, contenu et SHA source vérifiés, aucune APK/AAR/clé. Admission L-CL-30 conservée à l'identique : SHA-256 `c62e59fc4bf8ff027e7ddf7d9f13fa48d56a5d495a03fbe4229410c3ec51b364`.

Assemblage Android interne **0.48.0/58 sur `37b4d4cb` acquis**, non répété : [assembleDebug et 100 ciblés](https://github.com/paulhug/programme-sport/actions/runs/40041737419), aucune APK publiée. La réception visuelle compile/teste son code propre ; elle n'est pas une nouvelle preuve d'assemblage ni une recette Galaxy.

Seule livraison éditoriale restante : corpus **sélectionné**, avec identifiants canoniques stables, nature/attribution/provenance et usages jour/semaine renseignés. Raccord existant `EditorialEntry` / `EditorialCorpus.parseLines` / `validate`, ressources `editorial/shards.txt` et JSONL, bibliothèque, historiques et favoris dans le journal conservés ; aucun moteur ou adaptateur supplémentaire nécessaire en l'absence du corpus retenu. Aucun des 2 642 candidats non sélectionnés importé, corpus existant inchangé. Après réception éditoriale : validation finale de la candidate, puis Bêta Révélation uniquement sur autorisation explicite.

Réserves maintenues : poids Gemma et génération réelle, SDK Samsung officiel, preuves physiques Galaxy ; coût initial Santé dense et PHANTOM-02 sans cause démontrée. SEC-O2 réservé, N8 en pause. Aucun nouvel exercice, module, fonctionnalité 2028, clé Preview, signature utilisateur, permission, sauvegarde, Release ou fusion main.

## Acquis techniques et réceptions antérieures

# Assemblage technique 2027 — réception interne

Branche exclusive `codex/studio-coach-20261020`, code assemblé **`37b4d4cb1850beb0c6e9152207cc5c8861314888`**, PR brouillon #146 vers #112. Réception sélective du seul commit Grok `4e9ee4c` ; ancêtres Codex et lots Claude A/B conservés. Côtes précède désormais Marche dans `RouteNetworkRank.practice` et ne demande pas de préférence sentier dans `RouteMath`, y compris WALK + HILLS. Aucun nouveau moteur ou chantier d'optimisation.

Assemblage `:app-ui:assembleDebug` **réussi**, variante interne debug 0.48.0/58, dépendances strictement vérifiées. [Réception 40041737419](https://github.com/paulhug/programme-sport/actions/runs/40041737419) : 100 contrôles existants/ciblés réussis, zéro échec/erreur/ignoré (moteur et transport de routage, navigation/démarrage, Studio, natation, Outdoor). Empreinte de l’APK interne `a366bf62df092212d6ac4d8ec4e82989c673f94175d1b2c7c208c1d08fbb00d0` ; APK éphémère, non publiée. Artefact de reçus uniquement 12539902551, SHA-256 `c37c0dc77334111ab239a036f673636842fe202bc73ce6ba63b99ed4e6ff27b0`, contenu et résultats JUnit vérifiés (100 cas dans 12 rapports). Natif MapLibre déjà reçu sur `4ebfe01` : deux parcours réussis (40039065535), pas de répétition sur code natif inchangé, aucune preuve Galaxy déduite.

Raccords présents dans l'assemblage : `app-ui` → moteurs/contenu/journal/connecteurs, `experience-2027`, `exercise-visual-2027` et `outdoor-follow` ; anatomie et éditorial acquis par dépendances transitives. Entrées Programmes/Tests/batteries, Studio et séance canonique/service/voix, école de natation, Santé/sources/historique, Assistant et processus d'inférence, imports/exports, carte/enregistrement/comparaison, expéditions/terrain/carnet. Contrôle existant des 19 destinations réussi. Le code n'a pas été modifié pour créer artificiellement un nouveau raccord.

Dépendances non reçues : vrais poids Gemma et génération réelle, SDK Samsung officiel, preuves physiques Galaxy. Chemin Android sans SDK explicite conservé ; Health Connect et SDK Samsung ne sont pas confondus. Le premier calcul Santé dense reste coûteux (mesure acquise : 36,895 s sur le scénario million de points) ; réouvertures et caches déjà reçus, aucune nouvelle optimisation revendiquée. N8 demeure dans son périmètre en pause. PHANTOM-02 ouvert sans cause démontrée ; SEC-O2 réservé. Aucun changement de clé/secret/signature Preview, permission sensible ou sauvegarde. Aucune APK utilisateur ni Release/main fusion ; version utilisateur inchangée.

Deux derniers lots distincts, non intégrés prématurément : illustrations Claude via `ExerciseIllustration2027` / `IllustrationReview2027` / ressources `poses2027`, avec correspondance aux identifiants d'exercices et admission des médias ; phrases/citations via `EditorialCorpus`, ressources `editorial/shards.txt` et JSONL, `EditorialLibrary2027` et stockage canonique des identifiants/historiques/favoris. Corpus et registres existants inchangés ici ; les nouvelles livraisons seront reçues sélectivement. Après intégration de ces contenus : validation finale de la candidate, puis Bêta Révélation uniquement sur autorisation explicite du propriétaire.

## Réceptions antérieures conservées

# Réception courante — Outdoor natif et lisibilité Santé

Code de production **`f8808b894bf74e262c34504c0fcbf40a3548e9d0`**, chaîne CI corrigée et reçue sur **`4ebfe018151f9185c5b35675d5b69d37847e5daf`**, branche exclusive `codex/studio-coach-20261020`, PR brouillon #146 vers #112. Réception du 24 octobre 2026 (Europe/Paris).

**Outdoor** : `767f7c7` isole autorisation et requêtes raster par vue ; quitter une carte ne révoque plus les ressources d'une autre. Identifiant opaque retiré avant allowlist et HTTP, annulations propriétaires conservées ; relance du style raster au retour visible, sans rechargement systématique régional/local. Retrait des callbacks de fournisseurs/générations périmées et changement de précision dans l'enregistrement, toujours une acquisition. Le statut accessible distingue fix reçu et point transmis au style. `5a13e0a` transmet chaque recentrage volontaire au SDK même à cible identique, interrompt l'animation précédente et refuse son ancien idle ; un geste rend immédiatement la caméra libre. Aucun changement de conversion GeoJSON, moteur Grok, archive régionale, consentement ou politique réseau.

**Santé** : réception sélective Claude `2a1a90f` et `83ab89c`, publiée `162b213` puis `f8808b8`, sans fusion de branche. « Données et sources » distingue lectures confirmées, essais récents, permissions et fichiers ; diagnostic replié et bibliothèque accessible. État local non lu/échoué dit inconnu, jamais absence de réussite. Détails : valeur avant graphe, nature observée/calculée/partielle, couverture des jours et changement de source sous le titre. Lecteurs et caches pluriannuels acquis inchangés ; retours Recherche conservés.

**Réceptions bornées** : [45 hôtes sur `162b213`](https://github.com/paulhug/programme-sport/actions/runs/40038244888), puis [31 hôtes sur `f8808b8`](https://github.com/paulhug/programme-sport/actions/runs/40038917295), zéro échec/erreur/ignoré. 27 captures synthétiques du détail Santé conservées ; Poids clair/sombre/grand texte inspectés. Artefact hôte 12538479242, SHA-256 `0e0cbf1e97e856a576f5405782f96815b277eb4b8c93e3c92bcc4326917713e4`. La réception initiale `767f7c7` avait 118/120 réussites : deux variantes d'une assertion historique attendaient « Position en direct » au lieu de « Précision de position inconnue ». Assertion corrigée, reprise du cas sans suffixe dans les 31 contrôles ; les 120 n'ont pas été relancés ni déclarés intégralement verts.

[Deux parcours natifs existants réussis sur `4ebfe01`](https://github.com/paulhug/programme-sport/actions/runs/40039065535) : raster/coexistence/recentrage/consentement/lifecycle, puis fix Android injecté/caméra/marqueur/reprise. Reçu final `complete=true`, 2 exécutés, 0 échec/ignoré ; phases `RASTER_PIXELS_VISIBLE` et `MAP_RESUMED_POSITION`. SDK/JNI réels, tuiles rouges et coordonnées synthétiques ; aucune preuve de disponibilité du serveur IGN ni de terrain physique. Artefact 12539645047, SHA-256 `82fe3213cc983ba8537dd758bffced34ebef9f2e710ca4c80149b28058ca3f87`. Le natif initial 40037567871 compilait correctement mais appelait `assistant-repair` en dur : il n'est pas une preuve Outdoor. `4ebfe01` corrige la sélection, et le candidat natif intermédiaire 40038917522 a été remplacé avant instrumentation.

Émulateur API 34/KVM, GPU logiciel ; Galaxy non reçu. Poids Gemma exécutés et SDK Samsung officiel non reçus. PHANTOM-02 reste ouvert sans cause démontrée ; SEC-O2, clés, secrets, permissions et sauvegardes inchangés. Acquis Santé/Recherche/Assistant/fichiers/régions conservés. Aucun nouveau lot Grok route publié parmi les branches vérifiées ; Claude A/B reçus, aucune écriture sur branches donneuses. Aucune APK utilisateur, Bêta Révélation, Release ou fusion générale.

## Passations antérieures conservées

# Reprise courante — Santé groupée, recherche et retours

Code fonctionnel courant **`e870f7a0058ffd74c9810bc177df567c27b9792b`** ; lot Santé reçu sur **`c2c42730ee5b840e04cae2bb9bc3ff3fdf0cc8b1`**, branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146). Les mois manquants consécutifs sont pliés ensemble, douze mois maximum ; les jours et corrections restent répartis par mois/source/unité. Un mois valide interrompt le groupe et est réutilisé indépendamment. Budget de 16 384 accumulateurs pour un groupe, puis repli mensuel existant si dépassé. Reçus avant/après des mois reconstruits et reçu global conservés ; cache chiffré, formats, originaux, dates et révisions inchangés.

[67 hôtes réussis](https://github.com/paulhug/programme-sport/actions/runs/40030562438), zéro échec/erreur/ignoré, sans augmenter le nombre de tests. Les contrôles existants prouvent cinq pliages bornés au lieu de soixante pliages mensuels sur cinq années froides ; enregistrement traversant janvier/février, exclusions par mois, changement d’heure, annulation, refus des mutations concurrentes et réutilisation mensuelle reçus. [Scénario Android existant réussi](https://github.com/paulhug/programme-sport/actions/runs/40030562619), 1 095 600 points, deux sources : premier calcul **36,895 s**, vue mensuelle **205 ms**, réouverture cinq ans **984 ms**, année resserrée **414 ms**, jour **20 ms**, après ajout **1,183 s**, après correction **1,885 s** ; original exact. Artefact 12535043750, SHA-256 `d6f3b73e774238afd3a90bc92a985bdf099d391a90220f1b8323bc84be001242`. La baisse de temps n’est pas isolée du runner : l’import indépendant passe aussi de 161,207 à 112,429 s. Aucun pourcentage causal ni premier accès instantané revendiqués ; coût initial encore ouvert. Pas de nouvelle campagne générale.

Réception sélective Grok publiée **`739c25aada931b8ab7c3ea725f9173f2b14b61af`**, apports `96bdb9e`, `d7cd87d`, `7b98bea`, `0492ff8` sans fusion : recherche par faits visibles, journal relu seulement sur révision, catalogue hors Main, révocation immédiate de la projection personnelle, ancien lecteur refusé, droits revérifiés à l’ouverture. Retours fiche → test → Programmes → recherche, synchronisation et calendrier de régularité unique ; sports et activités hebdomadaires conservés. [Réception hôte ciblée réussie](https://github.com/paulhug/programme-sport/actions/runs/40033494347) : 34 contrôles, zéro échec/erreur/ignoré. `e870f7a0058ffd74c9810bc177df567c27b9792b` décode aussi les objets ouverts sur Default après lecture de la tête sur IO ; [réception limitée aux cinq contrôles existants de résolution/navigation réussie](https://github.com/paulhug/programme-sport/actions/runs/40034330889), zéro échec/erreur/ignoré, aucune requalification native Santé identique. Claude reste à `d90aa42db77d3e93c40a30ff0f74140e7b735ace`, sans nouveau lot UI publié. Acquis Assistant, cartes et fichiers conservés. PHANTOM-02 ouvert, SEC-O2 inchangé ; Galaxy, poids Gemma réels et SDK Samsung officiel non reçus. Aucune APK utilisateur, Release, fusion générale, clé, secret, permission ou sauvegarde modifiés.

## Passations antérieures conservées

# Reprise courante — modèles locaux, propositions et premier calcul Santé

Code publié `c71725e2634a4dae46dabb47ddcfe9db9487a3d3`, branche `codex/studio-coach-20261020`, PR brouillon #146 vers #112. Réception sélective des quatre commits Grok `c537bb0..0d9e514`, complétée par les corrections ci-dessous ; branches donneuses intactes.

Modèles : SHA-256 réel avant réutilisation/publication ; remplacement et reçus atomiques sous verrou interprocessus. Les reçus antérieurs restent lisibles et sont revérifiés une fois avant le cache `sha256-v2`. Confirmation manuelle vérifiée en arrière-plan et annulable. Réparation accessible, fichier tronqué distingué d'un fichier absent ; un fichier durable sans reçu peut être récupéré à partir de l'identité publiée par le dépôt. Une vérification d'ancienne requête ne peut pas rétablir une identité remplacée. Chargement/génération ont des budgets distincts, sortie adaptée au profil, attente explicite et annulation propriétaire ; le worker natif abandonné reste en quarantaine.

Propositions : choix et proposition revue conservés dans AppModel pendant la recréation, feuille Assistant liée au fil et isolée des autres préparations. Faits/demande réels invalident la proposition ; callbacks retirés refusés, confirmation et moteur canonique conservés. La relecture volontaire en pause annonce la pause sans prescription périmée. Santé : identités transitoires dédoublonnées dans leur révision sans recopier le préfixe à chaque point, chemin partagé entre point et preuve ; cache mensuel et résultats inchangés.

Réceptions acquises : `b63c21b`, [100 hôtes](https://github.com/paulhug/programme-sport/actions/runs/40022346288) et [deux scénarios Android](https://github.com/paulhug/programme-sport/actions/runs/40022346208) réussis ; proposition/recréation/fil, puis perte et reconnexion du processus d'inférence. `a5309ff`, [67 ciblés Santé](https://github.com/paulhug/programme-sport/actions/runs/40023099802) réussis. Réception finale de `c71725e` : [39 ciblés hôtes](https://github.com/paulhug/programme-sport/actions/runs/40025030541) et [deux scénarios Android](https://github.com/paulhug/programme-sport/actions/runs/40025030547) réussis, zéro échec/erreur/ignoré. Publication/réparation sur petits octets synthétiques sans poids Gemma, reçu d'ancienne identité refusé, mort/reconnexion du processus, puis historique fin exact. Les natifs intermédiaires ont été remplacés avant instrumentation ; aucune exécution interrompue n'est un succès.

Sur `c71725e`, première consultation **54,319 s**, mois **691 ms**, réouverture de cinq ans **1,526 s**, année resserrée **638 ms**, jour **28 ms**, après ajout **1,637 s**, après correction **2,717 s** ; 1 095 600 points, deux sources, original exact. La réduction des copies d'identité est effective dans le code, mais cette campagne ne démontre pas d'accélération ; la mesure précédente 38,814 s appartient à un autre runner et aucun pourcentage causal n'en est tiré. Le coût initial reste ouvert. Artefact 12533810820, SHA-256 `03d1ebb54e0a4c0354f03f1f24c6886a75c8fc3ca13b40b6bd29a0b9cf409437`. Propositions non confirmées en mémoire privée du processus, sans garantie après sa mort complète. Gemma avec poids réels, Galaxy et SDK Samsung officiel restent non reçus ; aucune vraie conversation déduite des contrôles. PHANTOM-02 reste ouvert sans cause établie ; SEC-O2, sauvegardes, permissions, clés et secrets inchangés. Aucune APK utilisateur, Bêta Révélation, Release ou fusion générale. Cartes, TCX et cycles antérieurs acquis ; les passations suivantes sont historiques.

## Passations antérieures conservées

# Reprise courante — Santé pluriannuelle, Assistant et fichiers

Code publié **`723714ae6c4932e0fdc92ded0300bf95fa33deb6`**, branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Mandat de coordination poursuivi par des changements de production ; cartographie acquise et inchangée. Ne pas reconstruire les lots précédents ni relancer une qualification générale sans nouveau besoin.

**Santé (`efae7f0`)** : les mesures complètes deviennent consultables avant la fin de la vérification secondaire de provenance, dont l'attente reste explicite. Réutilisation des projections mensuelles après réouverture, ajout et correction ; retour à l'historique conservé même si le jour était déjà ouvert ou la pile pleine. Les détails originaux restent accessibles, le retour traverse les pages intermédiaires et « Tout l'historique » suit les bornes étendues par synchronisation. **`acad7e7`** conserve une échelle exploitable lorsque cette période s'étend. **`723714a`** prépare les règles exactes des unités et les libellés une fois, et réutilise le dernier accumulateur de source/jour ; les dates, valeurs décimales et corrections restent identiques.

**Assistant (`acad7e7`, `bdc5174`)** : après échec ou annulation avant enregistrement du tour, la relance explicite conserve la question, sa sélection et la note de reprise datée dans le même fil et la même génération. Réouverture, purge et changement de fil respectent ces limites ; la demande échouée reste visible. L'oubli du moteur efface aussi sa preuve de disponibilité et le backend actif. Aucune inférence Gemma réelle déduite de ces états.

**Fichiers (`acad7e7`)** : un résultat TCX tardif ne peut plus effacer un nouvel aperçu ni lui attribuer l'erreur de l'ancien. Les demandes documentaires Outdoor, leurs identités et leur travail vivent dans AppModel et survivent à la recréation de l'Activity ; lancement depuis la composition active, annulation et perte de processus distinguées. Tampons nettoyés et authentification système conservée. La correction d'orientation des photos reste acquise.

Première réception **sur `efae7f0`** : [32 tests hôtes réussis](https://github.com/paulhug/programme-sport/actions/runs/40011955782) et [Android Santé + fichiers réussi](https://github.com/paulhug/programme-sport/actions/runs/40011955733). Son premier calcul à 54,434 s a motivé la réduction des allocations ; les mesures du code final sont ci-dessous.

Réception Assistant/fichiers : [49 tests sur `acad7e7`](https://github.com/paulhug/programme-sport/actions/runs/40013462689), dont 47 réussis et deux hypothèses de test rectifiées dans **`46aa0f7`** (défilement d'une action fixe, reçu automatique `editorial_shown`). [Réception ciblée sur `46aa0f7`](https://github.com/paulhug/programme-sport/actions/runs/40015034315) : **24 tests réussis, aucun échec, erreur ou ignoré** — 3 TCX, 4 contexte Assistant, 14 purge et 3 traces Outdoor. Le run intermédiaire `40014480912` a été annulé et remplacé ; aucun résultat supplémentaire compté.

**Réception du code final `723714a` :** [51 contrôles hôtes réussis](https://github.com/paulhug/programme-sport/actions/runs/40016113297), aucun échec, erreur ou ignoré (32 Santé, 10 présentation exacte et 9 explorateur). [Deux scénarios Android réussis](https://github.com/paulhug/programme-sport/actions/runs/40016113451) : historique fin et reprise TCX. Sur **1 095 600 points**, deux sources : premier calcul **38,814 s**, mois **260 ms**, réouverture de cinq ans **1,108 s**, année resserrée **470 ms**, jour **26 ms**, après ajout **1,255 s**, après correction **2,046 s** ; original exact. Émulateur API 34/KVM ; pas de pourcentage de gain attribué à une modification à partir de runners distincts. Le premier calcul reste coûteux. Artefact 12529481837, SHA-256 `1fdbd295fe78a39c3dd92511654cff25fd349a1dd20286e691ba888798a65dc7`. Aucune requalification générale des milliers de tests revendiquée.

PHANTOM-02 reste ouvert, cause non démontrée. Gemma avec poids réels, SDK Samsung officiel et Galaxy restent non reçus ; SEC-O2 inchangé. Aucune APK utilisateur, Release, fusion générale, clé, secret, permission ou politique de sauvegarde modifiée. Les passations suivantes conservent l'historique ; leurs anciennes indisponibilités de réception ne remplacent pas les reçus ci-dessus.

## Passations antérieures conservées

# Reprise courante — trois cartes régionales réelles 12–17

Production **`da43c624a917d3e631fcf367b35384079addb048`**, branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers #112. [Fichiers PMTiles et notice d’import](regional-archives/README.md) : Queyras, Courmayeur/Val Vény/Val Ferret, Aoraki/Hooker/Tasman. Réception sélective de Grok `35f8ad3b`, dont le run 39974881526 est réussi ; pas de fusion de son historique.

Queyras réindexé en six feuilles pour respecter la limite racine PMTiles v3 : 60 octets au lieu de 39 732, sans changement des tuiles ni métadonnées. Empreinte actualisée dans la notice ; une ancienne copie doit être réimportée. Un niveau de feuilles et 200 000 entrées maximum ; contrôles complets avant publication, lecture limitée aux feuilles utiles à la caméra.

Les chemins détaillés et noms locaux utilisent la plage de l’en-tête jusqu’à 17. Lecture des libellés bornée : fenêtre 5×5, 512 candidats, 24 noms, annulation et une seule lecture de la racine par fenêtre, puis des seules feuilles utiles. Générateur : découpage/simplification par zoom, cache PBF réutilisé sans réseau, sortie remplacée après validation seulement. Futures dates = snapshot attesté dans l’en-tête PBF. **Les trois archives reçues n’ont pas été régénérées** : sources absentes ; date historique calculée avant filtrage, affichée « portée non vérifiée ». Ne pas assimiler ce champ à la dernière modification locale.

Les noms de voies restent ancrés sur un sommet réel proche du centre. Parmi les candidats de la fenêtre, le lecteur choisit l’occurrence la plus proche avant dédoublonnage, puis conserve la priorité des catégories et départage par distance. Cela corrige le déplacement d’un nom hors écran après recentrage sur une autre tuile du même chemin, reproduit sur Balconata Chetif à Courmayeur.

La publication native des images de noms et du GeoJSON local passe explicitement par `Dispatchers.Main.immediate` après le calcul CPU, avec annulation et gardes de style/vie de la vue. Corrige `CalledFromWorkerThreadException` reçue dans le scénario ; aucun calcul lourd déplacé sur Main.

Le contrôleur, le magasin, le renommage par SHA et les sept fichiers GPS/enregistrement/itinéraires sont inchangés depuis 8d2dc98d. Même parcours Android et budget partagé IGN/régions : 64 Mio, 256 Mio et vingt zones. Le champ régional optionnel `dataDateKind` explicite la provenance ; anciens manifestes lisibles, sauvegarde/SEC-O2 inchangées.

Réception réussie le 23 octobre 2026 sur `da43c624a917d3e631fcf367b35384079addb048`, campagne [40004486150](https://github.com/paulhug/programme-sport/actions/runs/40004486150) : **huit tests régionaux existants**, puis **un scénario Android existant parcourant les trois régions**, sans échec. Import documentaire et empreintes, réouverture du magasin, échec de lecture documentaire préservant l’archive précédente, zoom 15→16→17, noms vectoriels et libellés locaux au zoom 17, changement de fond/restauration, parcours prévu et trace mesurée, trois captures et archive corrompue refusée. Rapport `complete=true` / `instrumentOk=true`, captures des trois régions reçues et inspectées ; émulateur API 34, GPU logiciel.

Le premier zoom et rendu régional nommé de chaque région produit zéro demande SDK. Après le passage au raster, les demandes refusées restent comptées et le transport demeure désactivé ; ce résultat ne revendique pas le mode avion système. Le scénario a été synchronisé avec l’horloge Compose et le style réellement actif, sans affaiblir ses exigences de contenu.

Réserves : sélecteur système/OEM et Galaxy non qualifiés ; le scénario intercepte le résultat OpenDocument, pas la lecture du document. Pas de routage hors ligne, altitudes/cotations ajoutées ni couverture mondiale. PHANTOM-02, Gemma réel/poids, SDK Samsung officiel et autres réserves du grand cycle restent ouverts. Aucune APK utilisateur, Release, fusion main, clé, permission ou secret modifié. Claude vérifié `d90aa42d`, Grok `35f8ad3b`, PR147 distincte. Ne pas recommencer les cycles acquis ci-dessous.

## Réception précédente acquise — état historique

# Reprise courante — cartes régionales intégrées dans Outdoor

Code de production reçu **`6ed0b11e230b162392104da63f3d869c769d17fa`**, branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146), base #112. [Parcours, code et preuves](docs/evidence/regional-integration-20261023/RECEPTION.md). Les états « runner indisponible » conservés ci-dessous sont historiques : le propriétaire a relevé le plafond Actions et les runners exécutent désormais les campagnes.

Réception sélective de Grok `ef76107d`, sans fusion d’historique ni écriture sur sa branche. Outdoor importe une archive PMTiles via le sélecteur documentaire, affiche nom/couverture/état/date/licence, sélectionne et centre une région, conserve archive et choix, et revient aux fonds IGN/OSM. Même carte MapLibre ; parcours, alternatives, position et segments mesurés conservés. Les sept fichiers du cœur GPS/enregistrement/itinéraires sont identiques au HEAD Codex `dc4e0313`. Aucun chantier Santé/Assistant/fichiers recommencé.

Correction Android démontrée : `Files.createLink` refusé (`AccessDeniedException`). Le fichier vérifié est désormais renommé selon son hash, sans seconde copie ; le manifeste garde son format et le magasin accepte aussi l’ancien nom fixe. Remplacement/récupération préservés. Le message « prête » attend la réouverture réussie. Fournisseur documentaire synthétique du test passé en Java Android/JDK car son processus séparé ne contient pas Kotlin.

Qualification : 183 contrôles hôtes ciblés verts sur `1275dd63` (39930581743). Seuls RegionalMapController et RegionalMapStore changent ensuite en production ; huit tests régionaux et scénario Android MapLibre **verts sur `6ed0b11`** (39943379100). Import Binder, réouverture magasin, noms vectoriels, zoom, deux PNG, HTTP0 après sonde et corruption refusée. Archives reçues et empreintes vérifiées. Pas de consolidation générale neuf modules revendiquée ; pas de qualification OEM/process restart complet ou Galaxy déduite.

Capacité conservée : 64 Mio par archive, 256 Mio et vingt zones partagés IGN/régions ; spool transitoire en cache <=64 Mio, nettoyé en fin d’opération (un arrêt de processus peut le laisser à la purge OS). Extraits reçus Courmayeur/Aoraki, zooms12–14. Index à feuilles refusés explicitement, grands volumes/zooms supplémentaires restent spécialisés. Pas de carte mondiale détaillée ni routage hors ligne. La capture Courmayeur est serrée après zoom ; les noms vectoriels ont été vérifiés séparément avant zoom.

PHANTOM-02 et SEC-O2 restent ouverts. Galaxy, sélecteurs OEM, Gemma réel/poids et SDK Samsung officiel non validés. PR147 distincte non fusionnée. Aucune APK utilisateur, Release, fusion main, permission, clé, signature, secret ou politique de sauvegarde modifiée. Ne pas reconstruire ce lot ni relancer les mêmes campagnes sans nouvel élément.

## Checkpoints antérieurs conservés — statuts datés remplacés ci-dessus

# Reprise courante — Outdoor 2027

Code Outdoor publié **`fe639219ee8a7b5306437ff9526c77f0410e13ec`**, après `827f3155`, PR brouillon #146 sur la même branche. [Fonctions, sources exactes et limites](docs/evidence/outdoor-production-20261023/RECEPTION.md).

Huit fichiers de production : acquisition multi-fournisseurs annulable et relance bornée, sélection des fix tenant compte de la précision et de leur âge réel ; carte branchée sur le GPS d'enregistrement sans second suivi ; variantes de trajet conservées en mémoire et classement chemin appliqué ; restrictions de nœuds OSM et cotations techniques conservées ; callbacks retirés refusés avant écriture, changement de précision réinscrit et sortie interrompue protégée contre l'ouverture d'une autre trace. NativeMap.kt/MapLibreRouteRenderer.kt et périmètre PMTiles Grok non modifiés.

**Qualification indisponible** : unique tentative hôte 39923304606 échouée en deux secondes avant toute étape, sans runner ni artefact. Dernière garde de précision publiée avec `[skip ci]` afin de ne pas répéter la campagne dans la même panne. Aucun résultat Kotlin/Android revendiqué. Dépendances locales incomplètes et réseau Corretto seulement. Reprendre compilation/ciblés Outdoor existants lorsque l'exécution est rétablie, puis natif pertinent. Pas de nouveau banc. Symptômes physiques Galaxy non déclarés résolus.

Directive propriétaire 21/23 octobre prioritaire : finaliser N1–N9, aucune nouvelle idéation obligatoire ; PR documentaire #147 distincte et non fusionnée. Grok régional observé `20056e15`, Claude `d90aa42d`, aucune écriture sur leurs branches. Aucune APK utilisateur, Release, fusion, permission, clé, signature ou politique de sauvegarde modifiée. PHANTOM-02 et SEC-O2 ouverts. Le cycle précédent ci-dessous reste acquis, ne pas le reconstruire.

## Passation précédente conservée — Santé, Assistant et fichiers

# Reprise — fonctions Santé, Assistant et fichiers publiées, réception bloquée

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146), base #112. **Code courant : `4697263a19f889ffb74abab09100bae93d856d8e`**. [Bilan des fonctions, code exact et réserves](docs/evidence/reliability-20261023/RECEPTION.md), [22 fichiers de production et empreintes](docs/evidence/reliability-20261023/production-files.json). Les développements des cycles précédents sont acquis ; ne pas les reconstruire.

Santé : lecture multi-sources allégée, cache mémoire partagé et projections persistantes exactes **par mois** dans les réglages chiffrés existants. Après synchronisation quotidienne, correction ou révision fournisseur, seuls les mois touchés doivent être recalculés. Reçu global avant/après, sources et originaux préservés, état Reading pendant provenance/calcul. Synchronisation : dates véritables et priorité de lecture forcée corrigées.

Assistant : propriété des tours/préparations au changement de fil, rejeu daté et contexte utile frais par demande, sans mesures personnelles permanentes dans la préface. Questions généralistes préservées pendant recalibrage sportif, pagination ancienne incrémentale et changement de modèle observé. Installation/préparation ne sont pas une inférence réussie.

Fichiers : aperçu/sélection/lecture TCX dans AppModel, erreurs et annulation cohérentes, confirmation seule écriture ; opérations documentaires Outdoor conservées à la recréation, tampons/mots de passe hors Bundle. Orientation photo appliquée aux pixels avant suppression GPS. Export JSON borné **pendant** l'encodage, avant allocation du dépassement de 50 Mio, format/chiffrement inchangés.

## État exact de réception

Les deux échecs hôtes précédents sont traités : défaut d'allocation avant limite d'export ; assertion historique Assistant mise en cohérence avec contexte au tour consenti. La protection native du marqueur reste intacte : Santé/fichiers passent désormais avant le nettoyage terminal Outdoor. Ces dernières corrections **n'ont pas encore été compilées ni exécutées**.

Le 23 octobre, campagnes [hôte 39917446742](https://github.com/paulhug/programme-sport/actions/runs/39917446742) et [Android 39917446781](https://github.com/paulhug/programme-sport/actions/runs/39917446781) terminées en échec avant toute étape, sans runner affecté ni artefact. Cause précise inaccessible ; ne pas supposer quota, facturation ou défaut du code. [Constat](docs/evidence/reliability-20261023/current-ci.json). Aucune relance identique effectuée. Cache local insuffisant et réseau limité à Corretto empêchent la compilation locale.

À reprendre une fois l'exécution rétablie : compilation/ciblés de ce code, puis réception consolidée ; recevoir les mesures du cache mensuel, réouverture de cinq ans, ajout quotidien et correction sur le scénario million de points existant. Pas de nouveau banc ni d'investigation PHANTOM répétitive.

Preuves précédentes conservées : ee22a153 compilation/ciblés verts, consolidation 3928 tests dont deux échecs ; c59beb38 quatre anciennes suites natives 33 exécutions vertes, Santé/fichiers non exécutés. Ni ces résultats ni les 3918/33 de la convergence ad7d34bc ne qualifient 4697263a. Première lecture historique 78 779 puis 44 475 ms ; coûts finaux non reçus.

## Réserves

PHANTOM-02 ouvert, cause non démontrée ; SEC-O2 inchangé. Poids Gemma, SDK Samsung officiel 1.1.0 et Galaxy absents : aucune conversation réelle, liaison Watch Ultra 2, sélecteur OEM ou qualification physique annoncée. Protocole physique borné existant conservé. Grok traite la carte régionale séparément ; aucune réception ni modification de son périmètre. Claude `claude/bold-bardeen-dq1fup` vérifié `d90aa42d`, aucun relais nouveau pertinent.

Aucune APK utilisateur, Release, fusion, clé/signature/secret, permission globale, format de sauvegarde ou schéma modifié. Continuer le code utile ; les tests servent à prouver les améliorations, pas à créer un nouveau chantier.
