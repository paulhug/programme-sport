# D42 / CW066 : cinq ambitions sur Android natif

Le banc `NativeFiveAmbitionsDeviceTest` reprend les huit cas de `FiveAmbitionsApplicationJourneyTest`, les cinq phrases exactes et les attentes de `DEMO-CINQ-AMBITIONS.md`. Les sceaux restent : marathon **Construit**, grand écart **Construit**, Diagonale **Adapté ou Accompagné**, apnée **Accompagné**, kitesurf **Adapté**. Un écart produit doit rester rouge.

## Préparer la paire et le contexte

Le banc local construit une nouvelle paire D20 propre au SHA publié de #285, suivant la procédure D20 déjà visée. Les APK historiques ne contiennent pas ce banc. Cette recette ne crée aucune clé, n'installe rien, ne lance aucun relais et n'autorise aucune autre cible. Ne pas rejouer les deux C10 statiques déjà qualifiés.

Avant l'instrumentation : mode avion actif, Wi-Fi et données mobiles arrêtés, aucune connectivité Internet ; aucun accord Santé ni source externe ajouté. Le test observe le mode avion, `wifi_on=0` et l'absence de réseau ayant la capacité Internet ; il ne change aucun réglage radio. Le contrôle du trafic appartient au banc local. Aucun fournisseur ou modèle n'est simulé ou contacté : préférence en ligne désactivée, répondant `ENGINE`, consentement Santé de l'Assistant désactivé durant chaque cas.

Arguments obligatoires de l'instrumentation ciblée :

```text
nativePlatformFixture=true
nativeD20IsolatedFixture=true
nativeSourceSha=<SHA publié de 40 caractères, identique aux deux APK et au marqueur D20>
nativeD20FiveAmbitionsFixture=true
nativeFiveAmbitionsRun=<identifiant inédit de 8 à 64 caractères : lettres, chiffres, _ ou ->
```

Les gardes D20 existantes vérifient réellement les identités installées, signature, UID, source de l'application et du test, métadonnées et marqueur. La nouvelle admission ferme également la classe et les huit noms JUnit ; aucun alias de phase n'ouvre un autre scénario. Un reçu préexistant pour le même identifiant et la même méthode est refusé.

## Exécuter le groupe dédié

Exécuter explicitement ces méthodes de `com.programmesport.adaptive.NativeFiveAmbitionsDeviceTest`, avec le même identifiant de campagne :

1. `canonicalFixtureHasExactMeasuredFortySecondHangAndHistoricalTenKilometres`
2. `marathonFreePhraseP4UndoReadoptionAndActualCandidate`
3. `splitFreePhraseKeepsBothAxesAndUnmeasuredLimitsHonestThroughP4`
4. `diagonaleFreePhraseNeverInventsUltraNightOrTechnicalDescentProgram`
5. `apneaFreePhraseRemainsAccompaniedAndNeverManufacturesAnAquaticSession`
6. `kiteFreePhraseKeepsTechniqueAccompaniedAndSourcesExact`
7. `assistantEntryAfterOneCanonicalReceiptReportsTheRealTapAndOfflineReply`
8. `fiveAdoptedAmbitionsExposeCommonRevisionSafetyAndTheActualOfflineAssistantGap`

Chaque méthode conserve le journal D20 initial en mémoire, vérifie qu'il satisfait les préconditions de restauration, puis utilise une fixture synthétique. Les trois courses, le 10 km ancien et la suspension pronation de 40 s sont identiques à la répétition Robo ; les mesures passent par les vrais `BenchmarkRun`/actions/réducteurs et `Journal.inspect`. Après fermeture de l'Activity, le test réinitialise son journal de campagne, restaure et compare exactement les entrées initiales, puis restaure les préférences de l'Assistant. Un refus d'admission ne déclenche aucune de ces écritures ni nettoyage. Une mort du processus pendant une méthode peut empêcher ce nettoyage : le banc reste dédié et les données sont synthétiques.

Les cinq parcours utilisent la vraie `MainActivity`, son modèle, Room/SQLCipher/Keystore et des gestes Compose Android : phrase libre, compréhension, exigences, inconnu explicite, protocoles nommés, P4 sans écriture anticipée, adoption, vrai Annuler, réadoption et relecture par une seconde connexion de production. Aucun `setContent` ni appel direct du callback de décision ne remplace le geste. Les contrôles restent un défilement normal suivi d'un vrai toucher ; un reçu qui masque un bouton reste un défaut produit.

L'Assistant répond aux deux questions après la réadoption, **avant** placement : cadre exact du projet et cadre `STABLE`. Après les cinq adoptions, le cas commun attend le cadre exact du projet et une recomposition dont la seule cause canonique est l'ajout des autres ambitions (`AMBITION_CHANGED`). Il ne transforme pas ce changement réel en « rien de nouveau ». Le nouvel essai de suspension 45 s est également lié/authentifié, puis viennent comparaison C7, douleur, cohérence Jour/Fil et résolution sans décision imposée.

Un candidat réel est placé après aperçu, choix explicite du jour proposé et heure `10:17` ; P4 doit créer exactement une activité `PLANNED`, avec prescription et instant civil intacts, relus dans une seconde connexion. L'absence de candidat est consignée sans fabriquer de séance, notamment pour une pratique accompagnée.

## Preuves et limites

Récupérer après chaque cas son résultat JUnit et le reçu privé :

```text
files/native-five-ambitions-<campagne>-<méthode>.json
```

Le reçu relie source, méthode, campagne, PID, modèle/API, étapes synthétiques et restauration. Il ne contient pas le journal initial ni de secret. Les calculs de chemin sont chronométrés sur l'horloge monotone réelle ; le parcours individuel échoue si son dernier calcul dépasse trois secondes. Les captures ne sont pas nécessaires à ce premier banc : il n'en prend aucune, ne lève aucune protection de fenêtre et ne produit pas de capture globale.

La compilation contre le vrai classpath AndroidTest AGP est un contrôle de types. Elle ne constitue ni une exécution Android, ni une paire D20 installable, ni un visa Claude. Le journal initial conservé en mémoire et une seconde connexion ne qualifient pas une reprise après mort du processus. La démonstration complète demande encore les passages émulateur/S21+, la vraie relance après mort, la vérification de trafic vide, les captures synthétiques protégées en clair/sombre et à 360 dp prévues par `DEMO-CINQ-AMBITIONS.md`, puis le jugement de Claude. Les garanties Santé matérielles, l'efficacité sportive et l'IA en ligne ne sont pas revendiquées par ce banc.

## Borne de fixture CW068

Les deux fixtures Five n'acquièrent désormais qu'un journal initial VIDE et un catalogue de récupération automatique VIDE, contrôlés avant toute mutation. Un état initial non vide est refusé sans reset pour fabriquer la précondition. Le nettoyage après fermeture restaure cet état vide par reset seul : restore(empty) créerait une nouvelle archive automatique. Aucune archive préexistante n'est supprimée pour admettre un test.

Pour la continuité de processus, le writer lie dans son State chiffré/authentifié l'inventaire des archives qu'il possède (identifiant, date et nombre d'entrées). Le reader compare cet inventaire avant Main puis avant nettoyage ; il n'exige pas aveuglément que son journal courant ou les archives de son writer soient vides. Une archive extérieure apparue depuis le checkpoint refuse le nettoyage. Le retour exact ne revendique pas la préservation d'un journal initial non vide : cet état n'est pas admis par ce banc.
