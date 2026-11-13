# Plafond cloud — revalidation avant le premier octet du corps

Base examinée : `0d563e4055e755179016c2ff5bf0a2ca6112f095`.
Patch gelé : `combined.patch`, SHA256 `7f49098974bd64d52a0ea358a6b06adc9358fdf981b049befffb45417955996f`.
Source et quatre fichiers épinglés dans `source-manifest.json` ; travail minimal sous `/tmp/cloud-presend-guard`, sans copie complète du dépôt.

## Défaut causal

Une réservation est confirmée avant l’ouverture HTTP. Cette ouverture peut bloquer. Entre la réservation et le retour de `outputStream`, un autre propriétaire du même registre peut abaisser le plafond sous les engagements existants, ou enregistrer le coût confirmé excédentaire d’une requête antérieure. Le code vérifiait ensuite seulement l’accès et l’annulation ; il pouvait donc écrire le corps malgré le déficit désormais connu du registre.

Les trois chemins concernés sont les transports de dialogue Mistral et Claude, et l’arbitre. Le réglage du plafond et le règlement confirmé passent par le registre existant ; sa réservation CAS et sa persistance authentifiée ne sont pas contournées par une nouvelle comptabilité.

## Correction gelée

`CloudBudgetLedger.ensureCanTransmit(id, maximum)` relit un seul snapshot cohérent et normalisé : présence de cette réservation, maximum exactement égal à la borne du corps à envoyer, disponible global non négatif en comptant toutes les réservations, y compris celle de cet appel. La lecture n’écrit pas de nouvelle réservation et ne libère pas l’ancienne.

Les trois chemins appellent ce garde après le retour de l’ouverture HTTP et avant `transmissionPossible = true` puis `write`. Un contrôle d’annulation suit la lecture potentiellement bloquante. Les backends revérifient aussi leur arrêt/révision non secrète sans nouvelle lecture de clé. Les deux lectures de clé existantes restent inchangées : début de requête et frontière d’envoi ; aucune lecture budget n’est ajoutée par ligne SSE.

Un refus avant transmission libère seulement la réservation prouvée non transmise ; les marqueurs web suivent leur nettoyage existant. Après une écriture possible, une issue ambiguë conserve la réservation et interdit le rejeu payant. Les coûts déjà confirmés d’un autre appel ne sont pas effacés.

Aucun schéma, prix, modèle, plafond choisi, consentement ou politique de sauvegarde ne change. Aucun verrou ne couvre une écriture réseau ; `setCeiling` n’attend pas un transport sous un verrou financier.

## Preuve préparée, résultats à confirmer

`red-tests.patch` : SHA256 `dc7a05d5551986f50c555189d32c61c8a3ab4a8cfac02c1726cf42f4d021dab6`.
`fix-and-core-tests.patch` : SHA256 `26b65db944ed727c80b95a27b3aa8c10e62066fdb87abb8f7d82ee33d2b076d1`.

La nouvelle classe `CloudBudgetPreSendBoundaryTest` contient huit tests avec un `HttpURLConnection` entièrement injecté, sans socket : abaissement du plafond et coût antérieur excédentaire pendant l’ouverture pour chacun des deux fournisseurs, abaissement pendant l’ouverture de chacun des deux arbitres, puis conservation d’une écriture possiblement payante pour chacun des deux fournisseurs.

**Six rouges sur la source antérieure sont ATTENDUS par lecture causale, mais n’ont pas été exécutés par cet agent.** Les deux tests de conservation après écriture sont des régressions attendues déjà passantes, sans résultat exécuté revendiqué ici.

Le ciblé prévu comporte **39 tests ATTENDUS, à confirmer par les XML du banc** :

- `CloudBudgetPreSendBoundaryTest` : 8 nouveaux cas.
- `CloudBudgetLedgerTest` : 10 cas, dont 3 ajoutés pour snapshot cohérent, présence/maximum et réservations globales, changement de mois/règlement tardif/retour d’horloge.
- `CloudD45SpendingTest` : 9 cas de réservation/règlement/marqueur web.
- `CloudTransportRevocationBoundaryTest` : 12 cas, notamment les deux lectures de clé et les annulations/révocations.

Lint est prévu par root. Application à blanc du patch réussie et revue root/Journeys favorable ; **aucun Gradle, fournisseur payant ou appel externe n’a été lancé par cet agent**. Aucun succès de compilation ou de test de cette correction n’est encore revendiqué. Aucun fichier central modifié par cet agent.

## Limite de garantie et arbitrage maintenu

Ce garde ferme le cas où la modification est déjà visible au moment de la dernière lecture locale. Il ne rend pas atomiques la lecture du registre, une modification ultérieure et l’écriture chez le fournisseur : une micro-course reste possible après le contrôle. Il ne garantit donc ni une transaction atomique fournisseur, ni un plafond effectivement facturé.

La borne locale du dialogue et la réserve web D-45 existantes sont conservées. La recherche web garde notamment le risque résiduel expressément décrit par le contrat actuel. Le véritable arbitrage Claude/propriétaire déjà demandé sur la garantie de plafond reste ouvert ; cette correction technique ne vaut ni décision produit ni réponse à cet arbitrage.


## Réception exécutée Work

Source `b1fa0672c99be042fd5c91d5a2fa8053d60589cf` : **39/39 tests ciblés réussis, zéro échec/erreur/ignoré**, Lint exécuté sans erreur (102 avertissements SARIF). Sortie OS0 conservée, 11min14, 3170 entrées source/build et SDK officiel inchangés. Les six rouges décrits plus haut restent des résultats attendus par lecture, jamais des exécutions revendiquées. Compilation native non demandée dans ce ciblé ; physique et appels payants zéro. Voir `qualification/SUMMARY.json`.
