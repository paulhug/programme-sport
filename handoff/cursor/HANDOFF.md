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

Au 12 octobre 2026, après les PR #12 à #17, cette liste était vide. Le cycle 5 a ensuite qualifié trois SHA. Le 12 octobre au soir, Cursor a raccordé l'empreinte de L-ML-04 (`2e6cba8`) à `86ca4400`. Le cycle 6 a qualifié L-GK-10 (`5720ba9`) et L-CL-07 (`2dbbe2a0`), reportés à `49fba882`. L-ML-05 (`de188529`) et L-GK-11 (`715d2cc`) sont qualifiés et non copiés. Le cycle 7 (`2b5051f`, dépôt éditorial) republie ces deux verdicts et n'en ajoute pas. L-ML-06-rev1, L-ML-07, L-CL-09, L-CL-10 et L-GK-13 sont des fiches non auditées. `SportLoop` n'est pas appelé. CL-13 n'est pas reporté. Claude a validé esthétiquement R10–R12 sur `49fba882` : ce n'est ni Validé Android ni Validé Galaxy.

Le même soir, G46-AI-01 reste ouvert. Le protocole Galaxy est sur la branche d'assemblage, `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`. Aucune génération Gemma n'est exécutée ici. Aucune APK.

Le cycle 8 admet L-ML-06 comme banc, L-GK-12, et L-CL-09 pour la branche Claude. La matrice est `docs/cursor/MATRICE-CONVERGENCE-20261012.md` sur l'assemblage. `SportLoop` n'est pas appelé. Les quatre tests journal ne sont pas filtrés : ils passent sans retirer d'assertion.

Le 12 octobre, les archives Santé longues utilisent les lecteurs déjà en place. Le refus d'une famille ouvre l'historique par série. Les agrégats de plusieurs jours partagent une lecture, puis redeviennent des jours. Sur le même corpus, la navigation cardiaque annuelle passe de 33 264 à 717 requêtes (assemblage `c987cbbc`). L'ouverture froide reste à 1 784. Le contrat est `docs/cursor/CONTRAT-SANTE-LONGUE-20261012.md`. L'inventaire de bêta est `docs/cursor/INVENTAIRE-BETA-20261012.md`. L-ML-09 `321195f` et L-ML-10 `525746d` ne sont pas copiés. La rangée de test brut est dans le candidat 0.46.0. Le bouton sans textes personnels ne l'est pas. Aucune APK. SQLCipher n'est pas exécuté sur cet hôte.

Le cycle 9 est dans `handoff/audit/validations/` (`fbe9f8e3`). Assemblage `31d98f68` : CL-13 (`89524b4d`) est `ListRow` et son test. L-GK-13 (`2e4f60e`, code `e1ab2ac`) est la chaîne recherche, choix, confirmation et étape sur l'écran déjà en place. Un lac classé par la catégorie reçue n'est pas une position exacte. L-ML-07 (`f6b78da`) est qualifié et non copié, en attente des verdicts L-ML-08, L-ML-09 et L-ML-10. L-GK-11 n'ajoute rien au contrôleur GPS. `SportLoop` n'est pas appelé. La recette physique consolidée est sur l'assemblage, `docs/cursor/RECETTE-PHYSIQUE-CONSOLIDEE-20261012.md`. Aucune APK.

Les cycles 10 à 12 sont reçus (`00ddb21d`, `6bf90f40`, `835b7118`). Assemblage `7568295a` : L-ML-08, L-ML-09 et L-ML-10 via `525746d`. Une séance finie, une séance partielle, un abandon, une correction, une activité ancienne et un import tardif sont prouvés sur Robolectric, SQLite de framework. `easyPlan` ignore encore l'état d'une course continue abandonnée si on la lui passe : c'est noté pour Mistral Sport. Le Host distingue `TooDense` et `Refused`. L'écran L-CL-12 et la mémoire L-CL-11 ne sont pas intégrés. L-GK-14/15/16 (`1adc3c2`) attendent le verdict de L-GK-17 (`73820a5`, PR #40 non fusionnée). Aucune APK.

Manifestes des lots déjà assemblés par Cursor, sans redéveloppement : `livrables/`. Les dossiers `mistral-lab/`, `grok/`, `claude/` et `audit/` attendent les fiches de leurs propriétaires. La photographie du matin n'est pas remplacée à leur place.
