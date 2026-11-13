# CW080 — Caméra Outdoor privée et reprise exacte

Patch gelé : `combined.patch`, SHA256 `9f6aa72f78f6397801f92242d0b81fdbd99c1a83d775e9bc73d081a7260b6b9b`.

Autorité : Claude CW0806629401093, documentation67f3925c6. Base applicative2a12625c ; NativeMap est rebasé sur les hunks fit/recenter du guard89ab8425 déjà reçu par root. Application à blanc avec contrôle des espaces réussie sur le WIP root8ebb1ad2. Aucun fichier central modifié par cet agent.

## Stockage et propriété

La dernière pose (latitude, longitude, zoom, orientation et inclinaison) et la classification privée sont conservées dans le store Outdoor existant `noBackupFilesDir/outdoor-universe`, sous son alias inchangé `programme-sport-outdoor-journal-v1`. Aucun nouveau schéma Room, alias, préférence de coordonnées ou champ SavedState. Le namespace opaque `oc-camera-<sha256(contexte)>` et ses stages sont exclus des copies portables. La caméra n'est pas une trace, une activité ni une aventure.

`openCamera(context)` s'exécute hors Main et produit un lease de propriétaire avec snapshot éventuel. `saveCamera(access,snapshot,sequence)` refuse un lease remplacé/effacé et une écriture IO plus ancienne. La réservation de séquence précède le dispatch IO. La purge canonique existante invalide les leases avant de supprimer les documents, y compris en cas de refus partiel. `forgetCamera(access)` retire uniquement le contexte et son stage, utile au nettoyage du banc public.

## Raccord réel

Le propriétaire AppModel lit et écrit sur IO. RoutePlanner attend la lecture avant la première MapView. La classification privée restaurée est appliquée avant le rendu et reste combinée aux protections de position/enregistrement existantes. Le NativeMap initialisé avec la pose ne refait pas le fit au premier layout ; les changements ultérieurs de parcours et les gestes explicites restent opérationnels. Le zoom quitte aussi SavedState.

MapLibre reçoit dès sa création le centre/zoom et les deux angles. Son idle transmet une seule pose cohérente ; NativeMap vérifie l'acquittement initial complet et le guard cible/zoom avant de persister. En suivi GPS, la pose ne peut être retenue que si elle correspond à la cible courante ; un ancien idle ne rembobine pas la caméra.

## Preuves et limites

CLI : 10 cas store/atomic réussis (8 nouveaux + 2 existants), 1 cas de chiffrement réel EncryptedOutingPersistence et 1 cas de propriétaire IO : 12 réussites. Commandes, vrais codes de sortie, journaux et dépendances épinglées sont conservés. Le test chiffré injecte uniquement une clé synthétique de test ; aucune Keystore Android ou clé réelle manipulée/qualifiée. La passphrase du test de copie est générée : zéro credential littéral et aucun waiver ajouté. Scanner12blobs : zéro finding.

`OutdoorCameraRestorationJourneyTest` ajoute un cas Compose de restauration centre/zoom sans refit ; non exécuté ici. La compilation complète app/native, Lint et les essais S21+ restent à root/Test Local. Le Canvas existant reste nord-haut et enregistre son orientation réellement rendue0/0 ; aucune reprise d'angle MapLibre n'y est revendiquée. Une mort de processus avant achèvement de l'écriture authentifiée n'est pas présentée comme une sauvegarde acquise. Aucune qualification300ms, pixels ou réouverture physique déduite de ces tests hôte.
