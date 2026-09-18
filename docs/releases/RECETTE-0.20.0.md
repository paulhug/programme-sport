# Vérification du lot interne 0.20.0

546 tests applicatifs réussis : 234 moteur, 56 connecteurs et 256 Android locaux, sans échec ni test ignoré. Les cinq tâches complètes ont réussi avec vérification stricte des dépendances.

Analyse Android : zéro erreur et trois avertissements non bloquants (deux UseKtx existants et un appel superflu au nettoyage parent du lecteur). Les captures des saisies de 42 km et du Luc Léger ont été examinées. Les neuf tests des outils de sécurité et les 22 contrôles du fichier compilé sont validés. La signature correspond au certificat essai 2 sauvegardé. L’archive vérifiée contient les sources exactes de cette compilation ; aucun APK n’est envoyé.

| Suite | Contrôle du lot |
| --- | --- |
| ExtendedRunningTest | Les six distances exactes, temps h:mm:ss, référence longue exigée, score partiel libre, sauvegardes au-delà de 20 km, séquence des paliers, PCM, audio absent, valeurs impossibles, panne tardive et comparaison séparée |
| ExtendedRunningJourneyTest, API 34/36 | Saisie de 42 km en heures, restauration sans doublon ; palier/navette séparés et validation ; panne audio après saisie avec préférence concurrente ; préparation avec audio obligatoire |
| ShuttleAudioTest, API 34/36 | Refus de priorité, volume nul, perte de priorité, aucun redémarrage silencieux et suppression du fichier audio temporaire |
| UpgradeTest, API36 | Migration 15→16 ajoutée aux migrations antérieures ; événements et état conservés |
| Suites existantes | Moteur, Health Connect et doublons, cartes et GPX, séances, douleurs, verrouillage, révisions, tests de musculation, Cooper et 5 km |

Les cinq tâches complètes sont requises : moteur, connecteurs, tests Android locaux, assemblage preview et lint preview. Dépendances vérifiées en mode strict, sans filtre ni réécriture. Le conditionnement vérifie l’identité des sources compilées et du paquet contrôlé.

Robolectric et rendu natif local : ces essais ne remplacent pas la recette sportive et sonore sur Galaxy. Aucun résultat sportif réel, verdict Play Protect ou connecteur Samsung direct n’est simulé comme une réussite.
