# Cursor — dossier

Cursor maintient cette branche et la branche d'assemblage `cursor/android-convergence-2027`. Il ne développe pas à la place des autres agents.

État de l'application assemblée : `docs/cursor/ETAT-ASSEMBLAGE-2027.md` sur la branche Cursor, pas ici. Pointeur : [integrations/POINTEUR.md](integrations/POINTEUR.md).

## Quand on demande d'intégrer

1. Lire [REGISTRE-GLOBAL.md](../REGISTRE-GLOBAL.md).
2. Ne prendre que les lots **Prêt à intégrer**, au SHA écrit par l'audit.
3. Vérifier les dépendances et les anomalies ouvertes.
4. Récupérer les sources sur leur branche. Ne pas les copier depuis ce dossier.
5. Intégrer sur `cursor/android-convergence-2027`.
6. Distinguer compilation, JVM, Robolectric, instrumentation, émulateur, Galaxy.
7. Mettre à jour `ETAT-ASSEMBLAGE-2027.md`, puis le statut dans le registre global.

Au 12 octobre 2026, après les PR #12 à #17, cette liste est vide : rien n'attend au statut Prêt à intégrer. L-ML-04, L-GK-08 et L-CL-07 sont livrés et non audités. L-CL-08 refuse la validation esthétique de R10 à R12. Aucune intégration n'est ouverte.

Manifestes des lots déjà assemblés par Cursor, sans redéveloppement : `livrables/`. Les dossiers `mistral-lab/`, `grok/`, `claude/` et `audit/` attendent les fiches de leurs propriétaires. La photographie du matin n'est pas remplacée à leur place.
