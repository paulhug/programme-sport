# fcd81598 — deux gestes physiques S21+ — 8 novembre 2026

GO physique : #347/6722535720, après prévol D53 PASS #347/6722502492. Source exacte `fcd8159878bd6d65fa31a23efea317c04be87ec1`. S21+ SM-G996B, Android15/API35. Aucun S25+ ciblé.

APK de l’artefact13619294053, SOURCE_REVISION et signature vérifiées dans le binaire ; SHA-256 `af608923bf186237589b1bef7fced34858ab86bb5c070b58195e1e79de8d8e90`, certificat `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Version0.48.1-cw029/code59, RECIPE_RUN133. Upgrade réel depuis ff86876e par install-r, UID/première installation conservés, aucun clear/uninstall. Journal synthétique conservé : même séance et même série utilisées par Corps.

## Santé manuel avec automatique OFF — PASS fonctionnel

1. État initial confirmé : aucune permission Santé accordée.
2. « Synchroniser automatiquement » vérifié décoché avant le test ; aucun appui sur ce réglage.
3. Lecture foreground Health Connect accordée temporairement par la fenêtre Android. Ni historique étendu ni arrière-plan demandés.
4. Avant le geste : carte « À jour / Pas encore de données », heure technique de synchronisation13h34.
5. Un seul appui sur « Synchroniser maintenant ». Après le geste : heure technique15h19. Le déclenchement auparavant sans effet produit donc bien une nouvelle lecture terminée sur cette fixture vide. Aucun import confirmé/validé, aucune valeur Santé publiée.
6. Automatique de nouveau vérifié OFF après la lecture.
7. Les seules permissions READ_HEALTH de cet essai ont été révoquées ; contrôle final : aucune permission Santé accordée, état NONE rétabli.

Le changement d’heure est un témoin d’exécution de la lecture, pas une preuve de données fournisseur présentes ni de couverture de toutes les familles.

## Toucher direct de la silhouette hebdomadaire — PASS sélection/fiche, limite temporelle

Parcours : Corps → « Ton corps cette semaine », silhouette anatomique double face/dos ; aucune Carte corporelle des réglages utilisée.

- **Face** : appui direct dans la silhouette gauche, point327/1093 dans la vue1080×2400, région **Cuisse** sélectionnée, titre et fiche Cuisse apparus. Capture0 pendant l’arrivée de la fiche ; une partie de la zone est déjà masquée par la feuille. Vidéo native brute et trois captures conservées pour revue de la séquence d’éclairage.
- **Dos** : retour à la silhouette puis appui direct dans la silhouette droite, point709/872 ; **Haut du dos** sélectionné, surlignage violet nettement visible dans la première capture, puis fiche correspondante. Aucun signalement/douleur ni donnée ajoutée.

### Mesure et limites

Les deux gestes ont été enregistrés en vidéo native8s. Les horodatages proviennent du téléphone, autour de la commande input et de trois acquisitions screencap séquentielles :

| Geste | Durée de la commande input sur le téléphone | Début demandé de la première acquisition après début input | Fin de capture+encodage après fin input |
|---|---:|---:|---:|
| Face |58,93ms|92,75ms|555,89ms|
| Dos |99,74ms|120,94ms|598,03ms|

**Ces nombres ne sont pas les latences de rendu de l’application.** L’instant exact d’injection/présentation GPU et la fin d’encodage diffèrent. Les captures montrent les régions/fiches correctes, mais ne prouvent pas à elles seules un surlignage sous100ms. Aucun seuil abaissé, délai de production modifié ou vert<100ms annoncé. La décomposition des MP4 par le pont média Windows local n’a pas abouti ; les originaux restent fournis pour revue. Aucun logiciel/codec installé ni scénario rejoué pour contourner cette limite.

## État final et réception

- Droits SantéNONE, automatiqueOFF vérifié avant/après.
- PIN initialNONE conservé ; aucun nouveau PIN, sauvegarde, sortie ou contrôle acquis rejoué.
- Preview fermée après les deux gestes ; APK fcd toujours installée, UID/date préservés.
- Aucun code de production, compilation/CI, autre package, reset ou S25 touché.
- Copie nue déjà disponible sur PC dans Téléchargements : `Programme-Sport-Preview-fcd81598.apk`, même empreinte.

**Verdict : Santé manuel corrigé sur ce scénario ; toucher direct face/dos corrigé pour la sélection et les fiches. Éclairage dos prouvé visuellement ; séquence face fournie en vidéo, capture précoce partiellement masquée. Le seuil Corps100ms reste non établi, sans verdict temporel inventé.** Réception Root/visa Claude/remise propriétaire attendus ; aucune installation S25 implicite.
