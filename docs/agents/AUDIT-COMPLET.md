# Audit complet de l'application : S21+, 21/11/2026

Build `a4ebac94f` (Programme Sport 0.48.1-cw029, debug), installé par `:app-ui:installDebug`. Une seule passe d'environ 1 h 30, avec le regard d'un nouvel utilisateur exigeant (référence : Samsung Health, AllTrails). Aucun code modifié, aucune clé ni aucun mot de passe saisi.

- **Captures :** [`device-captures/audit/`](device-captures/audit/). Les écrans Santé, Corps, Progrès, Le Fil, Assistant, une partie de l'accueil et Sauvegarde sont protégés à la capture (image noire). Leur texte, relevé dans l'arbre d'accessibilité, est dans [`device-captures/audit/textes/`](device-captures/audit/textes/).
- **Journal :** niveau E et `HealthImport` pendant toute la passe. **Aucun plantage** (tampon crash vide) et **aucune erreur de l'appli**. Seules apparaissent des lignes système Samsung sans rapport.
- **Contexte de l'appareil :**
  - Localisation système coupée : réglage non modifié par moi.
  - Health Connect : 31 permissions accordées.
  - Données fictives de la passe 2 présentes.
  - Clé Mistral enregistrée par le propriétaire.
- **Non testé, avec la raison :**
  - Création d'une sauvegarde : il faut choisir un mot de passe, et je n'en saisis pas.
  - Suppression d'un objectif : aucun bouton trouvé (voir n° 13).
  - Vraie marche de 2 min : sans localisation système, aucune position n'est reçue. J'ai testé le parcours à vide.

## Tableau des constats (trié par gravité)

