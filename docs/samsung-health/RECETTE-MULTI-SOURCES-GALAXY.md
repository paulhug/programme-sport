# Recette Galaxy — méga-cycle multi-sources

APK à tester : **`Programme-Sport-0.43.0-Samsung-mega-beta-run48.apk`** — run 48 réussi,
source `607ed6898e3b885d532d7707e37115665b76757d`, version **0.43.0 / code 53**.
Les contrôles locaux/CI et la signature sont vérifiés ; ils ne remplacent pas cette recette.

**Nouveau lot non validé physiquement.** Run 44 reste la référence des 17 éléments réellement
comparés. Installer l'unique APK final comme **mise à jour de Preview**, sans désinstallation,
sans effacement des données et sans changement de clé. Source/run/SHA dans HANDOFF.
Le mode développeur Samsung Health déjà actif et ses permissions restent nécessaires.
Aucune Release générale, aucun accès Assistant, aucun envoi de santé au réseau ajouté.

## Parcours court, environ 30 jours

1. **Retrouver l'existant.** Plus → Synchronisation → Samsung Health direct. Ouvrir une ancienne
   activité connue des 17 éléments, puis sa source. Durée lisible et instant local/fuseau doivent
   correspondre ; « Données techniques brutes » doit conserver l'original. Si le magasin est
   indisponible, le « Mode recette / diagnostic » doit rester accessible. Ne pas réinitialiser.
2. **Importer normalement.** « Importer / choisir la période », environ 30 jours, sélectionner
   séances/sommeil/FC (autres familles seulement si souhaitées), GPS laissé désactivé ou accord
   distinct. Autoriser, puis « Lire toute la période ». Toutes les pages sont automatiques.
   Mettre une fois en pause si possible, quitter/revenir, « Reprendre », puis une confirmation
   globale. Un échec doit expliquer qu'il conserve les données, jamais afficher un faux succès.
3. **Ajouter Health Connect.** Dans le même centre, « Health Connect · données complètes ».
   Autoriser les familles choisies, importer la même période. La permission d'historique ne
   sert que si Android la demande pour la fenêtre. Ouvrir une activité présente dans les deux
   sources : une seule fiche si l'identité est forte, plusieurs observations conservées.
   « Comparer les valeurs » et « Sources et audit » expliquent un choix ou un conflit. Si HC
   n'a aucune donnée complémentaire, noter « non testable avec les sources présentes ».
4. **Lire deux fiches.** Une nuit : stades/timeline et physiologie réellement disponible ; une
   activité : résumé/courbes et alternatives. Absences masquées/inconnues, jamais zéro ajouté.
   Une valeur exacte de courbe et sa source suffisent ; inutile de comparer des centaines de points.
   Deux activités consécutives connues doivent rester distinctes, sauf preuve explicite contraire.
5. **Revenir et redémarrer.** Garder une fiche et sa comparaison ouverte, passer dans Samsung
   Health puis revenir ; retrouver fiche/période/filtre/position autant que possible. Répéter
   après verrouillage. Fermer complètement puis relancer : archives toujours présentes, import
   en attente reprenable. Android peut perdre un SavedState après arrêt forcé : les données
   durables doivent rester, sans prétendre restaurer un écran qu'il n'a pas sauvegardé.
6. **Vérifier la reprise incrémentale.** Relire la même période : pas de multiplication de séances.
   Si souhaité, activer la case de sync lors d'un import confirmé. Après une nouvelle donnée
   Samsung/HC et au moins 15 min, rouvrir l'écran concerné : nouveaux/mis à jour/déjà connus.
   Pas de promesse d'import pendant que l'app est fermée. Ne pas supprimer de vraies données
   pour ce test ; expiration/révocation sont surtout couvertes par les tests synthétiques.
7. **Essayer le contexte.** Pendant une vraie séance guidée Programme Sport, ouvrir « Chronologie
   de cette séance », voir prescriptions prévues et actions distinctes. Une annotation facultative
   (ex. gourde) doit rester après retour. Après import des mesures de cette séance, rouvrir la
   timeline : observation et rattachement éventuel sont explicitement séparés du confirmé.
   Un repos long ne doit pas être qualifié automatiquement de fatigue. « Observations et
   tendances de la période » doit rester descriptif et ne modifier aucun programme.

## Lisibilité et sécurité

Essayer une fois police 130 %, clavier des dates et scroll jusqu'aux actions basses. Les boutons
ne doivent pas être recouverts par la barre basse. Aucun écran Aujourd'hui ne doit apparaître
sous l'écran santé. Les captures et la vignette récente masquées sont **volontaires** (`FLAG_SECURE`).
Le diagnostic montre pages/JSON/IDs, la vue normale montre activités/nuits/dates/unités humaines.

## Retour utile

Pour chaque bloc : OK / défaut / non testable. Pour un défaut : écran, geste, texte exact,
source et période approximative, retour arrière-plan ou redémarrage, et si les anciennes données
restent visibles. Ne pas envoyer un dump santé complet. Toute régression physique prime sur
les tests locaux/CI et bloque la généralisation du lot.
