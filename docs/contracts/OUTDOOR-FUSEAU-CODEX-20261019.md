# Réception CV-JOURNAL-3 — fuseau Outdoor

Base : #106 `82461af4a587ba1b3bebe72b944c81dd36d7b124`. Branche indépendante `codex/outdoor-timezone-20261019`. Décision Experience : `CONVERGENCE-EXPERIENCE-20261018.md`, CV-JOURNAL-3, lue sur la branche Claude. Aucune modification de #106/#107/#108 ou des corrections Oki.

## Contrat persisté et identité

`OutingMetadata.departureZone: String? = null` est le seul champ source ajouté. Le runtime lit `ZoneId.systemDefault().id` au départ volontaire, après contrôle du consentement et de la permission existants. Seuls les identifiants disponibles dans la base IANA du runtime sont conservés. Un appareil configuré avec un simple décalage fixe sans identifiant IANA reste inconnu ; aucune ville n'est déduite. Reprise, réouverture et fin ne recapturent jamais ce contexte. Ni GPS supplémentaire, ni géocodage, ni permission nouvelle.

Les frames historiques ne sont ni réécrites ni migrées. Le défaut null permet leur lecture. Création et validation portable refusent les identifiants non admis. Le stockage chiffré, les enveloppes/version de sauvegarde, clés et contrôles d'intégrité restent inchangés ; l'évolution additive concerne seulement les métadonnées contenues dans les frames existantes. La lecture d'une nouvelle trace par un ancien client n'est pas garantie ; la compatibilité revendiquée est ancienne archive → nouveau lecteur.

**Empreinte :** `OutdoorSourceIdentity` retire uniquement `departureZone` si sa valeur JSON est null. Tous les anciens champs, null historiques, ordre, UTF-8, échantillons, marques et séparateurs NUL sont conservés. Un fuseau connu, y compris UTC, participe à l'empreinte. Aucun essai d'empreinte alternative ne permet d'accepter une source différente. Publication et inspection de sauvegarde passent toujours par le même `OutdoorJournal.sourceFingerprint`.

L'oracle synthétique figé avant modification est `engine-core/src/test/resources/outdoor-timezone/legacy-fingerprint.json` : `295f9f58faaebc83b1d882251da89174f79fbda75f77a6451ca264665bb831ca`. Il représente les champs/defaults et l'ordre du sérialiseur historique au SHA de base, sans position personnelle. Le banc autonome exécute l'ancien algorithme de hachage extrait de ce SHA et le nouveau sur ces préimages. Le raccord effectif aux sérialiseurs générés et à `OutdoorTraceBackup` fait l'objet de tests écrits, encore à qualifier sous Gradle.

## Journal et présentation

Une nouvelle activité reçoit le fuseau capturé. `fieldSources["zone"]` utilise `Origin.IMPORTED` (valeur existante), avec « Fuseau déclaré par l’appareil au départ » et l'identité source Outdoor : contexte lu du système, **pas mesure GPS**. Aucun nouveau type persistant d'origine. La fusion reprend déjà `at` et `zone` de sa première activité ; elle conserve désormais aussi leurs provenances explicites. Elle ne choisit pas un nouveau fuseau parmi des sources concurrentes.

Le repli historique concerne uniquement une activité canonique native `outdoor-*`, UTC, avec source/observation Outdoor, sans provenance du fuseau et sans correction manuelle de date. Il utilise le fuseau d'affichage, annonce « heure affichée sur cet appareil · fuseau au départ inconnu » et ne modifie rien en base. Une activité Santé/manuelle/autre réellement en UTC garde UTC. Une association sur une activité préexistante non native conserve son propre contexte temporel ; sa liaison Outdoor ne prouve pas un fuseau de départ.

`ActivityCivilTime` fournit le même instant zoné/jour au journal (recherche et mois inclus), Aujourd'hui, calendrier, rythme et synthèses de Progrès, fiche et recherches. Les points d'endurance gardent leur instant réel et leur libellé civil source. Pas de changement des moteurs ni des mesures. Le fuseau courant ne nécessite pas d'identifiant à l'écran ; Paris devient « heure de Paris » en déplacement. Les autres zones utilisent leur nom français. La liste des traces Outdoor utilise aussi leur contexte persistant.

Le formulaire conserve sa saisie dans le fuseau courant, explicitement annoncée en mots lisibles. Le mécanisme existant `ActivityFormCorrection.apply` reste inchangé : une note ne touche pas à la date, au fuseau, à la durée active, aux sources, aux distances ni à la continuité. Aucun statut de qualification n'est amélioré par l'ajout du fuseau.

## Réception ciblée à effectuer par Oki après ses missions actuelles

12 méthodes JUnit/Robolectric nouvelles, non exécutées ici :

- `OutdoorTimezoneTest` (6) : préimage historique, association inchangée, restauration chiffrée historique et idempotence, nouvelle trace avec fuseau, refus de fuseau invalide, provenance après fusion, correction de note et statut incomplet (plusieurs garanties par méthode).
- `ActivityCivilTimeTest` (1) : 18 contre-épreuves communes de dates, voyage, UTC connu/inconnu/autres sources, octobre/mars et libellés.
- `OutdoorCivilPresentationTest` (2) : règle Experience connue/historique.
- Nouveau cas de `OutdoorRecordingRuntimeTest` (1) : Paris → Tokyo → nouveau runtime → fin interrompue → réouverture ; même identité, fuseau initial, aucune qualification inventée.
- `OutdoorCivilDateJourneyTest` (2) : vrais `HistoryScreen`, `ProductActivityCalendar` et `ActivityRecordDetails`, sortie du 19/10 à 23:30 Paris, appareil ensuite à Tokyo.

Réutiliser `ActivityTimestampJourneyTest`, `ActivityFormCorrectionTest`, `OutdoorTraceBackupTest`, `OutdoorRestorePublicationTest`, `OutdoorJournalJourneyTest`, `OutdoorRecordingJournalTest`, les tests ActivityFusion, Progrès/Aujourd'hui/rythme existants. Ne pas relancer de gate général pour ce seul lot. Les tests modifiant le fuseau global le restaurent dans finally/@After ; ne pas les exécuter concurremment dans la même JVM avec d'autres tests qui modifient ce fuseau.

Les dix scénarios du mandat sont couverts : 23:30 (règle + vrais écrans), matin (07:42), voyage (runtime et règle), ancien sans zone (oracle/association), sauvegarde historique (test dédié), nouvelle sauvegarde (test dédié), deux transitions DST (instants exacts), note (apply existant), interruption (runtime et contrôle de qualification), mort processus (runtime et unicité). Voir le checkpoint pour distinguer écrit et réellement exécuté.