| # | Écran | Problème | Gravité | Capture |
|---|---|---|---|---|
| 1 | Entraîner, séance du jour | « Commencer cette séance » sur « Prise de repères · corps entier » affiche « L'opération n'a pas pu être terminée. Relis l'état actuel avant de réessayer. » Reproduit 3 fois, y compris après une autre séance terminée proprement. Aucune exception au journal. **La séance du jour ne peut pas être lancée.** | BLOQUANT | [04](device-captures/audit/04-seance-pendant.jpg) |
| 2 | Bouton Play, séance proposée | Même message pour « Course facile à la demande ». Les deux séances proposées par l'appli sont inaccessibles. Seule la séance « maintenant » composée à la main démarre. | BLOQUANT | [06](device-captures/audit/06-seance-pendant.jpg) |
| 3 | Santé (Corps > Santé) | « Lecture de tes dernières semaines… » tourne plus de 20 s sans rien afficher. Sommeil, poids et FC (présents dans Health Connect) n'apparaissent pas. En tête : « Lecture à vérifier. Données indisponibles. Date de synchronisation inconnue », alors que l'import est « À jour · 21 nov. · 17 h 05 ». | BLOQUANT | [texte](device-captures/audit/textes/13-sante-bas2.txt) |
| 4 | Le Fil, fiche d'une course, Assistant | Les courses importées de Samsung Health n'ont **aucune distance** (« Non renseignée », cumul 0,0 km), alors que l'import Health Connect a confirmé `DistanceRecord`. L'assistant ne peut pas calculer d'allure. Pas de grille de cartes ni d'allure sur la fiche. | BLOQUANT | passe 9 |
| 5 | Séance en cours (séance libre) | Une séance lancée à 18:35 affiche dès le départ « Reprendre une séance conservée », « Durée totale inconnue : séance commencée avant que l'application mesure le temps » et « Durée non mesurée ». Le résumé de fin répète « Durée inconnue ». **La durée d'une séance neuve n'est pas mesurée.** | BLOQUANT | [08](device-captures/audit/08-libre-pendant.jpg), [11](device-captures/audit/11-fin-seance.jpg) |
| 6 | Séance libre, proposition | Paragraphe brut : « Le moteur indique : « 20 min demandées · 13 min proposées : aucune exposition démontrée comparable pour walk : leur dose reste celle du catalogue… enregistre tes séries réelles de walk (répétitions et charges)… » ». Jargon interne, mot anglais « walk », « répétitions et charges » pour une marche. | GÊNANT | [07d](device-captures/audit/07d-proposition.jpg) |
| 7 | Séance libre, proposition | Contradictions de durée : 20 min demandées, « ≈ 14 min » affiché, « 13 min proposées » dans le même écran, « 8 min : ce que laissent tes 20 min ». | GÊNANT | [07d](device-captures/audit/07d-proposition.jpg) |
| 8 | Fiche d'une ambition (détails) | Une dizaine de paragraphes incompréhensibles : « Le sceau décrit ce que le chemin sait préparer », « Aucune prescription fraîche ne correspond exactement au chemin tenu ; examiner une révision, sans déplacer une ancienne candidate », « La reconfirmation exige… », et des tests de 21 et 42 km pour un objectif de **pompes**. | GÊNANT | [33c](device-captures/audit/33c-ambition.jpg) |
| 9 | Création d'un programme | « Endurance de force : Pas encore de séances. Aucune méthode admissible pour ce périmètre exact. » (idem Gainage). Le programme « 50 pompes » est créé **sans aucune séance**. | GÊNANT | [31b](device-captures/audit/31b-confirmer-bas.jpg) |
| 10 | Création d'un programme | « Vérifier et créer mon programme » semble ne rien faire : la confirmation s'insère au milieu de la page, hors de l'écran. Il faut deux touchers sur « Créer mon programme ». Texte de confirmation : « Activités, séances et jalons : inchangés, puis inchangés ». | GÊNANT | [30b](device-captures/audit/30b-verifier.jpg), [32](device-captures/audit/32-programme-cree.jpg) |
| 11 | Ambitions | « Quelle sera ta première ambition ? », alors que 3 éléments sont actifs (plan adaptatif, course adaptative, objectif Cooper) et que le Coach place des séances « pour l'objectif Cooper · 12 minutes ». | GÊNANT | [26](device-captures/audit/26-ambitions.jpg), [27](device-captures/audit/27-objectifs.jpg) |
| 12 | Entraîner | « Aucune séance guidée cette semaine » affiché juste au-dessus de « Prochaine séance : Prise de repères ». | GÊNANT | [02](device-captures/audit/02-entrainer.jpg) |
| 13 | Ambition, Programmes d'objectifs | Impossible de **modifier ou supprimer** une ambition : la fiche ne propose que « Choisir une échéance » et « Mettre en pause ». Un appui long ne donne rien. « Programmes d'objectifs » dit « Ton premier ensemble d'objectifs ». | GÊNANT | [33c](device-captures/audit/33c-ambition.jpg), [39](device-captures/audit/39-programmes.jpg) |
| 14 | Corps | « Ton corps s'allumera après ta première séance », alors qu'une série vient d'être validée et que le journal compte 12 activités. | GÊNANT | [14](device-captures/audit/14-corps-onglet.jpg) |
| 15 | Assistant, sommeil | « Sur les 7 derniers jours ton sommeil moyenne 3,5 h, avec seulement 2 mesures (0,9 h à 6,1 h) » : une moyenne alarmante sur 2 mesures dont une partielle, puis un renvoi vers un médecin. La nuit fictive de 7 h n'est pas comptée. | GÊNANT | [texte](device-captures/audit/textes/24-ia-sante.txt) |
| 16 | Entraîner, séance complète | « Commencer cette séance » n'est accessible qu'après **7 défilements**. Toucher la carte « Prochaine séance » ne fait rien. Lancer la séance du jour prend 4 gestes ou plus. | GÊNANT | [03-fin](device-captures/audit/03-seance-complete-fin.jpg) |
| 17 | Séance en cours | Arrêter demande 4 gestes (Outils, Arrêter la séance, défilement, « Arrêter et garder la série ») : la confirmation s'affiche sous le pli et « Arrêter la séance » semble sans effet. | GÊNANT | [10](device-captures/audit/10-arret.jpg) |
| 18 | Séance proposée (Play) | « La source de cette allure n'est pas conservée dans la prescription. » répété sous chaque étape. | GÊNANT | [06](device-captures/audit/06-seance-pendant.jpg) |
| 19 | Explorer, sortie | Sans localisation système : « Localisation Android indisponible ; en attente d'un fournisseur… », sans bouton pour l'activer. L'enregistrement continue à vide. | GÊNANT | [19](device-captures/audit/19-sortie-en-cours.jpg) |
| 20 | Réglages | « IA locale : le modèle répond sur cet appareil », alors que Gemini Nano est « Indisponible » et que les réponses viennent de « Mistral · en ligne ». « Inférence locale activée » : jargon. | GÊNANT | [36](device-captures/audit/36-reglages.jpg), [43](device-captures/audit/43-reglages-assistant.jpg) |
| 21 | Création d'un programme | « Aucune lecture de modèle disponible. La préparation à partir de ta phrase reste utilisable. » et « Réessayer la lecture locale », affichés trois fois dans le parcours. | GÊNANT | [29](device-captures/audit/29-programme-propose.jpg) |
| 22 | Création d'un programme | « en mars » dans la phrase n'est pas compris : « Sans date d'échéance enregistrée ». | GÊNANT | [32b](device-captures/audit/32b-apres-creer.jpg) |
| 23 | Assistant, programme | 40 s pour répondre à « programme de 4 semaines pour courir 10 km ». Les autres réponses prennent 8 à 29 s, sans indication de progression. | GÊNANT | [texte](device-captures/audit/textes/23-ia-programme.txt) |
| 24 | Fiche ambition, confirmations | Formules internes : « Ambition et chemin conditionnel adoptés », « Reçu de l'adoption », « Préparé · rien n'est écrit », « Lu à l'instant dans ton journal. Si l'objet change avant ta validation, rien ne sera écrit. », « Priorité : 1 · propre à l'ambition ». | GÊNANT | [32b](device-captures/audit/32b-apres-creer.jpg), [34 (texte)](device-captures/audit/textes/34-pause-ambition.txt) |
| 25 | Fiche ambition, progression | Cinq avertissements méthodologiques empilés (convention de mesure, fuseau Europe/Paris, 12 semaines…) avant tout contenu utile. | GÊNANT | [33](device-captures/audit/33-ambition-bas.jpg) |
| 26 | Séance complète, séance en cours | Jargon d'entraînement non expliqué : « RIR 4 », « tempo 2-2-2 », « Échauff. ». « Poids du corps » est indiqué pour la marche et la respiration calme. | DÉTAIL | [03-bas](device-captures/audit/03-seance-complete-bas.jpg) |
| 27 | Séance proposée | Durée incohérente : 44 min dans Le Fil (« 15:00 – 15:44 »), 46 min dans l'aperçu Play. | DÉTAIL | [05](device-captures/audit/05-play.jpg) |
| 28 | Séance libre | L'ordre affiché change entre la proposition (Marche, Mobilité de cheville, …) et la séance (Mobilité de cheville en 1). | DÉTAIL | [07d](device-captures/audit/07d-proposition.jpg), [08](device-captures/audit/08-libre-pendant.jpg) |
| 29 | Fin de séance | Fautes d'accord : « 1 séries sur 4 », « 0 série(s) enregistrée(s) conservée(s) ». | DÉTAIL | [11](device-captures/audit/11-fin-seance.jpg) |
| 30 | Séance en cours | « Pas d'illustration validée pour cet exercice » (Mobilité de cheville). | DÉTAIL | [08](device-captures/audit/08-libre-pendant.jpg) |
| 31 | Entraîner, « Ensuite » | La frise des prochaines séances affiche « 3 » avant « 2 ». | DÉTAIL | [02-bas](device-captures/audit/02-entrainer-bas.jpg) |
| 32 | Corps | La puce « Douleurs » est coupée au bord droit. | DÉTAIL | [14](device-captures/audit/14-corps-onglet.jpg) |
| 33 | Explorer | Le bouton retour s'appelle « Retour aux progrès » sur l'onglet Explorer. Pendant une sortie, on lit « Revenir à Outdoor » (nom interne). | DÉTAIL | [16](device-captures/audit/16-explorer.jpg), [19](device-captures/audit/19-sortie-en-cours.jpg) |
| 34 | Réglages | Deux numéros de version : « 0.48.1-cw029 / 59 » et « Version 0.32.0 · règles 1.7.4-d43-official-road-v1 ». | DÉTAIL | [36](device-captures/audit/36-reglages.jpg) |
| 35 | Réglages | « Objectifs » ouvre un écran titré « Coach multisport ». | DÉTAIL | [40](device-captures/audit/40-objectifs.jpg) |
| 36 | Gestion des données | Tutoiement et vouvoiement mélangés : « Vos itinéraires enregistrés et votre matériel déclaré », « vos favoris ». | DÉTAIL | [44b](device-captures/audit/44b-gestion-donnees.jpg) |
| 37 | Réglages, retour | Le retour système depuis un sous-écran des Réglages ramène à l'accueil, pas aux Réglages. | DÉTAIL | — |
| 38 | Le Fil | « 1 décision de chemin » dans le résumé de la semaine. | DÉTAIL | [texte](device-captures/audit/textes/47-le-fil.txt) |
| 39 | Mise en page | Plusieurs écrans (Santé, Synchroniser) réorganisent leur contenu pendant qu'on les lit : un toucher tombe à côté du bouton visé (constaté aussi en passes 7 et 8). | DÉTAIL | — |

