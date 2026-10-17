# Work — état courant du 18 octobre 2026

Branche autorisée `work/substantial-convergence-20261017`, PR [#95](https://github.com/paulhug/programme-sport/pull/95). Source courante qualifiée **ce45b782b6d99b62222633bbc9d993496da45ad2**, arbre **1dd9b2a0bf88edd594b5856b270f9cfa4bb40680** ; checkpoint précédent 78f02d7e, développement Outdoor sauvegardé 67660fab.

**Aucune nouvelle APK, signature, Release, version ou fusion Samsung autorisée.** 0.48.0/58 inchangée. Samsung ac7ff70f / Run92 reste un jalon interne historique ; aucun succès Galaxy ou acceptation utilisateur déduit du code. Claude dirige Experience ; Work Android/données/sécurité/qualification. Aucun workflow Actions lancé.

Outdoor réellement raccordé : activité libre ou préparée → consentement distinct → fournisseur Android dans un service privé de premier plan → pause/reprise/fin → historique et récapitulatif Outdoor → GPX de la trace mesurée. Journal AES-GCM durable, événements et points, récupération volontaire après interruption. Prévu jamais recopié en réalisé. GPS de fond permanent non demandé ; service NOT_STICKY, pas de démarrage au boot. [Parcours, architecture, limites et relais Claude](docs/evidence/work/OUTDOOR-RECORDING-20261018.md).

**Nouveau lot : 33 tests distincts verts (8 JVM, 18 hôte Android/Robolectric, 7 Python), 25 contrôles du manifeste fusionné.** Compilation Samsung officielle, dépendances strictes. Les reprises ciblées et les échecs initiaux sont conservés. Le défaut réel de pause à timestamp égal est corrigé par l’ordre des frames ; perte de signal et pause volontaire restent distinctes. [Reçus exacts](docs/evidence/work/outdoor-recording-20261018/qualification.json).

Acquis non recommencés : Sport48/Santé91 (202 cas historiques), guides L-CL-23 et position Outdoor (77 JVM/57 hôte historiques), Sport49B/diagnostics G49/ancrage des guides (93 cas historiques). [Premier lot](docs/evidence/work/SUBSTANTIAL-CONVERGENCE-20261017.md), [L-CL-23](docs/evidence/work/LCL23-ANDROID-20261017.md), [Sport49B/G49](docs/evidence/work/SPORT49B-G49-20261017.md). Retraits graphiques, performances, sources et compatibilité de données préservés.

Claude final 0da9c8c0e27543b28a4148b0e387e65eff39107f : L-CL-24 et correction du développé couché examinés pour chevauchement, non importés ; registre canonique préservé. Revue demandée sur commandes, pause, interruption, fin et distinction prévu/réalisé. Présentation Work non normative, aucun dessin admis modifié.

Limites : GPS/MapLibre/GPU, Keystore matériel, restrictions énergétiques, écran éteint et vrais arrêts OS restent à qualifier sur Galaxy lors d’une bêta ultérieure autorisée. Aucun test instrumenté ou arrêt forcé réel dans ce lot. Le journal Outdoor séparé n’est pas encore projeté dans le journal sportif/Coach ni inclus dans la sauvegarde générale ; consultation et GPX sont effectifs. Pas de nouvelle carte hors ligne annoncée.

Suite utile : revue Experience Claude ; raccord explicite et idempotent au journal sportif/à la sauvegarde sans fusion de performances involontaire ; recette physique du service et de la récupération à la prochaine vraie bêta autorisée. Ne pas rejouer les lots acquis ni produire une APK maintenant.
