# Codex — convergence Android Sport / Outdoor / Experience

18 octobre 2026. **Livraison de code à qualifier, PR brouillon. Ni compilation Kotlin ni test Android exécuté sur ce lot dans l'environnement Codex. Non intégrable sans réserve : défaut DST du planning à recevoir de Mistral et qualification croisée encore nécessaires.** Le SHA complet est indiqué dans la PR ; ce checkpoint appartient au même commit.

## Mission et bases vérifiées

Branche exclusive `codex/convergence-android-sport54-experience-20261018`, créée depuis le HEAD Outdoor livré `7552d2ec61b8ba851105f6d80755614846ae4bc5`. Comparaison avec `318cb3eeacc795ffaacbeafee3f8141271193fba` : changements uniquement dans `docs/`. Le reçu et le checkpoint confirment la passation, le statut brouillon n'a pas été utilisé comme motif d'attente. Les 8/8 instrumentés de Grok restent une preuve de **318cb3ee**, pas de ce futur HEAD.

Sport #105 corrigé séparément, HEAD **f10768ff7a8e52c1b23619de09662fc773fc1910**, à requalifier. Les corrections portent sur les smart casts intermodules, trois provenances synthétiques manquantes et `movedTo.startAt`. Le diagnostic Grok 62f0458e (90 JVM et 4/5 natifs) ne qualifie aucun commit Codex. Requalification demandée dans #105.

Le code Sport est reporté sélectivement ; aucun commit ou dossier de preuve de #101 n'est recopié. `Model.kt` est fusionné par champs : `guidanceVibration` conservé, `timeZoneId` ajouté en fin de constructeur ; préférences vocales et catégories d'annonces optionnelles avec défauts compatibles. Base Work revérifiée : `f7602b1ae0a0705beafe95e2b8e7e75894ad93c7`. Aucune branche d'un autre agent modifiée.

Sources reçues : laboratoire Sport #22 `4244cb15b109b0a95ba6b8c057306daa0bf1ed32` ; Experience formalisée L-CL-25 **abb08de0f36db288fe294b619f183f30ed66c3e2**. Le HEAD Claude vivant vérifié `ee1e2e3b32b8bbaeeaa90487e6a9d1cc6f2de6d5` sert à lire le contrat actif `CONVERGENCE-EXPERIENCE-20261018.md`, copié pour audit dans `CONTRAT-CLAUDE-LU.md`. Il n'est pas importé en bloc.

## Raccords développés

- **Coach et séance** : l'écran Coach lit la trajectoire via SportDirector. Le planning utilise le même Coach et la même séance à la demande ; le départ relit le journal et la prescription, refuse une opération périmée ou un autre jour, puis utilise SessionReducer, Repository.start et le service de séance existant. Aucun second Coach, journal ou moteur de séance.
- **Planning réel** : entrée « Planning et cours » depuis Coach ; agenda Claude de 14 jours, formulaires ajout/modification et déplacement, annulation/rétablissement datés, suspension/reprise/arrêt confirmé, reçus après transaction, annulation par correction du journal. Prévu / Proposé / Fait restent distincts. Les ajouts sur plusieurs jours sont atomiques ; une édition périmée est refusée. Le fuseau est explicite, sans écraser les préférences Outdoor.
- **Batteries** : entrée depuis Tests. Création confirmée d'une batterie Luc Léger / tractions / gainage, procédures et blocages du moteur, accès aux véritables préparations et résultats Benchmark, association volontaire de mesures canoniques, interruption/reprise/fin, corrections relues sans copie de mesure. Retirer le regroupement conserve les résultats. Une épreuve manquante ne devient ni zéro ni échec.
- **Guidage Experience** : composants de bandeaux L-CL-25 raccordés au runtime Grok et à la carte MapLibre conservée. Le démarrage affiche la carte de sortie, pas un nouveau moteur. Les gestes vont au runtime existant ; une pause de guidage n'arrête pas l'enregistrement. Voix, vibration, virages et étapes sont persistés par fusion dans les réglages courants. Voix indisponible explicitement annoncée. Le panneau Grok est conservé comme banc, non monté par les raccords produit. Les étapes/pauses du parcours restent accessibles dans une feuille utilisant le stockage existant.
- **Illustrations** : 54 admissions supplémentaires du SHA formalisé. Les 80 admissions L-CL-24, leur registre, leur fichier de verrou et leurs poses restent inchangés octet pour octet. Admissions additionnelles et verrou séparés ; vérification globale qu'aucune pose n'échappe aux deux verrous. Résultat courant 134 AUTHORED / 5 GUIDE / 21 LEGACY / 41 NONE pour les 201 historiques ; le crawl reste une déclaration séparée sans image. Aucun verdict inventé, aucune empreinte régénérée.

## Corrections P1 et contrats

