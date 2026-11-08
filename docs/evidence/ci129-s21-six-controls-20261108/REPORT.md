# CI129 — six contrôles physiques S21+ — 8 novembre 2026

Recette demandée : #347/6720287502 et Claude #285/6720210728. S21+ Samsung SM-G996B, Android 15/API 35. Aucun S25+ ciblé.

## Identité et protection des données

- SOURCE_REVISION embarquée : `ff86876e168f68e101294b6e4d07743055ae34f4`.
- APK de l’artefact `13607197028` du run `42451571615`, désigné CI129 par le relais. BuildConfig porte `RECIPE_RUN=121` : conserver cette distinction.
- Preview `com.programmesport.adaptive.preview`, version 0.48.1-cw029/code 59 ; SHA-256 `9e88dc285942c0c708069a77a80cc69669f9f291b30700fb52315b9df9333901`.
- Certificat vérifié : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- Mise à niveau depuis CI114 `22477fc0` par `adb install -r` ; UID et première installation conservés. Aucun clear, uninstall ou reset. Aucun autre APK installé. Démarrage à froid Android : TotalTime 272 ms ; ce n’est pas une mesure de disponibilité complète de tous les écrans.

## Résultats exécutés

| Contrôle | Observation physique | Verdict |
|---|---|---|
| Carte | Premier « Autoriser » réellement présenté ; fond vectoriel visible sans quitter la vue. Recherche Marseille : centrage observé, actions optionnelles affichées, aucune sortie/itinéraire démarré. Mode avion ON, aucun réseau par défaut ; retour Jour puis Explorer : fond visible et mention Hors ligne. Mode avion remis OFF. | Fonctionnel PASS. Pas de seuil de latence revendiqué. |
| Sauvegarde | Export unifié chiffré créé et vérifié : 101030 octets, SHA-256 `c739e5d8df7643e6c248c98b187fc09d4a1c1d1e54532d7a6e6183960c588a99`. Aperçu : 21 événements Journal, 0 version/0 correction Santé. Restauration réelle du courant, puis de l’ancien Journal eaa99 (3 événements, export UI 0.46.0). Message observé : « Restauration terminée. Les données du fichier ont été vérifiées. » État courant ensuite restauré, séance unique retrouvée. | PASS pour ces fichiers. Santé brute non vide non qualifiée. |
| Santé | Sans lecture accordée, le bouton manuel ne produit aucun changement visible. Accord des lectures demandées via Android, puis nouvel appui : état et dernière synchronisation inchangés. Automatique observé OFF, non activé pour contourner le défaut. Carte d’état lisible ; réouverture sans chargement persistant. | ÉCHEC du déclenchement manuel. Aucun type indisponible exercé : couleur non qualifiée. |
| Assistant | Six questions distinctes : allure 10 km/50 min → 5:00/km ; semi à 5:00/km → 1 h 45 min 29 s ; culture → limite sans connexion ; identité → identité Programme Sport ; suivi → aucun objectif dans l’instantané ; absurde → limite sans modèle local. La dernière réponse concerne bien la dernière question, sans reprise d’une réponse ancienne. | Aiguillage dernière question PASS. Moteur affiché Gemini Nano indisponible ; aucune génération par modèle qualifiée. |
| Corps | La synthèse hebdomadaire et la Carte corporelle sont deux parcours différents. Dans la vraie Carte corporelle, toucher Épaule/Gauche/Avant allume la zone et affiche « Sélection : Épaule · Gauche ». Vidéo native 8 s conservée. | Fonctionnel PASS ; seuil inférieur à 100 ms non établi par ce relevé. |
| Outdoor | Marche de test démarrée, Pause → En pause, Terminer confirmé, résumé honnête « Sortie trop courte pour être mesurée / Trace incomplète ». Supprimer puis sa confirmation : retour carte du premier coup, sans nouvel essai. Service d’enregistrement absent ; Fil final : une seule activité, la séance synthétique conservée, aucune sortie fantôme. | PASS pour les commandes. Aucun point GPS exploitable obtenu ; précision GPS non qualifiée. |

## Premier défaut reproductible et relais Work

Santé manuel dépend indûment de l’activation de l’automatique :

- `app-ui/src/main/kotlin/com/programmesport/adaptive/SyncHubScreen.kt:178` : READ_NOW appelle `vm.healthAuto.onVisible(); vm.healthAuto.readNow()`.
- `connectors/src/main/kotlin/com/programmesport/HealthAutoReader.kt:45-49` : `!config.enabled` renvoie DISABLED avant la lecture, même pour une demande forcée.

Attendu : un appui manuel effectue une lecture ou expose une cause/action claire, sans obligation d’activer l’autosynchronisation. Observé : aucun changement, même après les droits de lecture. Correction à Work : séparer la demande manuelle du consentement aux lectures automatiques, en conservant les protections de permissions et de génération. Aucun code de production modifié sur le banc.

## Authentification et état final

Le S21+ était en Glissement sans code : l’export a d’abord été refusé clairement et a laissé un fichier vide. Le propriétaire a explicitement autorisé un PIN de banc temporaire puis son retrait. Export et restaurations ont ensuite utilisé l’authentification Samsung normale. Le parcours redemande le secret après authentification ; les cycles bornés ont abouti sans modifier les fenêtres de production (18,04 s pour le premier cycle courant ; 14,82 s pour l’ancien Journal). Les reprises précédentes expirées ne sont pas présentées comme un défaut confirmé de restauration.

À la fin : PIN retiré, Glissement/NONE vérifié ; mode avion OFF et Wi-Fi initial rétabli ; automatique Santé OFF ; trace de test supprimée ; service Outdoor absent ; Preview fermée pour terminer la localisation ponctuelle. Droits Santé de lecture accordés pour la recette, aucun droit d’écriture. Aucun fichier propriétaire ni numéro de série publié.

Preuves visuelles jointes : premier fond carte, centrage Marseille, réouverture hors ligne, dernière question Assistant, sélection corporelle et vidéo corporelle. Les captures de sauvegarde/Santé et du Fil ont été refusées/masquées par la protection ; elle n’a pas été désactivée. La vidéo carte brute reste conservée localement, sans prétention de seuil temporel.

**Verdict : recette physique exécutée, pas de vert global V1. Déclenchement Santé manuel à corriger ; génération IA, couleur d’un type indisponible et seuil Corps de 100 ms restent des limites explicites de preuve. Aucun D-60, campagne générale, nouveau build, CI ou publication Release lancé.**
