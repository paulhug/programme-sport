# Preuves du checkpoint plateforme Work 2027

**Preuves historiques.** Le [lot natif 2027](NATIVE-DURABILITY-2027.md) ajoute les preuves
SQLCipher JNI, Android Keystore, instrumentation et kill explicite sur émulateur. Les niveaux
ci-dessous restent ceux des anciens lots ; aucun résultat Robolectric n’est réétiqueté.

Lot repris à partir du dépôt réel le 8 octobre 2026. Base distante Work
`9f168bcb922e4715cd2f2f42681fbbedbbdd9ba5`, commit local récupéré
`df69263c88da7827e9ef1ef8543fd9320b741f46`, puis modifications non poussées conservées.
Claude distant **`a6354641e9225fc9033b9c8be5e9d216709b539c`**, inchangé depuis la revue précédente.
Les trois nouveaux commits depuis `738cb488` sont consignés dans la
[revue sélective](REVUE-INTEGRATION-CLAUDE-V2.md) ; rapports phases 1/2/3 et alignement revérifiés.

## Niveau réellement atteint

| Élément | Preuve | Limite |
| --- | --- | --- |
| Code plateforme | Compilation Kotlin Android/Compose réelle, SDK 37.0, dépendances strictes/verrouillées | Variante locale sans SDK propriétaire Samsung ; aucune preuve IPC Samsung nouvelle |
| Scroll/reprise Assistant | Ancre courte, retour récent après plusieurs jours avec marqueur historique conservé, streaming sans voler la lecture | Test Compose/Robolectric ; cold start/process death et modèle réel à constater |
| Gestes | View native dans scroll Compose : pan, deux pinchs, aucun CANCEL parent, multi-doigts sans tap ; secours MapGesture distinct | Dispatch Android testé, MapLibre GPU réel et vitesse/inertie Galaxy ouverts |
| Étapes | Edit/remove/reorder/undo, identité stable, memento périmé/corrompu refusé ; parcours Compose et cache de tronçons existant | SavedState/recréation simulée, pas kill physique ni praticabilité terrain |
| Santé | Résultats exacts comparés à l'ancien lecteur, précision/sources/corrections, révisions après index chaud, séries denses | Fixtures synthétiques Framework SQLite ; ni SQLCipher privé ni perf Galaxy |
| Durées | Tests de formatter/locale/nanosecondes/absence et parcours d'endurance mis à jour | Audit complet des futurs écrans à poursuivre ; aucune précision stockée modifiée |
| Confidentialité | Verrou/propriétaires imbriqués, ligne sensible, fenêtre recréée et libération sans retirer un autre propriétaire | Bits de Window + Compose seulement ; capture/Recents/OEM non prouvés, classification heuristique |
| Claude | Cinq modules compilés/testés séparément ; 85 blobs du SHA exact vérifiés ; replay Canvas/Skia natif des ressources et opérations | Aucun module de production ajouté, guide générique ≠ prescription, labels/TalkBack/Compose/Galaxy ouverts |
| CI / APK / Galaxy | Aucun nouveau workflow, assemblage, signature ou test appareil | Dernière APK : Run57, source `a5616c75`, 0.46.0/56 ; ces correctifs n'y figurent pas |

Les décomptes sélectionnés par suite sont dans
[tests](evidence/platform-2027/test-results.json), les versions source de ce lot dans
[entrées](evidence/platform-2027/source-inputs.json), les commandes reproductibles dans le
[banc](../tools/platform-2027/README.md). Compiler des tests ne prouve pas leur exécution.
Les XML précédant la reprise ont été conservés lorsqu'une nouvelle sélection a remplacé les
rapports du même module ; aucune addition de deux exécutions du même test pour gonfler le total.

**206 tests uniques sélectionnés**, sans échec/erreur/ignoré : **98 Work** (dont **30 Android**
dans la sélection finale), **105 modules Claude**, **3 probes Android Claude**. Pas les 2 015
tests de Run57 réexécutés. Les parcours placés sous `src/samsungTest` ne sont pas inclus dans
cette variante locale sans AAR Samsung ; un filtre de nom sans classe exécutée n'ajoute aucun test.

## Santé : résultat égal, coût inférieur dans un cas borné

Fixture : cinq années civiles 2021–2025, **60 mesures mensuelles synthétiques**.
Ancien lecteur : **1 826 journées** interrogées ; lecteur optimisé : **60 journées source
occupées**. Valeurs, descripteurs, épisodes et records bruts comparés exactement. Mesure du
temps après une préparation d'index froide, ancien lecteur chaud puis nouveau lecteur chaud :
[mesure descriptive](evidence/platform-2027/health-performance.json).

