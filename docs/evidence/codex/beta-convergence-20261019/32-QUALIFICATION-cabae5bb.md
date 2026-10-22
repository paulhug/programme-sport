# Jalon fonctionnel reçu — batteries et convergence P0

**Code testé : `cabae5bb0069af4a3ddb1d4f477b86ad530c1a1f`.**
Run https://github.com/paulhug/programme-sport/actions/runs/39285873445 ; job 118171569850, journaux terminés du 19 octobre 2026, fin des tests à 16:41 UTC. CI interne Codex, pas qualification indépendante attribuée à Oki.

## Travail livré et contrats

Mandat : achever les capacités existantes sur #112, préserver architectures/données/Experience et obtenir une vraie compilation puis des parcours ciblés et des régressions. Réceptions sélectives #132/#134/#135/#136 (P0 Oki), #131 (cohérence Coach/Planning), #130 (dominance routière Trail), #133 (batteries typées), composants batteries Claude de `4a091c2d7e250d2687ce0ac4dd3c5fd567dbade2`. Pas de fusion des branches sources. SHA donneurs, fichiers et adaptations dans `provenance.json`, preuves 28/29/31 ; aucun résultat des donneurs attribué au nouvel arbre.

Parcours batteries effectif : Programmes → carte choisie ou composition Claude → préparation existante / première prise de repères → mesure canonique et lien de batterie transactionnels → bilan, correction, détail Progrès et retour. Interruptions, restauration, tombstones, concurrence et Undo sans résultat fictif. Le contexte facultatif des anciennes tentatives reste absent, les payloads sans batterie ne gagnent pas de champ null. Aucun second moteur/journal.

Principaux fichiers de raccord : `BatteryJournalBinding.kt`, `AssessmentBatteryScreen.kt`, `Battery2027.kt`, `Batteries.kt`, `BatteryForm.kt`, `BatteryInput.kt`, `BenchmarkScreens.kt`, `MainActivity.kt`, `LocalStore.kt`, `BenchmarkModel.kt`, `Programs2027.kt`, `Progress2027.kt` ; inventaire exact dans preuve 29 et provenance. Contrat reçu : `docs/contracts/ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md`. Garanties du parcours de première évaluation préservées par fragments épinglés ; moteur, évaluation et journal existants réutilisés.

Derniers correctifs : golden historique comparé exactement hors six demandes null/EASY en pause de #131 (six refus exacts comptés, snapshot gzip intact) ; note de durée sans lecture explicitement inconnue/absente, vraie lecture de montée et absence explicite sans récupération de l'ancien nombre. Détails/preuves de rouge antérieur dans le checkpoint 31. Aucun test ignoré, désactivé ou valeur métier effacée.

## Exécutions réelles du SHA

| Contrôle | Résultat |
|---|---|
| Compilation stricte app et tous tests hôtes | Réussie, 6 min 58 s |
| Moteurs/Experience ciblés | Réussis, 1 min 29 s |
| App-ui ciblé, dont vrais hôtes Compose/Room | Réussi, 1 min 30 s |
| Régression domain-model/content/engine-core/experience/data-local | Réussie, 1 min 7 s |
| Synthèse des XML finaux | **2 145 cas distincts / 266 classes, 0 échec, 0 erreur, 0 ignoré** |
| Nouveaux cas batteries | **17/17** : 6 binding JVM, 7 Room/Robolectric, 4 Compose/Robolectric |
| Golden matrice historique | 1/1, ensemble de scénarios exact, six exceptions de pause seulement |
| OutdoorRouteTest | 10/10, dont nouvelle contre-épreuve de durée |
| Notification, coût 20 000 cartes | 107,755997 ms, borne 2 000 ms intacte |

Les 162 ciblés sont verts ; ils sont partiellement réexécutés par le gate transversal. La synthèse XML ne les double pas. Détail par classe : `32-RESULTATS-cabae5bb.json`. Commandes exactes des compilations/tests et contrôles de chaîne : `.github/workflows/codex-beta-qualification.yml` **au SHA testé** ; strict, sans remplacement de dépendances. Les 35 tests Python locaux de supply chain/déclencheurs/références et l'assemblage/provenance/72 CV ont aussi passé avant publication de cabae5bb ; ce sont des contrôles d'outillage, pas Android.

## Limites, dépendances et suite

Ce jalon est compilable et reçu sur hôte. **Pas une bêta Galaxy prête.** Pas de gate complet de tous les tests app-ui, ni compilation/exécution instrumentée, SQLCipher sous ART, SDK Samsung privé ou recette physique. Les anciens échecs app-ui hors sélection ne sont pas déclarés résolus. Local Gradle reste bloqué par cache incomplet/HTTP 403 : aucune nouvelle installation répétée ni vérification affaiblie ; la preuve Android provient de GitHub Actions.

Les 72 CV restent suivis sans verdict global de complétude. Dans le contrat batteries, date historique de reprise et ligne de batterie en cours dans Aujourd'hui restent à raccorder ; `Batteries.todayLineFr` existe mais n'est pas appelée par l'hôte Today. Les parcours déjà testés depuis Programmes/Progrès ne valent pas couverture de ces deux compléments. GPS apparemment décalé et tuiles lentes/figées restent des défauts physiques ouverts ; #138 lu à `ee6badec`, non reçu, diagnostic non assimilé à une réparation Galaxy.

Vérification finale des donneurs : #131 `94f68897`, #133 `c9000463`, #130 `39babc10` inchangés. Claude a avancé à **`dabe4ec655cea975d9e5e496c67b638244375ab7`** : contrat L-CL-29 et patch ciblé lus, **pas encore intégrés**. Trois constats SessionSwitch réels (matériel de l'Assistant, refus de départ conservant l'aperçu, boucle de durée refusée), présentation planning multi-objectifs typée et cohérence de sortie/notification constituent la prochaine réception. L'ancien parcours complet est retiré par Claude : ne pas le recopier. CW-ENGINES-003 (durée mobilité annoncée 16 min puis refusée) doit être corrigé/testé dans le moteur ; la garde UI seule ne le résout pas.

**Prochaine action concrète :** réception sélective L-CL-29 sur ce socle, avec ses contre-épreuves rouges/vertes et résolution ciblée de CW-ENGINES-003 ; poursuivre les raccords CV déjà engagés puis qualification élargie. Oki conserve sa réception indépendante du SHA exact, sans répéter ses anciens runs. Aucun APK utilisateur, clé, signature, permission, dépendance, secret, Release ou fusion Samsung/main.

Le commit publiant ce reçu final ne modifie que la documentation et les preuves. Le SHA de code effectivement compilé/testé reste cabae5bb ; l'identité de l'arbre des fichiers hors documentation est vérifiée avant publication, sans attribuer une nouvelle exécution Gradle au commit documentaire.
