# I — récupération après coupure et stabilisation H

Base publiée vérifiée : `578e299f4a0fac9116d43a7479aceeecd4a8023a`, parent G
`d91c66120496055d5eb3c3b2089e47f981c7aa3d`, lui-même après F `9ae6565`.
Arbre intégral H `ed7b87a15bedfec7fcfdd064f9d14d14877e9d8e` : 3 512 entrées,
réponse récursive non tronquée. Aucune restauration aveugle de F.

Le checkout moderne G/H et les fichiers du banc préparés en mémoire n'ont pas survécu.
Aucun code non publié de cette préparation n'est déclaré récupéré. Les journaux plus anciens
`conv3-*` et les bundles historiques présents sont conservés sans écrasement ; ils ne prouvent
pas un travail G/H. Les fichiers actuels sont reconstruits depuis les blobs du vrai HEAD.
Le snapshot local est réduit : publication différentielle sur l'arbre intégral GitHub,
parent réel, lease et mise à jour sans force. Aucun push du graphe local réduit.
L'inventaire de processus natifs avec `ps` a échoué dans le terminal (« lookup self ») ;
aucun processus n'a été tué sur cette base. Java 17 présent, SDK/adb/KVM local absents.

## Résultats H réellement récupérés

[Run 38157176267](https://github.com/paulhug/programme-sport/actions/runs/38157176267),
job `114522446988`, source H exacte. Checkout complet et trois contrôles CI réussis.
25 tests Python du banc réussis. Deux boots KVM API34, émulateur 37.2.12 :
61,607 s et 59,238 s. Il s'agit de précontrôles, pas de cas ART.

Le build strict dure 16 min 47 s et échoue sur un test :
`Movement3DNativePipelineTest.muscleLayerUsesTheNativePainterAndCanBeRemovedWithoutChangingTheGuide`.
73 cas JVM/Robolectric exécutés, un échec, zéro erreur et zéro ignoré :
50 cas exercise-visual verts, 22 cas app-ui verts, un app-ui en échec.
La scène native CPU de 160 images passe. Aucune preuve GPU, appareil ou Galaxy.
Le reçu historique est conservé tel quel : son étiquette « G-host/local » vient du collecteur,
mais son exécution est bien le runner H ; le commit, le job et les empreintes font foi.
Compilation Android principale et fixtures observées ; le build global n'est pas réussi.
Étape ART sautée : **zéro cas instrumenté exécuté**.

Artifact `11709836836`, ZIP 190 370 octets, SHA-256
`4535a85d7fbb6072c54b1dd5b05448280a9c519fe9ff3fed3b52debd814a0e48`.
JSON originaux conservés dans [native-H](native-H/). La planche PNG synthétique est conservée
avec ses pixels d'origine ; aucun journal brut ou donnée personnelle.

## Correction ciblée

`VectorPath` est une classe sans égalité de valeur. Deux rendus allouent des chemins distincts ;
comparer les listes DrawOp compare donc leur identité. Ce test ne démontre pas une différence de pixels.
I compare désormais exactement les bitmaps Android de base et après retrait de la couche,
pour toutes les vues, thèmes et guides, et conserve la contre-épreuve de pixels ajoutés par les zones.
Il vérifie aussi joints, repère et fond et produit un reçu dédié.
Aucun changement de rendu ni nouvelle fonctionnalité métier.

La prochaine campagne ne rejoue que la méthode en échec, compile les mêmes fixtures internes,
puis tente les cas ART encore absents. Les 72 cas verts H restent acquis.
Même KVM obligatoire, même ACL bornée, même délai 35 min, rapports seuls et rétention un jour.
Les trois contrôles CI sont exécutés localement avant publication ; le nouveau test Android
reste **à exécuter** au checkpoint I. Aucun résultat natif anticipé.

