# État du projet — correctif natif 0.21.0 validé

**Mise à jour du 17 septembre 2026 : lire d’abord `../HANDOFF.md`.** Le blocage natif signalé dans le checkpoint précédent est levé. Aucun développement fonctionnel supplémentaire n’a été commencé et aucun APK n’est transmis avec ce correctif interne.

« ?? » signifie que l’utilisateur ne voit plus l’avancement : donner immédiatement l’état réel puis continuer. Dernière bêta envoyée : **0.15.0**. Les lots 0.16 à 0.21 restent regroupés pour une future recette utile.

## État validé

Version **0.21.0/code29**, moteur 0.21.0, schéma Room 16 et pack 1.6.0. Les nouvelles sauvegardes complètes `.psbackup` sont chiffrées par mot de passe ; le journal Room utilise SQLCipher 4.19.0 avec une clé aléatoire enveloppée par Android Keystore. Les anciens JSON restent importables ; CSV et GPX demeurent des exports volontairement lisibles.

La première passe Android a reproduit trois défauts : SQLCipher ne pouvait pas créer le candidat attaché avec les drapeaux d’ouverture conservateurs de l’ancien journal ; le test d’interruption échouait par conséquence ; la fixture WAL utilisait un `PRAGMA` à résultat via `execSQL`, refusé par Android 15. Le code crée désormais explicitement le candidat privé avant `ATTACH`, sans autoriser la recréation silencieuse de la source. La fixture impose WAL et interroge le `PRAGMA` par `query`.

Sur Android 15/API 35, image Google APIs x86_64, émulateur 37.1.11 en TCG logiciel, 4 vCPU et 3 Gio :

- **11/11 tests natifs réussis séparément** ;
- **11/11 réussis en suite groupée** en 452,329 s ;
- migration complète, WAL, reprise après interruption, clés absentes/altérées, corruption, schéma incompatible, nouvelle clé locale et fixture Unicode validés ;
- aucun arrêt de `system_server`, aucun crash applicatif et aucune instrumentation interrompue.

Le contrôle complet après correction réussit également : **578 tests applicatifs** (245 moteur, 66 connecteurs, 267 Android locaux), zéro échec/erreur/ignoré ; lint zéro erreur et trois avertissements ; 9 tests adversariaux et 22 contrôles du véritable APK réussis. Signature essai 2, licence SQLCipher, quatre bibliothèques natives fournisseur et alignement ZIP 16 Kio conformes. Le rapport OSV valide encore 124 coordonnées runtime verrouillées, sans avis connu renvoyé.

Sources compilées : `788e7a8418c14ca115ef330817ec8eaf0b5ff6a992b463f736639b148c199e0a`.

APK applicatif contrôlé en interne : `d13a1974c773d622bbac0b5b9a0da8ecb7b3c72e75f48fc8cf3ae262e7cee896`.

APK d’instrumentation : `2ce079bf1df0d16a5b0ac9c3b81ab9d1e1909bd089c64345e8708d8ff4dba52a`.

Les preuves finales sont dans `evidence/encryption-0.21.0/`. L’ancienne tentative incomplète est conservée dans `evidence/encryption-0.21.0/previous-incomplete-run/` et n’est pas réinterprétée comme un défaut applicatif démontré.

## Limites et prochaine reprise

`release_go` reste **false** : il reste la recette groupée sur Galaxy S25+/Android 16, la migration du journal personnel sous sauvegarde récupérable, les performances de gros historiques, le verdict Play Protect et l’identité de production durable. Aucun test sur matériel Keystore du Galaxy ni audit de pénétration externe n’est revendiqué.

La prochaine intervention ne doit pas recommencer le correctif SQLCipher. Elle reprend la recette physique groupée ou les fonctions encore ouvertes de `COUVERTURE.md` : connecteurs directs Samsung/Strava, KnowledgePack distant signé, progression course/ruck spécialisée, anatomie fine, accessibilité complète et autres exigences V1. Les exports CSV/GPX lisibles et la cadence Luc Léger interne restent des limites explicites.
