# Vérification et recette — bêta 0.22.0

**592 tests applicatifs réussis**, sans échec, erreur ou test ignoré : 255 moteur, 66 connecteurs, 271 Android locaux. Construction/signature complètes en vérification stricte et sans filtre, lint zéro erreur/trois avertissements existants, 14 tests des outils et 22 contrôles du véritable APK réussis. Les quatre bibliothèques SQLCipher correspondent au fournisseur épinglé ; licence et alignements ELF/ZIP 16 Kio conformes.

| Suite | Risque vérifié |
| --- | --- |
| EnduranceProgressTest · 10 tests | Dernière activité incomplète, distance sans durée, seuil ±5 %, contexte, charge ruck, fenêtre 28 jours, cinq points maximum, faits invalides et absence de données |
| PerformanceReviewJourneyTest · API 34/36 | Vues course/ruck, charge/allure affichées, données incomplètes sans valeur inventée |
| AuditResetIntegrationTest | Ancien formulaire fermé, notification expirée avant le nouveau toucher, nouveau formulaire vide |
| Suites antérieures | Journal/révisions, séances, santé/doublons, cartes/GPX, sauvegardes/restauration, matériel, carte corporelle, progression, verrou, six distances, Cooper/Luc Léger |
| Tests d’outils | Neuf gardes de sécurité et cinq tests du restaurateur |

La preuve native provient de **0.21** : 11/11 scénarios séparés et 11/11 groupés sur Android 15/API 35. Elle n’a pas été réexécutée en 0.22, dont les sources de chiffrement sont inchangées. Voir `evidence/endurance-0.22.0-dev/unchanged-encryption-sources.json` et `evidence/encryption-0.21.0/native-validation.json`. Les tests locaux ne remplacent pas cette instrumentation et les cas natifs ne sont pas comptés dans les 592.

Sources compilées : `fc42e686e18cbfe78613b03b87e31fd08b5cf25248d2b7018ae6a44010eaac9b`.

APK : `289ad10f8d3060788555e587ff2d8edf2375d0d12043646519f1ef682e5cf897`.

**Essai téléphone : `RECETTE-BETA-0.22.md`.** Exporter et vérifier une sauvegarde avant la mise à jour ; aucune désinstallation, aucun effacement de données ni contournement Play Protect. Les essais physiques avancés demeurent dans `RECETTE-GROUPEE-0.20.md`.

La réussite automatique ne valide pas le journal personnel, le Keystore matériel du Galaxy, Android 16/Doze, le fournisseur santé réel ni les gros historiques. Aucun verdict Play Protect, audit indépendant ou conformité V1 revendiqué ; `release_go=false`.
