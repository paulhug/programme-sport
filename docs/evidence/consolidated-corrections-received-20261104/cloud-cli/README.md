# Continuation d’outils non financée — timing de la fixture après le premier corps

Base full gelée : `8f6d13628da50a0b129f45f19571873b9b79cd1a`.
Patch TEST SEUL : `paid-continuation-timing.patch`, SHA256 `45cf5c51fc241a12b34e0b1f8ee2ca45d5b3062ef736da7b3b3c7d2f84ef283e`.

## Cause exacte

Le test prétend observer une réponse partielle déjà payée, mais abaissait le plafond dans la factory `connect`, avant le premier corps. La nouvelle revalidation locale doit alors refuser ce premier envoi, puisqu’il n’est plus financé. La réservation non transmise est libérée et le routage peut utiliser son repli autorisé : aucune réponse partielle payée n’existe à conserver. L’assertion ligne198 était donc atteinte dans un scénario différent de son contrat annoncé.

Le garde de production reste intégralement inchangé.

## Fixture corrigée sans abaissement des assertions

Le faux `Wire` reçoit un callback `onResponseCode`, neutre par défaut. Pour ce cas seulement, il baisse le plafond à l’ouverture de la réponse, après avoir exigé que le premier corps contienne déjà des octets. `paidBodySeen` est également vérifié après le tour.

Le transport réel lit `responseCode` une fois par invocation avant la boucle SSE ; l’assertion d’une seule connexion demeure. Le callback n’est appelé ni par le constructeur ni par l’ouverture du flux d’écriture. Ainsi, le scénario exerce une réponse déjà transmise et réglée, puis l’impossibilité de réserver la continuation.

Toutes les assertions originales restent en place : texte partiel conservé, phrase explicite d’arrêt pour plafond, une transmission HTTP, aucun autre fournisseur, un résultat d’outil, coût exact confirmé et aucune réservation restante. Les deux fournisseurs sont toujours exercés par ce même test. Aucun plafond, modèle, prix, schéma ou politique produit n’est modifié.

## Preuve exécutée

Compilation Kotlin CLI du seul `CloudReceptionContractTest` corrigé contre les JAR app/engine/domain/content réellement produits par le full8f6, avec friend-paths app ; aucune classe Android/Robolectric ajoutée. Puis JUnit : **13 tests réussis**, zéro échec/erreur. Les entrées JAR, dépendances et source sont hashées avant et après, identiques. Commandes et sorties OS sont conservées ; aucun Gradle concurrent ou nouveau Gradle.

`case-identities.json` et `case-identities.txt` contiennent les treize identités `class#method` réellement découvertes via JUnitDescription sur la classe corrigée compilée et sur la classe originale compilée du full. Ensembles exactement identiques, aucun doublon, aucun test rejoué lors de cette découverte. Le log rouge original est conservé dans `original-full-failure.txt`.

Ce reçu prouve uniquement cette classe pure JVM et le timing de sa fixture. Il ne revendique aucun essai réseau, fournisseur payant, Android physique ou garantie transactionnelle de plafond facturé. Aucun fichier central modifié : root applique après le full gelé.
