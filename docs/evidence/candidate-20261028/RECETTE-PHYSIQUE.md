# Recette Galaxy — procédure, aucune exécution physique revendiquée

La candidate est un **Debug interne**. Utiliser le SHA source, le run, l’artefact et le SHA-256 APK du [reçu clavier courant](COPILOT-IME.md) et de la PR #209. Les anciens reçus restent historiques. Noter modèle Galaxy, Android/One UI, clavier, police, version et empreinte APK ; garder des preuves synthétiques uniquement.

## Installation et journal

1. Sur un appareil ou profil de recette autorisé, télécharger `experience-2027-internal-debug-lab`, extraire **debug/app-ui-debug.apk** ; ne pas installer `androidTest`. Vérifier l’empreinte : `sha256sum app-ui-debug.apk` ou PowerShell `Get-FileHash app-ui-debug.apk -Algorithm SHA256`.
2. Identifiant : **com.programmesport.adaptive.debug**, distinct de la version principale et de `.preview`. Cette séparation ne protège pas le journal d’une ancienne installation `.debug` : ne jamais la désinstaller ni effacer son stockage pour contourner un certificat incompatible. Signaler le refus et conserver les données.
3. Installer par le gestionnaire de fichiers Android, ou `adb install -r app-ui-debug.apk` si le débogage USB a déjà été volontairement autorisé pour cette recette. Retirer ensuite l’autorisation ponctuelle d’installation si souhaité. Aucun `adb uninstall` ni `pm clear` sur une installation contenant un journal à conserver.
4. Pour les écritures ci-dessous, utiliser une installation/profil de recette avec journal **SYNTHETIC jetable**, sans import personnel. Une installation neuve peut être vide : elle n’atteste aucun accès Samsung, GPS ou modèle Gemma.

## A — lectures, navigation et aperçus sans confirmation

Ces parcours n’ajoutent aucun fait sportif. Un brouillon **non envoyé** n’est pas une question sauvegardée. Les préférences de recette modifiées doivent être rétablies.

- Parcourir Jour, Planning, Entraîner, Corps, Records, Chapitres, Explorer et les fiches d’exercices. Noter lancement froid/retour à chaud, blocage, crash et défaut de défilement avec le parcours précis.
- Ouvrir la **Revue de semaine** depuis Jour, Planning, Copilote et l’action rapide de l’orbe. Parcourir Faits → Apprentissages → Proposition. Ouvrir une source puis revenir : même revue et même section. Vérifier fuseau, dates, inconnus, estimations, restrictions et provenance des charges/allures. Une période vide ne prouve pas une inactivité.
- Ouvrir « Interroger le Copilote sur cette semaine » sans envoyer : contexte joint accessible en remontant le fil ; Retour retrouve la revue et sa section. Dans un fil de test déjà long, toucher la saisie et garder le clavier ouvert : champ et bouton Envoyer entièrement visibles. Lire le début, le milieu et la fin de la réponse, ouvrir une preuve, revenir puis retrouver sa lecture.
- Saisir un brouillon multiligne **sans l’envoyer**. Passer en paysage puis portrait, à 100 % et 200 %. Le champ défile intérieurement sans perdre son texte ; le fil reste défilant. En petite hauteur, la navigation du Copilote est accessible en remontant le fil. Retour ferme d’abord le clavier en gardant la conversation ; le retour suivant retrouve l’origine habituelle.
- Recréer l’activité par rotation. Pour une recréation après sortie, activer explicitement l’option développeur « Ne pas conserver les activités » **uniquement sur l’environnement de recette**, sortir/revenir, puis la rétablir. Vérifier brouillon, contexte et lecture. Ne pas assimiler cet essai à une mort forcée du processus.
- Depuis une proposition existante, ouvrir le diff P4, faire défiler à 200 %, tourner et **refermer sans confirmer**. Rien ne doit être adopté. Dans une séance existante, lire prescriptions, conventions de charge et provenance sans démarrer ni enregistrer.
- Ouvrir les sources de Records et les périodes de Corps ; une première mesure reste une référence. Préparer une image de chapitre, annuler le sélecteur Android **sans partager**, revenir à la même période. Lire carte, provenance et couverture hors ligne sans démarrer de sortie.
- Activer réellement **TalkBack**, parcourir titres, réponses, liens, contexte, saisie, Envoyer, diff et boutons de retour ; vérifier noms, ordre du focus et actions personnalisées de l’orbe, **sans activer Envoyer ni Confirmer** dans ce parcours de lecture. Rétablir les réglages. L’inspection automatique de l’arbre Android n’atteste pas le service TalkBack sur Galaxy.

