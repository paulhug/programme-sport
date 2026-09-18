# Vérification 0.12.1

**365 tests applicatifs réussis** : 159 moteur, 47 connecteurs, 159 Android locaux, sans échec ni test ignoré. **9 tests Python des contrôles de sécurité réussis**. **Android Lint : 0 anomalie**. Les cinq tâches ont réussi en vérification stricte en 162,26 s. **20 contrôles sur l’APK réel réussis** ; signature essai 2 identique et valide. Version 0.12.1/code 19, minimum API 34, cible API 37.

Les cinq tâches requises restent moteur JVM, connecteurs, Android local, assemblage preview et Lint, en vérification stricte des dépendances. Le conditionnement relie l’empreinte des sources à la compilation complète, vérifie l’APK final et exécute les tests Python des contrôles de sécurité.

| Contrôle | Comportement vérifié |
| --- | --- |
| Comparaison 0.11 / 0.12 | Certificat, manifeste, permissions, dépendances, archives et fichiers modifiés sur les APK conservés |
| DiagnosticsSurfaceTest, API 34/35/36 | Service historique absent, page privée, alias protégé ; absence de repli vers le fournisseur historique si le module système manque ; informations inconnues jamais transformées en verdict Google |
| DiagnosticsJourneyTest, API 34/35/36 | Accès depuis Profil ; copie seulement après action ; aucun fait du journal dans le diagnostic ; journal inchangé |
| Contrôle de hachage | SHA-256 des octets réels, limite de lecture, rejet au-delà de la borne |
| test_security_gates.py | ZIP préfixé/tronqué/modifié, doublons, chemins invalides, CRC ; avis ancien/futur/incomplet, changement de verrou, avis masqué par résumé |
| Audit APK | Identité, API, débogage, permissions/composants, TLS, exclusions de sauvegarde, clés et structure ZIP |
| Suites antérieures | Journal/migrations/backup, séance/corrections/timers, priorité Samsung et agrégats, six graphiques, cartes/200 km/GPX |

## Recette physique restante

1. Identifier le texte exact de Play Protect sur la 0.12.0. Ne pas assimiler une alerte inconnue à un faux positif. Conserver une capture et la version. Aucun contournement de protection n’est une étape de recette.
2. Après clarification de l’alerte, vérifier une mise à jour autorisée avec sauvegarde JSON préalable, sans désinstaller l’essai 2. Comparer le certificat et l’empreinte APK du diagnostic avec les fichiers remis.
3. Ouvrir la confidentialité depuis les réglages Health Connect ; vérifier autorisation, lecture, reprise, révocation et conservation du journal sur le téléphone.
4. Dans Profil → Informations de diagnostic, vérifier Android/date de correctif système, lisibilité avec grandes polices et copie volontaire. L’absence d’information doit rester explicite.
5. Conserver les scénarios 0.12 de priorité Samsung, doublons et poids de balance, pas/sommeil à minuit, camembert, reprise de séance et routes de 200 km. Les résultats automatisés ne valident pas les délais ou données du fournisseur réel.

Le rapport `SECURITE-0.12.1.md` documente la portée de l’audit. Aucun appareil physique ni résultat Play Protect n’est accessible dans cet environnement. Le verdict Google et la recette du Keystore matériel restent ouverts.
