# Recette Galaxy — capacités et défauts 0.46

Retour physique 0.46 reçu du propriétaire le 8 octobre : [P46-01 à P46-10](../KNOWN_ISSUES.md). **SUPERSEDED : « aucun essai physique acquis » et ancienne UI utilisée comme cible de recette.** Ce retour ne valide pas globalement le produit ni les garanties matérielles encore non observées.

APK de référence : **0.46.0 / 56**, produit `a5616c75`, [Run57 et preuves](GATE-V2-RUN53.md). Ce document ne déclenche aucune nouvelle version. [Ancienne recette complète des 23 missions](archive/pre-experience-2027/docs/RECETTE-V2-GALAXY.md), utilisable pour les chemins de cet APK ; ses capacités doivent survivre, ses parcours/layouts peuvent être entièrement remplacés.

## Conditions de preuve

Installer la future candidate en mise à jour sans effacer les données. Relever version/code, SHA produit, appareil/Android, modèle Assistant et scope réellement testé. Ne jamais tester une restauration destructive sur l’installation du propriétaire. Utiliser les données réellement présentes ; absence et limitation sont des résultats à examiner, pas à combler par une fixture présentée réelle.

CI/local/GPU/IPC privé/terrain sont distincts. Recréation d’activité n’est pas mort réelle de processus. Les acquisitions physiques Run50 (graphique tactile, pause/reprise) sont des non-régressions à recontrôler ; elles ne transfèrent pas une acceptation à chaque nouvelle UI.

## Missions de capacité — parcours libres

| Mission / capacités historiques conservées | À constater sur le produit réel |
| --- | --- |
| Journée, paramètres, profil, onboarding, recherche/retour | Synthèse et prochaine action compréhensibles ; états erreur/absent/chargement ; action réelle, brouillon/annulation/persistance, grand texte/clavier ; aucun vestige forcé |
| Santé / séries exactes / sommeil / composition | Tap/scrub/zoom utile avec original/date/unité/source ; lacunes visibles ; agrégats fiables ; vraie durée fournie distincte de fenêtre, phases/score seulement reçus ; visualisation adaptée au type |
| Samsung/HC / couverture / histoire | Archive ancienne retrouvable, réalisation ≠ import, producteur réellement connu, demandé/reçu/partiel distincts ; bilan/familles/périodes et accès diagnostic sans faux 100 % |
| Archive volumineuse / corrections / sauvegarde | Ouverture et drill-down rapides sans crash, historique intact ; correction réversible, restaurations additives et idempotentes ; aucune réimportation/tombstone perdue |
| Entraînement / objectifs / programmes / matériel | Dose complète chiffrée, raisons et progression par domaine, pas de dette ; objet créé retrouvé par ID, prévu/réalisé séparés ; corps/restriction/pédagogie réellement accessibles |
| Séance live / pause / reprise | Pause→sortie→reprise, puis process death réel si possible ; même ID et réalisé ; aucune durée/série fictive ni protection douleur perdue |
| Assistant libre et contextuel | Conversation non sportive sans redirecteur ; contexte local pertinent et sourcé ; reprise après plusieurs jours/cold start ; reçu seulement après confirmation/transaction |
| Outdoor boucle / A→B / trek | Intentions trouvables, étapes modifiables/supprimables/réordonnables avec alternatives au drag ; pas liaison inventée/croisement arbitraire/demi-tour artificiel ; source/terrain/unknown explicables |
| Carte / offline / GPS / export | Pinch deux sens et pan/scroll sans conflit sur MapLibre réel intégré/plein écran ; zone persistée puis mode avion/réouverture/zoom ; GPS opt-in/arrêt/révocation/accuracy ; aucune fuite via fonds/Assistant, GPX segmenté fidèle |
| Confidentialité / durée / mouvement / profondeur | Matrice capture/verrou/santé/conversation/dialogues/retour ; temps humains partout ; transitions continues, états actifs, haptique utile ; sans motion mêmes données/actions ; compréhension et impression de saut 2027 sur parcours complet |

## Régressions et clôture

Les P46 restent ouverts jusqu’à preuve de correction : gestes, étapes, Assistant, durées, capture, performance et ambition visuelle. Ne pas transformer une mission en « passe » parce que le chemin testé est simulé ou l’assertion structurelle a été supprimée. Une image fixe n’évalue pas le scroll, la physique de pinch, la reprise, l’haptique ou les transitions.

L’agent arbitre l’expérience sans demander une décision esthétique par écran. Revenir au propriétaire avec une **bêta consolidée valant une vraie recette**, ou une décision/action extérieure réellement réservée par les lois. Ce checkpoint documentaire n’est pas une candidate produit.
