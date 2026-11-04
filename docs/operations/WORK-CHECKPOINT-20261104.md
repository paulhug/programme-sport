# Réception Work — 4 novembre 2026

Source applicative publiée pour la prochaine paire D20 de test : `7a434f8f5808093b8e28a5d55e3da5f7b967a6f4`, arbre `6d2b7ada414193098754fc309c03b5c54005debc`. PR privée #285, branche `codex/convergence-experience-20261102`. Claude CW076 reste `64fca74c01349f1e51b87e3361a739004bec9c77`. Les commits ultérieurs de tests, CI et preuves ne changent pas le code de production et ne retardent pas cette construction.

## Reprise active — D48 et corrections de production

Claude a publié D48/CW077 sur `152aa39f254ea866ea594d259fef86a67036d983` ; ses trois documents sont fusionnés. Le conflit du registre conserve la nouvelle ligne077 et les anciens blocs déjà replacés dans leurs lignes canoniques, sans les dupliquer en fin de fichier.

Trois défauts concrets sont reçus : suppression régionale sans propriétaire occupé ; erreurs de suppression ignorées ; signe d’alerte absent de l’empreinte de séance. La contre-épreuve Gradle741c022 est rouge (2 échecs,1 succès) et les témoins CLI IO/Coach sont rouges avant, verts après leurs corrections. Le code réuni b677 est qualifié :29 tests frais réussis, compilation native réussie, Lint0 erreur/102 avertissements ; sortieOS0 réelle à07:22:34UTC. Les3173 entrées et le SDK sont conformes. Preuves : `docs/evidence/regional-delete-coach-20261104`.

La source D20 de test7a reste distincte de cette convergence qui avance. Aucun nouvel APK reçu. D48 source3bce est qualifiée :35 tests frais réussis, compilation AndroidTest réussie et Lint0 erreur/102 avertissements,3218 entrées/SDK conformes. Le correctif Canvas suivant aligne les rôles et les contours sur D48 ; contrôle compile/Lint séparé requis, sans rejouer35. Preuves : `docs/evidence/d48-received-20261104`, `docs/evidence/d48-qualified-20261104` et `docs/evidence/d48-canvas-roles-20261104`.

## Qualification antérieure conservée

Les 42 cas UI ciblés, les 23 cas CLI, la compilation AndroidTest et Lint ont qualifié les corrections source7a. Le composite remplace exactement les identités concernées du full initial, sans addition de campagnes recouvrantes. Les 353 DEX intermédiaires Debug AndroidTest ont été inspectés ; ils ne sont ni une paire APK, ni une admission physique.

Les six exports opt-in ont été exécutés. Sur source895, le composite disjoint comporte 6 534 identités réussies, zéro cas ignoré. Les deux méthodes Empty produisent 17 PNG et 17 arbres ; les trois Grid et le Candidate3D sont conservés avec leurs provenances. Les 14 scènes Empty ont réussi au premier essai : aucune reprise du mécanisme transactionnel n’a été observée. Les précédents runs rouges et images incohérentes restent conservés.

Une revue réelle des images a constaté que les captures Studio20 et21 montraient toutes deux Ajouter. Le commit `83008ef4ea53ebf9e4ef4701b22b47ca0d2d25ae` sélectionne explicitement SESSION puis vérifie chaque onglet avant capture ; seul le corps de cette méthode de test change. Le parcours EveryUniverse et ses helpers restent identiques. Le replay de cette seule méthode est terminé : sortie OS 0 réelle à 04:24:41 UTC, un cas réussi et six PNG/six arbres frais. Le préfixe comprenant les helpers et EveryUniverse est byte-identique à895 ; cette méthode réussie reste donc conservée sans répétition. Le nouveau composite reste à 6 534 réussites, zéro échec, zéro cas ignoré. Preuves : `docs/evidence/studio-three-tabs-qualified-20261104`. La revue indépendante des trois PNG Dialog et de leurs arbres confirme SESSION, COMPOSE et MODELS sélectionnés respectivement, avec trois images distinctes ; reçu `visual-review.json`. Les trois collectes ont réussi au premier essai.

Le premier démarrage de ce replay a échoué avant tout test : environnement sandbox sans accès réseau, Gradle FileLockContentionHandler sans wildcard IP. Journal et sortieOS1 conservés dans `/workspace/qualification-studio-session-final`. Ce démarrage n’est pas un échec applicatif.

Le composite local ne remplace pas le full CI final sur son SHA/run/attempt exact. Aucun nouveau certificat, APK, résultat S21+, visa de style ou visa final n’est acquis.

## Réception après consolidation complète

La consolidation source `8f6d13628da50a0b129f45f19571873b9b79cd1a` est terminée :6534cas,6523réussis/5échecs/6ignorés opt-in. 6367cas frais et167retenus parGradle, sortieOS1,48min27,3170entrées/SDK inchangés, compilation AndroidTest réussie. Archives originales immuables : `docs/evidence/consolidated-original-20261104`.

