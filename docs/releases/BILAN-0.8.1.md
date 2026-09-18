# Programme Sport 0.8.1 · audit et correctif de la 0.7

Cette révision répond à la demande de vérifier que le travail prévu pour **0.7.0** a réellement été fait, puis de compléter les manques. Les sources archivées 0.7 sont conservées sans modification. Le correctif est intégré à la branche courante, qui conserve aussi les ajouts 0.8.

## Résultat de l’audit

Le périmètre annoncé est présent : suite d’une séance depuis le journal, hausse/baisse d’un palier matériel, reprise par exercice 70/80/90, recalibrage après au moins 28 jours, corrections rejouables et migration 7→8. Les empreintes des quatre livrables 0.7 correspondent à la livraison ; archive valide, identité Android et certificat vérifiés. Le premier enregistrement avait échoué, puis une seconde tentative avait réussi pour les quatre fichiers.

Un défaut de protection de l’aperçu a été reproduit : après une modification du matériel déjà enregistrée, l’écran pouvait encore fournir son ancien instantané au contrôle de lancement. Une charge devenue indisponible pouvait alors être acceptée. Le code concerné était identique dans les sources 0.7 et 0.8.

## Correctif

- Préparer une suite et démarrer une séance lisent maintenant un instantané actuel du journal enregistré.
- La prescription est recalculée et comparée à l’aperçu à partir de cet instantané.
- L’enregistrement de la séance vérifie, dans la même transaction, que les révisions lues sont encore actuelles. Un changement intervenu entre vérification et écriture bloque le démarrage avec une explication.
- Un refus n’écrit ni séance ni décision. Après réexamen, un lancement normal reste possible.

Aucun changement du modèle JSON, des règles de dose ni des séries historiques. Moteur 0.8.0, schéma 8 et pack 1.3.0 conservés. Version Android 0.8.1, code 12, identité et signature de l’essai 2 conservées.

## Vérifications

**184 tests de la 0.7 archivée réussis** (119 moteur, 19 services/cartes, 46 Android), sans échec ni test ignoré. Reconstruction complète réussie ; son empreinte de sources est strictement identique à celle de la livraison 0.7. Android Lint : aucune anomalie.

**200 tests du code corrigé réussis** (129 moteur, 19 services/cartes, 52 Android), sans échec ni test ignoré. Construction complète réussie, Android Lint : aucune anomalie. Les deux nouveaux contrôles de démarrage sont inclus.

Le nouveau scénario d’interface a d’abord échoué en reproduisant le démarrage indu avec le code antérieur. Il est conservé comme test de non-régression. Un contrôle transactionnel couvre aussi une restriction ajoutée et une référence supprimée entre vérification et écriture ; l’échec doit laisser le journal exactement inchangé.

L’audit détaillé et ses preuves sont dans `docs/AUDIT-0.7.0.md`. Les tests cartographiques sont réexécutés sans nouvel essai réseau de 200 km. Les données de test sont synthétiques. Aucune recette physique Galaxy S25+ ni conformité complète V1 n’est revendiquée. Les exigences initiales et complémentaires ouvertes restent dans `docs/COUVERTURE.md`.
