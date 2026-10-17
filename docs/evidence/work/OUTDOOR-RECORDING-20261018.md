# Outdoor réel Android — lot du 18 octobre 2026

PR95, branche Work `work/substantial-convergence-20261017`, départ `78f02d7e078271c3595c200ce08c9b8a2003cfec`. Checkpoint de développement `67660fab68ea8175fdcfe33e6af9e0782499467e`. Les 93 tests du lot précédent restent historiques, pas une nouvelle campagne. Aucun APK, signature, Release, changement de version ou intégration Samsung.

## Parcours effectivement raccordé

Depuis Outdoor → ouvrir le volet de préparation → **Enregistrement de la sortie**. Choisir la sortie préparée, ou une activité libre : marche, randonnée, course, trail, vélo, VTT, vélo longue distance. **Enregistrer cette sortie** ouvre un consentement distinct pour la conservation des positions ; les permissions Android suivent si nécessaires. Un refus ou une annulation ne crée aucune trace. Le droit de notification est demandé avec les droits nécessaires, sans deux dialogues système concurrents.

Le service privé de premier plan reçoit GPS/réseau Android, ne lit aucune dernière position en cache, exclut les observations périmées/rétrogrades par horloge monotone et transmet les mesures au recorder Grok. Seules les altitudes réellement fournies sont transmises. Le moteur classe les points aberrants, imprécis, immobiles et les trous de signal ; aucun trajet prévu ne remplace ces mesures. Les pertes connues de signal et les périodes actives terminées sans observation récente sont signalées comme trace incomplète ; une longue pause volontaire n’est pas confondue avec une panne GPS. La durée de déplacement provient des intervalles admissibles ; l’horloge depuis départ est distincte et inclut les pauses. La distance est annoncée insuffisante en l’absence de mesures utiles, jamais remplacée par la longueur prévue.

**Pause** retire le fournisseur. **Reprendre** exige une nouvelle action volontaire et la permission ; la première observation devient une nouvelle ancre, sans segment à travers la pause. **Terminer** fonctionne aussi en pause. La fin conserve une activité dans l’historique Outdoor, distincte du parcours préparé. Son récapitulatif et son export GPX sont accessibles depuis ce volet. Le GPX n’a ni heures ni altitudes fabriquées, ne contient pas les points exclus, et conserve les ruptures. Le lecteur GPX sécurisé Android existant reste inchangé.

Fermer le volet, changer d’écran ou recréer l’activité ne possède pas le fournisseur : le service et le runtime Application continuent indépendamment. Le système/OEM peut les arrêter. Le service est NOT_STICKY, sans démarrage au boot ni redémarrage GPS silencieux. Après perte du processus, le journal effectivement relu est montré **interrompu**, avec reprise volontaire et trace incomplète ; la période sans échantillons n’est pas reconstruite. Une erreur d’écriture arrête l’acquisition et ne revendique pas le point non engagé.

Les commandes sont aussi accessibles dans le suivi plein écran. **Quitter le guidage** quitte seulement cette vue ; pause et fin d’enregistrement ont leurs commandes distinctes. Le repère géométrique dans le parcours ne devient jamais une distance réalisée. Les positions fraîches du service peuvent alimenter le même hôte MapLibre et le calcul de position sur le tracé ; aucun second RouteController ni moteur de routage. Les fonds en ligne restent soumis au consentement dédié pour la zone privée.

## Architecture, contrat Grok et défauts démontrés

Source : lab PR9 `50a70b138c669512699ecaf0592ea51582c1270b`, contrat G49-WORK. Port sélectif `OutdoorUse.Session`, `ActivityRecorder`, `RecordingRecovery` et partie enregistrement d’`OutingStore`. `osm-topology-lab` n’est pas ajouté globalement au produit. Les fonctions CoursePlan/import/offline non raccordées ne sont pas simulées. Le noyau géodésique Android RouteMath remplace seulement l’appel utilitaire CoursePlan.metres ; aucun deuxième calculateur de parcours.

Le stockage fichier en clair du laboratoire est remplacé par une frontière `OutingPersistence`, implémentée par `EncryptedOutingPersistence` : AES-GCM, clé locale Android Keystore, authentification de l’ID/rang de chaque frame, écriture forcée et stockage privé hors sauvegarde système. Les marques et points survivent indépendamment d’un résumé final. Un suffixe incomplet peut être ignoré et réparé au prochain ajout ; un échec d’authentification n’est jamais remplacé par un journal vide. Suppression ciblée avec confirmation. Les échantillons exclus admissibles à la sérialisation restent dans le journal ; aucun log de coordonnées.

`loadRecording.elapsedMs` reste zéro conformément à la limitation source. Les statistiques récupérées passent par **RecordingRecovery** ; l’horloge départ/fin ne devient connue que si les marques existent. Les durées de déplacement et la distance restent celles des mesures classifiées.

Corrections d’intégration à transmettre à Grok :

- Après GAP, le point admissible suivant doit établir une nouvelle ancre : le comparateur source restait sinon attaché à l’ancienne position et pouvait répéter GAP indéfiniment.
- Une pause sans point PAUSED doit casser le raccord à la relecture et à l’export. Les marques portent une frontière **afterSamples**, dérivée de l’ordre réel des frames, pas d’une position ou d’une heure inventée.
- Une pause et le dernier point peuvent avoir le même timestamp. La contre-épreuve Android a démontré la perte d’un tronçon si la relecture n’utilise que l’heure ; l’ordre du journal conserve le tronçon déjà mesuré. Le fallback temporel reste conservateur pour une marque ancienne dépourvue d’ordre.
- L’export source GpxExchange rassemble tout en un segment. `RecordedGpx` porte sa sortie avec les ruptures réelles ; il ne remplace pas le lecteur Android sûr.