**Ce qui est déjà au niveau :**
- Démarrage à froid en 1,8 s.
- Accueil sobre (date, phrase du jour, prochaine séance avec ses muscles).
- Questionnaire de séance libre en 3 questions.
- Résumé honnête d'une sortie trop courte.
- Réponses générales de l'assistant de bonne qualité (diffusion de Rayleigh, conseil de récupération).
- Liste des régions classée.
- Aucun plantage pendant la passe.

## 10 améliorations prioritaires

1. **Réparer le lancement des séances proposées** (n° 1 et 2) : c'est le cœur de l'appli. Il faut identifier quel contrôle produit « L'opération n'a pas pu être terminée », le journaliser en debug, et remplacer le message par une action possible.
2. **Mesurer la durée de toute séance neuve** et supprimer le bloc « Reprendre une séance conservée » quand rien n'est à reprendre (n° 5).
3. **Reporter la distance Health Connect sur les séances déjà importées**, afficher allure et distance dans la fiche et dans Le Fil, et les rendre lisibles par l'assistant (n° 4).
4. **Débloquer l'écran Santé** : chargement borné à 2 s, avec affichage progressif. Sommeil, poids et FC visibles. Le statut de synchronisation doit correspondre au bilan réel (n° 3).
5. **Retirer tout texte de moteur de l'interface** : « Le moteur indique », « sceau », « chemin conditionnel », « prescription », « candidate », « méthode admissible », « inférence ». Garder ces textes derrière le mode développeur, et remplacer à l'écran par une phrase courte (n° 6, 8, 9, 18, 20, 21, 24, 38).
6. **Mettre « Commencer » toujours visible** (bouton fixe en bas) sur la carte de la séance du jour et dans l'aperçu. Rendre la carte « Prochaine séance » cliquable (n° 16).
7. **Afficher les confirmations à l'endroit du geste** (feuille ou bas d'écran), pour Créer un programme, Arrêter la séance, Mettre en pause (n° 10, 17).
8. **Rendre les états cohérents entre écrans** : séance guidée et prochaine séance, ambitions existantes, « Ton corps s'allumera », durées 44 et 46 min, 13 et 14 min (n° 7, 11, 12, 14, 27).
9. **Permettre de modifier et supprimer une ambition et un programme**, en 2 gestes depuis la fiche (n° 13). Comprendre les échéances écrites dans la phrase (« en mars ») (n° 22).
10. **Fiabiliser les réponses santé de l'assistant** : pas de moyenne sur moins de 4 nuits, exclure les nuits partielles, citer le nombre de nuits avant le chiffre (n° 15). Afficher une progression pendant les réponses longues (n° 23).
