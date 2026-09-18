# Revue de sécurité — 0.15.0

Périmètre : suggestions et saisie de prescription locales. Aucun SDK, composant Android, domaine réseau, permission ou chargement distant ajouté. Aucun envoi des données de séance pour générer une suggestion.

La proposition lit le journal ; seule l’acceptation explicite, précédée d’un aperçu et des contrôles sur les révisions courantes, écrit une adaptation. La réponse d’une ancienne sélection est ignorée ; une saisie manuelle invalide une réponse encore en attente. Les métadonnées de provenance ne créent jamais de réalisé.

La validation des sauvegardes contrôle exercice, type de référence, sources, dose, tempo, charge et allure proposés. Le champ est facultatif pour les anciennes lignes. Le schéma 11 évite qu’un lecteur ancien traite sans contrôle ce nouveau contrat ; la migration 10→11 conserve les charges utiles et le suivi santé chiffré.

Le conditionnement exige cinq tâches réussies avec vérification stricte des dépendances, tests sans échec ni cas ignoré, empreinte des sources identique à celle du build, analyse Android, 22 contrôles du binaire et certificat essai 2 attendu. Les neuf tests des outils de contrôle doivent également réussir.

Le rapport d’avis de sécurité des 123 dépendances reste réutilisable uniquement si ses verrous correspondent, qu’il est complet et qu’il date de moins de sept jours. Aucun changement de dépendance n’est inclus dans ce lot. Résultats exacts et limites : evidence/verification.json, evidence/apk-security.json et evidence/security-gate-tests.txt. Ces contrôles ne garantissent pas un verdict Google ni l’absence de toute vulnérabilité.
