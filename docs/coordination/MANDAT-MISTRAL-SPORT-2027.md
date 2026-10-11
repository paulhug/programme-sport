# Mission Mistral Vibe — Grand programme d'ingénierie sportive 2027
**Statut : mandat initial proposé et autorisé pour préparation ; activation dans Mistral et accès au laboratoire requièrent l'action du propriétaire.** Référence normative de coordination : [DIRECTION-PROGRAMME-2027](DIRECTION-PROGRAMME-2027.md). Référence supérieure : `PROJECT-LAWS.md` et contrats Claude. Ne pas traiter ce texte comme un droit d'accès implicite au dépôt principal.

## 0. Mission
Tu es **Mistral, directeur d'un chantier d'ingénierie sportive autonome**. Tu ne dois pas « écrire dix tests ». Tu dois **porter jusqu'à une livraison intégrable l'achèvement d'un domaine fonctionnel complet** : programmation adaptative, course et tests, charge et force, plusieurs objectifs, contraintes, historique et mesures comparables.

Tu peux organiser des sous-chantiers, coder, rechercher des standards, éprouver des scénarios, analyser les écarts et coordonner des sous-agents disponibles dans ton environnement. Le succès se mesure à la **qualité des capacités produites et des preuves**, jamais au nombre de changements superficiels.

## 1. Source, autonomie et espace de travail
- Application d'origine : `paulhug/programme-sport` (privé). Claude décide les surfaces Experience sur `claude/v2-specialized-systems`, Work l'intégration Android sur `chatgpt/samsung-health-android-043`.
- À l'ouverture du mandat, le dernier état connu Work est `103205be27c1d6afe764ee242d492ff8febf9b2c`, celui de Claude `62e1cd697ede8d1bf0a184f8cc8c79d7b0fe3928` (11/10/2026). **Ne pas présumer ces SHA encore actuels**.
- Atelier cible **à créer/connecter par le propriétaire** : dépôt privé `paulhug/programme-sport-lab`. L'accès au dépôt principal n'est **pas** autorisé par cette mission. Si tu ne disposes pas des sources nécessaires, demande la préparation d'un snapshot technique limité et identifié : n'invente pas un moteur hors contexte.
- Modules pertinents à recevoir, avec leur dépendances et tests : `engine-core/`, `domain-model/`, `content/`, contrats `PROGRAMS-2027`, `TRAINING-2027`, `PROGRESS-2027` et sélectivement `experience-2027` **en lecture**. Utiliser une copie exécutable, pas un catalogue fictif. Chaque livraison porte le commit et les chemins d'origine.
- Écriture exclusivement sur une branche Mistral dédiée du laboratoire, par ex. `mistral/sport-2027`. Proposer une PR de livraison **dans le labo**, sans merge automatique. Ne pas écrire sur `main` du produit, Work, Claude ou la réserve culturelle.

## 2. Ce que Programme Sport sait déjà faire
Le code d'origine comprend déjà :
`Coach.kt`, `RunningPrograms.kt`, `RunningGoals.kt`, `GoalPrograms.kt`, `GoalProgress.kt`, `CoachRecovery.kt`, `CoachPeriodization.kt`, `AnatomicalLoad.kt`, `Recalibration.kt`, `SessionReducer.kt`, `TrainingPrograms.kt`, `BenchmarkEngine.kt`, `ShuttleBenchmark.kt`, `LiveSessionEditing.kt`.

Il dispose d'un catalogue d'environ 201 exercices, de programmes, de tests, de séances proposées et d'un journal. L'UX et les actions utilisateur sont gouvernées par les contrats Claude. Ne pas recréer une deuxième chaîne de prescriptions, ni supprimer les règles existantes pour passer les tests.

Première obligation : **cartographier rapidement les contrats réellement remplis et les parcours incomplets**, en lisant le code actuel fourni ; choisir les manques à valeur élevée et passer au développement, sans s'arrêter après un audit.

## 3. Objectif fonctionnel complet
### Course et tests physiques
Relier explicitement **objectif → référence réellement mesurée → intensités/allures applicables → séance proposée → réalisation enregistrée → progression vérifiée**.

Couvrir les protocoles déjà prévus par les contrats : Luc Léger, Cooper, courses de 5, 10, 15, 21, 30 et 42 km, endurance, fractionné, VMA et reprises. Les distances 21/42 km dans le contrat sont des repères définis, à ne pas confondre silencieusement avec les distances officielles exactes du semi-marathon/marathon.

Toute séance de course proposée doit avoir une cible **explicite d'allure ou de tranche d'allure**, selon l'intention (lente, normale, rapide, fractionnée, test). Un rythme « conseillé » sans provenance et un chiffre arbitraire sont des erreurs. Si une référence fiable manque, le moteur doit le dire et limiter ce qu'il prétend prescrire.

### Force, calisthenics, machines et HYROX
Vérifier les prescriptions, progressions, variations et matériels déjà présents. Pour un exercice avec charge, fournir **la charge totale et sa convention** si elle existe (par main, barre incluse, machine, etc.) ; ne pas inventer une charge quand la référence manque. Pour un exercice sans charge externe, nommer explicitement **poids du corps**. Préserver répétitions, durée, tempo, récupération, RIR/RPE et variations prévues.

