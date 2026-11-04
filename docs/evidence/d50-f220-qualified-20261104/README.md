# D50 — réception hôte de la source f220

Source `f220864f5f3cea81e64e2f42c48843a61ff28fa2`, arbre `269be7a83cb3309a49aa027e701030f321323c1b`. **177 tests frais PASS, zéro échec/erreur/ignoré**, 39 classes exactes : 158 cas carte et 19 Santé. Observateur clos, identités XML/start/end uniques et concordantes, source/SDK inchangés, `gatePassed=true`. Compilation AndroidTest et Lint exécutés ; zéro erreur, 98 warnings et 8 hints. Le mode `full` de l'observateur décrit sa collecte, la sélection est ciblée sur deux modules.

Le premier lancement est conservé : 104 PASS/47 FAIL/0 ERROR/0 SKIP. Les 47 échecs venaient exclusivement du répertoire temporaire absent dans le lanceur (38 erreurs directes et neuf initialisations Robolectric). La reprise crée ce répertoire avant la JVM, épingle ses entrées et persiste la sortie OS avant de parser les rapports. Aucun produit, assertion ou sélection n'a changé entre ces deux invocations.

Archive `f220-qualified-177-evidence.tar.gz` : 476 fichiers, 1 130 338 octets, SHA-256 `6dd122af1e636a651cf653769f96a8c7b4cc8b17906a6002dff1aee969da1c72`. Elle contient les deux invocations, XML/observateur, sources et reçus hôte des agents, anciens contre-exemples et corrections. Les programmes/probes indépendants ne s'additionnent pas aux 177 JUnit. Les 6 692 tests complets verts restent ceux du parent E07, distincts de cette réception.

Le [GO physique](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6642684888) garde le pin f220 : préparation indispensable puis lecteur hors ligne après mort réelle, sans effacement depuis la paire02a. `docs/carte/CW065-BANC-DYNAMIQUE.md` de ce pin donne les commandes et garde les seuils/caméra/géographie/SDK0. Aucun succès natif GL, S21 ou visa final n'est déduit de cette réception hôte. Le nouveau binaire et ses empreintes appartiennent au reçu du banc.

La piste de purge directe de cache a été examinée et classée non bloquante : le chemin utilisateur retire les propriétaires avant de purger. Aucun complément spéculatif n'est inclus. L'exception SDK à la fermeture bénéficie du nettoyage ciblé en `finally` ; cela ne garantit pas l'infaillibilité de chaque callback natif.
