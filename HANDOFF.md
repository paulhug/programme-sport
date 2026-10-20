# Reprise — Studio multisport, voix et parcours 2027

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Socle inchangé : `3011d900face23e233b144ac6d8334563cd377b4`. **Second lot en qualification**, dernier code : `b5f24e43ddaf6ad3fa8b9b19b16a910e524c7415`. Vérifier le HEAD réel avant écriture. Aucun merge, aucune APK utilisateur.

## Développement actuel

N4 compose des blocs/supersets effectivement alternés, réutilise les moteurs de phases course/vélo/natation/marche et conserve la bibliothèque, les brouillons et les résultats dans le journal canonique. Recherche/pagination éprouvées avec 200 modèles ; suppression et annulation par révision sans suppression des activités. N3 partage une seule voix française locale avec Outdoor et le duel, avec arbitrage et interruption de focus sans reprise automatique d’annonce.

N1 verrouille ordre des épreuves et récupération après la fin de tentative disponible. N2 compare la course courante à une cible personnelle ou une trace réellement comparable, affiche des passages mesurés et refuse les données insuffisantes. N7 compose des passages pédagogiques crawl, suit la maîtrise déclarée et propose un objectif technique suivant ; jamais une certification ou une distance automatique. N8 prépare des rounds personnels de boxe sans contact dans la même séance. Le Studio ouvre le formulaire du planning canonique avec nom/discipline ; le créneau ne crée pas de réalisé et ne lance pas automatiquement le modèle.

[Parcours, limites et qualification du second lot](docs/evidence/studio-coach-20261020/MULTISPORT-RECEPTION.md). Ne pas déclarer N1/N2/N3/N4/N7/N8 globalement reçus sur la seule compilation.

## Preuves et réserves

- Second lot : compilations principales et tests hôtes compilés sur `aadc7f3a`, `1f80fe99`, `e5e81bc4`, `bcbefd58`. Ciblé `e5e81bc4` : **88 tests / 1 échec**, pause du superset depuis l’en-tête. Batteries 16 tests réussis. Correction de callback vers la dernière révision rendue reçue dans le parcours superset sur `b1df31a5` ; protection des révisions concurrentes conservée.
- `bcbefd58`, run39471771269 : **19 tests de calcul terminés réussis**, puis blocage du test Android du duel, timeout dix minutes, absence de XML app-ui complet. Fixture bloquant Main remplacée par le helper borné existant. Les runs39473349283 et39474483598 ont été remplacés, aucun verdict repris.
- `b1df31a5`, [run39474825203](https://github.com/paulhug/programme-sport/actions/runs/39474825203) : compilation réussie, **104 tests / 2 échecs**. Superset pause/recréation, duel restauré, voix partagée et planning passent. Les bilans natation/boxe atteignent leurs assertions finales mais échouent (distance du premier passage ; accès Activity depuis fixture IO). La suite attend maintenant l’étape précise avant de saisir la distance et capture le ViewModel sur Main ; assertions métier conservées et renforcées.
- `40facc0f`, [run39476745536](https://github.com/paulhug/programme-sport/actions/runs/39476745536) : compilation et tous les ciblés réussis, y compris natation/boxe avec bilan/restauration, reprise du duel après pause et modification de cible. **Consolidé général en cours** sur ce SHA figé, démarré à 18:52:24 UTC.
- `b5f24e43` : borne les fenêtres de comparaison ambiguës d’une référence immobile (cas 10 000 points), indexe les coupures pour éviter un balayage des pauses à chaque position, et ajoute la vérification du raccord natation → objectifs canoniques. Qualification ciblée en attente après le consolidé ; pas de second consolidé pour cette petite correction.
- Premier lot `5f1fcaf8`, run39457612447 : **216 tests ciblés sans échec/erreur/ignoré**, corrections Studio/itinéraires/runtime/fraîcheur et tout connectors. [Reçu du premier lot](docs/evidence/studio-coach-20261020/RECEPTION.md).
- Ancien consolidé `bbef6619`, run39452987223 : **3 746 tests / 3 échecs**, ensuite corrigés dans le ciblé 216 ; ce rouge historique n’est pas remplacé rétroactivement par un ciblé.
- Android natif `2c49c900`, run39449064535 : recette `journal-order`, cas seul 1/1 puis classes précédentes et journal **17/17**. Ancien verrou SQLite non reproduit, cause inconnue ; réserve globale conservée. Aucune qualification physique du nouveau code déduite de ce résultat.
- Local : contrôles CI, auto-déclenchement, navigation, genres du journal et couverture catalogue passent. Cache Gradle incomplet et aucun KVM : verdict Kotlin/Android exécutable obtenu en CI, pas localement.
- PHANTOM-02 conservée, reçu78 `d02e6d0b`, run39431832673. Ne pas refaire ce lot ni transférer sa preuve au nouveau code.

## Convergence

Outdoor #145 relu au **`9db65752ef58ae4e7db92c734f53709bfce63fd6`** : relief mondial/recherche OSM ajoutés ; empreinte de toute géométrie corrigée. [Revue actualisée](docs/evidence/studio-coach-20261020/OUTDOOR-RECEPTION.md) : réserve sur deux pannes successives de publication sans récupération intermédiaire, et erreurs d’écriture non protégées dans plusieurs callbacks Compose. Ces constats sont statiques, pas une injection exécutée ; aucun fichier de sa branche modifié ou incorporé. GrokBot garde N5/N6/N9.

Claude garde esthétique et illustrations. HEAD relus : `dabe4ec655cea975d9e5e496c67b638244375ab7` et `7e57f393d3c58d058dc361ec47dffd9f1826463c`, inchangés ; L-CL-29 déjà reçu dans le socle. Le nouveau mouvement de combat déclare explicitement son absence d’illustration technique, sans altérer le registre historique.

## Suite autonome

Recevoir le consolidé figé `40facc0f`, puis le ciblé correctif `b5f24e43`. La pause/recréation réelle du superset, la voix partagée, les bilans natation/boxe et le duel ont passé leurs ciblés. Publier les corrections substantielles et leurs preuves exactes, puis un consolidé sur source figée après les ciblés réussis. Ne pas s’arrêter au compilateur ni réclamer une nouvelle autorisation de publication déjà donnée. Conserver les limites appareils : voix audible, Bluetooth, musique/appels, écran verrouillé, gants et GPS terrain ne sont pas prouvés par Robolectric.

N10–N17 et F9 restent réservées à 2028. Aucune fusion main/Samsung, Release, signature, nouvelle permission sensible ou APK utilisateur autorisée.
