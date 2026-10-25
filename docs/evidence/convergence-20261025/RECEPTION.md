# Convergence Android — réception du 25 octobre 2026

Base vérifiée : `c5ed23b3dbccd6126669207ae9ffd54329c994c8`, branche `claude/ux-refonte-20261025`. Les raccords testés sont inclus dans le commit contenant ce reçu. Claude reste directeur principal ; ChatGPT assure la coordination suppléante ; Codex réalise les raccords techniques. Aucun arbitrage visuel nouveau.

## Réceptions exactes

| Source | Cherry-pick sur la refonte | Portée |
|---|---|---|
| Code `8b5b7bcc` | `bdb8f699` | Inventaire préalable explicitement réautorisé ; remplace le retrait antérieur |
| Code `dda45199` | `f7c303e3` | Réponses courtes et lectures du journal |
| Code `77db4312` | `af37ecdd` | Face/dos/flanc, colonne et articulations |
| Code `1b3df148` | `193b2476` | Relais intégral lu et conservé |
| Grok `1bd6dff7` | `3040dca8` | Échecs de boucle, distance, géométrie, repli documenté |
| GrokBot `10bfdef3` | `188d8573` | Deux postures L-CL-34 et preuves |
| GrokBot `8c155673` | `03f12015` | Dix guides JSON L-CL-35, candidats non admis |

Aucune fusion d’historique ni écriture sur les branches sources. Les raccords de carte et Santé précédents ne sont pas rejoués. Les six fichiers moteur de figures de Code et sa référence de 1 486 empreintes sont identiques à `77db4312`.

## Raccords exécutés

- `AssistantWorld.engagements` reçoit les `sport_engagement` des têtes courantes de `Snapshot`, mêmes entrées que le journal Sport, sans dépendre d’un cache de planning UI. Le parcours de test écrit via `saveSportEngagement`, lit le vrai tour `interpretAssistant`, puis supprime l’engagement et vérifie l’absence de réapparition.
- `ChatConversation.outputTokens` traverse le contrat IPC. Client et moteur natif prennent le minimum du plafond demandé, du profil utilisateur et du plafond de tour ; `LiteRtChat` reçoit cette valeur pour `ConversationConfig.maxOutputToken`. Une valeur nulle conserve le profil, notamment pour les réponses Santé/détaillées prévues par Code. Aucune modification des consignes médicales, prescriptions exactes ou barrières d’écriture. Le changement de plafond peut rouvrir la conversation native selon sa clé existante ; son coût réel reste à mesurer sur Galaxy.
- Les lectures de journal sont celles de Code : objectifs/programmes, activités réalisées, records et charges enregistrées, planning, Santé autorisée, sorties accessibles. Une réponse n’écrit pas au journal sportif ; seules la conversation et sa provenance sont persistées. Le test sur activité GPS réelle du dépôt confirme la lecture avec le consentement existant et son retrait après révocation.
- `PlannerState` porte le code d’échec Grok jusqu’à `RouteSearchStatus`, avec titre lisible et message spécifique conservé. Le réessai conserve la requête ; des services en échec ne produisent ni géométrie ni sélection. Les tests Grok vérifient les six codes, la distance, les géométries ouvertes, les limites du repli et l’absence de requête sans consentement.
- L-CL-34 est chaîné à L-CL-33 par SHA-256. L’exception d’admission hors snapshot est limitée aux deux identifiants autorisés ; une autre fiche inconnue reste refusée. Couverture du catalogue et rendu sont raccordés. `SketchCard` accepte une posture admise sans ancienne planche : positions, repères et note proviennent du JSON, le rendu reste `AuthoredFigure2027`. Même interface, commandes et peintre ; aucune pose de substitution. La vue annoncée suit `view` (profil/face/dos/flanc).

## Ressources non admises

L-CL-35 : `reverse_lunge`, `bar_row`, `strict_press`, `hip_thrust`, `bar_rdl`, `front_plank`, `dips`, `leg_press`, `lat_pulldown`, `goblet_squat`.

Les dix JSON se parsèment et passent les trois contrôles GrokBot de catalogue/anatomie/consignes d’arrêt. Mais `ExerciseMotions.ALL` ne contient que bench, pullup, back_squat, pushup et deadlift. Aucun des dix nouveaux guides n’a donc le moteur exigé par `ExplorerGuides.has`, ni une vignette animée cohérente. Ils restent embarqués comme ressources candidates : pas d’ajout dans les identifiants admis `Guides.IDS`, pas de choix de vignette inventé dans `GuideThumbnails.CHOICES`, pas de nouvelle démonstration visible. Les cinq guides existants restent accessibles et leurs parcours Android passent.

L-CL-36 non publié au dernier contrôle : HEAD GrokBot `8c155673aa01fe7507d4026375a295a5b0e97727`. Réception future après lecture sélective, chaîne d’admission, vérification des appuis/équipements et rendu ; aucune attente ne bloque les autres raccords achevés.

