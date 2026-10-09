# Convergence Experience 2027 n°1 — Work

## Borne et procédure

Branche exclusive `chatgpt/samsung-health-android-043`, base locale/distante initiale **c504c870dfb9d9569f7eb967dc42a545cd7448f6**, workspace initial propre. Les lots sécurité, CI/supply-chain, runtime et faits Santé restent acquis sans nouvel audit ni réemploi de leurs résultats comme preuve de convergence.

Borne Claude **647efc5c07cd447f1245ad8405cfc7f8009f0c7c**, clôture Santé explicite de HEALTH-2027 §12. Son parent est le registre de relais `4bafe76`, lui-même enfant du checkpoint Santé proposé `de08f3d`. Le commit suivant **a560f9ff6017916773f76288855b4d4eb0d9f3f9** commence le moteur `experience.training`, puis **4e6dfe9bb7da65f197dc4dd52d9c1b42d65add9a** ses écrans et points d'entrée : tous deux exclus, ainsi que leurs nouveaux descendants Entraînement. Le commit documentaire **28810fddd13390702928973ff872389caaf3199e** arbitre explicitement les primitives c504c87 : ses décisions sont appliquées après lecture, sans fusion de son ascendance Training.

[52 commits Claude inclus](evidence/experience-convergence-2027-1/included-commits.json), déterminés par ascendance réelle et recoupés avec le compare distant. Base commune **5f28f6147c252c70b83f1590d43b7a414c443200** ; les commits Work jusqu'à cette base étaient déjà dans Claude. Les cinq commits Work ultérieurs (`add13ef`, `45d73aa`, `1947eac`, `ed3ecde`, `c504c87`) sont conservés.

Comparaison de trois arbres Git complets, pas la liste REST tronquée à 300 fichiers : **302 chemins Claude modifiés**, 111 Work ; un seul chemin modifié des deux côtés avec versions réellement différentes, `MainActivity.kt`. Dry-merge Git explicite à trois arbres : aucun conflit textuel, arbre **ba7fade90690a90ae34ce3437a00ffdf31ea57c3**. Inspection des responsabilités avant application ; aucune mise à zéro locale.

MainActivity préserve verrou/lifecycle/permissions, lancement explicite du service de séance et intents Work ; intègre les destinations stabilisées Today/Editorial/Explorer/Santé et le décodage Assistant défensif. Les modules purs anciens map/navigation/export/media/safety appartiennent à l'histoire bornée ; ils restent candidats sans nouveau raccord Outdoor Android. Le commit ancien nommé `feat(training)` **ec8e2f0** concerne seulement le tempo prescrit de l'Explorer, avant la clôture Santé ; il n'introduit pas Training2027.

Git natif distant sans authentification dans ce workspace : lecture/publication via GitHub, objets et arbres locaux vérifiés par SHA ; publication avec parent Work et second parent Claude borné, puis lease de ref. Cela ne prouve aucun scan full-history : des objets anciens restent manquants, et ce gate demeure **NON VALIDÉ**.

## Arbitrages appliqués

