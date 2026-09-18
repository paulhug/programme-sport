# Sécurité — lot interne 0.18.0

Le parcours de tests reste local. Aucun nouveau SDK, domaine réseau, permission ou composant exporté n’est ajouté. La comparaison avec l’archive 0.17 vérifiée confirme des fichiers identiques pour le manifeste, la configuration TLS, les règles de sauvegarde, les verrous Android et les métadonnées de vérification des dépendances ; détails dans `evidence/security-surface-0.18.json`.

Les nouvelles données sont contrôlées avant écriture et restauration : nombres finis, bornes de doses/durées, comptage intermédiaire inférieur ou égal au total, textes de conditions/écarts/motifs limités à 500 caractères, cohérence des étapes et des états. La qualification standardisée est recalculée à partir des faits du test lors de la validation ; modifier seulement le statut dans un fichier ne contourne pas les écarts ou l’interruption enregistrés.

La restauration vérifie le lien tentative–score–activité et refuse plusieurs séances/tests actifs simultanés. Le remplacement du journal attend la validation complète. Les actions sont idempotentes et gardées par révision ; la sauvegarde d’un score, sa correction et sa suppression utilisent une transaction. Le test et une séance ordinaire ne peuvent pas démarrer simultanément.

Les faits déclarés ne sont pas authentifiés médicalement : un utilisateur peut modifier un export dont il possède les données. Ces contrôles visent la cohérence et la conservation, pas l’attestation d’une performance. Les notes restent locales et figurent dans l’export JSON volontaire ; aucun texte libre n’est exécuté. Le verrou natif et le chiffrement de la file Health Connect restent applicables ; le verrou ne chiffre pas l’ensemble de Room.

La validation finale impose les cinq tâches complètes avec dépendances verrouillées et empreintes strictes, l’analyse Android, les 22 contrôles du binaire, les neuf tests des outils de vérification et le certificat essai 2 existant. Le rapport OSV daté du 16 septembre 2026 porte sur les 123 mêmes coordonnées : sa complétude, son âge et l’empreinte des verrous sont contrôlés avant réutilisation. Il ne s’agit pas d’une nouvelle interrogation ni d’un audit exhaustif.

Les résultats exécutés sont dans `RECETTE.md` et `evidence/verification.json`. Ces contrôles locaux ne sont ni un verdict Play Protect ni une garantie d’absence de vulnérabilité. Aucun contournement de la protection Android n’est ajouté.
