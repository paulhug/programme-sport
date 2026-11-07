# CI115 — premier Autoriser sur l'AVD C10 indépendant

Source exacte `9b7ccc6ba366153d3f4ef185f2d20feed3ac6d3d`, APK SHA256 `b9e1cd6e2139c205120d3f5e38f49d5a2b7c192ddd1a7d846b62bdf33680ef2e`, certificat Preview historique `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. AVD **déjà existant** `D20_C10_API34_20261102`, Android14/API34, ancien Debug avec marqueur `no_backup/native-durability-disposable=fixture-only`. Preview était absente, y compris liste des packages conservés après désinstallation ; installation initiale du seul APK9b7, empreinte installée vérifiée. Aucun consentement carte Preview antérieur possible sur cette installation neuve.

Diagnostic demandé par #347/6712168457 et6712180590. Ma position via l'UI, position synthétique d'émulateur, permission Android uniquement cette fois-ci. [Vue neutre avec première invite privée](autoriser-avant.png). Clic effectif Autoriser au centre294/707 du rectangle frais `[179,644][409,770]`, sans autre action ni navigation pendant la trace. Invite disparue ; même vue toujours neutre, avec Chargement des détails de la carte.

[Vidéo brute](autoriser-continu.mp4), produite par screenrecord Android existant, sans pilote/appAndroidTest ajouté. Limite demandée40s ; métadonnées Windows : durée35,9886s,540×1200,environ5,196images/s,724858octets. **Le premier clic a précédé la réception de l'ordre de fermeture du principal** : deux AVD actifs, environ415Mo disponibles sur16Go, contention et latences de capture. Le délai strict10s n'est donc pas qualifié par ce lot.

| Capture | Cible depuis la commande de clic | Fin réelle de capture côté hôte |
| --- | --- | --- |
| [01s](autoriser-apres-01s.png) | +1s | +4,302s |
| [05s](autoriser-apres-05s.png) | +5s | +8,194s |
| [10s](autoriser-apres-10s.png) | +10s | +13,593s |

Les noms de fichiers expriment les cibles, pas des instants exacts des pixels. La commande de clic s'est terminée à+0,799s. [Chronologie brute](autoriser-observations.txt) ; ses booléens après10s sont relevés après la dernière capture, pas à l'instant exact10s. Aucune géographie dans ces captures. Aucun Réessayer visible dans l'arbreUI, donc aucun clic de remplacement inventé.

Conformément à Work6712311726, fermeture **normale** du seul AVD principal ensuite, sans reset/effacement/désinstallation ; son répertoire/import/témoin conservés. Environ2,3Gio libres après cette fermeture. [C10 seul, même vue après stabilisation](apres-stabilisation-meme-vue.png) : encore neutre. Aucune navigation Jour→Explorer, aucun restart, cache effacé, renderer modifié ni nouvelle tentative de consentement pour produire ce constat.

[Haut du relevé lu ensuite dans Paramètres](diagnostic-compteurs-premier-autoriser.png) : fournisseurOpenFreeMap,34tuiles demandées/10reçues/24enattente,0revalidation. RéponsesHTTP200 affichées, transports9,888–13,023s. [Rapport de processus](diagnostic-premier-autoriser.png) :28HTTP200 cumulés,0erreur/429/503, MapView1création/1destruction. Ces compteurs sont lus **après sortie vers Paramètres** et ne distinguent pas les tuiles avant/après consentement ; compteurs de processus et fenêtre de diagnostic ne sont pas équivalents. Ils ne donnent ni la cause du fond neutre ni le temps de rendu.

[Fond global constaté coché après la trace](reglage-global-carte.png), aucun changement de ce réglage dans la séquence. Style attaché/chargé non mesuré directement dans la vue initiale : un état retrouvé après recréation ne lui est pas attribué. Le diagnostic de position existant expose ces drapeaux, mais revenir à Explorer aurait recréé la vue. Ce manque de preuve est conservé, sans nouvel instrument ni inférence à partir des HTTP200.

Verdict : **rouge visuel constaté après un premier Autoriser réel**, cause et seuil strict10s non qualifiés. Principal fermé normalement et conservé, aucun téléphone ni upgrade3db, aucune préférence/consentement modifié parADB, aucune donnée propriétaire, aucun reset/désinstallation/CI. Captures privées reprotégées et Preview C10 arrêtée ; contrôle final : permissions de position précise et approximative revenues toutes deux à false après expiration automatique. Les8PNG, vidéo et chronologie sont bruts ; aucun nouveau manifeste.
