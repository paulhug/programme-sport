# Réception native ciblée — deux parcours reçus, notification encore rouge

Source `9c22eb238c1b6f8767d3581edc170373c8a02927`, run `40658356117`, job `122714854255`. Application SHA-256 `1ab6034baa32ccdb4f99dccd9c42d1513070ea6e57a203b3c44bfd9955859779`. [APK Debug interne](https://github.com/paulhug/programme-sport/actions/runs/40658356117/artifacts/12804755607). Passage global non reçu.

- Capture/navigation complète : 1 test, zéro échec/ignoré, 381,1 s ; 29 PNG et retour de la configuration texte/thème. Le crash de dépassement d'actions d'accessibilité n'apparaît plus.
- Carte native : 1 test, zéro échec/ignoré, 17,7 s ; MAP_TRANSFERS_CHECKED, identité/caméra et absence de réseau conservées.
- Notification : Activity atteinte, progression 0→1 et pause vérifiées, puis échec à la reprise. Le pilote écrivait directement au dépôt après l'arrêt volontaire du service en pause ; il contournait le bouton Android qui le redémarre. Le pilote suivant envoie le vrai PendingIntent « Reprendre », sans changer le runtime et sans affaiblir les assertions.
- Zéro récupération d'ANR du launcher, aucun dialogue d'erreur cible/autre détecté dans les trois scénarios.

Six PNG inspectés sont copiés ici ; les 29 originaux sont dans [l'artefact de preuves](https://github.com/paulhug/programme-sport/actions/runs/40658356117/artifacts/12803946883). Le fichier 24 est pris pendant la préparation de la figure : son emplacement est encore blanc ; ce n'est pas une preuve de fidélité du rendu admis. La fidélité graphique reçue précédemment n'est pas requalifiée par ce tour. Les vues à 200 % prouvent leur capture et la navigation testée, pas une recette TalkBack physique ni une validation esthétique. L'index brut conserve les empreintes des 29 fichiers même si seuls six sont copiés dans le dépôt.

API34/x86_64/KVM, scènes et journal SYNTHETIC ; aucune donnée de production ni mesure Galaxy, SDK Samsung officiel ou Gemma physique.