Ce n'est ni un benchmark équilibré/statistique, ni une extrapolation à toute densité. Le test
de **9 000 points FC** vérifie aussi l'absence de double-compte du résumé scalaire, la moyenne
exacte et les extrema originaux. Intervalles/DST, arrivée d'un nouvel import et nouvelle révision
après préparation restent couverts. Les plafonds produisent un état explicite ; le repli sur
toutes les dates reste obligatoire si l'index des dates occupées ne peut être complet. Aucune
réduction de la période conservée et aucune migration destructive.

## Claude : coûts et écarts concrets

Snapshot compilé : anatomie **37**, visuels/guide **21**, carte **15**, navigation **24**,
praticabilité **8** : **105 tests**, zéro échec/erreur/ignoré. C'est un périmètre de cinq modules,
distinct du total des huit modules déclaré dans son ancien rapport phase 3. Adaptation explicite :
le guide a635 exige `testRuntimeOnly(:content)` pour `base-fr.json` ; les sources Claude restent
identiques au manifeste, aucun patch créatif upstream.

Replay Android natif sous Robolectric SDK34 : douze scènes atlas (face/dos × modes × thèmes),
cinq exercices × trois phases × deux thèmes, et quatre scènes guide. Toutes les familles de
DrawOp sont raccordées : remplissage/gradients/alpha/clip, contour/tirets, glow et ombre. Chemins
et peintures sont compilés une fois ; la mesure de replay géométrique chaud omet texte/TalkBack
et le coût complet Compose. [Atlas](evidence/platform-2027/claude-android-canvas.txt) et
[exercices/guide](evidence/platform-2027/claude-exercise-canvas.txt). Aucun FPS Galaxy déduit.

Le filtre PRIMARY du guide a635 change la sélection/hit-test, **pas les opérations peintes**.
Comparer les commandes/valeurs des chemins, pas l'égalité d'identité de `VectorPath`, a permis
de le constater. Écart à reprendre dans le cycle Claude ; Work valide les événements Android
finis et prépare le raccord sans créer une pédagogie concurrente.

## Incidents du banc et continuité

Les premiers essais de restauration ont révélé un cache JDK transformé incohérent et des
références historiques de ressources/types ; les corrections du banc et assertions sont
explicites. Un ajout de test lors de cette reprise a d'abord produit une collision de classe :
test existant conservé, deux contre-épreuves de lifecycle déplacées dans un fichier distinct,
puis compilation/tests ciblés relancés. Aucun échec caché par un ignoré ni gate déclaré vert
sur cette première tentative.

Le `git fetch` natif a été tenté et a échoué sur l'authentification. Les refs exactes ont été lues
via GitHub ; le checkpoint se sauvegarde avec un arbre identique et une avance normale de la
branche autorisée. Le commit local de récupération et son historique restent conservés ; aucun
reset, force-push, suppression de travail ou nouvelle clé. Ref de conservation locale :
`recovery/work-platform-2027-20261008`. La version/signature/schéma SQLCipher
restent inchangés, et les chantiers Claude restent sur sa branche.

Contrôles statiques d'exposition/types/imports Compose/journal/activation cloud/claviers et gate
visuel : verts (gate heuristique : zéro erreur/avertissement). L'audit repository signale encore
**l'archive Samsung de références illisible**, défaut historique inchangé à
`docs/design-v2/samsung-health-reference-originals.zip` ; cet audit global n'est donc pas déclaré
vert. Le blob de cette archive n'est pas modifié par ce lot, et aucun nouveau finding sensible
n'est autorisé dans les fichiers du checkpoint.

## Prochaine preuve

Les **P46-01 à P46-10 restent ouverts physiquement**. Claude peut reprendre depuis
HANDOFF/WORK-PLATFORM/contrats/revue sans parcourir l'historique archivé. Work doit continuer les
raccords de ses nouveaux checkpoints, puis intégrer sélectivement un ensemble créatif réellement
consolidé. Un gate final sur SHA exact et une APK unique de recette seulement à ce stade. Pas de
rebuild Run57 parce qu'un chat reprend, pas de micro-bêta de ce checkpoint.

## Suite bornée, checkpoint lot 2

Le lot 1 ci-dessus est acquis dans `fa68e0aa4b5b1c56f1c691d25f273cd54c754921`.
L’[audit global du scroll](PLATFORM-2027-SCROLL-AUDIT.md) et les
[contre-épreuves/mesures du lot 2](PLATFORM-2027-LOT2-VALIDATION.md) prolongent ces acquis.
Leurs décomptes ne s’additionnent pas aux 206 tests précédents : des scénarios communs sont
réexécutés, les nouvelles preuves sont distinguées. Toujours aucune CI complète/APK/recette Galaxy.
