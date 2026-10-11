# Assistant 2027 — généraliste d'abord, données sur demande, rien de recréé après effacement

> Contrat Experience (Claude). Politiques pures : `experience-2027/…/experience/assistant/`
> (`AssistantCommitGate`, `AssistantExperience.kt` : `AssistantWelcome`, `AssistantSources`,
> `AssistantDraftPolicy`, `AssistantCopyPolicy`) ; reprise : [ASSISTANT-RESUME-2027](ASSISTANT-RESUME-2027.md).
> Raccords : `AppModel` (brouillon, frontière d'écriture), `AssistantSession.interpretAssistant`
> (`commit`), `AssistantScreen` (accueil, sources, copie, « Revenir à ma lecture »),
> `SensitiveClipboard`, consigne `content/…/assistant-chat-fr.txt`.

## 1. Un assistant généraliste (P46-05)

- **Identité du modèle** : « assistant personnel… Généraliste d'abord, tu deviens son coach quand
  elle parle d'entraînement ou de santé » ; le profil sportif ne sert « que si la question touche
  au sport ou à la santé ». Consigne ≤ 2 000 caractères (test existant), 1 986 aujourd'hui.
- **Accueil d'un fil vide** : quatre demandes ordinaires (expliquer, écrire, décider, cuisiner),
  puis, seulement s'il existe un journal, un groupe distinct « Avec tes données — seulement quand
  tu le demandes ». Une ligne dit où est la conversation, que rien n'est modifié sans confirmation,
  et si l'archive Santé peut être lue (ou qu'elle est désactivée).
- **Moitié déterministe prouvée** : 13 questions ordinaires (culture, écriture, cuisine, langues,
  sciences, programmation, organisation, histoire) posées par une personne qui a un objectif de
  course et une douleur récente : aucun sujet sportif ou santé, aucun bouton, aucune écriture,
  aucune remarque proactive, objectif et douleur jamais ramenés (`AssistantExperienceTest`), et
  les 86 tests Assistant d'engine-core restent verts avec la nouvelle consigne. **Moitié modèle** :
  à mesurer sur le modèle réel (CW-ASSISTANT-003) — rien n'est prétendu ici.

## 2. Les données de santé ne sont jamais lues en silence

- L'archive Santé n'est lue que pour une question qui la demande (cinq besoins typés) ou un
  contexte joint explicitement, et seulement si « Données santé locales » est activé.
- **Chaque réponse qui l'a lue le dit** sous la réponse : « Archive Santé lue sur ce téléphone, pour
  cette question » ; si la lecture a été refusée : « Archive Santé non lue » (`AssistantSources`).
  Le profil sportif est toujours présent pour le modèle : l'écran ne prétend donc jamais « journal
  non consulté ».
- **Sémantique du réglage (décision Claude)** : « Données santé locales » désactivé ⇒ **aucune
  valeur de santé** n'atteint le modèle, y compris les dernières mesures de récupération (sommeil,
  FC au repos, VFC, pas) que la préface du profil contient aujourd'hui. Mise en œuvre côté données :
  CW-ASSISTANT-006.

## 3. Rien n'est recréé après effacement (relais Work C04)

Trois chemins effacent des fils : supprimer une conversation, effacer la catégorie
« Conversations », réinitialiser les données locales. Tous passent par `AppModel.eraseAssistant` :
1. un tour en vol qui concerne les fils effacés est arrêté (moteur arrêté, tâche annulée, bulle en
   cours retirée) ;
2. l'effacement s'exécute **sous le même verrou que l'écriture d'un tour** ; chaque envoi a ouvert
   un ticket (`AssistantCommitGate`) ; un tour ne s'écrit que si aucun effacement postérieur à son
   envoi ne vise son fil ;
3. un tour refusé ne déclenche rien (`AssistantReply.discarded`) ; le brouillon du fil effacé part
   avec lui ; tout effacer fait aussi oublier au modèle ce qu'il tenait et ouvre un fil neuf.

