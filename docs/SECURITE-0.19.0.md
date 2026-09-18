# Sécurité — lot interne 0.19.0

Les ajouts restent locaux : aucun SDK tiers, domaine, permission ni composant exporté supplémentaire. La comparaison avec les sources 0.18 vérifiées confirme les mêmes manifeste, règles TLS et de sauvegarde, verrous de dépendances et métadonnées d’empreinte ; voir `evidence/security-surface-0.19.json`.

Les sons sont produits par l’API native Android, sans microphone, fichier téléchargé, code dynamique ou service de fond. La demande audio est temporaire ; le refus reste silencieux, la perte de priorité et le passage en arrière-plan arrêtent la lecture. Le volume du téléphone n’est pas modifié. Un son manqué n’est pas rejoué. Les tests locaux ne prouvent pas l’audibilité sur un téléphone réel.

Les nouveaux champs sont bornés avant écriture et restauration : distance, temps, FC moyenne facultative, conditions, météo et dénivelé. Aucun texte libre n’est exécuté. Les valeurs nulles et inconnues sont distinguées. La qualification standardisée est recalculée depuis les faits ; un drapeau de meilleur score ou une distance récapitulative falsifiés ne suffisent pas à passer les contrôles du journal.

Les révisions et transactions relient toujours tentative, score et activité. Une correction isolée de l’activité d’un test est refusée. Les horloges restent monotones ; une reprise sans horloge fiable conserve le relevé libre. Les migrations gardent les anciens tests de musculation silencieux, sans nouvelles données de course fabriquées.

Le rapport OSV du 16 septembre 2026 porte sur les 123 coordonnées runtime inchangées. Sa complétude, son âge maximal de sept jours et l’empreinte des verrous sont contrôlés avant réutilisation ; ce n’est pas une nouvelle interrogation. La validation complète requiert les tests, Android Lint, les 22 contrôles du binaire, les neuf tests des outils de sécurité, la correspondance des sources compilées et le certificat essai 2 existant.

Les résultats exécutés sont consignés dans `RECETTE.md` et `evidence/verification.json`. Ils ne valent ni certification Play Protect ni garantie d’absence de vulnérabilité. Le verrou natif ne chiffre pas à lui seul toute la base Room ; les exports volontaires restent des fichiers personnels à conserver avec précaution.