| Besoin | Décision Claude appliquée | Raccord Work dans la vague intégrée |
|---|---|---|
| Editorial durable et binding | ADOPTÉ | Journal autoritaire, première sélection gagnante, IDs/dates et favoris ; « Mes phrases » relit un snapshot déjà chargé hors Main. Ancien writer provisoire non réactivé. |
| Today Android | ADAPTÉ | Scène/pager et points d'entrée Claude, état borné, lifecycle/mouvement Work ; une seule surface Today. |
| Explorer SavedState | ADOPTÉ | Codec sans scène et restauration en pause ; validation worker de sélection. |
| Runtime Explorer | ADAPTÉ | Pause hors RESUMED, horloge monotone/frame initiale sans rattrapage, effets uniquement live. |
| Host candidat, accessibleSelect, ancienne selection policy/viewport compensé | REJETÉ / SUPERSEDED | Hôte Claude et `ExplorerEvent.SelectTarget` seuls en production. Aucun ancien host réintroduit. |
| CW-HEALTH-001 | ADOPTÉ | Résumés compacts Work → nuits : stades/partiel/absence/non-lu. La liste ne décode plus les phases de chaque ligne ; détail de la nuit ouverte conservé, aucune timeline compressée inventée. |
| CW-HEALTH-002 | ADOPTÉ | `HealthIntervalTotals` dans jours/accueil/agrégations ; somme reçue explicitement non vérifiée si recouvrement, intervalle invalide ou fenêtre non prouvée. Aucun prorata ni fusion de producteurs ; sommes incertaines exclues des comparaisons de totaux. |
| CW-HEALTH-003 | ADOPTÉ | Comptage fenêtre/série → « n mesures exclues par vous », uniquement si complet. Distinction en-têtes scalaires/points fins ; jours antérieurs de la lecture familiale exclus du compteur affiché. |
| CW-HEALTH-004 | ADOPTÉ | Inspection d'une observation → « révisé par la source » uniquement sur preuve vraie, inconnue conservée ; clé/provenance/version et valeur exactes. |
| CW-HEALTH-005 | ADAPTÉ | Identité moteur Work exposée ; heuristique Experience ≥50 % supprimée dans sommeil/activité. ID confirmé une fois, candidats/ambiguïtés séparés et consultables ; aucun seuil métier modifié. |
| CW-HEALTH-006 | FERMÉ | Lectures groupées et index dérivé c504c87 réutilisés ; aucune table/latest-index/migration supplémentaire ni anciens benchmarks répétés comme preuve nouvelle. |

Ancienne Santé produit retirée par Claude ; lecteurs de métriques, archive originale/sources/corrections restent des capacités nécessaires, pas une seconde Santé. Today est un wrapper de la nouvelle scène. La séance stable antérieure et son runtime Work restent utilisables ; aucun écran Training2027, aucune nouvelle politique d'entraînement raccordée.

## Défaut bloquant et garanties plateforme

**WC-ASSISTANT-C04 — P1 corrigé à la frontière Work** : `interpretAssistant` pouvait engager `repo.put` en `NonCancellable` après une purge. Une capacité en mémoire, partagée entre repositories du même LocalDatabase, invalide les engagements en cours après la transaction de purge. Purge/engagement sérialisés ; en cas d'échec de purge la capacité reste valide. Nouveau Send explicite = nouvelle capacité. Pas de contenu, d'identifiant de fil ni de tombstone durable ajouté. AppModel invalide aussi sa génération de callbacks et libère l'inférence ; un ancien finally ne peut effacer un nouveau tour. Effacement de conversation/catégorie, reset et remplacement réussi de snapshot invalident les réponses en attente ; un restore rejeté ne les invalide pas. La politique de restauration d'un ancien export reste distincte.

**WC-ASSISTANT-C01** : correction Claude `dc17e3e` intégrée, contexte SavedState corrompu/incompatible abandonné sans crash.

**Explorer — deux défauts Android corrigés** : la clé de composition reposait sur l'identité mémoire d'`ExerciseExplorer`, ce qui perdait le scrub lors d'une vraie recréation du registre SavedState du host. La clé est désormais l'empreinte existante guide/exercice/tempo. Un contre-test reproduit puis ferme la perte de position ; reprise en pause, sans effet rejoué. La rangée pondérée pouvait réduire le bouton Lire sous 48 dp à largeur 280 dp : les mêmes commandes se replient dans un FlowRow, mêmes textes/ordre/actions, cibles ≥ 48 × 48 dp sur les 60 configurations. Aucun changement de physique globale, SelectTarget, caméra ou sélection.

**Tests périmés adaptés** : le scénario export Editorial vérifie le refus d'une sauvegarde antérieure à des tombstones, puis la restauration dans un journal réinitialisé explicitement. Les purges indépendantes Keystore sont déléguées à des shadows nommés et comptés, jamais présentées comme des preuves natives. Les préconditions « journal vide » admettent seulement les deux kinds de références éditoriales que Today engage automatiquement ; aucun scénario métier supprimé. Les tests Today identifient sa surface actuelle plutôt que le titre retiré. Une assertion ScrollTo n'est plus employée sur un contrôle déjà visible sans parent scrollable. Aucun changement de version, clés, signatures ou corpus.

