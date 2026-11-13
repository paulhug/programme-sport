# Correctifs préparatoires de phase 2 — source b03

Six patches disjoints, neuf classes de tests, **non appliqués au dépôt central lors de cette capture et non exécutés après correction**. Le bloc app de b03 a réellement terminé avec **261 cas, 18 échecs, zéro ignoré** ; le bloc visuel a ses XML conservés séparément. La compilation native/Lint et la clôture de la campagne globale ne sont pas réceptionnées par ce paquet. Il ne constitue pas un verdict final du run actif.

Base exacte : `b03f30262c13c4f205d5cc1511f851f79987396a`. `evidence/phase2-prefix.log` est un préfixe horodaté et haché du journal vivant, pas un journal final reconstruit. Les 18 rouges ont chacun leur extrait exact, leur plage de lignes et leur empreinte dans `RECEPTION.json`. Tous les XML des classes sélectionnées par la commande réelle sont conservés ; aucun ancien XML hors sélection n’est réattribué à ce run.

| Patch | Classes | Cause et conservation des contrôles |
| --- | --- | --- |
| audit-reset | AuditResetIntegrationTest | La première snackbar pouvait encore montrer la purge en cours alors que le modèle contenait le résultat final. Attente de la même phrase terminale exacte dans modèle et Compose, capture de cette phrase ; les trois phrases honnêtes existantes, délai 15 s, compteurs de purge, epoch, formulaire fermé puis rouvert vide sont conservés. |
| detailed-body | DetailedBodyJourneyTest | Lecture de `compose.activity` hors worker IO, avant `repositoryFixture` ; accès ActivityScenario/looper PAUSED sur le fil du test. |
| extended-running | ExtendedRunningJourneyTest | Même correction sur deux sites, marathon et navette ; scores, défaut audio, archives et activités restent inchangés. |
| four-compose-owners | FeatureDiscoveryJourneyTest, GoalLifecycleJourneyTest, RunningBenchmarkJourneyTest, RunningGoalsJourneyTest | Même getter déplacé avant le worker ; attachement du propriétaire et toutes les opérations de stockage restent dans IO. |
| workout-owner | WorkoutStudioSportJourneysTest | Même getter déplacé ; les deux restaurations et leurs assertions d’archives sont conservées. |
| run-complete-blocker | RunSessionSheetJourneyTest | Oracle de texte **exact** complété par `GUIDANCE_EASY_RUN_AVAILABLE`, déjà produit en b03 (`SessionOnDemand.kt:436`). Le bouton de démarrage reste absent, le compteur de départs reste 0 et le refus de prescription spécifique sans référence reste exigé. |

Les sept classes de déplacement de getter couvrent huit sites et seize rouges SDK. Leurs lignes d’assertion sont identiques avant/après. Les arguments de tous les `waitUntil` sont identiques dans les neuf fichiers ; aucun délai n’a été gonflé, aucun dispatching produit n’a été changé et aucune exception brute n’a été rendue publique. Le correctif Audit attend une frame cohérente ; les preuves disponibles sont les sémantiques/traces du rouge et les sources exactes, sans inventer de capture pixel absente.

Les patches ont tous passé `git apply --check --whitespace=error-all`, puis leur application combinée sur une copie minimale des neuf fichiers issus de Git b03, **hors dépôt central**. `sources-before/` et `sources-after/` permettent de relire toutes leurs différences. `causality/` contient seulement des extraits en lecture seule de la source de production b03 ; aucune modification production n’est incluse.

Les deux lots d’outillage D20 restent hors de ce paquet. Aucun Gradle, APK, test physique ou appel réseau n’a été lancé pendant sa préparation. Les anciennes preuves et les anciens paquets restent inchangés.

`MANIFEST.json` couvre tous les fichiers hors manifeste lui-même et son empreinte `MANIFEST.sha256`. L’archive et sa propre empreinte sont externes au répertoire. Toute qualification après application doit créer une réception distincte et conserver ces rouges.
