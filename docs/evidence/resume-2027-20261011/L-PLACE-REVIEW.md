# L — revue du stockage des lieux et actualisation des candidats

Base Work K `c582a0e7f8b9d5bd6cfd1514979b0afa82e27c57`.
Grok PR3 ouverte/brouillon, HEAD vérifié `241a9839d8717c3674d9f440bd3e6814845ba57e`.
Les blobs PlaceIndexStore/GeoNames et les quatre correctifs CE sont inchangés depuis `898250b`.
Copies exactes hors sourceSets dans [le manifeste](../../../tools/lab-compatibility/place-candidates.json).
**CANDIDAT NON ADOPTÉ**, aucune branche partenaire écrite ni PR fusionnée.

## Tests réellement exécutés

Compilation K2 2.4.20 / JDK17 des huit classes candidates, deux suites et du banc contre
les classes pures Work compilées à I `7b274d989ef42dc4eea2d39513cd5840d9c363da`.
Les 25 fichiers source/ressource copiés correspondent à leurs blobs GitHub ; jars vérifiés
par le metadata courant. Aucun SDK local ni résultat Android attribué à ce banc.

Première exécution des suites d'origine : 15 cas, 13 verts ; deux défauts du **banc** :
répertoire de travail incorrect pour une assertion de source et ressources publiques IGN/OSM
non encore copiées. Le [reçu initial](place-review/initial-bench-environment.json) est conservé.
Après correction du banc, **seules ces deux méthodes** sont rejouées, toutes deux vertes.
Bilan : **15 cas JUnit distincts qualifiés**, pas 17 cas distincts ni 15 dans une seule relance.
Code candidat inchangé ; aucun appel à IGN/Nominatim/GeoNames pendant les tests.

Quatre vérifications additionnelles synthétiques ont été exécutées : témoin GNX installé et
rouvert projeté vert, **trois violations**. Elles sont reprises sans nouvelle exécution dans
le reçu de relance. [Résultats et provenance](place-review/results.json),
[fixture](../../../tools/lab-compatibility/PlaceCounterexamples.kt),
[collecteur reproductible](../../../tools/lab-compatibility/review_place.py).

| ID | Reproduction synthétique | Observation réelle | Responsable / critère |
| --- | --- | --- | --- |
| GEO-STORE-01 | `manifest.json` contient `{}` ; `open(mapped=true)` | NullPointerException, aucune sortie dégradée | Grok : version/schéma validés ; refus ou santé dégradée sans exception non typée |
| GEO-STORE-02 | Un pack GNX sain + entrée `broken` incomplète | NullPointerException ; le pack sain n'est plus rendu | Grok : isoler l'entrée invalide, conserver les packs sains et leurs attributions, avis explicite |
| GEO-STORE-03 | Métadonnée active `pack=../../outside`, précédente valide `safe/1` ; rollback | `rollback=true` et sentinelle `outside/99.gnx` supprimée | Grok : valider aussi les métadonnées persistées ; confinement canonique de toutes lectures/renommages/suppressions, y compris liens symboliques |

La sentinelle de GEO-STORE-03 est créée dans le répertoire temporaire **appartenant à la fixture**.
Aucun fichier personnel n'est touché. Ce résultat établit l'effet d'un manifeste altéré ; il
ne prétend pas démontrer une entrée distante exploitable dans l'application, où le magasin
n'est pas adopté. Le contrat Grok annonce qu'un pack défaillant est écarté sans rendre les
autres inutilisables : cette garantie n'est pas satisfaite sur un manifeste incomplet.

Work ne corrige pas l'implémentation interne Grok. Adoption du magasin bloquée jusqu'à un
HEAD propriétaire publié, tests de ces contre-exemples et maintien des 15 contrôles positifs.
Concurrence entre plusieurs instances et atomicité sous ART restent à qualifier ; aucune
preuve de défaut concurrent n'est inventée à partir du seul `@Synchronized` par instance.

## Autres HEAD et prochaine intégration

Mistral PR4 ouverte/brouillon : `c38bbfbddd53b3683e62fd4f272fd0188ac2b70b`.
Les 13 nouveaux commits depuis `76ff971` ajoutent notamment JSON/fixtures/budgets ; les blobs
SportDecisions/ProgressionStates/MultisportContract éprouvés J sont inchangés. Les **23 violations J
restent ouvertes**, sans les rejouer ni traiter le sérialiseur comme correction des faits.

Claude : nouveau HEAD `3154a335b54b4eef3bae8687a1fda3f5ed65934c`, un commit depuis `4665c91`.
CW-A11Y-001 reçu : grand texte/360 dp, composants Compose et trajectoire SPORT. Registre canonique
relu. Prochain lot indépendant : revue sélective du raccord de présentation, préservation des
garanties Santé/Assistant et compilation Android. HEAD Claude final revérifié `c77522bf974d77082d023e3a4a40779c5135365d` : un correctif du banc
de défilement Santé uniquement, registre identique ; aucune adoption produit dans L.
CW-ENGINES-001 dit explicitement qu'aucun
adaptateur nouveau n'est demandé tant que les moteurs n'exposent pas les faits complets.

Campagne native K `38162987228`, source K exacte : en cours de compilation à ce checkpoint.
Ne pas la relancer sur ce changement documentaire. Aucun ART anticipé ; H/I sont conservés.
Pas d'APK utilisateur, Release, version, clé, permission, fournisseur ou dépense nouvelle.
