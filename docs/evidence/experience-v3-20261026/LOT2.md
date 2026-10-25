# Lot 2 — historique Health Connect, réception locale

Le worker `HealthAutoWorker` existant reçoit une branche archive ; il garde ses tâches de synchronisation habituelles. Aucun manifeste, permission, service, schéma, SDK ou clé ajouté. Le choix confirmé reste dans la table settings de l'archive chiffrée ; WorkManager reçoit seulement une génération et une empreinte de période. `enqueueUniqueWork(KEEP)` donne une identité stable à la tranche.

Conditions cumulatives : sélection automatique déjà confirmée, synchronisation globale et arrière-plan activés, permission de lecture en arrière-plan accordée, droits des catégories toujours présents. Contrôles avant/après chaque page et avant confirmation. Le worker ne confirme jamais un import manuel en attente. Chaque exécution confirme une tranche (28 jours maximum), puis programme la suivante ; le curseur de page reste durable en cas d'interruption. Une reprise de lecture récente ne contourne pas le délai protégeant une **nouvelle** lecture récente. Deux échecs d'une tranche d'historique la laissent en pause, pas terminée ; Reprendre permet un nouvel essai.

L'interface indique avant lecture le cas où il faut rester sur l'écran et ouvre les réglages existants. Aucune demande de droit automatique. Les états par période viennent des tâches enregistrées des derniers imports (limite existante de 100 imports, pagination de l'affichage), sans pourcentage estimé. Le relevé global d'historique reste celui du registre confirmé. Annuler l'écran ne possède plus le job délégué à WorkManager.

Compilation `:app-ui:compileDebugSources` et 28 tests ciblés réussis, dépendances vérifiées strictement. [Reçus par classe](LOT2-tests.json). Le test WorkManager réel vérifie une seule tâche après trois enfilages, le worker historique, les deux seuls champs opaques, le rejet d’une ancienne génération et l’annulation après retrait de permission.

## Limites à conserver

- Tests hôtes/Robolectric sur SQLite et fournisseur synthétique : pas de vraie lecture Health Connect, pas d'instrumentation, pas de Galaxy. Le fonctionnement du fournisseur, les restrictions batterie du téléphone et les arrêts forcés Android restent à qualifier sur appareil. Aucun délai de fin garanti par WorkManager.
- Publication du successeur protégée contre l'annulation de coroutine ; une relance du job précédent ré-enfile le ticket courant. Il n'y a pas de transaction commune entre les bases de l'archive et WorkManager. Une coupure de processus au premier enfilage peut demander une réouverture, qui restaure le ticket.
- Samsung : AAR authentique indisponible ici (fichier local candidat de 0 octet), variante non compilée. Les accords Health Connect n'autorisent pas Samsung. Son entrée conserve ON_STOP et annonce cette limite avant lecture. Ce n'est pas une affirmation que le SDK Samsung interdit l'arrière-plan : son contrat ne peut pas être qualifié ici. Aucun faux SDK.

## Recette Galaxy à effectuer

1. Santé & Progrès → sources/imports → Health Connect : vérifier l'avertissement avec arrière-plan désactivé, puis ouvrir les réglages existants.
2. Avec l'automatisation et les droits déjà accordés, reprendre une sélection confirmée couvrant plus de dix mois ; vérifier « tranche programmée », puis quitter l'écran.
3. Revenir ensuite : vérifier les périodes confirmées, le reste manquant et la dernière synchronisation ; ne pas interpréter une absence de mesures comme une absence de lecture.
4. Retirer l'accord d'arrière-plan depuis le réglage explicite : la lecture doit se suspendre sans confirmer la page désormais interdite. Réaccorder puis Reprendre ; les périodes confirmées restent conservées.
5. Dans Samsung, vérifier que l'écran annonce de rester présent. Aucune qualification de lecture Samsung fermée n'est revendiquée.
