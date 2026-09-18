# Décisions de référence

Les ADR fonctionnels et techniques existants restent dans [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Aucune décision historique n'est annulée par cette reprise.

## 2026-09-18 — historique Git et sauvegarde permanente

- GitHub doit être la source de vérité technique après synchronisation vérifiée. Le dépôt est privé. Les données de santé et les secrets restent hors dépôt.
- `main` contient uniquement l'état recommandé et validé selon le périmètre déclaré. Pas de branche `develop` par défaut. Une branche de lot est utile seulement pour un travail incomplet ou risqué.
- Les checkpoints 0.28.0/code37, 0.29.0/code38 et 0.29.1/code39 sont importés successivement. Ils n'avaient pas d'historique Git fourni. Les dates Git sont celles de l'import, sans fabrication d'ancien historique.
- Les sources importées conservent le code applicatif ; la signature est configurée par variables d'environnement privées. Les mots de passe littéraux sont absents de tous les commits. Les imports assainis ne sont pas présentés comme les archives compilées originales.
- Les archives originales privées ne sont jamais écrasées ni envoyées telles quelles sur GitHub. APK dans Releases ; code, Gradle, ressources, schémas, tests, outils et documentation dans Git. Annexes personnelles et diagnostics bruts hors Git.
- Commits par lots cohérents suffisamment testés ; push après chaque lot et avant interruption prolongée. Aucun force-push, amend ou rebase de l'historique partagé ; correction par nouveau commit ou `git revert` examiné.
- Tags immuables pour les bêtas importantes. Le dernier état stable est explicitement nommé dans `HANDOFF.md`, sans assimilation automatique au commit le plus récent.
- Aucun nouveau keystore pour contourner l'absence de la clé historique. La restauration du projet et les tests peuvent se faire depuis GitHub ; la fabrication d'une mise à jour signée exige en plus la clé privée conservée séparément.

Architecture préservée : Android natif Kotlin/Compose, moteur local déterministe, Room/SQLCipher local-first, Android 14 minimum. Pas de semaine fixe, de dette après repos/refus ni de données inventées.
