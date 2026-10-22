# Carte hors ligne : attente du contrôleur et fin de fixture

Mission : stabiliser l’assemblage #112, sans changement de moteur, GPS, stockage, chiffrement, images ni téléchargement réel.

## Preuve exacte

SHA d486b29e12a9b8c0e096adf64c7d1b2c7d041b48 ; run 39314187964 / job 118271865530. Compilation élargie, contre-épreuve historique mobilité (rouge attendu puis restauration), ciblés moteurs/Experience/visuels, ciblés app-ui et transversales réussis. **App-ui entière effectivement exécutée**. Bilan XML final : 3 504 cas distincts, un échec OfflineMapJourneyTest, zéro erreur/ignoré. Les cinq défauts du premier gate, les six cas Santé et les parcours d’affinité Main ne sont plus rouges dans ce run. Compilation instrumentée publique réussie ; aucune instrumentation exécutée.

Détail durable : `38-RESULTATS-d486b29e.json`. Commandes exactes : workflow codex-beta-qualification, notamment `./gradlew :app-ui:testDebugUnitTest --continue --dependency-verification=strict --no-daemon --console=plain`, sans filtre.

## Défaut observé et correction de banc

OfflineMapJourneyTest expire ligne 59 après 15 secondes : première attente `!busy && route != null`. Ce fait seul ne prouve ni blocage IO ni panne cartographique. Le contrôleur lance sur Main.immediate et reprend après trois opérations IO ; le prédicat ne lit qu’un StateFlow. Contrairement aux phases suivantes, il n’utilise pas `awaitOrDump`, dont le contrat existant synchronise Compose et le looper Android. Cause de synchronisation étayée par le code ; effet causal précis à confirmer au nouveau SHA, aucune dépendance d’ordre nommée comme démontrée.

- Les deux attentes brutes (initialisation et réouverture) utilisent le helper existant, **mêmes conditions et même budget 15 secondes**, diagnostic de phase en cas d’échec.
- Avant remplacement du contrôleur et suppression du magasin, `stopAndJoin`, annulation et terminaison du Job propriétaire sont attendus sur Main via `repositoryFixture` (looper pompé, attente bornée). L’ancienne fixture annulait puis détruisait immédiatement ses fichiers.
- Le cas entre dans les ciblés, puis reste exigé dans app-ui entière. Aucune assertion retirée : 24 appels de fixture exactement, un enregistrement de parcours, fermeture/réouverture du paquet chiffré sans réseau, zoom, point d’eau et absence d’erreur.

Ce correctif n’est pas encore exécuté au moment de sa publication. Aucun timeout augmenté, sleep ajouté, dispatcher global remplacé ou test ignoré. Aucun résultat d486b29e attribué au nouveau SHA.

## Reprise et limites

Qualifier le nouveau SHA complet : compilation stricte, ciblés avec ce cas, transversales et app-ui entière ; traiter tout rouge démontré. Puis reçu Oki sur SHA figé. Sources/commandes natives : checkpoint 34. SDK Samsung officiel, ART et Galaxy indisponibles ici ; pas de preuve physique sur GPS décalé/tuiles lentes. CV encore partiels au registre, dont CV-SANTE-5 (source et familles réellement relues). Aucune APK utilisateur, clé/signature, Release, dépendance/permission, secret ou fusion Samsung/main.
