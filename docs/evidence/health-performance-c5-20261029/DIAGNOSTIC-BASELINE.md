# Baseline instrumenté — avant optimisation

Historique du checkpoint 639134f6 ; les instrumentations et mesures reçues ultérieurement sont dans [RECEPTION.md](RECEPTION.md).

Base reprise : 7e16754f. Ce checkpoint ajoute seulement des compteurs opt-in, sans données, par session de lecture ; le pliage et les règles restent ceux du code reçu. Les mesures imbriquées sont inclusives, pas additives. Aucun cache global déchiffré, aucune augmentation des plafonds (deux pages, deux MiB encodés) ni changement de schéma/format/clé.

Baseline hôte reproduit avec 1 095 600 points. Le profil JFR agrégé et les compteurs isolent le pliage (environ moitié du temps), le décodage (environ tiers), puis SQL/empreintes/cache. Les 60 pages sont décodées 60 fois : pas d’explosion de décodages sur cette fixture. Les plans SQLite utilisent les index des révisions et des chunks, avec tri temporaire pour les curseurs ; aucun index ajouté sans preuve.

Le banc natif garde exactement la fixture quotidienne 3 652 enregistrements/deux sources et les assertions de non-perte ; il exporte maintenant séparément ses compteurs et plans, sans élargir le reçu de valeurs autorisées. Compilation AndroidTest reçue, instrumentation du baseline pas encore exécutée. Une comparaison native sur le même runner doit suivre l’optimisation ; les anciens 34 841 ms restent historiques.
