# Reprise — Studio multisport, voix et parcours 2027

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Socle inchangé : `3011d900face23e233b144ac6d8334563cd377b4`. **Second lot en qualification**, dernier code : `10c21ca8f6b69d2d8b6083d917c16a37aecb49ec`. Vérifier le HEAD réel avant écriture. Aucun merge, aucune APK utilisateur.

## Développement actuel

N4 compose des blocs/supersets effectivement alternés, réutilise les moteurs de phases course/vélo/natation/marche et conserve la bibliothèque, les brouillons et les résultats dans le journal canonique. Recherche/pagination éprouvées avec 200 modèles ; suppression et annulation par révision sans suppression des activités. N3 partage une seule voix française locale avec Outdoor et le duel, avec arbitrage et interruption de focus sans reprise automatique d’annonce.

N1 verrouille ordre des épreuves et récupération après la fin de tentative disponible. N2 compare la course courante à une cible personnelle ou une trace réellement comparable, affiche des passages mesurés et refuse les données insuffisantes. N7 compose des passages pédagogiques crawl, suit la maîtrise déclarée et propose un objectif technique suivant ; jamais une certification ou une distance automatique. N8 prépare des rounds personnels de boxe sans contact dans la même séance. Le Studio ouvre le formulaire du planning canonique avec nom/discipline ; le créneau ne crée pas de réalisé et ne lance pas automatiquement le modèle.

[Parcours, limites et qualification du second lot](docs/evidence/studio-coach-20261020/MULTISPORT-RECEPTION.md). Ne pas déclarer N1/N2/N3/N4/N7/N8 globalement reçus sur la seule compilation.

## Preuves et réserves

