# Outdoor → journal sportif → Progrès et Coach — 18 octobre 2026

Branche `work/substantial-convergence-20261017`, PR #95. Reprise exacte de `f77ba49b50f34ccf6626e7417ac8a3fbd5cd8f7a`. Sources du présent lot : `a08c02cf23732cf47ae63329cd8add5ad47b5f49`. Aucun lot Sport/Santé/guides/GPS antérieur recommencé ; aucun changement de version, APK, signature, workflow Preview, Release ou fusion Samsung.

## Parcours raccordé

Dans l’hôte Outdoor existant, une sortie terminée propose **Ajouter au journal sportif**. Une confirmation distincte présente la qualification et les éventuelles activités proches. L’utilisateur choisit explicitement le rapprochement compatible ou la conservation de sorties distinctes. Le reçu mène à la fiche sportive existante. Depuis cette fiche, **Consulter la trace source** revient à l’historique Outdoor ; une trace supprimée produit une erreur de lecture, sans reconstruction.

L’activité rejoint le journal principal et les projections existantes. La course qualifiée alimente `EnduranceProgress` ; les autres sports restent dans le journal et les entrées métier déjà prises en charge. Les adaptateurs `Snapshot.input` et `SessionOnDemandBridge.input` transmettent seulement les observations Outdoor admissibles au moteur existant. Le test de parcours appelle réellement `Engine.replay` : une réalisation qualifiée contribue selon ses règles ; une observation non qualifiée ne contribue pas. Une trace GPS ne crée ni résultat de test VMA, ni série de course continue, ni charge, ni RPE. L’appel réel au moteur VMA sans référence reste refusé.

Il n’existe pas de nouvelle progression multisport ou de prescription Work. Les comparaisons d’endurance existantes concernent course/ruck ; une trace de randonnée n’est pas transformée en ruck et aucun sac n’est pesé fictivement. Les types Grok vélo/VTT/longue distance rejoignent `bike`, course/trail rejoignent `run` (contexte `trail` conservé), marche `walk`, randonnée `hike`.

## Identité, transaction et provenance

- Observation stable `outdoor:<recordingId>`, activité initiale `outdoor-<recordingId>`. Les identifiants externes sont préfixés, sans collision avec un identifiant Santé non préfixé.
- `outdoor_activity_link`, entrée typée du **journal existant** : identifiant de trace, observation, activité canonique, empreinte SHA-256 de la source, confirmation et qualification. Aucun point GPS dans cette association. Aucun nouveau journal sportif ou table indépendante.
- Les trois écritures (observation, activité, association) sont dans une transaction Room. Une panne à la troisième écriture annule l’ensemble. L’UI n’annonce la sauvegarde qu’après le retour de cette transaction.
- Répétition ou redémarrage : association existante relue ; aucune nouvelle activité. Une empreinte différente est refusée. Une activité retirée reste retirée : la trace peut toujours se consulter, sans résurrection lors d’une nouvelle confirmation.
- Les versions de l’association et de l’activité sont observées par Room : correction/suppression externe à Outdoor actualise son reçu sans rejouer les échantillons GPS et sans rouvrir une fiche périmée.

Les champs proviennent de `RecordingRecovery`, jamais de `loadRecording.elapsedMs` ni du parcours prévu. Distance seulement si des segments mesurés l’établissent ; valeurs nulles conservées. Durée = départ → fin établi, **pauses incluses**, jamais zéro par défaut. Altitude conservée seulement dans la trace (aucun champ canonique inventé). La fiche indique les provenances de distance/durée et le sens de cette durée.

Une interruption, une rupture, un intervalle actif sans couverture suffisante ou des mesures insuffisantes maintiennent la réalisation à relire. L’absence de précision GPS connue interdit l’utilisation automatique comme référence. Une pause volontaire n’est pas une interruption : la sortie peut être `COMPLETED`, mais sa durée incluant la pause reste exclue du Coach et des repères tant que le contrat métier ne distingue pas ce temps. Le marqueur source conserve cette non-qualification même si une fusion sans conflit numérique recalcule `reviewState=VERIFIED`. Les séries partielles ordinaires de musculation gardent leur sémantique antérieure.