- **CV-JOURNAL-4 / CW-CODEX-004** : cause source démontrée dans ActivityForm, qui reconstruisait l'activité et ajoutait une provenance après arrondi. Nouveau helper de fusion `old.copy` : seuls les champs dont le texte a changé remplacent leurs valeurs. Note seule : durée active, continuité, secondes/mètres précis, fuseau et provenances intacts. Formulaire inchangé : « Enregistrer » désactivé, raison « Aucune modification », aucun appel au writer. Trois tests purs et deux tests du vrai formulaire écrits, non exécutés ici.
- **Distance sans durée** : EnduranceProgress conserve le record de distance historique indépendant, sans inventer d'allure. Les conflits, sources Outdoor non qualifiées et périodes sans données restent exclus.
- **Catalogue historique/courant** : compteur 202 explicite avec les 201 historiques et unicité du crawl. L'inventaire pédagogique autorise uniquement l'absence d'image déclarée du crawl et vérifie ses consignes écrites ; les anciennes planches conservent tous leurs contrôles.
- **Réglages** : lecture des anciens JSON, sérialisation/restauration des préférences communes, fusion planning/guidage testées par scénarios écrits, dont un test natif du dépôt. Pas de remplacement destructeur de schéma.
- Types et stockage de Sport #105 conservés ; détail reçu dans `CONTRAT-STOCKAGE-RECU.md`. Ajouts de convergence : `replaceSportEngagements` (transaction + comparaison de la liste attendue), `observeSportSnapshots` (têtes incluant tombstones), `updateGuidanceSettings` (fusion des seuls champs concernés).

## Blocages et limites connus

1. **DST Sport 53** : défaut démontré de la formule de conversion locale du donneur : 18:00 devient 17:00 à l'automne et 19:00 au printemps. Contre-épreuve Java réellement exécutée, source et sortie dans `contre-epreuves/`. Le moteur n'est pas réécrit par Codex : relais exact dans `RELAIS-MISTRAL.md`. L'adaptateur refuse une projection incohérente plutôt qu'afficher une heure fausse ; la réception du planning reste bloquée pour ces cas. Aucune correction automatique de l'horaire persisté.
2. **Qualification** : compilation et tous les tests Kotlin/Compose/ART restent à exécuter sur ce SHA. L'environnement géré ne permet que corretto.aws ; absence constatée des artefacts kotlin-stdlib 2.4.20 et kotlinx-serialization-json 1.9.0 dans le cache. Aucun nouvel essai Maven ni installation. Le log hors ligne de #105 documente le blocage précédent, il n'est pas présenté comme une compilation de ce lot.
3. **Quatorze hérités** : attribution et état du diagnostic dans `ANOMALIES-HERITEES.md`. Aucune suppression, aucun ignore ni test artificiellement vert. Huit causes restent à isoler. Les corrections proposées ne sont pas annoncées réussies.
4. **Guidage** : son d'alerte supplémentaire indisponible et interrupteur désactivé avec raison explicite ; voix/vibration et leurs préférences sont réelles. Le ressenti en poche, la voix française réelle et les modes système sur Galaxy restent ouverts. Reprise du guidage après mort : geste volontaire conservé ; pause/reprise de la nouvelle surface doit être requalifiée.
5. **Réception des suites laboratoire** : #24 libre-course `e6723468d2a4f09cd6f97594fe8530c761b0877b` et #25 longs GPX `40a80c39f6ce48f9a46b7b3372a29f3039979408` revérifiés, contrats lus. Non importés aveuglément. #24 demande la contre-épreuve de provenance/correction indiquée au relais. #25 est un port P2 utile aux longs voyages : il dépend de la relecture GPX, de la conservation des ruptures et de la frontière de densité ; recevoir son adaptateur après qualification de cette convergence, en conservant GpxImport/RecordedGpx/ActivityRecorder et le contrôleur existants. La préparation #23 reste séparée, aucun second calculateur ajouté.
6. Finition Experience P2 du backlog Claude et parcours directs vers la fiche canonique à poursuivre ; pas de réécriture esthétique des 72 points. Les composants reçus sont fonctionnels mais ne valent pas adoption visuelle nouvelle ni recette utilisateur.

## Contrôles réellement exécutés

Résultats bruts : `CONTROLES.txt`. Contrôles du journal et de la couverture graphique réussis ; **6 + 7 = 13 tests Python exécutés et réussis** ; contrôle de convergence statique et `git diff --cached --check` réussis. Java 17 exécute `PlanningDst.java` et observe les deux décalages attendus. Ce programme reproduit la formule, pas l'ensemble du moteur Kotlin.

`verifier_convergence.py` vérifie les 54 Git blob SHA des poses contre la source admise, les 80 poses historiques, registre et verrou inchangés, les comptes, les nouveaux defaults, l'absence du panneau de banc dans les raccords produit, le manifeste, settings.gradle, les empreintes et verrous de dépendances inchangés. Ce sont des contrôles statiques, pas des preuves de compilation ni de gestes Android.

Aucun test Kotlin écrit/compilé n'est présenté comme exécuté. Aucun Robolectric, ART, CI ou Galaxy nouveau revendiqué par Codex.

## Qualification et reprise

Commandes ciblées dans `QUALIFICATION.md`, matrice des six chaînes dans `CHAINES-A-F.md`. Grok Bot reçoit le SHA exact publié, travaille sur sa branche indépendante et publie compilations, XML, instrumentation et corrections démontrées. La PR reste brouillon tant que le code n'est pas qualifié et le défaut d'heure locale non reçu. Après réception Mistral, intégrer sélectivement son correctif et requalifier le nouveau HEAD.

Relais Experience : Claude peut retrouver les deux bandeaux, les feuilles de planning et batteries dans app-ui ; les modèles de présentation et les intentions reçus restent dans experience-2027. Examiner notamment l'accès Coach → planning, Tests → batteries, le passage à la carte au lancement du guidage et les états d'erreur/DST. Les rendus synthétiques et captures éventuels de sa branche ne sont pas des captures du présent HEAD.

**Aucune fusion, APK utilisateur, version, signature, clé, permission nouvelle, migration destructrice ou Release.** La direction peut contrôler le code et ses limites sur la PR ; une nouvelle grosse bêta n'est pas demandée à ce stade.