- Second lot : compilations principales et tests hôtes compilés sur `aadc7f3a`, `1f80fe99`, `e5e81bc4`, `bcbefd58`. Ciblé `e5e81bc4` : **88 tests / 1 échec**, pause du superset depuis l’en-tête. Batteries 16 tests réussis. Correction de callback vers la dernière révision rendue reçue dans le parcours superset sur `b1df31a5` ; protection des révisions concurrentes conservée.
- `bcbefd58`, run39471771269 : **19 tests de calcul terminés réussis**, puis blocage du test Android du duel, timeout dix minutes, absence de XML app-ui complet. Fixture bloquant Main remplacée par le helper borné existant. Les runs39473349283 et39474483598 ont été remplacés, aucun verdict repris.
- `b1df31a5`, [run39474825203](https://github.com/paulhug/programme-sport/actions/runs/39474825203) : compilation réussie, **104 tests / 2 échecs**. Superset pause/recréation, duel restauré, voix partagée et planning passent. Les bilans natation/boxe atteignent leurs assertions finales mais échouent (distance du premier passage ; accès Activity depuis fixture IO). La suite attend maintenant l’étape précise avant de saisir la distance et capture le ViewModel sur Main ; assertions métier conservées et renforcées.
- `40facc0f`, [run39476745536](https://github.com/paulhug/programme-sport/actions/runs/39476745536) : compilation et tous les ciblés réussis, y compris natation/boxe avec bilan/restauration, reprise du duel après pause et modification de cible. **Consolidé général terminé : 3 779 tests / 7 échecs** pédagogiques autour de `combat_shadow`, aucune erreur ni ignoré. Reçu ZIP/SHA publié. Correction de la fiche technique, guide essentiel, anatomie et inventaires dans `b00cd6de`, en qualification ciblée puis consolidée (module anatomique ajouté).
- `b5f24e43` : borne les fenêtres de comparaison ambiguës d’une référence immobile (cas 10 000 points), indexe les coupures pour éviter un balayage des pauses à chaque position, et ajoute la vérification du raccord natation → objectifs canoniques. Qualification ciblée en attente après le consolidé ; pas de second consolidé pour cette petite correction.
- Premier lot `5f1fcaf8`, run39457612447 : **216 tests ciblés sans échec/erreur/ignoré**, corrections Studio/itinéraires/runtime/fraîcheur et tout connectors. [Reçu du premier lot](docs/evidence/studio-coach-20261020/RECEPTION.md).
- Ancien consolidé `bbef6619`, run39452987223 : **3 746 tests / 3 échecs**, ensuite corrigés dans le ciblé 216 ; ce rouge historique n’est pas remplacé rétroactivement par un ciblé.
- Android natif `2c49c900`, run39449064535 : recette `journal-order`, cas seul 1/1 puis classes précédentes et journal **17/17**. Ancien verrou SQLite non reproduit, cause inconnue ; réserve globale conservée. Aucune qualification physique du nouveau code déduite de ce résultat.
- Local : contrôles CI, auto-déclenchement, navigation, genres du journal et couverture catalogue passent. Cache Gradle incomplet et aucun KVM : verdict Kotlin/Android exécutable obtenu en CI, pas localement.
- PHANTOM-02 conservée, reçu78 `d02e6d0b`, run39431832673. Ne pas refaire ce lot ni transférer sa preuve au nouveau code.

## Convergence

Outdoor #145 relu au **`eba2b4a6e8c4192ce3a8e91492ec554049277a9d`** : depuis `9db65752`, anneau France corrigé pour le Queyras, fixtures Asie/Amérique/couture et Overpass ajoutées ; les réserves statiques de sauvegarde restent inchangées. Les documents distinguent les deux échecs connectors préexistants et deux parcours UI isolés réussis de leur campagne générale rouge. [Revue actualisée](docs/evidence/studio-coach-20261020/OUTDOOR-RECEPTION.md) : réserve sur deux pannes successives de publication sans récupération intermédiaire, et erreurs d’écriture non protégées dans plusieurs callbacks Compose. Ces constats sont statiques, pas une injection exécutée ; aucun fichier de sa branche modifié ou incorporé. GrokBot garde N5/N6/N9.

Claude garde esthétique et illustrations. HEAD relus : `dabe4ec655cea975d9e5e496c67b638244375ab7` et `7e57f393d3c58d058dc361ec47dffd9f1826463c`, inchangés ; L-CL-29 déjà reçu dans le socle. Le nouveau mouvement de combat déclare explicitement son absence d’illustration technique, sans altérer le registre historique.

## Suite autonome

Recevoir les ciblés et le consolidé à neuf modules de `10c21ca8`, [campagne39486827432](https://github.com/paulhug/programme-sport/actions/runs/39486827432). Dernier ciblé reçu `b2b00a45` : **217 tests/1 échec rédactionnel** dans la nouvelle fiche combat (« selon les gestes choisis » détecté comme attribution). Formulation clarifiée, contrôle conservé. Tous les parcours sportifs passent, dont le bilan natation COMPLETED et ses trois faits d’objectifs ; PARTIAL reste explicitement exclu. Les 40 tests anatomiques, l’empreinte historique, les inventaires et les chargements de fiches passent. Les versions21/22 ont été remplacées sans verdict.

Ne pas assimiler ce ciblé au consolidé : le dernier général exécuté reste `40facc0f`, 3 779 tests/7 échecs, désormais corrigés et reçus dans les ciblés. Archives17/20/23 téléchargées, SHA sources et SHA-256 ZIP vérifiés ; reçus publiés. Trois tests Python de ressources exactes/refus passent, sur ZIP synthétiques, sans APK utilisateur. Le test natif de ressources est actualisé mais pas exécuté sur ART. Aucun verdict appareil déduit de Robolectric.

Sources figées ; ne plus ajouter de fonctionnalités pendant la qualification. Corriger seulement les défauts démontrés. Publier le verdict général exact et la documentation finale après la campagne, sans demander une nouvelle autorisation. Conserver les limites appareils : voix audible, Bluetooth, musique/appels, écran verrouillé, gants et GPS terrain ne sont pas prouvés par Robolectric.

N10–N17 et F9 restent réservées à 2028. Aucune fusion main/Samsung, Release, signature, nouvelle permission sensible ou APK utilisateur autorisée.
