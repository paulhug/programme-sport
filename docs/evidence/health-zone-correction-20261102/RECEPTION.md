# Santé dense — réception corrigée de #279

Base #285 `0dea7886f769bd7f0673958c0323e9fce002e3ad`, source GLM
`8805f2bda72479c890fc31e2084105a0e3303a9c`, revérifiée avant écriture.
Le delta complet de cinq fichiers est conservé, avec trois corrections locales du secours.
Aucun changement de schéma, consentement, chiffrement, archive ou optimisation rejetée #269.

- Fuseau : la contre-épreuve historique `fe3ca74d` omettait une observation après Paris → Los Angeles
  (1 586 contre 1 587), en annonçant `limited=false`. Le secours porte désormais son fuseau et
  n'est réutilisé que dans sa fenêtre d'instants. Sinon, balayage exact.
- Plage de quelques heures : nouvelle contre-épreuve rouge sur `912ac90cb` ; les types du jour
  entier étaient encore présents dans une plage vide. Le secours est réservé aux jours complets,
  avec leurs vraies bornes locales, y compris les changements d'heure.
- Écriture pendant la notification finale de progression : nouvelle contre-épreuve rouge sur
  `912ac90cb`. La notification précède maintenant le contrôle d'annulation et la validation du
  reçu ; une archive modifiée rend un refus `retryRequired`, sans publier les anciennes valeurs.

## Exécutions ciblées et limites

Linux, Robolectric API 34, SQLite natif hôte, SDK Samsung officiel requis, dépendances strictes,
Java 17 / tests Java 21, un worker. Aucun test général ni benchmark rejoué.

1. Code `912ac90cb` : `HealthDenseFirstOpenTest` 4 verts et contre-épreuve fuseau 1 verte.
2. Même code, deux contre-épreuves ajoutées : 2 rouges observés, XML conservés avant correction.
3. Après les deux ajustements : `HealthDenseFirstOpenTest` 4 verts et
   `HealthDenseRescueBoundaryTest` 2 verts. Aucun test ignoré ou erreur technique.

La contre-épreuve fuseau n'est pas rejouée après les ajustements : son chemin de balayage reste
inchangé ; les six tests finaux couvrent le chemin de secours modifié. Sept cas distincts sont
ainsi prouvés. Les commandes, XML et empreintes du code final sont joints.
Le gain de décodage est conservé par le test livré, sans prétendre une nouvelle mesure matérielle.
Ces preuves ne qualifient ni Galaxy, ni SQLCipher Android, ni la mort du processus.

Après assemblage avec Progrès reçu #288 (`37fdf1e7`), les trois méthodes de
`ProgressLongitudinalReceptionTest` passent également sur `9596c151e36dc4688fdcd8f0ac888ea06a965470`
(2 min 18, même SDK officiel strict). Leurs fonctions de lecture Santé ont réellement changé ;
les onze autres preuves Progrès inchangées ne sont pas rejouées. Revue indépendante favorable.
