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

## 6. Outdoor : rideau de la carte, bandeaux, fin et bilan de sortie (captures du propriétaire)
**Bloquant V1.** Tous ces textes sont toujours au HEAD. Fichiers : `NativeMap.kt` (rideau « Carte et position »), `MapLoadStatus.kt`, `OutdoorLocationControls.kt`, `OutdoorRecordingPanel.kt`, `OutdoorRecordingBinding.kt`, `OutdoorRecording.kt`, `OutdoorRoute.kt`, `Forms.kt:279`. La suppression réutilise l'existant `TraceDeletion` : aucune nouvelle capacité.

### Le rideau de la carte
| Aujourd'hui | Attendu |
|---|---|
| « Carte et position » | **« Carte »** |
| « Région hors ligne · 0 prête(s) », « Importer une archive régionale », « 64 Mio par archive · 256 Mio et 20 zones partagés… » | Une ligne **« Cartes hors ligne · 2 »**, qui ouvre la gestion ; bouton **« Ajouter une carte hors ligne »**. Pas de tailles ni de quotas. |
| Bloc « État du fond » (fournisseur, tuiles demandées, reçues, revalidations, file OSM, « ce relevé reste en mémoire ») | **Retiré de l'écran.** C'est un diagnostic, qui va dans Paramètres › Détails techniques. |
| « Ma position · Localisation inactive » et quatre lignes d'explication | Un interrupteur **« Ma position »** et une ligne : « Utilisée seulement sur ce téléphone. » |
| Puce « Fonds en ligne » | Retirée : le fond est actif par défaut (D-46), l'interrupteur vit dans Paramètres. |
| « Couches facultatives » | **« Couches »** |
| « Hors ligne : tracé et tuiles déjà consultées en cache… », « Point plein : départ / retour », « Fais glisser, pince pour zoomer… » | Retirés. La légende s'affiche sur la carte, en petites icônes, seulement quand un tracé est visible. |
| « Topo 25 · ouvrir chez IGN ↗ », « Crédits IGN · Géoplateforme ↗ » | Une ligne en bas : **« À propos de la carte »** (crédits et liens). |

### Les bandeaux sur la carte
| Aujourd'hui | Attendu |
|---|---|
| « Fond de repli · réseau désactivé » | Une petite pastille **« Hors ligne »**, seulement quand on est vraiment hors ligne. |
| « Fond en ligne suspendu : aucune tuile n'est demandée tant que la position peut être révélée… » et « Autoriser les fonds autour de ma position » | **Une seule fois**, une carte courte : « Afficher la carte autour de toi ? Elle se charge depuis internet. » avec **Autoriser** et **Plus tard**. Une fois acceptée, elle ne revient plus. La garantie de confidentialité (D-50) ne change pas. |

### Terminer une sortie
La boîte « Terminer la sortie ? » propose **trois choix** : **Continuer**, **Terminer** et **Supprimer**. « Supprimer » demande une seule confirmation : « Supprimer cette sortie ? Rien ne sera gardé. » Puis plus rien n'est enregistré et on revient à Explorer. On peut donc jeter un essai ou un départ par erreur sans passer par le journal.

### Le bilan de sortie
- **Sortie trop courte** (moins d'une minute, ou distance non mesurable) : titre **« Sortie trop courte pour être mesurée »**, la durée (« 41 s »), puis **Supprimer** en bouton principal et **Garder quand même** en secondaire.
- **Sortie normale** : titre **« Marche · 3,2 km · 42 min »**, une grille de 3 à 4 chiffres (distance, durée, dénivelé, allure), puis **Garder dans mon journal** en bouton principal et **Supprimer** en secondaire. Un lien **Voir la trace**.
- **Retirés** : « Aucun itinéraire prévu : seules les mesures réellement enregistrées sont conservées », « Temps en déplacement mesuré : intervalles GPS retenus… », « N échantillons exclus du calcul », les doublons « Sortie libre » et « Activité terminée », « Consulter la trace source » et « Trace GPS » (fusionnés dans **Voir la trace**), « Pas encore dans ton journal sportif », « Préparer une autre sortie », « Fermer le bilan » et « Revenir à Outdoor » (un seul **Fermer**).
- L'avertissement « Vérifie accès, traversées et conditions sur place… » s'affiche **avant le départ**, au tracé d'un itinéraire, pas sur le bilan ni pendant l'enregistrement.

## 7. Revue de la visite S21+ (`b91`) contrôlée sur le HEAD `e09b91a4`
Une bonne part de D-58 est faite (Jour, Outdoor, Santé, Assistant). **Restent présents au HEAD, bloquants V1 :**

1. **Bandeau « Captures autorisées sur cette version privée, y compris Santé… »** (`MainActivity.kt:1249`) : il s'affiche en haut de presque tous les écrans. **Retiré de l'interface.** Le réglage reste dans Paramètres, avec sa phrase (`SettingsScreen.kt:166`).
2. **Identifiants internes visibles** dans le bilan de séance (`SelfCompute.kt:621`) : « Écart entre le prévu et les séries enregistrées pour : bridge, dead_bug, hip_stretch, squat, wall_pushup ». C'est un défaut. Écrire **« Moins que prévu sur : pont fessier, dead bug, squat… »** avec les noms français du catalogue, trois au plus.
3. **Bilan de séance** : « Séance abandonnée : aucune série faite, rien n'est compté ni à rattraper » devient **« Séance arrêtée avant la première série. »** « Proposition : rien n'est ajouté sans ta validation » est retiré (le bouton suffit). Le mot « déduit » sous un constat est retiré.
4. **Aperçu de séance** : le paragraphe « Durées prévues : séries estimées (tempo prescrit, sinon ≈ 3,5 s par répétition)… Le chrono réel sera le vôtre. » devient **« Durée estimée : 27 min. »** « Prise de repères sous-maximale : les quantités sont des cibles ajustables, pas une mesure de ta capacité » devient **« Une séance facile pour situer ton niveau. »**
5. **Assistant** : retirer le sous-titre « Téléphone : Gemini Nano : … » (`AssistantScreen.kt:346`) et le pied « Répondu par : … » (`AssistantResponderChoice.kt:35`). Si l'information est utile, une petite mention **« Calcul local »** ou **« Claude »** sous la réponse. La puce « IA : Application seule, sans IA » va dans le menu ⋮.
6. **Matériel** : 17 entrées « … · à confirmer », avec des noms anglais (« Leg extension · machine dédiée »). Les noms deviennent français (**« Extension des jambes · machine »**), « à confirmer » est retiré. Un matériel non coché s'affiche simplement non coché.
7. **« Samsung Health direct »** (12 occurrences) devient **« Samsung Health »**.
8. **Phrases encore défensives** : « rien ne s'allume » (Corps vide) devient **« Ton corps s'allumera après ta première séance. »** ; « ce n'est pas un calendrier » (Séances) est retiré ; le texte du Coup d'œil (« Aperçu exact du widget, calculé maintenant… sans réveiller le téléphone ») devient **« Le widget de ton écran d'accueil. »**
9. **« Tapez un exercice… »** (Recherche) devient **« Tape un exercice, un matériel, un objectif. »**

**Avant la Preview** : une nouvelle visite S21+ sur le SHA final, avec les mêmes 25 écrans en clair et un seul passage, plus les états de la carte Santé (D-57) et la fin de sortie avec « Supprimer » (D-58 §6). C'est le seul contrôle visuel restant avant la recette du propriétaire.
