# Run 48 — import Samsung direct indisponible

## Retour physique du 4 octobre 2026

Le propriétaire rapporte un gros import Health Connect apparemment terminé, avec bilan de
nouvelles données. Ce constat ne valide pas tous les parcours HC. Côté Samsung direct,
autorisations présentes mais « Lire toute la période » grisé ; aucun gros import Samsung
effectué et dernier import confirmé encore daté de l'après-midi. Le défaut physique prime
sur les 1 258 tests CI du run 48. Toute nouvelle évolution fonctionnelle est suspendue.

Base vérifiée sur GitHub et localement : `7792aadfbfb3793b44a72d31899fceb920332aa3`, propre,
sans stash ni commit local supplémentaire. Branche `chatgpt/samsung-health-android-043`.
Version 0.43.0 / code 53, clé Preview historique, Assistant inchangés.

## Causes établies dans le code

1. L'écran Samsung sélectionnait `pendingRuns().firstOrNull { "families" in it.request }` ;
   la synchronisation automatique utilisait la même approximation. Aucune identité explicite
   du canal ni validation de la tâche. Le format HC actuel utilise `hcChoice` et n'ajoute pas
   normalement `families` : une confusion avec le run réel du téléphone **n'est pas prouvée**.
   Un ancien/enveloppe mixte contenant ce champ suffisait pourtant à bloquer Samsung et à
   exposer l'action d'annulation d'une mauvaise source.
2. L'état Compose `activeRun` n'était pas relu après chaque erreur/annulation de coroutine,
   ni systématiquement au retour au premier plan. Le stockage pouvait être PAUSED, REVIEW ou
   déjà CONFIRMED alors que l'écran gardait un autre état. `resume` refusait REVIEW avant même
   d'entrer dans la boucle qui devait le reconnaître.
3. La lecture des épisodes précédait celle des imports en attente. Une erreur de vue, une
   date invalide ou un payload illisible pouvait empêcher de reconstruire les commandes de
   reprise. Un REVIEW dont le bilan échouait ne présentait pas de récupération explicite.
4. Le panneau d'import était après le long formulaire, avec titre générique et sans période
   ni familles. Le blocage pouvait être visible bien avant son action de récupération.
5. Samsung ne contrôlait pas atomiquement l'existence d'un autre import de sa source au
   démarrage ; les garde-fous étaient surtout dans l'UI. HC avait un contrôle séparé de la
   transaction de création. Les deux importeurs acceptaient un ID sans vérifier son canal.

L'identifiant, le payload et les journaux privés du run bloquant sur Galaxy ne sont pas connus.
Ces défauts sont corrigés sans inventer ce qui est stocké sur l'appareil.

## Correction

- Identité de source typée pour les nouveaux runs, avec reconnaissance des anciennes
  enveloppes Samsung, HC et copie d'archive. HC et copie locale ne sont jamais assimilés à
  Samsung à cause du seul champ `families`. Une origine indéterminée reste signalée et
  conservée séparément ; elle ne bloque pas les deux canaux et n'est pas supprimée d'office.
- Sélection des imports par source dans le stockage, avant la borne d'affichage. Une ligne
  abîmée est représentée comme un import à récupérer ; elle ne fait plus échouer le décodage
  de tous les imports. Les archives confirmées illisibles ne sont pas ignorées silencieusement.
- Début atomique : au plus un nouvel import actif de la même source ; l'autre canal reste
  indépendant. Reprise/confirmation vérifient source, choix et tâches réelles avant mutation.
- Relecture de l'état durable indépendamment des épisodes et des champs de formulaire, après
  chaque opération, arrêt/retour et recréation. Un READING restauré sans collecteur devient
  PAUSED. Un ensemble de tâches déjà complet rejoint REVIEW sans relire la source.
