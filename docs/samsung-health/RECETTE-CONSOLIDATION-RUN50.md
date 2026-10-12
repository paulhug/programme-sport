# Recette courte de la consolidation après run49

L’unique APK signé est **Programme-Sport-0.43.0-consolidation-run50.apk**, source
`1e0c66cf9476d5171abad1983c1b98a9c930a2bd`, **run 50 / 37190504157**, version **0.43.0 / 53**.
SHA-256 : `5d0489e76c11128bfbd80e5d03220a64f59d3cb1ae4ca17f54137b001dbded8e`.
Le manifeste complet et les preuves figurent en tête de HANDOFF.
Ce document ne constitue pas une validation Galaxy. Installer en mise
à jour de la Preview existante ; ne pas désinstaller et ne pas effacer les données pour tester.
Package et signature historiques sont conservés. Vérifier l’identité source/run dans l’app.

## 1. Une tentative Samsung complète

Ouvrir Plus → Synchronisation. Le centre distingue Samsung direct, archive HC et ancien import
simplifié vers le journal. L’essai Samsung en attente doit être visible avant les réglages.
Reprendre cet import ou relancer la sélection complète habituelle après annulation ciblée.
Conserver la période et les familles souhaitées : aucun tri manuel famille par famille demandé.

Si une tâche échoue, laisser les tâches indépendantes continuer lorsque le contrôleur le permet.
Un défaut local/global arrête les écritures. Le bilan doit rester explicitement partiel si une
tâche a échoué. Sans page conservée, aucune confirmation trompeuse n’est proposée.

En cas d’échec, relever seulement : identité du build, code borné, étape, première famille,
mode/méthode (RECORD/TOTAL/CHANGES/association), fenêtre/fuseau affichés, appels tracés/réponses/pages
conservées, résultat des autres tâches. La fenêtre exacte est visible localement ; il n’est pas
nécessaire de transmettre une date personnelle pour signaler le défaut. Ne pas envoyer message
SDK brut, UID, token, valeur de santé, coordonnées ou logcat. Le diagnostic doit suffire à situer
le défaut avant requête, pendant le SDK, au mapping, à la validation/encodage ou à l’écriture.

Reprendre les seules tâches en erreur/restantes une fois ; les tâches réussies ne doivent pas
être relues inutilement. Une famille vide doit être nommée vide, une famille non disponible ou
sans permission doit garder son résultat propre. Confirmer uniquement un bilan compris.

## 2. HC et séparation des sources

Ouvrir l’archive HC et vérifier qu’un import précédemment confirmé reste consultable. Annuler
un staging Samsung seulement si l’on veut tester l’annulation : le texte doit nommer Samsung,
et aucune archive confirmée ni staging HC ne doit disparaître. Zéro nouveau après relecture
peut signifier « déjà connu » ; ne pas l’assimiler à un échec ou à un doublon inter-fournisseurs.

## 3. Une nuit et une activité

Ouvrir une nuit réellement reçue : période, phases et couverture, tableau des intervalles,
puis une courbe disponible. Vérifier un point exact et sa source ; inutile de comparer des
centaines de mesures. Un trou reste inconnu. Un score fournisseur absent n’est pas inventé.

Ouvrir une activité multi-source : résumé, valeurs concurrentes, source canonique et motif.
Inspecter un point ou une ligne du tableau trié. Dans Mes corrections, confirmer un choix utile
(source métrique, rapprochement ou type personnel), quitter/revenir et vérifier sa conservation.
Pour un point suspect, l’exclusion exige confirmation ; retrouver l’original dans Points exclus,
puis le réintégrer. Les résumés fournisseur restent inchangés. Revenir au calcul automatique
annule un choix de métrique/identité/type ; l’historique garde la décision et son annulation.

## 4. Reprise de navigation et séance avec imprévu

Depuis une fiche, passer à Samsung Health puis revenir ; vérifier source, fiche et filtre.
Distinguer simple retour, rotation/recréation et véritable arrêt du processus : ce ne sont pas
le même test. Les archives et corrections durables doivent survivre à tous ces cas ; aucun
secret de sauvegarde ne doit réapparaître.

Sur une séance de test choisie volontairement, essayer une modification habituelle (charge,
remplacement ou ordre), une interruption banale facultative, puis reprise/fin partielle.
La chronologie distingue plan, action confirmée et observation ; une pause longue ne devient
pas automatiquement fatigue et un clic absent n’invente pas des répétitions.

## 5. Sauvegarde contrôlée

Paramètres → Gestion des données présente **deux fichiers complémentaires** : journal sportif
et sources santé/corrections. Créer la sauvegarde santé seulement par action personnelle,
choisir une phrase conservée séparément et une destination maîtrisée, puis s’authentifier.
L’application relit et vérifie les octets enregistrés avant d’annoncer la réussite.

Choisir ce fichier dans Vérifier : la simulation affiche inventaire, ajouts et différences
sans valider de modification. Annuler au bilan suffit pour cette première recette. Une vraie
restauration additive exige encore confirmation et authentification ; elle garde les versions
et choix déjà présents. Ne pas faire de restauration destructive du journal sur l’installation
principale pour démontrer la fonction. Ne transmettre ni fichier personnel ni phrase au chat.

## 6. Parcours et disponibilité hors ligne

Ouvrir un parcours enregistré ou GPX avec altitude. Inspecter un point du profil par toucher
ou boutons ; ses coordonnées et altitude sont celles d’un échantillon existant, pas un GPS live.
Les segments importés restent séparés. Ouvrir « Que reste-t-il disponible sans réseau ? » puis
couper le réseau : trace/profil déjà conservés restent consultables ; ne pas attendre fond
régional, position, guidage ou recalcul hors ligne qui ne sont pas livrés. Un parcours prévu
ne doit créer aucune activité effectuée dans le journal.

## Retour minimal utile

Pour chaque échec : écran/action, code borné éventuel, comportement attendu/observé et identité
du build. Pour l’import, joindre les éléments non sensibles du diagnostic du §1. Les captures
peuvent être bloquées par la protection d’écran ; ne pas désactiver cette protection ni chercher
à exporter toute la base pour contourner ce choix. Le chantier Assistant reste séparé.
