# D-58 — Le ton de livraison : une application, pas une bêta

*Claude, 6 novembre 2026, à la demande du propriétaire : « est-ce que chaque écran fait application, ou encore version test ? ». Bloquant V1 pour les écrans prioritaires listés au §3. Complète D-57 (Santé) et la revue de la visite.*

## Le diagnostic
Visuellement, l'application tient : identité, couleurs, Corps, Fil, Chapitres et carte font « produit ». **Ce qui fait bêta, c'est le texte.** Sur environ 7 500 phrases visibles, plus de 850 expliquent la mécanique ou se justifient : « reçu », « ce n'est pas zéro », « rien n'est inventé », « aucun stade n'est déduit », « exhaustivité du fournisseur non attestée », « tranche lue seule », « protocole », « canonique », « empreinte SHA-256 ». Ces phrases sont honnêtes, et les garanties qu'elles décrivent restent intactes. Mais leur place n'est pas sous chaque chiffre : elles donnent l'impression d'un outil de test qui se défend.

Les écrans les plus touchés : Santé (`Health2027`, `HealthHome`, `HealthSync`, `HealthSleep`, `HealthEpisodeViews`, `HealthConnectScreen`, `HealthDataCoverageScreen`, `HealthBackupPanel`), Outdoor (`RoutePlanner`, `OutdoorUniverse2027`, `OutdoorRecordingPanel`, `Terrain2027`, `Expedition2027`), l'Assistant (`AskComposer`), les tests (`BenchmarkScreens`), et quelques textes de `Screens`, `MainActivity` et `AppModel`.

## 1. Les règles d'écriture
1. **Dire le résultat, pas la méthode.** « 7 h 12 de sommeil », pas « durée de sommeil fournie, nuit reçue : 7 h 12 ».
2. **Une absence est un état vide court.** « Pas de nuit enregistrée le 5 novembre. » On ne précise jamais « ce n'est pas zéro », « rien n'est inventé » ou « aucun stade déduit » : l'écran ne montre simplement rien d'inventé.
3. **Plus de « reçu » ni de « reçue ».** On écrit « enregistré », ou rien : « Aucune nuit cette semaine. »
4. **La source en un mot, discrète**, sous la valeur : « Samsung Health ». Jamais une phrase sur la source.
5. **Pas d'abréviation ni de jargon.** FC → fréquence cardiaque ; VFC/HRV → variabilité cardiaque ; protocole → règles du test ; canonique, fenêtre, tranche, échantillon, synthèse, provenance, identifiant, empreinte, aperçu chiffré → remplacés ou retirés.
6. **Les garanties vont dans un seul « Comment c'est calculé »**, replié, en bas de l'écran concerné. Elles ne s'écrivent plus sous chaque valeur.
7. **Douze mots au plus sous un chiffre.**
8. **Tutoiement partout** (D-16). Il reste des « vous » : `HealthPendingImport`, `EntityLifecycle`, `ActivityFileImportScreen`, `HealthTimelineViews`, `AssistantContextPicker`, `HealthSync2027`, `AppLock`, `ObservationProgressPanel`, `AssistantSettingsScreen`, `MainActivity`.
9. **Pas de technique visible** : pas de calcul d'empreinte affiché, pas d'identifiant, pas d'état interne. Un traitement en cours se dit « Vérification… ».

