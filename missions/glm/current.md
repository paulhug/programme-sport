# PROGRAMME SPORT 2027 — GLM Coding Lite Cloud
État : ACTIVE

## Mission pilote de développement réel — P10 C-18 : Chapitres sur cinq ans

Tu es GLM-5.3 dans OpenCode sur un runner Linux isolé. Tu as le droit de lire le dépôt et d'éditer les seuls fichiers de production/test autorisés ci-dessous. Tu n'as pas de Shell : le runner effectuera les tests après tes modifications. Produis une amélioration de code réelle et contrôlable, pas une analyse seule.

### Origine, autorité et frontières
- Dépôt privé : `paulhug/programme-sport`.
- Source verrouillée : branche `codex/integration-experience-190-20261027`, commit `21e629feeecd71e37036f60b94690ab37b106e4e`. NE PAS partir de `main`.
- Direction : `docs/DIRECTION-CLAUDE.md`, `docs/CHAPITRES-GALERIE-COUP-D-OEIL-P10.md` §2, §3, §5, §7 C-18 ; `docs/PLANS-INSTRUMENT-VIVANT.md`.
- C3 dans PR #239 (Codex), Outdoor dans #241 (Codex), entraînement confié à MiniMax. Aucun de ces chantiers ne doit être repris.
- C0/C1/C5 documentaires, M4 PROPOSED et C2 CLOSED. Aucune activation, aucun nouveau programme.
- Aucun accès à des données personnelles : données synthétiques uniquement.

### Code à inspecter en priorité
- `experience-2027/src/main/kotlin/com/programmesport/experience/chapters/Chapters.kt`
- `experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ChaptersTest.kt`
- Pour contexte lecture seulement : `app-ui/src/main/kotlin/com/programmesport/adaptive/Chapters2027.kt` et `engine-core/src/main/kotlin/com/programmesport/JournalNovelties.kt`, ainsi que `SelfWorld` et `DigitalBody`.

### Objectif principal

Améliorer la lecture `Chapters.book(SelfWorld)` lorsque le journal contient cinq années de pratique (environ 2 000 activités, 300 séances guidées closes ou plus, résultats de tests, séries et moments) :

1. Préserver intégralement les faits, la provenance, les dates locales et les mois vides, sans inventer d'activité.
2. Préserver les règles existantes de première fois, record, reprise, pause et régularité ; ne pas requalifier une charge ou un test sans preuve comparable.
3. Réduire les rescans inutiles des mêmes activités, moments et séances à chaque mois/année, si l'analyse du code montre ce coût ; regrouper les données par période avec une seule préparation réutilisable plutôt qu'un recalcul par chapitre.
4. Conserver la définition exacte des durées inconnues : `null` reste inconnu ; zéro n'est pas une mesure.
5. Respecter le fuseau `SelfWorld`, les bords de mois/année, le changement d'heure et les dates proches de minuit.
6. Garantir que `shareFr` n'expose jamais la sollicitation corporelle estimée, la santé, la douleur ni les notes ; ne pas toucher à l'interface de partage.
7. Préserver `Chapters.month`, `weeks`, `periods`, `moments`, `memories` et les signatures avec leurs contrats publics.
8. Ne pas ajouter de cache persistant, de nouvelle permission ni modifier les lecteurs Santé.

### Tests à ajouter et à rendre robustes

Ajouter des cas JVM purs `ChaptersTest` ou de nouvelles classes de test dans le même package :

- cinq ans / 2 000 activités synthétiques, 300+ signatures, plusieurs sports, nombreuses séances et séries ;
- mois vides et longue pause, puis reprise ;
- changement d'année, heures d'été/hiver, valeurs temporelles près des limites ;
- doublons non qualifiés et ordre stable des faits lorsqu'il importe ;
- records strictement meilleurs, premier repère jamais « record battu » ;
- unités et charges d'exercices distinctes, sans comparaison nouvelle inventée ;
- tests non conformes au protocole exclus des records ;
- changement des faits entraînant un recalcul sans fuite d'un état précédent ;
- partage `shareFr` privé même après optimisation ;
- comparaison déterministe avant/après pour les cas normatifs existants.

Réaliser un benchmark reproductible **informatif**, avec au moins une lecture froide et des lectures répétées, sur la même JVM avec fixture déterministe. Documenter les tailles et l'environnement dans les résultats de test ou un commentaire de test exploitable. Ne pas mettre de seuil temporel fragile qui provoquerait des échecs CI. La cible documentaire est 250 ms sur S21+, mais aucun benchmark Linux n'autorise à déclarer cette cible physique atteinte ; le défilement 60 FPS dépend de l'UI et reste hors portée de ce pilote.

### Périmètre exact des écritures

Seuls les chemins suivants sont permis :
`experience-2027/src/main/kotlin/com/programmesport/experience/chapters/`
`experience-2027/src/test/kotlin/com/programmesport/experience/chapters/`

Tout autre fichier est strictement en lecture seule. Ne modifie notamment pas `.github`, Gradle, AGENTS, PROJECT-LAWS, les registres de Claude, `main`, app-ui, P8, SQLCipher, Keystore, les archives ou les consentements. Le runner rejettera automatiquement les modifications hors périmètre.

### Méthode autonome

- Lis d'abord les deux fichiers principaux et les contrats de P10.
- Identifie un vrai point d'amélioration, surtout le coût combiné des découpes mensuelles/annuelles et de l'accès au journal.
- Implémente un refactor conservateur qui conserve les résultats pour les fixtures existantes.
- Ajoute des tests discriminants, y compris à fort volume.
- Si un point nécessite l'autorisation de Claude, conserve le comportement existant et explique l'incertitude plutôt que d'inventer une décision.
- Ne t'arrête pas à un diagnostic. Termine par du code et des tests que GitHub pourra exécuter.

### Livraison et niveau de preuve

Tu n'as aucune autorisation GitHub en écriture : ne tente ni push, ni PR, ni installation de plugin de terminal. Les modifications locales seront recueillies en `proposed.patch` par le runner ; puis la suite complète `:experience-2027:test` sera exécutée **sans clé du modèle**. Le patch, la réponse et le journal des tests seront conservés comme artefact privé de workflow.

Dans ta réponse finale, indique brièvement les fichiers modifiés, la cause des changements, les invariants préservés, les tests ajoutés et ce qui reste non démontré. Ne prétends jamais que les tests ont réussi avant le résultat effectif du runner.

**But : première livraison GLM avec un vrai diff Kotlin, des tests et un rapport de validation consultables à distance, sur un périmètre utile à Programme Sport 2027.**
