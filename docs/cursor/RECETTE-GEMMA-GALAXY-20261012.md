# Recette Gemma — Galaxy S25+ — 12 octobre 2026

Cette procédure n'a pas été exécutée sur un téléphone. Aucune réponse de Gemma n'est revendiquée. L'hôte de cette branche n'a pas le fichier modèle, et l'émulateur n'est pas relancé.

Anomalie ouverte : G46-AI-01. Le propriétaire a vu sur son Galaxy S25+ un modèle d'environ 2,41 Go présenté comme installé, sans réponse dans la conversation. « Installé » dans l'application veut dire que le fichier a la taille attendue. Le bandeau « prêt à essayer » / « est installé » est l'état `READY_UNPROVEN` : aucune génération n'a encore réussi dans la session. Une phrase du moteur déterministe n'est pas une réponse de Gemma. Sous la bulle, elle est annoncée par « Réponse du moteur local, sans le modèle ».

La taille 2,41 Go coïncide avec la fiche catalogue Gemma 4 E2B (`gemma4-e2b`, 2 588 147 712 octets, fichier `gemma-4-E2B-it.litertlm`). Gemma 4 E4B est d'environ 3,41 Go. Cette coïncidence désigne une fiche. Elle ne prouve ni que le fichier du téléphone est intact, ni que son empreinte correspond.

## Ce que cette recette ne fait pas

- Ne pas supprimer le modèle déjà installé.
- Ne pas le retélécharger, ne pas le réinstaller, ne pas changer de modèle avant le premier rapport.
- Ne pas ouvrir d'abord la conversation de l'Assistant : le premier essai doit partir à froid.
- Ne pas coller un message personnel, ni une transcription de conversation.
- Ne pas produire d'APK dans ce cycle. L'écran « Test brut du modèle » est déjà dans l'application 0.46. Si la rangée manque sur le téléphone installé, s'arrêter et demander l'autorisation du propriétaire avant toute APK privée. Signature Preview historique seulement. Aucune Release publique.

## Entrée

Icône Paramètres, puis la rangée « Test brut du modèle · diagnostic isolé ». Elle est visible sans le mode développeur. Cette rangée est présente dans le candidat 0.46.0, `eaa99df1`, versionCode 56. Le bouton « Copier le diagnostic sans les textes » n'y est pas : il est sur cette branche depuis `63759c0`. Un téléphone resté sur ce candidat a donc l'entrée de test brut, et seulement le bouton « Copier le résultat », qui contient l'invite et la réponse. Avec les invites préparées de cet écran, ce texte n'est pas un message personnel. Ne pas utiliser l'invite personnalisée.

La même entrée existe dans les réglages de l'Assistant, derrière le mode développeur. Ne pas l'utiliser pour le premier essai : rester sur Paramètres, pour ne pas ouvrir le fil.

L'écran envoie l'invite au processus d'inférence isolé. Il n'écrit pas au journal, n'extrait pas d'objectif, et ne passe pas par le moteur déterministe. Le délai de cet écran est de 90 secondes. Le profil mémoire choisi change la fenêtre de jetons, pas ce délai. La conversation de production, elle, coupe à 45 s (Prudent), 60 s (Équilibré) ou 120 s (Complet).

## Premier essai — à froid, modèle conservé

1. Laisser le processeur tel qu'il est (Automatique, GPU ou CPU). Le premier rapport doit décrire l'échec réel de la conversation, pas un réglage changé d'avance.
2. Invite : « Bonjour, comment vas-tu ? ». Ne pas choisir « Invite personnalisée ».
3. Instructions système : « Invite nue ».
4. Profil mémoire : « Prudent ».
5. « Lancer le test ». Attendre la fin, y compris si l'écran reste sur « Test en cours… » jusqu'au délai.

Lire le rapport de haut en bas. La première rubrique qui nomme un échec est l'étape défaillante. Ne pas en chercher une autre plus bas.

| Ce que le rapport dit en premier | Étape | Lecture |
| --- | --- | --- |
| « L'ENTRÉE NE TIENT PAS » ou « Entrée plus grande que la fenêtre de contexte » | Fenêtre | L'invite ne tient pas dans le profil. Ce n'est pas le fichier. Prudent tient l'invite nue. Si seule une invite avec instructions échoue ainsi, la cause est l'orchestration du prompt. |
| « MODEL_NOT_INSTALLED », « MODEL_FILE_ALTERED » ou « FORMAT NON RECONNU » | Fichier | Taille, signature ou reçu refusés avant le chargement. Ne pas effacer le fichier. Le copier hors de l'application si une sauvegarde est possible, puis transmettre le diagnostic. |
| « Processus mort pendant le test : oui », avec une autopsie | Processus | Lire le motif. « Plante natif du runtime » : panne native, pas un manque de mémoire. « Processus tué par Android » ou « Modèle trop gros » : mémoire, avec le PSS et le RSS au moment de la mort. Motif ANR : le natif bloque un fil qui doit rester libre. |
| « Motif exact de terminaison : ERROR » | Moteur | « Mémoire native épuisée » si le message parle d'allocation. « Incompatibilité matérielle ou de backend » si le message parle du GPU ou du CPU. Sinon : configuration du runtime. |
| « Délai dépassé : oui » | Temps | Comparer « Chargement du modèle » et « Génération ». Si le chargement prend l'essentiel des 90 s et que la génération est à 0, le modèle n'a pas produit de jeton. Si « Moteur déjà chaud : non » et « Cache de graphe : absent », relancer une fois la même invite avant de conclure. Si le chargement est court et la génération longue, le modèle tourne trop lentement pour le délai. |
| « COMPLETED » et « Caractères reçus : 0 » | Sortie vide | Le moteur a rendu la main sans caractère. |
| « COMPLETED » et des caractères reçus | Modèle | Le fichier a répondu. « Temps jusqu'au premier jeton » est « non mesurable » dans cette version : la librairie ne l'expose pas jeton par jeton. La durée de génération et le nombre de caractères tiennent lieu de preuve de sortie. |
| « Communication impossible avec le moteur », sans rapport | Liaison | Le processus n'a pas renvoyé de mesures. Ce n'est pas une réponse du modèle. |