Un cas réel a été corrigé : après une interruption de processus, terminer immédiatement la sortie persistait STOP sans garantir un marqueur d’interruption. Le caractère incomplet est désormais persisté avant STOP et survit aux réouvertures et sauvegardes.

## Santé, corrections et suppression

La proximité temporelle est une **proposition de revue**, pas une identité. Le raccord ne change ni les seuils ni les garanties d’`ActivityFusion`. Une correspondance plausible ne s’ajoute pas silencieusement. Un rapprochement explicitement choisi utilise la fusion existante ; des états, sports ou mesures incompatibles font refuser le rapprochement. Les conflits préexistants restent disponibles pour l’arbitrage existant.

Santé arrivant après Outdoor suit la revue `HealthImport.POSSIBLE_DUPLICATE`, avec LINK volontaire. Outdoor arrivant après Santé propose la revue symétrique. Une mise à jour Santé d’une activité déjà liée ne remplace plus la réalisation multi-source par un payload Santé seul : observation conservée, fusion existante, provenance Outdoor préservée. Aucun mécanisme de priorité Samsung affaibli.

Les corrections explicitement enregistrées portent `corrected=true` et les champs modifiés portent l’arbitrage utilisateur existant. Une valeur volontairement vidée reste nulle lors d’un apport ultérieur : elle n’est pas remplie par une source secondaire. Ni correction, ni retrait du journal sportif ne modifient les échantillons chiffrés. `deleteWorkout` retire les projections actives et leurs observations sportives ; l’association conserve l’identité retirée. La suppression **uniquement de la trace GPS** est une action Outdoor distincte, confirmée et sans suppression implicite de la fiche sportive. L’effacement du journal général indique aussi que les traces Outdoor se suppriment séparément.

## Sauvegarde portable volontaire

Les journaux restent dans `noBackupFilesDir`, AES-GCM avec clé Android Keystore non exportable et exclus de la sauvegarde système. La sauvegarde sportive générale inclut la fiche et son association, **sans les points de la trace** ; les textes produit le précisent.

Depuis une sortie terminée : **Sauvegarder cette trace chiffrée** → confirmation d’export des coordonnées → mot de passe → sélecteur de fichier. Le fichier `.psoutdoor` contient une seule trace sélectionnée, métadonnées et événements conservés, chiffrée par **`EncryptedBackup` inchangé** : AES-GCM, en-tête authentifié, PBKDF2-HMAC-SHA256 à 600 000 itérations. Aucun secret ni clé Keystore exporté. Aucune coordonnée en clair dans un fichier temporaire ou un export automatique.

Limites explicites : 4 Mio de frames source, 20 000 événements, 8 Mio d’enveloppe JSON, lecture du fichier bornée à 8 Mio + marge d’en-tête. Les bornes sont contrôlées pendant la lecture privée avant accumulation supplémentaire, puis avant décodage ; chaque frame JSON est également bornée en profondeur et en taille. Une trace trop grande est refusée intégralement. Ce format en mémoire n’est pas présenté comme une sauvegarde illimitée de toutes les traces ; aucune modification cryptographique pour contourner cette limite.

**Restaurer une trace chiffrée** → fichier choisi → mot de passe → authentification intégrale et validation du format avant écriture. Ajout seulement : pas d’appel au remplacement `Repository.restore`. Identité et contenu identiques = ignoré ; identité identique/contenu différent = refus. L’empreinte est aussi vérifiée contre l’association du journal central, même lorsque la trace privée a déjà été supprimée. La frontière du journal reste verrouillée jusqu’à la publication privée pour empêcher une confirmation concurrente de créer un lien contradictoire. Sur l’appareil destinataire, les frames sont rechiffrées avec sa propre clé privée dans un fichier `.pending`, synchronisées puis publiées par lien atomique sans remplacement. Un fichier provisoire interrompu ne figure jamais dans les activités. Sur un système sans publication par lien physique, l’opération échoue sans écraser une trace existante ; validation matérielle encore requise. Une reprise après incertitude peut répéter la restauration, qui reste idempotente.

La restauration ne confirme **aucun ajout automatique au journal sportif**. Une sauvegarde générale du journal reste distincte. Les coordonnées ne sont exportées que par cette action volontaire ou l’export GPX explicite déjà acquis, dont le lecteur Android sécurisé et les ruptures n’ont pas été remplacés.