Pour attester **200 %**, noter l’échelle réelle, pas seulement la position du curseur Samsung. Sur le profil de recette, si `adb` est déjà autorisé, relever d’abord `adb shell settings get system font_scale`, appliquer `adb shell settings put system font_scale 2.0`, puis rétablir exactement la valeur relevée après l’essai. Si la valeur initiale était `null`, rétablir son absence avec `adb shell settings delete system font_scale`. Sans cette possibilité, utiliser le réglage disponible et consigner sa valeur maximale ; ne pas le présenter comme 200 % sans mesure.

## B — écritures, journal SYNTHETIC jetable uniquement

**Envoyer une question sauvegarde une conversation.** Confirmer P4, créer/corriger un objectif ou une activité, démarrer/clôturer, importer et restaurer modifient le journal. Ne pas exécuter ces essais sur le journal personnel ni sur une ancienne Debug à conserver.

1. Créer les objectifs et disponibilités de test. Envoyer **« Fais la revue de ma semaine »** pour obtenir une longue réponse déterministe sans présumer des poids Gemma. Vérifier à nouveau saisie/envoi avec clavier ouvert, 200 %, paysage, recréation et Retour. Les réponses « oui » et « et si je déplaçais… » ne doivent pas écrire des faits sportifs sans la confirmation prévue.
2. Préparer la semaine, relire le vrai diff, fermer : aucune activité ajoutée. Préparer à nouveau, **confirmer volontairement**, lire puis fermer le reçu. Vérifier uniquement des activités **prévues**, sans performances réalisées. Utiliser Annuler dans son délai si souhaité ; ne pas prétendre restaurer une ancienne semaine hors de ce mécanisme.
3. Corriger une activité de test après consultation de la revue. L’ancien résultat/aperçu doit disparaître et être recalculé ; une ancienne confirmation ne doit pas écraser la correction. Rotation et arrière-plan conservent la section, avec chiffres relus.
4. Ouvrir l’activité prévue et son aperçu ; démarrer volontairement la séance guidée. Vérifier repos, pause/reprise, rotation, notification et Retour. Enregistrer seulement les séries réellement faites ; aucun effort physique n’est requis pour vérifier la navigation. Écourter/clôturer : même identité canonique, un seul bilan, aucune performance inventée.
5. Dans ce journal uniquement, tester import, correction puis sauvegarde/restauration via les parcours existants. Conserver identités et corrections, sans doublon ni réactivation d’un consentement révoqué. Ne jamais expérimenter une restauration sur le journal personnel.

## C — capacités physiques à qualifier séparément

- Ajouter le widget depuis le lanceur Samsung, vérifier ses liens, progression et fin de séance de test. Activer le verrouillage existant : widget neutre et notification confidentielle sur écran verrouillé.
- Le GPS réel exige l’accord volontaire aux permissions **existantes**, dehors dans un lieu sûr. Enregistrer une courte sortie de test, interrompre/reprendre, clôturer, retrouver la même identité et vérifier le retour et le fond hors ligne. Les positions simulées du banc ne prouvent ni précision physique ni praticabilité.
- Tester voix française installée et vibrations selon les réglages existants ; aucune commande vocale n’est requise. Pour Gemma, noter modèle déjà autorisé et appareil ; mesurer le pipeline réel avec ses poids. L’absence de poids ou de SDK Samsung dans le banc ne qualifie pas leur fonctionnement physique.
- Séparer les mesures : lancement froid/chaud, défilement, durée, batterie/température, écran/GPS et durée annoncée. Aucun chiffre CPU hôte ne vaut mesure Galaxy.

Pour chaque anomalie : SHA exact, appareil/clavier/police, étapes, attendu/observé, fréquence et preuve synthétique. Ne joindre aucun journal, capture Santé, archive ou secret personnel aux artefacts CI.