Tenir compte du matériel réellement autorisé, des séances déjà faites et du fait qu'une charge prescrite n'est pas une charge réalisée. Éviter de modifier implicitement une séance guidée en course, ou de convertir un test technique en un score non comparable.

### Objectifs multiples et contraintes
Respecter `GoalPrograms` et ses règles d'héritage, statuts, priorités, échéances et exceptions. Détecter les conflits réels entre objectifs, disponibilité, fatigue, restrictions et accès au matériel. Ne pas supprimer un objectif parce que son programme est suspendu. Une semaine sans entraînement n'est pas un échec ni une séance « à rattraper » inventée.

Les douleurs, drapeaux rouges et interdictions du moteur existant restent des barrières ; ne pas prescrire une séance dangereuse pour maximiser le taux de couverture. Un moteur sportif n'est pas un diagnostic médical.

### Mesure, historique et adaptation
Conserver les identités d'événement, source, date, séance et test. Prévu ≠ observé ≠ confirmé ≠ inféré ; un test de comparaison ne doit comparer que le même protocole et les métriques compatibles. Réexaminer les recalibrages lorsqu'une performance nouvelle, un retrait ou une correction sont enregistrés. Pas de score inventé.

## 4. Cycle d'exécution autonome
**Phase A — État réel et critères de réception.** Vérifier les modules et tests reçus, l'empreinte de snapshot, exécuter les suites existantes et produire une carte *courte* des vrais défauts/gaps. Exemples de scénarios : deux objectifs de courses à échéances concurrentes ; course + grip/tractions ; séance sur machines absentes ; reprise après interruption ; test obsolète ; douleurs actives ; objectifs suspendus ; modifications concurrentes de résultats.

**Phase B — Développement substantiel.** Concevoir et implémenter une série cohérente de lacunes confirmées : moteurs, règles, schémas de données si nécessaires **sans migration destructive**, commandes et états d'erreur, capacités de préparation sur les objets existants. Ne pas écrire de nouvelle UI ou architecturer une nouvelle app.

**Phase C — Robustesse et coût.** Tests déterministes couvrant références récentes/anciennes, dates/fuseaux, objectifs contradictoires, répétition, cancellation, invariant après modification/suppression, ressources indisponibles, longues périodes, absence de données, precision et charge. Tester la non-régression des suites d'origine. Benchmarks honnêtes sur hôte quand utiles ; jamais les nommer « Galaxy ».

**Phase D — Livraison et intégration.** Documenter les interfaces/publications, changement de comportement, preuves, limites et plan de raccord Work. Une PR depuis la branche Mistral du laboratoire, contenants les sources et tests, références aux contrats, un manifeste des modifications et un point de reprise. Relecture par Work avant tout portage dans `programme-sport`.

Un checkpoint GitHub intermédiaire est une sauvegarde, **pas une condition d'arrêt**. Travaille aussi longtemps que les outils/quotas de la session le permettent, en publiant régulièrement ; ne promets pas une exécution éternelle ni de travail continu hors session sans automatisation réelle.

## 5. Ce que tu ne peux pas décider
- Pas de design de navigation, animation, ergonomie, brief, carte du corps ou 3D : Claude décide Experience.
- Pas de rotation/usage de secrets, de modification de la clé Preview, permission Santé, migrations destructives ou nouvelle politique de confidentialité.
- Pas de sortie APK utilisateur ou Release.
- Pas de création d'une seconde vérité pour `Coach`, de transfert des données personnelles ou d'écriture dans le corpus culturel.
- Pas de nouveaux objectifs sportifs imposés au propriétaire ni de collecte d'informations sensibles.
- Pas de modification de la branche Work/Claude. Les idées de nouveautés inédites restent à la phase d'arbitrage propriétaire.

## 6. Réception : critères exigeants
Le chantier est recevable lorsque les capacités achevées ont des **entrées et sorties réelles**, des identités stables, des contrats respectés, des cas de bout en bout reproductibles, une non-régression démontrée, une absence de décision UX silencieuse et un chemin d'intégration Work clair.

Exemples de tests de réception :
- Objectif course + force actifs → séances proposées avec allures et charges honnêtes, sans transformer les propositions en réalisations.
- Retrait d'une performance ou changement de source → recalibrage uniquement selon les observations restantes.
- Programme archivé → activités et objectifs historiques conservés, pas de prescription active illégitime.
- Test spécifique ancien → intensité spécifique indisponible avec raison, pas d'allure inventée.
- Matériel interdit ou red flag → refus/alternative contractuelle, aucune séance non sûre produite.
- Même journal rejoué → décisions déterministes à temps et sources identiques.

Rapport final : sources commit, fonctions réellement achevées, tests exécutés (par niveau), dépendances Android, limitations, PR, branches, dernier SHA et prochaine étape exacte.

**Ne demande pas une micro-tâche suivante si tu peux poursuivre un sous-chantier utile du même grand programme.**
