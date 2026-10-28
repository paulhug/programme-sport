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

## Android natif

Recette au même SHA : [run 40602288517](https://github.com/paulhug/programme-sport/actions/runs/40602288517), **incomplète après 900 s**. Deux cas terminés avec succès : séance avec pause/reprise, notification, recréation et bilan ; navigation et 29 captures, dont Corps numérique sombre et police 200 %. Le test du widget échoue en attendant une durée dans les deux tailles alors que le petit affiche un nombre d’activités. La carte reste active jusqu'au timeout ; le cas de restauration suivant n'a pas démarré. Aucun vert global natif revendiqué.

[Métadonnées et captures sélectionnées](native-ced98101/receipt.json). Les 29 captures complètes restent dans [l'artefact de preuves](https://github.com/paulhug/programme-sport/actions/runs/40602288517/artifacts/12780731654), rétention trois jours. La capture de bilan visuel montre une séance volontairement abandonnée ; le cas distinct de séance complète atteste les séries réellement validées. Ne pas confondre ces deux fixtures.

[APK Debug interne de laboratoire construit](https://github.com/paulhug/programme-sport/actions/runs/40602288517/artifacts/12780960656), rétention sept jours, application 183 273 165 octets, SHA-256 `007134f184e1c0d4fe181e5767dafc98cb9b71d6b2b79a72e71587e1c7e6fca4`. Il n'est pas certifié par une recette native complète. Pas de signature Preview/production.

Reprise ciblée : widget corrigé selon son vrai contrat, carte avec phases techniques explicites et restauration non exécutée. Chaque cas dispose d'un délai borné indépendant pour conserver ses résultats sans priver le suivant de recette. Les deux cas terminés ne sont pas rejoués. 85 tests du harnais Python passent ; aucune nouvelle campagne JVM complète sur le code produit inchangé.

## Limites de recette

Les données du banc et toutes ses captures sont **SYNTHETIC**, jetables et sans rapport avec les données du propriétaire. Aucun appareil physique disponible : fluidité, batterie, GPU, GPS réel, lanceur Samsung, vibrations, voix installée, Gemma Galaxy et TalkBack physique non qualifiés. La cible Santé froide 300 ms n'est pas démontrée ; les mesures hôte antérieures restent distinctes d'une mesure téléphone.

Aucune fusion, Release publique, installation physique, nouvelle permission sensible, clé ou signature de production/Preview. Les APK Debug internes sont ceux du laboratoire existant.

### Reprise `5da3ec45`

[Run 40606243320](https://github.com/paulhug/programme-sport/actions/runs/40606243320) : **carte native et restauration natives validées**, un cas chacune, zéro échec ni ignoré. Six transferts de la même MapView entre planificateur et sortie, caméra conservée, aucune recréation ; restauration des faits aquatiques et documents Outdoor sans duplication. Le blocage du passage mélangé ne se reproduit pas lors des invocations indépendantes du même test ; aucune correction de moteur ne se justifie sur cette preuve.

Le widget remplit ses deux RemoteViews, ouvre Jour puis le vrai chapitre. Le test échoue ensuite sur un bouton de partage hors des éléments actuellement composés par la LazyColumn. Reprise limitée à ce cas, avec défilement de la liste jusqu'au bouton. Aucune assertion de confidentialité, de non-écriture ou de révocation d'URI supprimée. Sources produit et dépendances inchangées depuis `ced98101` ; compilation AndroidTest et 85 tests de harnais verts. [Reçus natifs séparés](native-5da3ec45/accelerated.json).
