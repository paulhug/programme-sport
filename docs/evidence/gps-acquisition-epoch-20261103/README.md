# Position mesurée avant la reprise

Correctif agent `b1e1b5d7a4b1e2fb170c634ff670f54f1a393c66`, intégré par Work. Le listener de la nouvelle souscription acceptait une position mesurée pendant la pause mais âgée de moins de30s. La contre-épreuve finale reçoit trois échantillons au lieu de deux ; après correction, les deux positions réellement postérieures à la reprise ne comptent que leur intervalle de5s et leur distance.

Le début de chaque souscription est capturé sur l'horloge monotone ; les mesures antérieures sont refusées avant l'ancre et l'écriture. Seuil de fraîcheur30s, caméra, permissions et calculs conservés. Revue indépendante favorable.

Les XML et logs rouge/vert sont des tests du vrai service/listener sous Robolectric, avec persistance synthétique et overlays explicites sur ABI16. Ils ne qualifient ni le GPS physique ni la source consolidée suivante. Les deux premiers essais de fixture non probants sont décrits dans `RECEPTION.json` ; ils ne sont pas des contre-épreuves produit.
