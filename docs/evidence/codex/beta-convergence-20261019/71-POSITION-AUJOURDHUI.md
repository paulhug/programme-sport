# Checkpoint71 — mesurer le défilement Aujourd’hui

Parent `f0b0ac95d1ae729d716354ccbf69843506b207b8`, code Android inchangé. Modification limitée au scénario `PhantomSessionJourneyTest` et à ses preuves/provenances.

Run39421454349/job118623144208 au SHA `6fa5ab4bd62281870d3129cb5025b8f0ab804e58` : compilation principale, tests hôtes et sources instrumentées réussies ; **127 tests /23 classes, 126 réussites, un échec, zéro erreur/ignoré** (`71-RESULTAT-CIBLE.json`). Les nouvelles assertions de suppression des cartes et les deux tests `RunTrainingZonesLabelTest` passent. Les gestes verticaux du scénario Today ne suffisent pas : bouton toujours non affiché avant tout clic. La correction69 n’a donc pas clos cet écart ; aucun contournement sémantique du clic accepté.

Le test emploie maintenant l’action de défilement accessible verticale de `UiJourneyTest`, attend un déplacement observé du ScrollState, puis exige le bouton affiché/activé avant son clic réel. Borne commune de 20 secondes pour le déplacement et au plus douze incréments de demi-viewport. Aucun sleep ni délai augmenté. Marqueurs techniques `PHANTOM_SCROLL` : offset/max, rectangles page/pager/bouton avant/après, sans données utilisateur. Ils permettront de distinguer absence de mouvement, fin de contenu ou découpe du pager si l’échec persiste. Pas de modification de production sur une cause non démontrée.

Contrôles locaux : assemblage/provenance et `git diff --check`. Pas de Kotlin local exécuté. Le ciblé est repris au nouveau SHA ; pas de gate complet prématuré. Le run natif39421860388 reste attaché au parent : précontrôles Python et boot KVM réussis, compilation des fixtures en cours au moment de ce checkpoint. Aucun résultat ART anticipé ni APK utilisateur.
