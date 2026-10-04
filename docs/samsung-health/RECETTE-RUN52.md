# Recette complète Run52 — refonte 0.45.0 / code 55

Installer l’unique APK vérifié indiqué dans HANDOFF **en mise à jour** de la Preview existante,
sans désinstallation ni effacement. Cette recette est à effectuer sur Galaxy ; les preuves
locales et CI ne constituent pas une validation physique. Garder les données historiques.

## Dix missions utiles

| Mission | Parcours et résultat à vérifier |
|---|---|
| Comprendre la semaine | Aujourd’hui : minutes connues, jours enregistrés, prochaine séance. Déplier la semaine, toucher un jour et consulter les valeurs exactes. Une durée absente ne vaut pas zéro. |
| Lire le sommeil sur trois mois | Santé → Sommeil → durée réellement fournie → 3 mois. Toucher un point, lire date/valeur, comparer la période précédente puis ouvrir la source. Les moyennes ne sont pas un score médical. |
| Retrouver un vélo de mars | Santé → recherche « vélo mars 2024 » (adapter l’année réellement disponible), avec « Dans tout l’historique ». Ouvrir l’activité : date de réalisation et année doivent correspondre à Samsung, même après import en octobre. |
| Comparer la course | Progrès → Endurance → Comparer. Distinguer récente, meilleure historique et comparaison à distance/contexte compatibles. Une mesure manquante reste annoncée. |
| Préparer le trek connu | Entraînement → Outdoor → Parcours → Trek multiétapes. Départ Guillestre, puis Ceillac, Lac Miroir, Lac Sainte-Anne, Saint-Véran, Ceillac. Vérifier les lieux choisis, ordre/inversion et cinq tronçons. Une portion en erreur doit être nommée ; les bonnes portions restent visibles et réutilisées. |
| Créer une boucle de randonnée | Même écran → Boucle. Examiner la géométrie et les éventuels demi-tours artificiels. Comparer avec un aller-retour volontaire dans « Circuit et aller-retour », qui reste autorisé. Aucune ligne ne doit inventer un chemin entre portions disjointes. |
| Suivre un exercice | Progrès → Force et technique → Par exercice. Choisir un exercice pratiqué et retrouver dates, charges, répétitions, marge et matériel. Corriger seulement une donnée choisie volontairement. |
| Comprendre la séance | Entraînement → prochaine séance → Pourquoi cette séance. Les raisons et les quatre suivantes doivent suivre le moteur et l’historique ; la séance ne démarre qu’après action explicite. |
| Comprendre l’accès Samsung | Assistant : « As-tu accès à mes données Samsung ? ». Réponse courte sur les capacités réelles, sans prétendre avoir lu une donnée absente. Vérifier aussi le réglage d’accès local santé. |
| Converser normalement | Assistant : plusieurs messages généraux et relances. Pas de dérive automatique vers santé/programme. Joindre ensuite volontairement un objectif ou une période, ouvrir la citation, retrouver ce fil par un ancien mot. Le contexte ne doit pas se joindre au message suivant sans choix. Copier/partager/capturer le fil ordinaire. |

## Trois contrôles physiques indispensables

**Archive volumineuse.** Ouvrir les années déjà conservées, changer de famille/période, chercher
une activité ancienne, ouvrir courbe/source, revenir puis relancer l’application. L’index peut
se préparer au premier accès. À une limite explicite, réduire la fenêtre ou ouvrir Toutes les
données : aucun total partiel ne doit se présenter comme complet. Vérifier que lire Santé ne
lance pas un nouvel import. Les dates contradictoires restent signalées, sans correction devinée.
Le crash privé Run51 n’a pas été reproduit avec les données personnelles, qui n’ont pas été demandées.

**Séance et confidentialité.** Mettre en pause une séance de test, quitter puis reprendre.
Retrouver la prescription et les résultats sans nouvelle séance créée. Vérifier aussi rotation,
retour, grands caractères et clair/sombre. Le fil Assistant ordinaire est capturable ; la santé
brute conserve sa protection. Les écritures et suppressions restent confirmées.

**Hors ligne.** Télécharger volontairement une zone autour d’un parcours, attendre sa fin,
fermer l’application, activer le mode avion et rouvrir Mes zones enregistrées. Inspecter relief
et objets disponibles dans la couverture ; sortir de la couverture doit le signaler. Ni routage
hors ligne ni garantie de sécurité/ouverture des chemins ne sont annoncés. La preuve publique
locale du trek valide les réponses et leur géométrie, pas les conditions sur le terrain.

## Retour

Indiquer mission, action et résultat observé, avec identité du build. En cas de fermeture,
préciser liste/détail/courbe/source et si une fenêtre plus petite fonctionne. Aucun besoin
d’envoyer la base privée, des identifiants, une phrase de sauvegarde ou un logcat de santé.