Les quatre fixtures et la publication Main des vignettes sont reçues ; la même affinité visuelle est explicitée défensivement pour Corps, SketchCard, Jour et Chapitres, calculs toujoursDefault. Aucun échec individuel supplémentaire n’est revendiqué. `docs/evidence/consolidated-corrections-received-20261104/RECEPTION.json` fixe neufpatches/sixfichiersproduction/quatretests. Les replays CLI10régionaux et13cloud sont acquis ; la qualification ciblée UI, native et Lint de la nouvelle réception est réussie (42 cas UI ; Lint : 0 erreur, 102 avertissements). Ne pas renommer la campagne originale en verte ni additionner ses cas avec les replays qui les remplacent.

## Correctif reçu après la candidate de carte

`b1fa0672c99be042fd5c91d5a2fa8053d60589cf` ajoute la revalidation locale de la réservation cloud après ouverture HTTP et avant écriture. Qualification :39/39 cas et Lint0erreur, preuves `docs/evidence/cloud-presend-qualified-20261104`. Aucun plafond facturé fournisseur garanti. La source applicative 7a remplace 0d563 pour la prochaine paire non encore construite. La consolidation et les replays sont terminés ; leurs sources et résultats distincts restent archivés.

## Résultats reçus

- CW076 : 126 tests ciblés réussis, compilation AndroidTest et Lint réussis ; 3169 entrées source/build inchangées pendant qualification. Preuves : `docs/evidence/cw076-qualified-20261104`.
- D47 : 119 cas disjoints reçus, compilation native et Lint réussis. Preuves : `docs/evidence/d47-qualified-20261104`.
- Collecteurs physiques C14/C18 : compilation AndroidTest et Lint réussis ; aucune exécution physique déduite. Preuves : `docs/evidence/native-c14-c18-20261104`.
- Réparation de la campagne initiale : agrégation disjointe de 311 cas réussis, provenant de quatre sources tracées. La campagne initiale rouge reste conservée. Preuves : `docs/evidence/baseline-a-corrected-green-20261103`.

Ces nombres ne doivent pas être additionnés entre campagnes qui se recouvrent. Tous les processus Gradle de ces campagnes sont terminés ; aucun travail n’est présenté comme continuant après une interruption de session.

## Relais ouverts

La paire signée D20 nécessite le signataire existant : aucune variable de signature configurée ici, aucune APK nouvelle, aucune empreinte APK disponible. Relais précis : PR285 commentaire 6622252349 et issue3 commentaire 6622264159. Procédure : `docs/operations/D20-LINUX-CANDIDATE.md`. Ne pas remplacer le certificat historique par Preview et ne pas créer/copier de clé.

Codex Test Local porte les essais S21+, les 32 captures CW076 et les collectes C14/C18. Candidate16 et acquis physiques conservés ; pas de rejeu des acquis ni de `pm clear`. Les nouvelles preuves restent à recevoir.

D48 répond aux arbitrages de contraste et de police demandés au commentaire PR285 6619267871. Le prototype local de glyphes demeure une preuve documentaire, sans intégration production ni promesse de couverture mondiale. D48 maintient le plafond de l’application et réserve au propriétaire la limite dans les consoles fournisseurs ; aucune garantie de facturation fournisseur n’est revendiquée.

Aucun visa de style, de performance physique ou de livraison privée finale n’est acquis. Les worktrees, résultats rouges et sources antérieures restent préservés. Reprendre par rafraîchissement des références/messages et réception des deltas utiles, sans rejouer les campagnes déjà acquises.

## Reprise exécutable et limite de capacité

Le dernier code qualifié est `83008ef4ea53ebf9e4ef4701b22b47ca0d2d25ae`, arbre `b4442f4a4aa3e8041615368ebfaaaa71abf0c5fc`. Le commit de documentation suivant publie ses reçus ; il ne change pas cette source exécutée. Les 55 worktrees sont conservés ; les 40 arbres comportant des modifications locales restent intacts. Leur inventaire est dans les preuves Studio. Tous les Gradle mentionnés sont fermés. Ne présumer aucun processus ou sous-agent actif après une interruption.

La prochaine action de livraison exige une capacité absente de ce runtime : le signataire Windows déjà détenteur de la clé D20 doit construire la paire sur7a selon les relais précités. Aucun moyen d’exécution Windows ni identité de signature n’est configuré ici ; une lecture de conversation ou un commentaire GitHub ne lance pas ce build. Ne créer, copier ou substituer aucune clé. Dès réception des deux vrais APK, vérifier tailles/SHA256/packages/certificat historique et exécuter l’admission complète puis `verify-d20-keystore-v2-artifact.py`. Codex Test Local poursuit les seules campagnes physiques non acquises ; Work reçoit et corrige leurs défauts.

Le full Preview final, les arbitrages Claude réservés et le véritable visa de livraison restent distincts. Les replays hôtes verts et cette passation ne constituent pas la livraison finale.
