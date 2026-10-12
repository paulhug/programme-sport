# Work — intégration exclusive, reprise du 11 octobre 2026

[HEAD réel de la branche Work](https://github.com/paulhug/programme-sport/commits/chatgpt/samsung-health-android-043).
Dernière base de ce checkpoint : K `c582a0e7f8b9d5bd6cfd1514979b0afa82e27c57` ;
[histoire K intacte](docs/evidence/resume-2027-20261011/handoff-K-before.md).
Claude vérifié : `c77522bf974d77082d023e3a4a40779c5135365d` ; CW-A11Y-001 de 3154a335 reçu,
puis correctif du banc de défilement Santé (aucun nouveau relais).

Checkout moderne G/H disparu après coupure ; aucun code moderne non publié retrouvé.
Blobs exacts reconstruits, anciens journaux/bundles préservés. Le banc seulement en mémoire
avant coupure a été **reconstitué puis exécuté**, pas récupéré.
Publication différentielle sur arbre GitHub complet, parent réel, lease, `force=false`.
Ne jamais pousser le graphe local réduit ni rétablir F `9ae6565` aveuglément.

**Work intégrateur/qualité exclusif** ; pas de grand chantier métier indépendant.
[Périmètre](docs/WORK-INTEGRATOR-2027.md), [registre A/B/C](docs/WORK-INTEGRATION-REGISTER-20261011.md),
[transferts proposés](docs/WORK-TRANSFER-PROPOSAL-20261011.md). Claude garde son périmètre.
A–F acquis et reçus conservés ; ne pas les refaire sans défaut nouveau.

H : 72/73 cas JVM/Robolectric verts ; échec de fixture VectorPath.
I `38161337242` : build Android strict et correction Robolectric verts,
40 scènes exactes après retrait des muscles, 38 avec muscles ; **zéro ART**, disque insuffisant.
[K : reçus I et garde disque](docs/evidence/resume-2027-20261011/K-DISK-AND-I.md) :
30 Python verts, nettoyage borné du runner, 6 Gio libres et partition jetable 2 048 Mo.
**K run 38162987228/source c582a0e en cours** ; lire son résultat exact, sauver artefact un jour,
qualifier ART sans relance documentaire. Aucun test physique/Galaxy ajouté.

Lab #3/#4 ouvertes et brouillons, non fusionnées :
Mistral `c38bbfbddd53b3683e62fd4f272fd0188ac2b70b` ; Grok `241a9839d8717c3674d9f440bd3e6814845ba57e`.
[J](docs/evidence/resume-2027-20261011/J-LAB-REVIEW.md) : SPORT 19 JUnit verts,
23 violations sur 27 invariants ; blobs concernés inchangés au nouveau HEAD, adoption bloquée.
Outdoor : 6 JUnit verts et CE1–4 corrigés, pas d'adoption automatique.
[L](docs/evidence/resume-2027-20261011/L-PLACE-REVIEW.md) : stockage lieux 15 JUnit distincts verts,
3 violations sur 4 vérifications synthétiques (manifeste et confinement rollback) : adoption bloquée.
Retours propriétaires : PR4/6112054273, PR3/6112054409 ; nouveaux défauts L à transmettre.

Prochaines actions : conserver K natif, retourner L à Grok, intégrer sélectivement le lot Claude
CW-A11Y-001 (revue et compilation), poursuivre les interfaces candidates indépendantes.
CW-ENGINES-001 : pas d'adaptateur tant que les faits moteurs ne satisfont pas le contrat.
Galaxy/GPS/tuiles/GPU, archive privée dense, Gemma réel et TalkBack physique ouverts ;
SEC-O2 reste arbitrage propriétaire. [Recette publiée](docs/evidence/work-2027-20261011/GALAXY-NEXT-RECIPE.md).

APK utilisateur historique **0.46.0/code56**, Run65 `38052466440`,
source `eaa99df1581ff53c330272ed6ce73743764cc882`.
Aucune APK utilisateur, Release, Preview/signature, version, clé, poids ou permission nouvelle.