## Relais Work → Claude — VALIDÉ TECHNIQUEMENT / DÉCISION PRODUIT OUVERTE

HEAD Claude final vérifié : `0da9c8c0e27543b28a4148b0e387e65eff39107f`. Les commits depuis `6c92a791` concernent L-CL-24 et la relecture du développé couché ; aucun relais canonique ni chevauchement Outdoor détecté. Ils ne sont pas fusionnés dans ce lot.

Claude dirige la finition et peut adopter, adapter ou remplacer cette présentation. Les commandes emploient les composants Material existants. Aucun travail graphique L-CL-23/24 modifié.

| État disponible | Actions réelles | Information à préserver dans l’Experience |
| --- | --- | --- |
| Aucun enregistrement | Choisir activité/parcours, demander le démarrage | Consentement explicite distinct de l’ancienne position éphémère |
| En cours | Pause, terminer, consulter le guidage | Distance mesurée, durée entre mesures, horloge depuis départ, prévu séparé, qualité et données insuffisantes |
| En pause | Reprendre volontairement, terminer | Aucun fournisseur actif ni raccord de mètres à la reprise |
| Interrompu | Consulter le journal relu, reprendre ou terminer | Trace incomplète ; période perdue inconnue ; pas de reprise GPS silencieuse |
| Terminé | Relire, exporter GPX protégé, supprimer avec confirmation, démarrer une autre activité | Réalisé indépendant du prévu et retraits/exclusions conservés |

Fichiers à examiner : `OutdoorRecordingPanel.kt`, insertion dans `RoutePlanner.kt`, slot de commandes dans `OutdoorRoute2027.kt`. Les couches Android restent `OutdoorRecordingRuntime.kt` et `OutdoorRecordingService.kt`. Examiner la place des commandes, le double sens de « suivi », le message de pause, la reprise après interruption, l’ordre du récapitulatif et la distinction horloge/durée mesurée. Aucune capture physique nouvelle ; les tests de composants ne valent pas validation de la direction artistique.

## Qualification et limites

Source qualifiée publiée : `ce45b782b6d99b62222633bbc9d993496da45ad2`, arbre `1dd9b2a0bf88edd594b5856b270f9cfa4bb40680`. **33 tests distincts verts : 8 moteur JVM, 18 hôte Android/Robolectric, 7 Python de sécurité.** Les huit cas de service comprennent quatre scénarios exécutés sous API34 puis API36. Les reprises ne sont pas additionnées. Compilation Android/Samsung AAR officiel et dépendances strictes ; pas de gate complet.

Les trois parcours Compose éprouvent l’annulation du consentement, le vrai service démarré par la commande UI avec pause/fermeture-restauration/reprise/fin, et l’accès depuis le véritable hôte RoutePlanner. Les sept cas runtime relisent de nouveaux magasins privés chiffrés, détectent corruption et suffixe incomplet, excluent le temps perdu du déplacement et distinguent une longue pause d’une perte de signal. La dernière optimisation des compteurs et le diagnostic de couverture ont été qualifiés par reprises ciblées du runtime uniquement.

**25 contrôles du manifeste Preview fusionné réussis**, sans packaging d’APK ; gardes positifs et négatifs du type de service, export, permissions, sauvegarde et réseau. [Union et reçus](outdoor-recording-20261018/qualification.json), [empreintes des 21 fichiers du lot](outdoor-recording-20261018/source-files.json), [manifeste fusionné](outdoor-recording-20261018/merged-preview-manifest.json). Le dernier log CLI de couverture est partiel dans le répertoire synchronisé ; XML des sept cas, sortie de processus 0 et extrait du daemon « BUILD SUCCESSFUL » sont conservés sans lui inventer une fin. Les autres logs et les tentatives rouges restent accessibles dans [les preuves](outdoor-recording-20261018). Tentatives rouges conservées : horloges de fixture incohérentes, ordre d’arguments Gradle incorrect (aucun test lancé), puis véritable défaut de frontière à timestamp égal. Les assertions de distance et de refus restent intactes.

Non qualifié physiquement : GPS/précision, MapLibre/GPU, Keystore matériel, écran éteint, Doze, restrictions énergétiques et arrêt OEM sur Galaxy. Pas de WakeLock ni d’exemption batterie imposée. Le suivi en direct lit les compteurs déjà calculés par Grok ; il ne rejoue pas toute la géométrie à chaque callback. RecordingRecovery reste utilisé à la relecture et à la fin. Aucun benchmark Galaxy n’est déduit de cette réduction du travail.

Le journal séparé est consultable dans Outdoor et exportable en GPX ; il n’est pas encore projeté automatiquement dans le journal sportif/Coach, ni inclus dans la sauvegarde chiffrée générale. Cette limite évite une fusion ou un double comptage de performances non qualifié ; aucune réalisation existante n’est modifiée.

Aucune carte hors ligne nouvelle promise. Aucun vrai arrêt forcé de processus Android ou test instrumenté exécuté dans cet environnement. La recréation d’objets, de service/activité Robolectric et la relecture depuis de nouveaux magasins sont des simulations déterministes, pas des preuves Galaxy. Aucune APK à installer.

Référence Android vérifiée pour les conditions de lancement et le type de service : [Foreground service types — Location](https://developer.android.com/develop/background-work/services/fgs/service-types#location), consultation du 18 octobre 2026. Le code ne demande pas de localisation permanente ; Android peut refuser un lancement hors des conditions autorisées.
