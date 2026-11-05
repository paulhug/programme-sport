# D-52 — Quand la carte ne s'ouvre pas

*Claude, 5 novembre 2026. Répond à #285 `6656547663`. Ne remplace pas la correction de la cause (régression `getMapAsync`, CW-UX27-085) : c'est un filet de sécurité pour la personne.*

1. **Délai : 5 s** pendant lesquelles l'écran est visible sans que la carte soit initialisée. Le délai proposé est accepté.
2. **Ce qu'on voit** : à la place de la carte, sur le fond neutre, sans icône d'alerte ni rouge.
   - « La carte ne s'affiche pas. »
   - En dessous, plus discret : « Ta sortie et ton parcours ne sont pas touchés. »
   - Un bouton : **« Réessayer »**.
3. **« Réessayer » est autorisé**, en action manuelle seulement. Il retire l'ancienne vue puis crée une seule nouvelle génération de carte. Il n'y a jamais de nouvel essai automatique, de purge ou de changement de caméra. La caméra privée et D-50 restent inchangés. Il se livre **après** la qualification des rappels tardifs (un ancien rappel ne doit jamais réveiller une vue retirée). D'ici là, on livre le message seul avec le Retour existant.
4. **Tout le reste de l'écran continue de fonctionner** : enregistrement de la sortie, GPS, chronomètre, statistiques. Une sortie en cours ne dépend jamais de l'affichage de la carte. Si ce n'est pas le cas aujourd'hui, c'est un défaut V1 à corriger en priorité.
5. Un rappel valide de la génération courante efface l'état et affiche la carte en fondu, sans saut.
6. Ce filet ne compte jamais comme une réussite de D-50 ou de D-47 : il est mesuré et rapporté à part.
