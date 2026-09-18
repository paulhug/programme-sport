# Programme Sport 0.12.1 — durcissement et diagnostic

Cette candidate fait suite au signalement Play Protect concernant la 0.12.0. **La cause de l’alerte reste à identifier : son texte exact manque.** Les vérifications locales et les correctifs ci-dessous ne constituent pas une validation Google.

## Vérifications de la version signalée

Les APK conservés 0.11.0 et 0.12.0 ont une signature valide et identique, les mêmes permissions, les mêmes dépendances et le même manifeste hors numéro de version. La nouvelle recherche d’avis publics couvre 116 coordonnées Maven runtime et ne renvoie aucun avis connu au 16 septembre 2026. La comparaison ne met pas en évidence un changement de permission ou de bibliothèque qui expliquerait l’alerte.

Le rapport détaillé `SECURITE-0.12.1.md` contient les empreintes, la portée de la revue et ses limites. Aucun résultat d’analyse Play Protect du téléphone n’a été obtenu ici.

## Changements 0.12.1

- Retrait du service public Health Connect réservé aux anciens Android. Depuis le minimum Android 14, le SDK utilise le client système. La page de confidentialité devient privée ; l’alias protégé d’Android conserve son accès depuis les réglages.
- Contrôle de la structure réelle des APK avant distribution : en-têtes, chemins, CRC, doublons et données ajoutées.
- Rapport de vulnérabilités exigé récent, complet et lié aux coordonnées réellement verrouillées. Un résumé vide ne peut pas masquer un avis présent dans la réponse.
- **Profil → Informations de diagnostic** : version installée, Android et date du correctif système, mode de débogage, politique réseau, empreinte du certificat et de l’APK de base. Les informations indisponibles sont signalées. Copie manuelle sans journal, jeton, emplacement ou identifiant personnel ; aucun envoi automatique.

Aucune nouvelle permission, connexion externe ou lecture en arrière-plan. Les séances, le journal, Samsung prioritaire, les six graphiques, les cartes et toutes les exigences antérieures sont conservés. Même paquet et signature essai 2, code 19, minimum Android 14/API 34 et cible API 37 stables. Moteur 0.12.0, Room 9 et pack 1.3.0 inchangés.

## Résultats

**365 tests applicatifs réussis** : 159 moteur, 47 connecteurs, 159 Android locaux, sans échec ni test ignoré. **9 tests Python des contrôles de sécurité réussis**. **Android Lint : 0 anomalie**. Les cinq tâches ont réussi en vérification stricte en 162,26 s. **20 contrôles sur l’APK réel réussis** ; signature essai 2 identique et valide. Version 0.12.1/code 19, minimum API 34, cible API 37.

Les tests locaux couvrent notamment l’absence du service historique, le repli quand le module système manque, l’alias protégé et le diagnostic sans données du journal sur API 34, 35 et 36. Les tests d’archives/avis présentent aussi des entrées volontairement modifiées, tronquées, périmées ou incomplètes.

## Alerte et essai physique

Conserver une capture ou le libellé complet de Play Protect avec la version concernée. Laisser Play Protect activé ; ne pas forcer l’installation d’une candidate bloquée. Un message d’application inconnue et un classement comme application dangereuse appellent des suites différentes. Voir [les explications officielles Google](https://developers.google.com/android/play-protect/warning-dev-guidance).

Cette candidate utilise la même identité que les versions essai 2 ; aucune désinstallation ou réinitialisation n’est nécessaire pour une mise à jour autorisée. Conserver une sauvegarde JSON du journal avant tout essai. La connexion Health Connect, la lecture du correctif Android et les empreintes sur le véritable téléphone restent à vérifier après clarification de l’alerte.

Le retrait du service ancien est un durcissement, pas une cause démontrée du signalement. Le correctif système Android relève de la mise à jour du téléphone. Aucune garantie d’absence de vulnérabilité ni certification Play Protect n’est annoncée.

La synchronisation automatique avec consentement, les connexions directes Samsung/Strava, la signature de production et les autres exigences ouvertes de V1 restent au suivi.