- Panneau avant les réglages : en cours/progression, en pause/Reprendre, terminé/bilan et
  Importer et conserver, ou obsolète/endommagé/Annuler. Période, fuseau, familles, pages et
  enregistrements disponibles sont affichés. Chaque condition désactivant la lecture a une
  explication voisine ; une panne de vérification propose Réessayer.
- Le message de fin n'est publié qu'une fois l'état durable relu et les actions disponibles.
  Les tests de navigation HC ont révélé ce décalage pendant la correction ; il est traité
  pour les deux sources. Le bilan n'est pas recalculé une deuxième fois avant ce chargement.
- Annulation ciblée par ID **et source**, transactionnelle. Refus de tout import confirmé,
  y compris si ses métadonnées sont incohérentes mais ses pages portent des révisions
  confirmées. Seuls ses chunks/pages/clefs de staging sont retirés et son quota est rendu.
  Les autres imports, checkpoints HC, archives confirmées et sources fournisseur ne changent pas.
- Même récupération appliquée à HC. Aucun reset global, migration destructive, nouvelle
  fonction sportive, nouveau consentement automatique, Worker ou accès Assistant.

## Tests et livraison

`SamsungPendingImportTest` couvre les états anciens, interruption/reprise/annulation,
arrière-plan/premier plan, confirmation pendant l'arrêt de l'écran, séparation des canaux,
HC confirmé et en attente, enveloppe avec `families`, tâche/payload/page abîmés, annulation
des seuls non-confirmés, et refus d'une deuxième création de la même source.
`SamsungUpgradeJourneyTest` ajoute la restauration d'un REVIEW après recréation Activity,
avec 17 archives confirmées intactes. Les anciennes suites d'import et de navigation restent
requises. Résultats mesurés et manifeste de l'unique APK correctif : HANDOFF.

Contre-épreuve : le nouveau test `pendingHealthConnectWithFamiliesCannotBeClaimedBySamsung`,
exécuté avec le fichier d'écran exact du run 48, échoue sur **Lire toute la période désactivé**.
Le même scénario passe avec la correction. Il démontre le défaut du prédicat, pas la présence
de cette enveloppe synthétique sur le téléphone. Le test historique de révocation utilisait
une tâche vide ; sa fixture contient désormais une vraie spécification Samsung pour tester
le refus d'autorisation après la validation de source/type, sans contourner cette validation.

## Livraison corrective vérifiée

Run 49 / 37160574603 réussi ; source exacte `34604a78ffd02e01c3dcafff60a9622c8ae028ce`.
1281 tests Kotlin/JVM CI réussis, en complément des 230 tests locaux ciblés.
Un seul APK signé : `Programme-Sport-0.43.0-Samsung-correctif-import-run49.apk` ; SHA-256
`2831ac70815dc0ab36c3b04a52a13d14f3ae2a9309c7a9a348ab22ef0d1da878`. Version, package et certificat historiques conservés.
Manifeste détaillé, audits et traçabilité : premier bloc de HANDOFF.
Le correctif n'est pas encore testé physiquement sur Galaxy.

## Recette physique corrective

Installer le correctif en mise à jour, **sans désinstallation ni effacement des données**.
Ouvrir Samsung direct : si un import attend, noter son état/période/familles/pages, puis utiliser
Reprendre ou Importer et conserver. Si cet import est obsolète ou indésirable, utiliser uniquement
« Annuler cet import en attente », puis relancer une période courte. Ne pas utiliser l'effacement
global. Sans import en attente, Lire toute la période doit être actif après l'ouverture locale.

Mettre une lecture en pause ou passer brièvement en arrière-plan puis revenir : le point de
reprise doit rester accessible. Confirmer une seule fois après le bilan. Vérifier que l'import HC
déjà confirmé et les anciennes archives Samsung sont toujours présents. Ne pas envoyer de dump
santé complet ; écran, état affiché, action et résultat suffisent. Aucune validation physique du
correctif n'est acquise par les tests locaux ou CI.