## Preuves de ce checkpoint

**Compilation Android réelle verte** : `:app-ui:compileDebugKotlin`, sources de la borne Claude + Work, variante Samsung. SDK compile/target 37 / min 34, Gradle 9.6.0, AGP 9.4.0, Kotlin 2.4.20, Compose Android 1.12.1/BOM 2026.09.00 du projet. AAR propriétaire 1.1.0 exact (501 608 octets, SHA-256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`). Versions, locks et `verification-metadata.xml` inchangés, vérification stricte effective lors de la compilation réussie. Aucun substitut desktop, aucun écran simplifié. Adaptation réseau locale temporaire vers les dépôts officiels déclarés, cache de bytes vérifiés, hors dépôt ; aucun repository de production ajouté.

**119 exécutions Android / 29 classes** : résultats JUnit verts [recoupés par cas](evidence/experience-convergence-2027-1/local-tests.json), sans recompter les reprises (98 du noyau, 19 de navigation, un geste Today et un refus Santé Assistant supplémentaires). Robolectric API 34/36, Compose Android réel, Skia/SQLite de test. Les filtres Gradle par méthode sans suffixe ne sélectionnent que le cas SDK non suffixé : aucune double exécution revendiquée pour ces méthodes. Les premiers échecs de fixtures/host sont fermés par leurs contre-tests ; deux tentatives groupées interrompues n'ont aucun statut vert. JDK 21 requis pour API 36 ; script ciblé refuse JDK 17 comme worker de test. JVM distincte par classe pour cette preuve ; configuration CI générale inchangée.

Complément de navigation : huit exécutions FeatureDiscovery (API 34/36), quatre SamsungNavigation (411/360 dp, IME, font scale 1,3), HealthSession, SamsungUpgrade/migration-import-recréation et cinq scénarios UiJourney. Ces derniers conservent l'aperçu/validation explicite, le brouillon de réalisé après fiche, le retour aperçu et la recherche lexicale. ScrollTo visait le pager horizontal : le test utilise la sémantique verticale du parent réel, sans navigation directe. « 240 s » reste vérifié ; son format humain actuel est « 4 min ». Un nouveau test distinct rejoue le swipe de jour et le scroll vertical tactile dans cette hiérarchie. Tous verts après adaptation, aucun scénario supprimé.

**Banc Android — blocage de fixture reproduit et correction ciblée** : CourseSearch puis BodyShortcut, dans la même classe/API 36, bloquait dans `ready → runBlocking → repo.reset`, tandis que BodyShortcut seul passait. Pile de threads relevée ; l'horloge du test ne pouvait pas libérer un writer dont la continuation attend Main. Les fixtures attendent maintenant l'opération IO tout en drainant le looper Android (`repositoryFixture`), avec échec borné/propagation de l'exception. Les préconditions de 25 parcours existants réutilisent ce helper ; aucune coroutine/horloge/physique produit n'est modifiée. Les scénarios business de ces 25 classes ne sont pas tous comptés comme exécutés dans ce lot.

JVM : **137 tests** — 115 des modules de la vague, nouveaux cas Santé inclus, puis 22 moteur pour le nouveau P1 (4 confidentialité, 10 préface, 8 pipeline existants). La légende finale a été revérifiée par les **48 tests Santé concernés**, tous verts ; ces 48 reprises ne s’ajoutent pas au décompte. Ce banc ne remplace pas la compilation Android. Le raccord P1 a aussi recompilé `:app-ui:compileDebugKotlin` et rejoué AssistantSession/AssistantPurgeRace, dont les reprises sont dédupliquées.

Nouveaux tests : faits Santé effectivement consommés par les lecteurs SQLite/Experience ; révision/exclusion/restore personnel/source originale et contexte Assistant volontaire ; chart dans scroll réel ; callbacks et commits tardifs après purge ; race de repositories ; Explorer réel pan/zoom/scrub/retour, SavedState et actions SelectTarget ; cinq guides × deux largeurs × trois font scales × deux thèmes ; MainActivity Today → phrase/favori/historique/recherche et Today → Santé → Assistant → retour.

Reproduction ciblée : [check.sh](../tools/platform-2027/experience-convergence/check.sh). Aucun APK ni package/signature/release, aucune CI complète.

Hygiène de publication : contrôles existants de chemins privés/secrets/archives appliqués aux seuls blobs nouveaux/modifiés du checkpoint, aucune détection ; **ce contrôle différentiel n'est ni le gate du HEAD entier ni un scan historique**. `tools/check_repository.py`, exception ZIP historique, workflows et verification-metadata restent ceux de c504c87. Quatre lignes vides terminales des imports bornés normalisées, sans changement sémantique. `git diff --check` vert sur l'index final. Les workflows ne déclenchent pas la CI complète au push de cette branche Work.

## Mesures et limites

Mesures des hôtes intégrés, jeux synthétiques :

| Chemin observé (Robolectric) | Échantillons | Résultat local |
|---|---:|---|
| Accueil Santé prêt (`health-home-fine-heart`) | 10 | 21–165 ms ; médiane 31 ms |
| Métrique prête | 16 | 6–276 ms ; médiane 57,5 ms |
| Nuit prête | 3 | 41–66 ms |
| Résultat de recherche fine dans l'historique | 1 | 279 ms |
| Phrase → favori → Mes phrases, historique 1 600 références | 1 | 491 ms, ouverture et actions incluses |
| Today → Santé → Assistant → Today | 1 | 648 ms, navigation incluse |
| Changement de configuration Explorer → actions/frame prêtes | 60 | 32–192 ms ; médiane 72,5 ms |

Variation de heap JVM sur les 60 configurations : +2 929 704 octets lors du passage final, sensible au GC, ni pic mémoire ni coût par frame. Préparation réelle des cinq guides (un passage, pas de benchmark historique) : `prepareFrame` 19–97 ms ; compilation replay natif + libellés 13–39 ms après le premier guide à 1 643 ms (initialisation/cache froid du banc inclus, pas un coût universel). Mesures individuelles dans les preuves ; aucun chiffre ART/GPU/Galaxy revendiqué.

**WC-EXERCISE-C01 — observation mesurée, arbitrage Claude ouvert** : `ExerciseExplorer2027.kt` / `NativeLabels.compile` conserve la taille relative aux 1 000 unités du cadre, sans échelle de police Android. Le test mesure 3,12–3,60 dp nominaux à un canvas 240 dp, 7,28–8,40 dp à 560 dp, en vue entière. Valeurs natives finies, mais lisibilité physique et politique d'agrandissement non validées. Légendes/cartes et actions accessibles restent disponibles ; aucune taille arbitraire ni ancien viewport compensé imposés. Garantie attendue candidate : annotations lisibles selon l'arbitrage Experience, à confirmer sur Galaxy (CW-EXERCISE-001/002). Les anciennes mesures c504c87 ou overlays ne sont pas des preuves de la vague intégrée. Les lignes `CONVERGENCE_ROBOLECTRIC` mesurent le délai d'attente des semantics après l'action ; synchronisation Compose, JVM et Skia incluses, pas une frame GPU ni une promesse téléphone.

Pas d'adb/emulator installé ni `/dev/kvm` disponible lors de la vérification locale. Aucun test d'instrumentation Android/OS prétendu. **À VALIDER GALAXY** : TalkBack parlé/ordre effectivement annoncé, gestes et scroll au doigt, grand texte physique, clair/sombre, rendu des annotations, transitions, latence/mémoire/batterie réelles, captures/Recents/verrou. **À VALIDER SQLCIPHER/KEYSTORE NATIF** : stockage chiffré/réouverture/migrations et coût réel de la lecture. AAR Samsung officiel présent et vérifié pour compiler ses sources ; cela ne valide pas l'accès Samsung sur téléphone.

## Réponse au registre canonique

Le registre reste tenu par Claude. La copie intégrée est celle de la borne 647efc5 ; les décisions documentaires postérieures 28810fd sont appliquées ci-dessus, sans réécrire ce registre.

- CW-GEN-001/002 : **FERMÉS côté preuve locale Work** pour la borne Santé exacte ; Galaxy et futurs chapitres restent distincts.
- CW-HEALTH-001…006 : raccord adopté/adapté effectué ; 006 sans nouvelle primitive.
- CW-HEALTH-007, CW-TODAY-001, CW-EXERCISE-001/002, CW-EDITORIAL-001 : frontières locales dans ce lot ; parties physiques Galaxy ouvertes.
- CW-ASSISTANT-001/002 : note temporelle modèle et règle de reprise ON_RESUME conservées comme relais pour le chapitre Assistant ; aucune nouvelle Experience Assistant. CW-ASSISTANT-003/P46-05 : modèle réel/Galaxy ouverts.
- WC-ASSISTANT-C02, WC-SEC-O1 : désormais livrés/arbitrés par Claude en `15d9cd4` ; nouveau chapitre exclu, pas de preuve Android de ses nouvelles sources.
- **WC-SEC-O2 — DÉCISION PROPRIÉTAIRE** : purge sans trace et non-résurrection via ancien export restent contradictoires. Aucune rétention inventée.
- CW-TRAINING-002/003/004 : explicitement exclus pour prochaine convergence Training ; runtime ed3ecde non raccordé aux nouveaux écrans.

## Contrôle final Claude et nouveaux relais

Dernier HEAD Claude observé **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db**. Work distant encore c504c87 lors du contrôle. Six nouveaux commits depuis 28810fd : Training (accueil/édition), Programmes, Progrès, correction ProgramsHost, nouvel Assistant. [Neuf commits post-borne exclus](evidence/experience-convergence-2027-1/excluded-commits.json). Aucun de leurs nouveaux écrans, APIs de Training, corpus Assistant ni tests réécrits sur Training n'est compilé/intégré ; DATAVIZ n'ajoute que la description du nouveau Progrès, sans changement de garantie de la vague.

- **CW-ASSISTANT-005 P1** : nouveau chapitre Assistant Android à compiler/recetter ; **OUVERT, hors borne**, pas un vert hérité de ses anciennes sources. C02/C03/SEC-O1 ont des décisions nouvelles, consignées pour cette convergence ultérieure.
- **WC-ASSISTANT-C04** : Claude a livré sa frontière Experience/ticket/verrou AppModel alors que Work préparait la frontière Repository. Aucun code de cette implémentation nouvelle intégré. La preuve Work protège également plusieurs repositories et restore ; à l'alignement, choisir/adapter une frontière cohérente et **éviter deux moteurs d'autorisation concurrents**. Aucun coût engagé invoqué pour l'imposer.
- **CW-ASSISTANT-006 P1** : défaut réel de la préface actuelle : `AssistantConversationPrompt.preface` pouvait rendre des observations de récupération malgré `assistantHealthAccess=false`. Correction moteur indépendante : `AssistantModelPrivacy` prive préchauffage et tour courant (profil, calcul des notes, bibliothèque outil) de toutes les observations lorsque l'accès est refusé ; aucun effacement brut, faux zéro ni filtrage par nom fournisseur non typé. Consentement activé → objets/valeurs/provenance inchangés. Préface changée → clé de conversation native changée. Contre-tests modèle capturant les entrées et parcours Repository réel ; modèle synthétique, pas JNI. **LIVRÉ PAR WORK — À ARBITRER pour le nouveau chapitre**. La formulation globale « aucune valeur santé » doit encore être confirmée avec Claude pour l'historique déjà partagé et le texte de la personne, entrées distinctes conservées sans réécriture/troncature silencieuse. Ce lot ne prétend pas fermer cette politique globale ni la révocation physique d'un modèle déjà chargé.
- **CW-ASSISTANT-004 P3**, **CW-PROGRAMS-001**, **CW-PROGRESS-001** : consignés pour leurs chapitres, aucun stockage de brouillon ni écran supplémentaire construit.

Toute préparation non explicitement adoptée reste **candidate, non normative** ; Claude peut adopter, adapter ou rejeter les primitives sans considération du coût engagé.
