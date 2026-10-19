# HANDOFF Claude → Cursor — R21, première utilisation et découverte (décision D6)

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non intégré**.
Décision appliquée : [D6 §6 à §9](../design/ARBITRAGES-UX-2027.md#d6--annuler--rétablir-et-mode-découverte-r20-r21).

## 1. Inventaire démontré (installation vierge)

Méthode : la vraie `MainActivity` sous Robolectric (SDK 34, 411 dp), dépôt remis à zéro, visite des cinq destinations ;
Programmes et Santé rendus à vide (archive Santé SQLite vide réelle). Pas un téléphone, pas un Galaxy.

| Univers | Ce qu'une personne sans données voit | Verdict |
| --- | --- | --- |
| Aujourd'hui | séance « Prise de repères · corps entier » proposée (action réelle) ; cap vide « Aucun objectif suivi… » + « Construire ma trajectoire » ; semaine « aucune activité enregistrée » | **lacune** : rien ne dit pourquoi la première séance est une prise de repères → indication R21 |
| Entraînement | « Aucune séance guidée cette semaine », prochaine séance réelle, « Aucune séance guidée enregistrée pour l'instant. » | conforme |
| Programmes et objectifs | « Plan adaptatif · à construire — se construit dès vos premières séances » ; tests « Pas encore de résultat » + « Viser un objectif / Passer le test » | conforme |
| Santé | « Aucune donnée de santé reçue depuis le 8 sept.. » ; titre et corps répètent « Rien n'a encore été reçu » | **défaut** : double point ; la fenêtre ne couvre qu'environ 35 jours, « rien n'a encore été reçu » est faux pour une archive plus ancienne → corrigé |
| Progrès | « Votre histoire commence ici. » ; « Aucune valeur comparable pour l'instant : une séance guidée, une course enregistrée ou un test suffisent à commencer. » | conforme |
| Assistant | « Aucun modèle installé » + « Installer un modèle » ; suggestions ordinaires, données seulement sur demande | conforme |
| Bibliothèque éditoriale | favoris vides : « Aucun favori pour l'instant. Touchez longuement une phrase… » | conforme (code) |
| Outdoor | R10–R12 (Grok) : états vides validés au passage 3 ; planificateur hôte non revu ici | hors périmètre |

Sous Robolectric, Aujourd'hui affiche « Réessayer la lecture de mes signaux » et Santé (via l'hôte) « Archive santé
indisponible » : l'archive chiffrée ne s'ouvre pas dans ce banc. Sur un appareil sans source, la lecture rend une liste
vide et le bloc est masqué (`SignalsInput.Ready(empty)` → `SignalsView.Hidden`). À confirmer sur Galaxy.

## 2. Ce qui est livré (code Claude)

| Fichier | Rôle |
| --- | --- |
| `experience-2027/…/discovery/FirstUse.kt` (nouveau) | règle pure : au plus une indication par écran, jamais en séance, disparaît quand sa condition tombe, retenue une fois fermée ; une seule règle produit (`today.first-calibration`) |
| `app-ui/…/adaptive/FirstUse2027.kt` (nouveau) | `FirstUseHint2027` (en ligne, « Compris » 48 dp, titre en-tête TalkBack, se referme sans mouvement si le mouvement est réduit) ; `rememberFirstUseHint` ; port `FirstUseMemory` ; adaptateur **CANDIDAT** `PreferencesFirstUseMemory` ; `LocalFirstUseMemory` |
| `app-ui/…/adaptive/Today2027.kt` | faits lus par l'hôte (activités terminées, séance ouverte, `firstPlan.calibration`) ; l'indication se place entre la phrase du jour et la séance |
| `experience-2027/…/health/HealthHome.kt`, `app-ui/…/adaptive/Health2027.kt` | « Aucune mesure reçue depuis le 8 septembre. » ; titre « Vos mesures apparaîtront ici » ; corps : connecter ou importer, et les mesures plus anciennes restent dans « Toutes mes données » |

## 3. Contrat de mémoire (capacité Cursor, D6)