## Qualification ciblée

**47 cas distincts verts : 19 JVM, 28 Android/Robolectric API34 ; zéro échec, zéro erreur, zéro ignoré.** Première commande : 45 cas. Reprise ciblée après extension de la priorité aux corrections manuelles historiques : 16 exécutions (15 reprises + un nouveau cas). La reprise du raccord de restauration ajoute 21 exécutions, dont un nouveau cas : 47 cas distincts au total, pas 82 tests différents.

Classes : `OutdoorJournalContractTest` 4 ; `EnduranceProgressTest` 15 ; `OutdoorJournalJourneyTest` 13 ; `OutdoorJournalUiTest` 2 ; `OutdoorTraceBackupTest` 6 ; `OutdoorRecordingRuntimeTest` 7. Les commandes et stades exacts sont dans le reçu JSON ; les reçus des classes non modifiées sont conservés avec leur stade réel, sans prétendre à une campagne monolithique. Compilation locale contre l’AAR Samsung officiel (empreinte contrôlée), Gradle 9.6.0 et vérification stricte des dépendances. Les empreintes des fichiers testés sont comparées aux blobs GitHub ; les anciennes métadonnées du checkout local ne servent pas de preuve de source.

Les essais réels incluent transaction Room sur fichier avec réouverture, injection d’échec SQL à la troisième écriture, observation des corrections/suppressions dans Compose, chiffrement privé source, autre clé de destination, doublon et conflit de restauration, mot de passe faux, corruption/troncature, JSON interne trop profond et refus de limites. Le log CLI de la reprise de compatibilité étant partiellement reflété par l’environnement, son achèvement réel est aussi conservé par extraction ciblée du daemon (BUILD SUCCESSFUL, sortie 0), sans reconstituer un faux log intégral.

Reçus : [qualification.json](outdoor-journal-20261018/qualification.json), XML JUnit des classes réellement exécutées et empreintes exactes des sources. L’historique GPS (33 tests et 25 contrôles du manifeste du lot antérieur), Sport/Santé/guides et leurs résultats restent historiques, non ajoutés à ce total.

Une première compilation a révélé un raccord de méthode manquant, corrigé ; une compilation pendant la mise au point des dépendances a été rejetée, sans neutralisation de garde. Un essai UI a été interrompu : son attente bloquait la boucle principale en appelant `runBlocking` sur un verrou tenu par une transaction suspendue de l’UI. L’attente observe désormais le reçu visible ; aucune assertion métier retirée. Les sorties de ces essais sont conservées séparément des reçus finaux. Les reprises supplémentaires sont limitées aux cibles modifiées et à leurs régressions directes.

Pas d’instrumentation, de GPS réel, de validation du Keystore matériel, de cycle de vie Galaxy, de restrictions énergétiques ou de fournisseur de documents physique dans ce lot. Pas d’APK signée, installée, testée Galaxy ou acceptée. Les tests SQLite utilisent Room natif sur hôte, pas le JNI SQLCipher du téléphone. La publication atomique de restauration est exercée sur le système de fichiers hôte ; sa disponibilité sur le Galaxy et les écritures SAF restent à valider lors de la prochaine bêta autorisée.

## Relais produit et métier

Le [relais concret à Claude/Mistral](../../contracts/OUTDOOR-JOURNAL-WORK-20261018.md) décrit les états, commandes, limites et le parcours assemblé. Les composants Material existants servent un parcours testable ; leur présentation reste candidate à la revue Claude, sans nouvelle direction graphique ni illustration modifiée.

Suite technique limitée : validation physique de stockage/SAF et du suivi à la prochaine bêta autorisée ; éventuelle adoption métier d’une durée active distincte et de projections multisport. Aucun de ces chantiers facultatifs ne bloque l’utilisation du journal actuel pour les sorties qualifiées.

Contrôle final Claude : `6608ddca72bd9163ae9f3da3a083372d66180514`, nouveau commit d’atelier L-CL-24 après `0da9c8c0`. Dix fichiers comparés pour le périmètre et les relais, aucun nouveau relais Outdoor ; non importé, aucun rendu visuel validé par Work dans ce lot.