## Preuves proportionnées

202 cas distincts reçus, zéro échec/erreur/ignoré au terme de la réception : 32 moteur Assistant, 46 routage, 86 figures/guides, 38 Android. Compilation `:app-ui:compileDebugSources`, Gradle 9.6.0, SDK 37 et vérification stricte. [Classes, comptes et empreintes](RECEPTION.json).

Première passe : cinq classes Assistant, quatre classes routage, module graphique concerné, puis cinq classes Android. Deux échecs expliqués : ancien attendu d’admission omettant L-CL-34 ; fixture d’engagement utilisant `put`, volontairement interdit au lieu de la commande Sport transactionnelle. Seules les réceptions modifiées et les nouveaux parcours ont été rejoués ensuite. Aucun assouplissement de validation du dépôt.

Adaptations des contrôles à l’admission effective : le verrou historique conserve ses 174 postures et ses 1 486 SHA-256, sans régénération ; les deux nouvelles postures conservent leur verrou séparé. Les contrôles L-CL-34 n’acceptent plus le mode « pending ». Le test d’une fiche sans déclaration utilise désormais une identité non admise, au lieu de swim_freestyle nouvellement admis. Les tests Android attendent les 176 postures effectivement admises et vérifient les deux nouvelles fiches, tout en conservant les contre-épreuves des dessins retirés. Ce ne sont pas des tolérances de rendu élargies.

Commandes exécutées :

```text
./gradlew --dependency-verification strict -I /workspace/android-env-check/test-environment.gradle :engine-core:test --tests com.programmesport.AssistantQuestionRegressionTest --tests com.programmesport.AssistantAppInventoryTest --tests com.programmesport.AssistantTurnRunnerTest --tests com.programmesport.AssistantModelPrivacyTest --tests com.programmesport.AssistantReplyComposerTest :exercise-visual-2027:test :connectors:testDebugUnitTest --tests com.programmesport.RouteLoopFailureTest --tests com.programmesport.RouteVariantTransportTest --tests com.programmesport.RouteControllerTest --tests com.programmesport.MapHttpTest :app-ui:compileDebugSources :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.AssistantConvergenceTest --tests com.programmesport.adaptive.AssistantSessionTest --tests com.programmesport.adaptive.AssistantSavedObjectsJourneyTest --tests com.programmesport.adaptive.MapHealthNavigationTest --tests com.programmesport.adaptive.DeletedDraftPersistenceTest --continue
./gradlew --dependency-verification strict -I /workspace/android-env-check/test-environment.gradle :exercise-visual-2027:test --tests com.programmesport.visual.AuthoredRenderLock2027Test.everyNewLcl25AdmissionHasItsOwnReviewedLockAndNoSpecEscapesEitherLock --tests com.programmesport.visual.IllustrationCoverage2027Test --tests com.programmesport.visual.IllustrationRegister2027Test :app-ui:compileDebugSources :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.AssistantConvergenceTest --tests com.programmesport.adaptive.RouteFailureJourneyTest --tests com.programmesport.adaptive.RouteItineraryJourneyTest --tests com.programmesport.adaptive.ExerciseIllustration2027JourneyTest --tests com.programmesport.adaptive.ExerciseExplorer2027Test --continue
```

L’init script externe dirige uniquement le `user.home` des tests vers le workspace inscriptible. Pas de campagne générale, de workflow déclenché, d’APK, de clé ou de signature pendant cette réception.

## Limites et recette physique

- La classification GPS reste celle d’`AssistantModelPrivacy`, inchangée : activités mesurées/importées et références brutes sont conservativement filtrées si l’accès Santé est désactivé. Distinguer le consentement Outdoor de celui de Santé exige encore une décision de confidentialité explicite ; aucune nouvelle autorisation implicite.
- Samsung officiel absent : fichier AAR local vide, aucun transport privé configuré ; seule la variante sans Samsung est compilée, aucun faux SDK.
- Aucun Gemma réel ni GPU/GPS Galaxy exécuté. Les tests synthétiques ne prouvent pas la latence, la durée du préremplissage, la lecture matérielle Santé ou l’accessibilité physique. Aucun nouveau visa Claude ni qualification Preview revendiqué.
- Sur une future construction autorisée : Assistant → « mes objectifs ? » → « tout » ; planning contenant un engagement réel → « mon planning ? » ; historique → activité réalisée → « ma dernière séance ? » → Voir la séance ; retirer l’accès Santé et vérifier le retrait des données protégées. Carte → départ → distance → générer → lire le motif d’échec ou l’aperçu calculé → enregistrer seulement une proposition réelle. Bibliothèque → crawl/shadow → chaque position → agrandir → retour ; les dix guides candidats ne doivent pas apparaître comme démonstrations complètes.