Un verdict « Modèle fonctionnel sur cet appareil » veut dire que le test brut a obtenu des caractères. Il ne veut pas dire que la conversation de l'Assistant fonctionne.

## Suite seulement si le premier essai répond

Sans quitter l'écran, sans changer de modèle :

1. Relancer la même invite nue, profil Prudent. Le rapport doit dire « Moteur déjà chaud : oui » et « Chargement du modèle : 0 ms (déjà chargé) ». C'est la reprise à chaud.
2. Invite nue « Quelle est la capitale de la France ? », profil Prudent.
3. Invite nue « Si je cours 5 kilomètres en 30 minutes… », profil Prudent.
4. Repasser l'invite de salutation en « Prompt de conversation », toujours Prudent. Ne pas commencer par « Prompt d'extraction ».
5. Si Prudent a répondu, répéter la salutation nue en « Équilibré », puis en « Complet ». Un échec qui n'existe qu'à partir d'un profil désigne le budget, pas le fichier.

Si le premier essai meurt et que le processeur est Automatique ou GPU : Paramètres de l'Assistant, choisir « Processeur central (CPU) », revenir au test brut, et refaire une seule salutation nue à froid, profil Prudent. Ne pas supprimer le modèle. Ne pas enchaîner plusieurs essais GPU.

## Conversation, seulement après un COMPLETED du test brut

Ouvrir l'Assistant. Envoyer deux questions préparées, l'une après l'autre, sans rien de personnel :

1. « Quelle est la capitale de la France ? »
2. « Et celle de l'Italie ? »

Lire le bandeau et la ligne sous chaque bulle.

- Bandeau « répond » et aucune ligne « sans le modèle » : les deux réponses viennent du modèle dans cette session.
- Ligne « Réponse du moteur local, sans le modèle » : le moteur déterministe a répondu. Le test brut peut avoir réussi et l'orchestration de l'Assistant avoir échoué. Les deux faits restent distincts.
- Bandeau « n'a pas répondu » : noter le motif affiché. Ne pas le prendre pour une génération.

Si le test brut a échoué, une phrase dans le fil n'est pas une preuve Gemma.

P46-05 (questions ordinaires qui ne doivent pas dériver vers le sport) et P46-04 (reprise d'un fil) se jugent seulement après ce COMPLETED. Ne pas enregistrer de transcription.

## Ce qui se transmet

Sur l'application déjà installée, le bouton « Copier le résultat » contient l'invite et la réponse. Avec les seules invites préparées de cet écran, ce texte n'est pas un message personnel. Ne pas utiliser l'invite personnalisée. Ne pas copier le comparatif : il contient des extraits de réponse.

Cette branche ajoute « Copier le diagnostic sans les textes ». Ce bouton n'est pas sur un téléphone qui a l'application d'avant ce commit. Il garde le verdict, la taille, la signature, le PID, l'autopsie, les durées et les nombres de caractères. Il retire l'invite, la réponse, et ces mêmes textes s'ils réapparaissent dans le message d'erreur ou les journaux. Le transmettre à la place du rapport complet dès qu'une application qui contient ce bouton est installée. Cette installation n'est pas faite ici : elle attend l'autorisation du propriétaire.

## Ce que le rapport ne tranche pas encore

Hypothèses ouvertes, dans l'ordre où le rapport les sépare. Aucune n'est choisie tant que le Galaxy n'a pas renvoyé un diagnostic.

1. Fichier, reçu ou format refusés avant le chargement.
2. Mort du processus pendant l'essai GPU ou le chargement : plante natif, tueur mémoire, ou ANR. Un réglage GPU explicite retente le GPU à chaque ouverture, même après un échec. Le mode Automatique, lui, ne le retente pas tant qu'on ne le demande pas.
3. Délai de production de 60 s en profil Équilibré, partagé entre le chargement, une sonde GPU et la réponse demandée. Un test brut à 90 s peut alors aboutir pendant que la conversation expire.
4. Le test brut répond et l'Assistant remplace ou refuse le texte (préface, garde de réponse, verrou de préparation).
5. Un appel natif ne revient pas et le seul fil natif reste occupé : les messages suivants échouent aussi.

Aucun de ces points n'est corrigé dans ce cycle. Le code ne change le délai, ni la politique GPU, ni le moteur, sans un rapport qui désigne l'étape.
