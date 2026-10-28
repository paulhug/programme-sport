# Candidate centrale — code `ced98101`

Une seule ligne : PR #209, cible `integration/experience-2027@b940c1b9`.
Code qualifié : `ced98101f7aedcb3f6e0238e802745c0a804ece4` ; les commits ultérieurs de preuves ne changent pas ce code. Claude reste à `9e118f18`, sans modification.

## Fonctions reçues et raccordées

| Lot | Réception effective |
|---|---|
| #214 déjà reçu | Publication durable pause/reprise conservée lors de la conciliation AppModel ; pas de reprise du correctif ancien. |
| #216 `7a293130` | Delta de raccord Atlas uniquement, au-dessus des moteurs #210/#213 existants : analyse publiée, sélection explicite, route canonique et provenance. |
| #218 `b6378821` | Deux widgets RemoteViews alimentés par Glance, notification existante, aperçu et partage PNG par FileProvider temporaire. Aucune permission produit sensible ajoutée. |
| #215 `d5fb952a` | Delta depuis P8-C : fenêtres temporelles du cache, invalidation RegionalMap, confiance et conclusions prudentes dans « Ce que je sais », avec liens de preuves et révisions. Aucune adoption autonome. |
| #217 `98d6530d` | Farmer et db_step_up seulement ; union avec les deux machines et les sept guides historiques. Onze guides complets, 191 fiches essentielles et une entrée catalogue : 203 identités disjointes. |

Bear_crawl et hanging_knee ne sont pas admis : leurs planches ne lèvent pas les réserves de fidélité. Burpee, split et box_jump restent candidats. Registres historiques, empreintes, seuils du gréement et assertions de fidélité conservés.

## Défauts reproduits puis corrigés

- Une restauration ancienne pouvait perdre une correction locale, rétablir le consentement Santé révoqué ou supprimer le journal lors de l'import d'une archive distincte. Trois reproductions rouges sont conservées dans `backup-before-fix.json`. La restauration vérifie maintenant les têtes et le journal fusionné avant la transaction ; elle ajoute les faits sans écraser les versions locales plus récentes. Suppressions et conflits restent contrôlés ; format, chiffrement et schéma inchangés.
- Les saisies manuelles canoniques portent des références brutes de transport ; elles étaient assimilées à tort à des données Santé et exclues de P8. Le raccord prouve l'origine manuelle dans le journal avant de nettoyer uniquement la copie d'analyse. Les corrections de date restent reconnues ; données Santé et origines inconnues restent refusées. Aucune mutation du journal ni autorisation implicite.
- Les anciens parcours d'objectifs ne confirmaient pas l'aperçu P4. Ils parcourent maintenant aperçu, absence de mutation, confirmation, reçu et fermeture ; la carte terminée possède une fermeture explicite. L'annulation canonique reste testée.

## Ambitions utiles

Les annonces françaises locales existantes sont conservées. La saisie rapide « 8 à 60 » prépare un SetDraft et affiche la convention de charge ; seul le bouton de validation habituel écrit. Aucun microphone ni service distant. Le repos respiratoire utilise une impulsion au changement de phase avec les réglages existants, sans rattrapage au retour au premier plan.

Pas d'infrastructure Wear disponible : [contrat exact et limites](../../contracts/CANDIDATE-ABSENCE-20261027.md), sans prétendre livrer un compagnon. Revue hebdomadaire automatique et rejeu annuel différés.

## Qualification JVM / Robolectric

Campagne complète significative au code ci-dessus, Gradle en vérification stricte, succès en 27 min 22 s :

| Module | Tests | Échecs | Erreurs | Ignorés |
|---|---:|---:|---:|---:|
| app-ui | 1 642 | 0 | 0 | 0 |
| experience-2027 | 447 | 0 | 0 | 0 |

Compilation `:app-ui:compileDebugAndroidTestKotlin` réussie dans la même commande. [Reçu intégral par suite et empreinte XML](full-candidate-ced98101.json).

La référence précédente app-ui était de 1 624 tests et douze échecs ; elle reste conservée dans `full-app-ui-93b2371d-baseline.json`. Les compteurs ciblés de réception se recoupent avec cette campagne : ne pas les additionner. Les 1 779 tests moteur annoncés par l'auteur de P8-D restent une preuve fournisseur distincte ; les 51 tests moteur ciblés exécutés ici sont documentés dans la réception.

## Android natif — qualification par parcours

