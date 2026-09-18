# Programme Sport — lot interne 0.20.0

Les tests de course proposent 5, 10, 15, 21, 30 et 42 km, plus Cooper 12 min et Luc Léger 20 m. Les références, résultats et comparaisons restent propres à chaque distance. Les temps peuvent être saisis en heures:minutes:secondes ; la distance accomplie demande toujours une saisie explicite.

Le Luc Léger dispose d’une cadence sonore locale versionnée, d’une préparation avec changements de direction et d’une saisie séparée du palier et de la navette. Les interruptions audio sont conservées, y compris si leur signalement arrive après l’enregistrement du score ; aucune seconde activité n’est créée. La version interne n’est pas une bande réglementaire certifiée.

546 tests applicatifs réussis : 234 moteur, 56 connecteurs et 256 Android locaux, sans échec ni test ignoré. Les cinq tâches complètes ont réussi avec vérification stricte des dépendances.

Analyse Android : zéro erreur et trois avertissements non bloquants (deux UseKtx existants et un appel superflu au nettoyage parent du lecteur). Les captures des saisies de 42 km et du Luc Léger ont été examinées. Les neuf tests des outils de sécurité et les 22 contrôles du fichier compilé sont validés. La signature correspond au certificat essai 2 sauvegardé. L’archive vérifiée contient les sources exactes de cette compilation ; aucun APK n’est envoyé.

Les essais physiques d’audio et de reprise sur Galaxy sont regroupés dans la prochaine grande bêta avec matériel min/max, adaptations, verrou, carte corporelle, progression et tests. Aucun petit APK n’est envoyé avec ce point. Le son réel et Play Protect ne sont pas certifiés par les tests locaux.
