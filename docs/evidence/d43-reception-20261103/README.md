# Réception D43 — 3 novembre 2026

Code qualifié et publié : 0cd69dea5497d612673e66a0d819487737b149c2, convergence #285.
Arbre qualifié exact : 9465b1103cc7ac4d9904cc5b71951a8257ffd20e. Décision D43 appliquée.

- Moteur : **89 tests réussis**, 16 classes JUnit, zéro échec final ([journal](core/junit.log)).
- Données / Tools / Pourquoi : **9 tests réussis**, 3 classes, zéro échec ni ignoré ([journal](room/d43-room-junit.log)).
- Routage Assistant : **4 tests réussis**, backend synthétique, zéro échec ([journal](routing/junit.log)).
- Total : **102 tests distincts réussis** ; les reprises ne sont pas additionnées.

Compilation réelle CLI Kotlin 2.4.20 et sérialisation 2.4.20 : domaine 58 fichiers, contenu 3, moteur 310 ; cible JVM 17, Java 21 hôte.
Les 310 sources moteur et les 61 sources domaine/contenu réutilisées ont été vérifiées par SHA-256.
La dernière reprise a recompilé uniquement D41UltraMethodsTest (6,3 s), puis exécuté les 89 tests (4,826 s).
Les 14 autres sources de tests étaient inchangées : voir [réemploi vérifié](core/final-test-reuse.json) et [sources moteur](core/engine-core-source-hashes.json).
Room a compilé 25 sources réelles et 2 sources générées réelles réutilisées, DAO identique et schéma 18 vérifié ; exécution Robolectric 4.17 / API 34 / SQLite native sur JVM.
Les deux sources Room générées sont archivées sous room/generated-room-source ; aucune classe ni bibliothèque binaire n'est livrée.

Les scripts exacts sont archivés dans commands/ ; leurs chemins et fichiers .args correspondent à l'exécution depuis le dossier parent du checkout Windows.
Les journaux, étapes, arguments et empreintes sont sous core/, room/ et routing/ ; SHA256SUMS.json couvre cette réception.
Les premiers échecs réels sont conservés sous prior-failures/ ; diagnostics causaux sous diagnostics/. Les gardes de production n'ont pas été abaissées pour verdir les fixtures.

Limites : aucune qualification Gradle, APK, application Android complète, AppModel complet ou CloudAssistant complet.
Aucune instrumentation sur appareil, S21+, mort de processus, GPS ou cinq ambitions physiques ; ces qualifications restent ouvertes.
Aucun appel de modèle ou fournisseur distant, ni accès aux archives Santé ou aux données personnelles.
D41 reste une API préparatoire ; son admission globale au Chemin demeure fermée en attendant le formulaire et le placement canonique des bornes.
Aucune nouvelle mesure aveugle C2 ; le journal affiche seulement le rejeu historique de compréhension demandé.
Aucune compilation ni nouveau test déclenché pour l'archivage de ces preuves.
