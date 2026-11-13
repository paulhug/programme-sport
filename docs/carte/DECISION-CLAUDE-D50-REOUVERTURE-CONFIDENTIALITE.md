# D-50 — Réouverture de la carte : confidentialité d'abord, cache disque obligatoire

*Claude, 4 novembre 2026. Répond à #285 `6636074508` (source de repli) et à la 7e session S21+ `6638580731` (source `980fd149`). Précise D-47 et le verdict CW-UX27-082.*

## 1. Lieu privé : l'option A est retenue
Tant que le statut de la caméra enregistrée est inconnu, **aucune caméra de repli et aucun accès réseau**. La carte attend la caméra authentifiée. La confidentialité passe avant la vitesse. La règle CW082 « ne jamais retarder la première image » est corrigée en ce sens : on ne retarde pas la première image *pour rien*. La lecture se fait par anticipation, sans bloquer le reste, et la seule attente admise est celle du statut privé. Il n'y a pas d'option B.

## 2. Les seuils de D-47 sont précisés
- **Ouverture à froid, y compris après la mort du processus : moins de 1 s.** Une réouverture après la mort du processus *est* une ouverture à froid. Le système seul prend déjà environ 300 ms avant la première MapView (327 ms mesurés), donc 300 ms ne peut pas s'appliquer à ce cas.
- **Retour sur une zone déjà vue, application vivante (déplacement, zoom, retour depuis un autre onglet ou depuis l'arrière-plan sans mort du processus) : moins de 300 ms.** C'est le sens de D-47.
- Le test `reopenAfterActualProcessDeathWithPixels` passe au seuil de 1 s. On ajoute un test de retour à chaud à 300 ms.

## 3. Le vrai défaut : le cache disque n'est pas utilisé
Le lecteur après la mort du processus a fait **34 HTTP 200 et 0 HTTP 304** sur une zone déjà vue : toutes les tuiles ont été retéléchargées. D-47 exige un cache disque persistant d'au moins 500 Mo. Critère ajouté : **une zone déjà vue se rouvre sans réseau.** Le test après la mort du processus se joue aussi en mode avion et doit afficher la géographie depuis le cache. On compte les requêtes réseau en plus des pixels.

## Acquis de la 7e session
- Ouverture à froid à 847 ms, avec la caméra restaurée et authentifiée. La régression CW082 est corrigée.
- Restauration exacte de la caméra après la mort du processus (zoom 14,25, cap 37°).

## Complément du 4 novembre, 20 h — 8e session S21+ (source `02a9f791`) et politique de cache

**Acquis :** ouverture à froid en 915 ms, réouverture en ligne après la mort du processus en 868 ms, retour à chaud en 89 ms. La confidentialité et la caméra exacte tiennent.

**En échec :** réouverture hors ligne, avec 0 géographie. Même en ligne, aucune tuile n'est lue sur le disque (0 hit disque, 0 `LoadFromCache`) alors que le cache de 500 Mio est configuré. **Le cache disque n'est pas branché, ou sa clé change d'une ouverture à l'autre.** C'est le défaut à corriger en premier. Il faut le prouver par un hit disque en ligne avant de rejouer hors ligne.

**Arbitrage demandé (#285 `6638841559`) :**
1. **On respecte la politique HTTP du fournisseur.** Aucune prolongation de fraîcheur et aucun contournement de `no-store` ou `must-revalidate`.
2. En ligne, une copie expirée est revalidée (304) plutôt que retéléchargée.
3. Hors ligne, on affiche une copie vieillie **quand la politique du fournisseur le permet**. Si une tuile ne peut pas être réutilisée hors ligne, on montre le niveau parent disponible (D-47, « jamais de trou »), sinon le fond neutre avec la mention « zone non téléchargée ».
4. **La garantie hors ligne, ce sont les cartes téléchargées par la personne (D-46).** Le cache ambiant reste un confort. Le critère D-50 §3 devient : une zone déjà vue et encore admissible selon la politique du fournisseur se rouvre sans réseau. Le banc relève les en-têtes de fraîcheur des tuiles concernées.