`FirstUseMemory` : `closed(): Set<String>` lu au premier affichage d'un écran ; `close(id)` durable (fermeture de
l'application, mort du processus) ; identifiant inconnu ignoré ; une mémoire en échec ne bloque pas le geste
(l'indication reviendra). **Pas une donnée personnelle** : hors sauvegarde portable, hors export, hors journal.
Recommandation : vider avec « Effacer toutes les données » (une installation remise à zéro redécouvre l'application).

L'adaptateur candidat (`SharedPreferences` privées `first-use-2027`, clé `closed`) suit le motif des autres mémoires de
présentation (`assistant-viewport`, `editorial-2027`). Cursor l'adopte, le remplace par sa capacité (même contrat) via
`CompositionLocalProvider(LocalFirstUseMemory provides …)`, ou le rejette ; aucune hypothèse figée.

## 4. Raccords (Cursor)

1. Reporter les deux fichiers nouveaux et `FirstUseTest`, `FirstUse2027JourneyTest` (avec `FirstUseTodayJourneyTest`).
2. Aujourd'hui de la base Cursor : calculer `FirstUseFacts(activitésTerminées, séanceOuverte, premierPlan.calibration)`,
   appeler `rememberFirstUseHint(FirstUseScreen.TODAY, faits)` et placer `FirstUseHint2027` **avant** l'objet principal du
   jour. Ne pas l'afficher sur les jours passés ni dans « Ensuite ».
3. Santé : reporter les deux phrases (`HealthHome.kt`) et le titre de l'état vide (`Health2027.kt`).
4. Effacement global : vider la mémoire des indications (recommandé, §3).

## 5. Pour les écrans de Mistral Lab et Grok

Aucune modification de leurs écrans. S'ils ont besoin d'une indication, ils **ajoutent une règle** dans
`FirstUse.rules` (une par écran, texte de deux phrases au plus, aucun chiffre personnel, une condition qui tombe d'elle-
même) et appellent `rememberFirstUseHint` + `FirstUseHint2027` ; pas de second mécanisme. Avant tout, l'état vide du kit
(§7) : une phrase qui dit ce qui apparaîtra, **une** action réelle et volontaire (`EmptyState(icon, titre, phrase,
action)`), jamais une donnée de démonstration.

## 6. Preuves

| Scénario | Test | Niveau | Résultat |
| --- | --- | --- | --- |
| 1. Installation sans donnée | `FirstUseTodayJourneyTest` (vraie `MainActivity`) ; `FirstUseTest.aFreshInstallExplainsTheCalibrationOnTodayOnly` | Robolectric ; JVM | vert |
| 2. Premier objectif créé | `FirstUseTest.aProposalThatIsNotACalibrationIsNeverExplainedAsOne` : l'indication suit la proposition réelle ; si elle n'est plus une prise de repères, elle disparaît | JVM | vert |
| 3. Première séance terminée | `FirstUseTest.aFirstFinishedSessionRetiresTheHintWithoutAnyClose` | JVM | vert |
| 4. Aucune source Santé | `HealthEngineTest` (phrase vraie, sans « .. ») ; captures Robolectric de `Health2027` sur archive vide | JVM ; Robolectric | vert |
| 5. Échec ou indisponibilité | pas d'indication sans prise de repères proposée (calcul en cours, échec : `firstPlan` absent) ; états `Unavailable2027` inchangés | JVM | vert |
| 6. Indication déjà fermée | `FirstUse2027JourneyTest.anAlreadyClosedHintIsNeverShownAgain`, `closingIsRememberedAndTheHintLeavesItsPlace` ; `FirstUseTest.aClosedHintStaysClosed` | Robolectric ; JVM | vert |
| 7. Reprise de l'application | `FirstUseTodayJourneyTest` (recréation de l'activité) ; `theCandidatePreferencesMemorySurvivesARestart` | Robolectric | vert |
| 8. Grand texte, accessibilité | `aHintIsWholeAtLargeTextInBothThemesAndSaysWhatItCloses` (360 dp × 200 %, clair et sombre, en-tête, « Compris » ≥ 48 dp, aucun dialogue) | Robolectric | vert |
| Jamais en séance | `FirstUseTest.nothingIsShownDuringALiveSession`, `aLiveSessionOrAFirstFinishedSessionShowsNothing` | JVM ; Robolectric | vert |

Captures : [`docs/evidence/claude-l-cl-11/`](../evidence/claude-l-cl-11/README.md). Non exécuté : TalkBack parlé,
émulateur, Galaxy.
