# Assemblage réel #322 / candidate

Candidate 0e1aa reçue normalement : le seul conflit est dans le test UI (helper id grip), résolu en gardant l’id stable et assertions CW040 ; production fusionnée automatiquement. Six méthodes du fichier UI directement touché sont vertes SDK34 ; le seul vrai Main squat est vert SDK36. Ces sept relances ne sont pas sept nouvelles méthodes.

Le premier passage Main assemblé run8 était vert mais son XML a été remplacé par le passage SDK34 avant archivage. Son log réel est conservé ; replay de ce seul Main run9, inchangé, avec copie XML DANS le verrou. Les deux XML assemblés montrent 6/6 et 1/1, zéro erreur/skip.

La candidate suivante 46744 a été reçue ensuite sans conflit : uniquement documentation D37 et correction indépendante CloudKeyCheck déjà qualifiée par root. Les trois sources de ce lot sont identiques à l’arbre assemblé testé ; empreintes jointes. Aucun test composant/core/backend inchangé rejoué.

Limites : Room/Robolectric du même processus, pas native/process death/APK. Source B5/314 toujours séparée. Revue initiale et nouveaux correctifs bornés favorables par packaging, visa CW048 conservé.
