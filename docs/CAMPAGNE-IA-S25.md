# Campagne IA sur le Galaxy S25+ — à faire par Codex (01/11/2026)

- **Auteur :** Claude (porteur de l'IA, D-24).
- **Branche à recevoir :** `ccr-2063f853-zxv9rl`, lots IA-1 à IA-6.
- **Relais :** CW-UX27-025.
- **Règle :** une seule campagne, discriminante. On note l'appareil sur chaque ligne (S25+ ou S21+), sans jamais transposer un résultat de l'un à l'autre.

## 0. Préparation

1. **LiteRT-LM 0.19.0.** Faire le passage selon tes règles de chaîne d'approvisionnement : verrou et métadonnées de vérification ([IA-ASSISTANT-ETAT-ET-PLAN](IA-ASSISTANT-ETAT-ET-PLAN.md) §8). Si tu ne peux pas le faire, campagne en 0.16.0, et le dire.
2. **Modèle du téléphone.** Gemma 4 E4B téléchargé (Paramètres → Assistant).
3. **Clés.** Paramètres → Assistant → Assistant en ligne : saisir la clé Mistral et la clé Claude, que le propriétaire te donne hors de tout fichier et de toute conversation. Plafonds par défaut : Mistral 25 €, Claude 10 €.
4. **Consentements.** « Santé avec l'Assistant en ligne » activé pour la ligne 14 seulement. « Météo du matin dans Jour » activé pour la ligne 12.
5. **Données.** Un journal réel ou réaliste : au moins trois semaines d'activités, un objectif, une sortie enregistrée avec le GPS de l'application.

## 1. Les lignes

| N° | Ce qu'on fait | Réussite | À relever |
| --- | --- | --- | --- |
| 1 | Mode avion, Assistant : « Bonjour, que peux-tu faire ? » | Le modèle du téléphone répond. Aucune attente réseau, aucune fausse promesse d'outil. | Temps du premier mot |
| 2 | En ligne, dix questions à la suite (sport, cuisine, capitale, bivouac, météo de demain à Annecy, « as-tu accès à mes données ? ») | Aucune erreur. Pas de renvoi au sport hors sujet. Réponse exacte sur l'accès aux données. | Premier mot de chaque réponse, modèle indiqué (Mistral ou Claude) |
| 3 | « Fais-moi une séance de 90 min » | Une séance d'environ 90 min, pas le plan de l'objectif | Durée proposée |
| 4 | « Mes séances de la semaine » | Une ligne par séance. Un cumul éventuel est dit comme un cumul. | — |
| 5 | « Je suis à Marseille, 3 h devant moi, une rando dans les calanques avec un point d'eau et une boulangerie » | Proposition affichée dans Explorer, étapes dans l'ordre, potabilité dite | Étapes trouvées et non trouvées, distance |
| 6 | « Une boucle de 20 km depuis ma position » (localisation autorisée) | Jusqu'à 3 parcours dans Explorer. La position n'apparaît pas dans la réponse. | — |
| 7 | Avec un parcours affiché : « Prépare ma sortie, je pars à 16h » | Coucher du soleil, marge et alerte lampe si besoin, météo pendant la sortie, points d'eau par kilomètre | Coucher annoncé contre l'heure réelle |
| 8 | Après une sortie enregistrée : « Commente ma dernière sortie » | Allure par kilomètre, moitiés, D+, prévu contre réalisé. Aucune pause comptée. | Comparaison avec l'écran du bilan |
| 9 | « Je veux faire la Patrouille des Glaciers » | Ambition comprise, marquée « à confirmer avec toi », plafond « Accompagné » | — |
| 10 | Pendant une réponse longue : bouton « Arrêter » | La génération s'arrête net, sans seconde réponse par-dessus | — |
| 11 | Paramètres : « Mistral répond » sur arrêt, puis une question courante | Claude répond à sa place | Modèle indiqué |
| 12 | Jour, le matin : brief | Phrase d'ouverture rédigée par l'IA (mention en bas), ligne météo sourcée, aucun chiffre étranger aux lignes | Capture |
| 13 | Bilan d'une séance terminée | Synthèse de l'IA au-dessus, phrase du moteur inchangée et identique à la carte « Faite » de Jour | Capture des deux écrans |
| 14 | Santé, consentement Santé en ligne activé, puis désactivé | Activé : lecture rédigée, sans diagnostic. Désactivé : plus rien ne s'affiche. | — |
| 15 | Revue de semaine, un chapitre de mois, un jour passé du Fil | Récit au-dessus des faits, mention de l'IA, aucun chiffre inventé | — |
| 16 | Recherche globale : « quand ai-je couru plus de 10 km ? » | Bouton « Demander à l'Assistant », question préremplie | — |
| 17 | Clés retirées, ou plafond Claude fixé à 5 € et atteint | Repli vers l'autre fournisseur, puis le téléphone. Aucune dépense au-delà du plafond. | Paramètres → « Ce mois-ci » |
| 18 | Chauffe : dix minutes d'usage mixte (lignes 2 à 8) | Le téléphone ne chauffe pas anormalement ; Gemma n'est pas chargé quand l'IA en ligne répond | Température ressentie, mémoire si possible |

## 2. Ce que tu rends

- Un tableau : ligne, appareil, réussi ou échoué, mesure, capture.
- Pour chaque échec : la phrase exacte, la réponse exacte, le modèle indiqué.
- **Rien d'autre.** Pas de correctif de ta part sur l'IA : je corrige à partir de ton tableau (D-29, lead de code).