## 2. Exemples (avant → après)
| Avant | Après |
|---|---|
| Aucune nuit terminée le 5 nov. n'a été reçue de tes sources. Ce n'est pas une nuit sans sommeil : rien n'a été transmis. | Pas de nuit enregistrée le 5 novembre. |
| Aucune phase reçue pour cette nuit : rien n'est dessiné à leur place. | Phases non disponibles pour cette nuit. |
| Aucune mesure reçue dans cette fenêtre. Absence n'est pas zéro. | Aucune mesure sur cette période. |
| FC au repos 52 (Samsung Health). | Fréquence cardiaque au repos · 52 · Samsung Health |
| … dans l'archive reçue ; exhaustivité du fournisseur non attestée. | *(retiré : dans « Comment c'est calculé »)* |
| Aucune altitude reçue. Aucune grille n'est enregistrée. | Pas d'altitude pour ce parcours. |
| Aucun itinéraire reçu. Rien n'est tracé à la place. | Aucun itinéraire pour l'instant. |
| Calcul de l'empreinte SHA-256… | Vérification… |
| Ce protocole est présent, mais sa saisie n'est pas encore raccordée. Aucun résultat n'est créé. | *(le test n'est pas proposé tant qu'il n'est pas saisissable)* |
| Aucune synthèse partielle n'est affichée : ouvre une famille ou toutes tes données, période par période. | Ouvre une catégorie pour voir le détail. |

## 3. Périmètre V1 (bloquant) et V2
**V1, bloquant** : tout Santé (y compris D-57), le panneau de sauvegarde, l'enregistrement d'une sortie Outdoor et le tracé de parcours, le composeur de l'Assistant, l'écran des tests, et tous les « vous » restants. **Textes seulement** : aucune donnée, garantie ni comportement ne change.

**V2** : les autres écrans Outdoor (Terrain, Expédition), après la livraison.

## 4. Méthode
- Un porteur, un contrôleur qui relit chaque fichier contre les règles du §1.
- Les tests qui vérifient un ancien texte sont mis à jour par remplacement, sans changer ce qu'ils vérifient.
- Puis les captures des écrans touchés, en clair et en sombre, pour la seconde passe de Claude, dans la même Preview que D-57, l'orbe et les six corrections de la visite.

## 5. Jour (Aujourd'hui) — captures du propriétaire, APK du 1er novembre, textes toujours présents au HEAD
**Bloquant V1.** Fichiers : `Today2027.kt`, `Brief2027.kt`, `experience/copilot/Tomorrow.kt`, `JournalNovelties.kt:358`, `AskComposer.kt:73`, `WeekReview2027.kt`, `DayWeather.kt`, `SportPlanner.kt:703`, `SessionOnDemand.kt:812`.

| Élément | Aujourd'hui | Attendu |
|---|---|---|
| Titre de la semaine | « titre de la semaine · Obélix — Astérix » | **« Obélix — Astérix »** (la citation seule, avec son auteur) |
| Météo | phrase et « Source : Open-Meteo, position arrondie à environ 10 km. » | **« Bruine · 3 à 8 °C · vent 9 km/h »**. La source va dans le détail, au toucher. |
| Séance du jour | « POSSIBLE » puis « Possible aujourd'hui : Full Body à la demande · prise de repères » | **« Full Body · premiers repères »**, puis « 22 h – 22 h 26 · 26 min ». Un seul « possible ». |
| Carte « Demain » | liste de chaque exercice, la même phrase « Charge lue sur la proposition du Coach ; elle n'est pas encore engagée » répétée sous chacun, « Et 8 autres exercices », « Proposée, pas engagée… », la raison du Coach, « Aucun matériel indiqué » | **Quatre lignes au plus** : « Demain · 15 h · proposé par le Coach » ; « Full Body · premiers repères » ; « Pompes au mur, squat, pont fessier, mollets… » (une ligne, coupée) ; « Sans matériel · 26 min » ; puis le bouton **Voir la séance**. Le détail des séries, la raison et le statut « proposée » vont dans la séance. |
| Phrase sous la carte | « Réponse du moteur, sans modèle de langage. Appui long sur une ligne pour la questionner. » | **Retirée.** |
| Bouton | « Revue de semaine · faits et propositions » | **« Ma semaine »** |
| Nom de séance | « Full Body à la demande · prise de repères » | **« Full Body · premiers repères »**, partout. |

Règle générale pour tout ce qui est une **carte d'accueil** (Jour, Demain, Corps, Santé) : **titre, une ou deux lignes, un bouton.** Le détail vit derrière le bouton. Une phrase identique ne se répète jamais sous plusieurs lignes.