Cinq identités de tests ont des preuves de réussite sur API 34 / x86_64 / KVM, réparties sur trois passages ciblés. Il ne s'agit **pas** d'une campagne mélangée terminée au dernier SHA. Les sources produit et les dépendances sont identiques à `ced98101` ; seuls tests, harnais et preuves changent. Les octets des APK diffèrent notamment par le SHA source généré et les métadonnées de build : [comparaison des sources suivies](production-source-equivalence.json).

| Parcours réel | SHA / run | Preuve |
|---|---|---|
| Pause/reprise → séries → notification → recréation → bilan | `ced98101` / 40602288517 | Cas terminé avec succès ; passage global ultérieurement incomplet |
| MainActivity, navigation, bibliothèque, Corps/Chapitres, 29 captures dont sombre/200 % | `ced98101` / 40602288517 | Cas terminé avec succès ; passage global ultérieurement incomplet |
| Six transferts de la même MapView entre planificateur et sortie, caméra conservée | `5da3ec45` / 40606243320 | Invocation complète, zéro échec et ignoré |
| Restauration aquatique et documents Outdoor, sans duplication | `5da3ec45` / 40606243320 | Invocation complète, zéro échec et ignoré |
| Deux widgets natifs → Jour → chapitre → aperçu PNG → sélecteur Android → annulation → retour/recréation | `73a52bf1` / 40609211249 | Invocation complète, zéro échec et ignoré ; fichier effacé et journal exactement inchangé |

[Reçu consolidé avec les identités exactes et chemins des preuves](integrated-native-receipt.json). Le dernier [run est vert](https://github.com/paulhug/programme-sport/actions/runs/40609211249) et ne rejoue que le partage auparavant inachevé. Le widget est posé dans un vrai AppWidgetHost de laboratoire ; aucun lanceur Samsung physique n'est certifié. Le sélecteur Android est ouvert puis annulé, sans sélectionner de destinataire externe.

Les deux échecs de test du partage étaient des attentes de recette incorrectes : durée attendue dans le compteur d'activités, puis recherche d'un bouton avant composition de sa ligne LazyColumn. Le test parcourt maintenant la vraie liste et conserve ses assertions ; le contrôle de non-écriture couvre tout le partage. Le blocage de carte du premier passage mélangé ne se reproduit pas isolément ; aucune correction de moteur ne se justifie sur cette preuve. L'endurance d'un passage mélangé reste à qualifier. Les reçus rouges/incomplets sont conservés, jamais transformés en reçus verts.

Quatre [captures sélectionnées](native-ced98101/index.json) sont conservées dans ce répertoire. Les 29 captures complètes restent dans [l'artefact initial](https://github.com/paulhug/programme-sport/actions/runs/40602288517/artifacts/12780731654), rétention trois jours. La capture de bilan visuel est une séance volontairement abandonnée ; le test distinct de séance avec séries atteste le vrai bilan réalisé. Ne pas confondre ces fixtures.

### APK Debug interne de recette

[Artefact du build `73a52bf1`](https://github.com/paulhug/programme-sport/actions/runs/40609211249/artifacts/12782642242), conservation sept jours jusqu'au 4 novembre. Application : 183 273 165 octets, SHA-256 `56cd95b6853a5e593a23055d91afdbbad6574709200b3e7f8ca8daa86f62d530`. L'instrumentation vérifie que cet APK exact est installé. L'archive contient aussi son APK de tests. Debug de laboratoire uniquement ; ni Preview ni Release publique.

Les 85 tests du harnais Python et la compilation AndroidTest passent. Aucun rejeu JVM complet pour ces changements de tests et de documentation.

## Limites de recette et relais Claude

Les données du banc et toutes ses captures sont **SYNTHETIC**, jetables et sans rapport avec les données du propriétaire. Aucun appareil physique disponible : fluidité, batterie, GPU, GPS réel, lanceur Samsung, vibrations, voix installée, Gemma Galaxy et TalkBack physique non qualifiés. Le banc ne contient ni SDK Samsung officiel ni poids Gemma réels. La cible Santé froide 300 ms n'est pas démontrée ; les mesures hôte antérieures restent distinctes d'une mesure téléphone.

La direction artistique est conservée ; les captures constituent le relais de revue de Claude, sans imposer de nouveaux écrans. Les admissions réservées, le compagnon Wear, la capture microphone, la revue hebdomadaire automatique et le rejeu annuel restent explicitement limités dans le contrat des ambitions.

Aucune fusion, Release publique, installation physique, nouvelle permission sensible, modification de schéma/chiffrement, clé ou signature de production/Preview. Les APK Debug internes sont ceux du laboratoire existant.
