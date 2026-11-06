# Brief — revue de sécurité indépendante de la V1

*Rédigé par Claude le 6 novembre 2026, pour des relecteurs indépendants de Work (Mistral, Grokbot). Lecture seule.*

## Contexte
Application Android personnelle (sport et santé), privée, pour un seul utilisateur. Données locales, hors ligne d'abord. Dépôt `paulhug/programme-sport`, SHA candidat `72192b951a17f6c86569715feb5cdf235a566bbc` (branche `codex/convergence-experience-20261102`), plus le seul correctif du plantage de l'orbe qui suivra.

## Ce qu'on te demande
Une revue **en lecture seule** du code à ce SHA. Tu ne modifies rien, tu ne pousses rien, tu ne lances aucune construction signée.

Vérifie ces sept points et réponds **une ligne par point** : OK, ou PROBLÈME avec le fichier, la ligne et le scénario concret.

1. **Permissions** (`AndroidManifest.xml` de chaque module) : chacune est-elle nécessaire ? Y a-t-il des permissions dangereuses inutiles (localisation en arrière-plan, contacts, stockage étendu) ?
2. **Réseau** : quels hôtes l'application contacte-t-elle (tuiles de carte, IA cloud, autres) ? Le trafic en clair est-il interdit (`network_security_config`) ? Une donnée de santé ou une position privée peut-elle partir sans action explicite de l'utilisateur ?
3. **Stockage local** : le journal et les archives Santé sont-ils chiffrés (SQLCipher et Keystore) ? Les clés sont-elles dans l'Android Keystore, jamais en clair dans le code ou les préférences ?
4. **Sauvegardes** : le format `.psbackup` (PBKDF2 et AES-GCM) a-t-il des paramètres sains (itérations, sel, nonce unique) ? La sauvegarde Android automatique (`allowBackup`, règles d'extraction) exclut-elle les bases et les clés ?
5. **IA cloud** (Anthropic, Mistral) : où sont les clés ? Le plafond de dépense est-il appliqué *avant* l'envoi ? Que contient exactement une requête (y a-t-il des données de santé, et avec quel consentement) ?
6. **Composants exportés** (activités, services, fournisseurs, récepteurs, widgets, `FileProvider`) : un autre programme du téléphone peut-il lire ou écrire des données ?
7. **Journaux et diagnostics** : des positions, des valeurs de santé, des clés ou des jetons sont-ils écrits dans logcat, dans les fichiers d'export ou dans les rapports de plantage ?

## Règles
- Seuls les problèmes **réels et exploitables** comptent, avec un scénario. Pas de liste de bonnes pratiques génériques.
- Classe chaque problème : **bloquant** (fuite de données ou accès non autorisé) ou **à noter** (amélioration).
- Le rapport fait 30 lignes au plus.
- Si tu n'as pas pu vérifier un point, dis-le en une ligne au lieu de deviner.
