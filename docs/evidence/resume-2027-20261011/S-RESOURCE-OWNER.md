# S — propriétaire du dossier de ressources

Le banc GEO exécute les tests dans le dossier du SHA candidat et ajoute ses ressources au classpath. Après réemploi des blobs inchangés, tous les fichiers (y compris ressources et sources lues relativement) doivent donc être présents dans ce dossier. Work les réplique par référence au blob Git exact, sans réimport ni changement de contenu. Le manifeste S est aligné. Le déclencheur S précédent, encore pending derrière R, est remplacé avant exécution par cette source complète ; aucun run actif annulé ni publication interrompue.
