# Réception sélective D-29 — un responsable de la réponse

Base de la candidate #263 : `70a7831009e943c038fb0149649cd51fbb83cd52`. Source autorisée : Claude `786d19260eacd59d5085d21398c74e4305cdb1e4`, delta depuis `8e9e63b2` déjà reçu. Validation dans un worktree détaché issu de la candidate, sans import de l’historique Claude. Ce reçu actualise le [lot D-28/Copilot](../ia-reception/RECEPTION.md), dont les preuves restent conservées.

## Delta pris et frontières

- `AssistantRouting` et sa matrice de tests ; documents D-29 ; décision applicative prise une fois avant le traitement du message : ONLINE, PHONE ou ENGINE_ONLY. Deux clés/fournisseurs et leurs plafonds restent distincts ; les pauses conservent les clés.
- Préparation locale conditionnée par cette même politique, avant **et après** la lecture asynchrone du contexte. Aucun préchauffage pendant un tour actif ; un préchauffage antérieur est libéré avant la réponse cloud. Les fichiers, réglages et reçus du modèle local ne changent pas.
- `offlineMessage` transitoire, construit par le pipeline existant : le repli reçoit la consigne locale adaptée au détail demandé, sans consigne d’outils cloud, toolbox ni web. Aucun format persistant/IPC sensible changé.
- Arrêt cloud propagé au job sans attendre la grâce locale ; le comportement d’arrêt local reste inchangé. Les deux clients mémorisent aussi l’arrêt entre deux requêtes/tours d’outils. Une pause de fournisseur coupe seulement ses clients ; les garanties de non-rejeu après traitement possible restent prioritaires.
- Seule nouvelle permission : **ACCESS_NETWORK_STATE**, normale et en lecture, nécessaire à `ConnectivityManager` pour vérifier INTERNET **et** VALIDATED. Pas de sonde HTTP de disponibilité ni de nouvelle permission de localisation, Santé ou données.

**Écarté :** itinéraire composé/localisation inclus dans le même commit, ses nouveaux outils et quatre tests ; commits suivants `9d06308fe` (OSM/brief) et `bde5cdf89` (C2.1), observés mais non autorisés dans ce lot. Les fichiers partagés sont adaptés par delta : aucun remplacement en bloc. Le `budgetOf` Codex compte toujours dépenses **et réservations**, contrairement à la version Claude ancienne ; `CloudReplayBlocked`, HTTP/SSE et écritures partielles restent protégés. Le suffixe `ChatThread` de R-01 est identique octet pour octet à la base ([empreintes](scope.json)).

## Comportements démontrés et limites

| Situation | Preuve exécutée |
| --- | --- |
| Interrupteur actif, clé configurée déchiffrable, réseau Android validé, plafond ouvert | Décision ONLINE, aucun drapeau de préchauffage local ; session complète contre fournisseur synthétique, outils canoniques et réponse persistée. La validité chez un vrai fournisseur n’est pas revendiquée. |
| INTERNET sans VALIDATED, interrupteur coupé, clé absente ou plafonds épuisés | PHONE dès la décision, sans attente d’appel HTTP ; ENGINE_ONLY si aucun modèle local disponible. Matrice pure et adaptateurs Android/chiffrement simulés. |
| Tour actif puis changement du réseau pendant la préparation du contexte | Le préchauffage reste interdit ; vérification avant chargement et libération du propriétaire local au choix ONLINE. Ce contrôle ne mesure pas la mémoire physique/JNI. |
| Repli avant traitement | Message local avec son profil bref/détaillé, sans instruction Outils, toolbox ou web. Le runner et le routeur réels sont utilisés avec des backends synthétiques ; pas seulement une inspection de texte source. |
| Une réponse déjà commencée / traitement potentiellement facturable | Aucun autre fournisseur ou modèle local par-dessus ; réservations incertaines maintenues, y compris usage SSE puis erreur, écriture partielle, réponse HTTP perdue. |
| Arrêt entre deux tours d’outils | Pour Mistral et Anthropic : un seul HTTP et son coût confirmé, aucune seconde réservation/requête et annulation propagée, pas de repli silencieux. |
| Santé, écritures et conversation | Consentement Santé cloud distinct, connecteur retiré en cas de refus, confirmation atomique des écritures ; quinze anciens tours et le seizième, retour épinglé, lecture conservée, saisie 360 dp/200 % et repli de streaming. |

## Preuves

**53 tests distincts réussis, 0 échec, erreur ou saut dans les rapports de qualification** : [comptes et classes](tests.json), [XML](tests/), [commandes](COMMANDES.txt). AssistantRoutingTest : 4 ; CloudAssistantTest : 9 ; CloudReceptionContractTest : 12 ; test du message de repli : 1 ; adaptateurs Android/routage : 6 ; session/confidentialité : 12 ; parcours applicatif : 1 ; origine/streaming : 8. Les réexécutions ne sont pas additionnées.

Avant correction : la [capture du message de repli](fallback-before.xml), sur la base intacte, contient la consigne « Outils — … appelle l’outil » envoyée au téléphone. La première assertion attendait à tort trois phrases pour une question classée « détail » ; elle a été corrigée pour respecter le profil effectivement demandé. L’observation utile avant réception est la fuite de consigne cloud dans le message capturé, et le test final vérifie son absence ainsi que le profil local approprié. La [contre-épreuve d’arrêt](stop-before.xml) observe exactement **2 requêtes au lieu de 1** avant correction.

Le chiffrement des adaptateurs est exercé avec une clé AES et un fournisseur KeyStore **logiciels de fixture** ; cela ne qualifie pas le Keystore matériel. Le réseau utilise les shadows Android, les transports de faux HTTP et les modèles des réponses synthétiques : aucun appel payant, vraie clé, réseau fournisseur réel ou génération Gemma exécuté.

Les 97 preuves précédentes restent acquises dans leur périmètre inchangé ; pas de suite générale, benchmark C2 ou campagne native de remplacement. Les erreurs de compilation initiales concernaient uniquement les signatures de la nouvelle fixture Provider/NetworkCapabilities, corrigées sans adaptation d’API de production.

## Réserves et convergence

**Environnement natif indisponible.** Le vrai réseau Android, les transitions Wi-Fi/captif/hors ligne, la mémoire/préchauffage de Gemma, l’arrêt du JNI et le Keystore matériel doivent être constatés sur le banc D-20 ; les résultats Robolectric ne les remplacent pas. Les preuves MapLibre reçues restent inchangées, avec leurs réserves réseau réel et Galaxy.

#270 LiteRT 0.19 reste expérimental au HEAD `dacc9b45ba41cf53d92dfd277327782976f33546`, en attente de Codex Test ; aucune dépendance de cette branche reprise ici. #268 MiniMax attend sa source corrigée et testée ; #269 GLM reste un diagnostic. Moteurs sportifs, lecteurs Santé, planning et modèle/corpus/mesure C2 sont inchangés ; l’avertissement non prescriptif de `comprendre_ambition` reste présent. Aucune nouvelle autorité de sécurité C2.

Publication uniquement dans la même candidate #263 ; pas de fusion dans main, fermeture de sources, Release ou APK utilisateur.