Aucune rétention : rien sur disque ; les identifiants effacés ne restent en mémoire que tant qu'un
tour envoyé avant l'effacement est en vol. Cela ne règle **pas** SEC-O2 (restauration d'un ancien
export après une purge sans trace), qui reste une décision du propriétaire.

## 4. Brouillon et textes tapés (relais Work SEC-O1)

- Le brouillon vit dans le modèle de vue : il survit à la rotation, à la sortie de l'écran et au
  verrouillage ; il n'entre **jamais** dans l'état sauvegardé (Bundle) ; il ne survit pas à la mort
  du processus (pas de stockage en clair ; un stockage chiffré reste possible, CW-ASSISTANT-004).
- Effacé à l'envoi, au changement de fil, à l'effacement de son fil ou de tous les fils.
- Même règle pour les recherches tapées dans l'Assistant (fils, contexte à joindre). Le contexte
  joint reste sauvegardé : ce sont des références et une sélection, pas du texte libre (audit Work).

## 5. Copie (relais Work C02)

« Copier » une réponse et « Copier le diagnostic » passent par le presse-papiers du système avec
`ClipDescription.EXTRA_IS_SENSITIVE` (aperçu masqué). Indice de rendu, pas une protection d'accès ;
la copie reste volontaire. Le diagnostic n'est plus sélectionnable librement (la sélection Compose
copierait sans marqueur). « Partager cet échange » reste un partage explicite par le système.

## 6. Reprise

Règle de journée inchangée ([ASSISTANT-RESUME-2027](ASSISTANT-RESUME-2027.md)). Nouveau : quand
le fil s'ouvre en bas un autre jour alors qu'on lisait plus haut, un bouton **« Revenir à ma
lecture »** ramène au tour lu (les tours nécessaires sont chargés) ; il disparaît au premier envoi.

## 6 bis. Disponibilité du modèle : installé n'est pas opérationnel (recette 0.46, 2026-10-11)

Sur le Galaxy, un modèle « installé » et sélectionné répondait en repli : l'écran affirmait plus que
la preuve. Désormais (`AssistantReadiness`, écran `AssistantReadiness2027.kt`) :

- **Dix phases distinctes**, chacune avec son libellé sous le titre « Assistant » : désactivé,
  aucun modèle, installation (pourcentage), reçu à confirmer, à vérifier, en préparation, prêt à
  essayer (rien d'éprouvé dans cette session), opérationnel (une réponse a réussi dans ce
  processus), écrit…, échec (dernière raison en clair : téléphone trop chaud, mémoire insuffisante,
  processus arrêté…).
- **« Où en est le modèle »** (toucher la ligne d'état ou la bannière) : l'échelle des preuves —
  Fichier, Vérification, Moteur, Modèle, Réponse — chacune faite, à faire, en échec ou **« ? » (pas
  encore éprouvée dans cette session)** ; une preuve d'exécution ne survit pas au processus.
- **Ce que devient un message** est dit à chaque phase : gardé pendant la préparation, traité par le
  moteur local (données, calculs) quand le modèle manque — la conversation libre attend le modèle.
- **Chaque réponse dit son origine** quand ce n'est pas le modèle : « Réponse du moteur local, sans
  le modèle : téléphone trop chaud », « Calcul exact du moteur local ». Un repli n'est jamais
  présenté comme une conversation du modèle.

Sur la branche Claude, vérification, moteur ouvert et modèle chargé restent « ? » : ces preuves
viennent de `AssistantRuntimeEvidence` (Work) à la convergence (relais **CW-ASSISTANT-007**).

## 7. Preuves et limites

- `AssistantExperienceTest` (6) dans `experience-2027` ; tests Assistant d'engine-core (86) relancés
  avec la consigne modifiée.
- **Non compilé dans l'environnement Claude** : `AppModel.kt`, `AssistantScreen.kt`,
  `AssistantSession.kt`, `AssistantContextPicker.kt`, `SensitiveClipboard.kt` (dépendances Android).
  Relecture ligne à ligne faite ; compilation, tests Robolectric existants et vérification Galaxy
  du presse-papiers : CW-ASSISTANT-005.
