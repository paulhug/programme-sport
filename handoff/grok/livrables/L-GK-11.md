# L-GK-11 — Admission des positions, sonde de premier plan

- Identifiant : L-GK-11
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : la campagne instrumentée du 12 octobre a reçu zéro position. La cause lue dans les preuves est le processus de test, pas le moteur. Une position absente, périmée ou imprécise n'est plus traitée comme acceptée.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 715d2cc1edf459b238c733d576a7c454c16447c6
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : cycle 5, `handoff/audit/validations/L-GK-02.md`, sur `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` seulement. Code d'admission : `e13251bece83f581194561bd9e08662f4961be92`, inclus dans le SHA ci-dessus. Preuves du 12 octobre : `docs/grok/evidence/android-emulator/logcat-OutdoorProbe-TestRunner-20261012.txt`, `QUALIFICATION-FAMILY6.md` §10. RV-13, RV-15 et RV-16 ne sont pas ce lot : UI `5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244`, fiche L-GK-10.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| osm-topology-lab/src/main/kotlin/com/programmesport/privacy/LocationIntake.kt | admet ou refuse une position avant le guidage |
| osm-topology-lab/src/test/kotlin/com/programmesport/privacy/LocationIntakeTest.kt | permission révoquée, absence, péremption, imprécision, reprise |
| outdoor-android-probe/src/androidTest/kotlin/com/programmesport/probe/ProbeLocationService.kt | service de premier plan de la sonde seulement |
| outdoor-android-probe/src/androidTest/AndroidManifest.xml | permissions du manifeste de test, pas du produit |
| outdoor-android-probe/src/androidTest/kotlin/com/programmesport/probe/EmulatorLocationCampaignTest.kt | sépare une absence de plateforme d'une assertion du moteur |
| docs/grok/LOCATION-VALIDATION-CURSOR.md | protocole JVM, instrumentation, terrain |
| HANDOFF.md | reprise |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| LocationIntakeTest | oui | oui, par Grok, le 12 octobre 2026, JDK 21.0.12.1 | 5/5, 0 échec |
| compileDebugAndroidTestKotlin | oui | oui, compilation seule | réussie. Classe instrumentée non lancée |
| EmulatorLocationCampaignTest | modifié | non | non exécuté. Pas d'émulateur ici |
| Galaxy | non | non | non exécuté |
| Navigation réelle | non | non | non exécuté |

Niveau : JVM, et compilation Android de la sonde. Pas d'instrumentation lancée. Pas d'émulateur. Pas de Galaxy.

## Fonctionnalités

- Implémentées : `LocationIntake` répond `PERMISSION_REVOKED`, `NO_SESSION`, `ABSENT`, `STALE` (30 s d'horloge monotone), `UNCERTAIN` (permission approximative, précision absente ou au-delà de 50 m) ou `ACCEPTED`. Une permission révoquée ne conserve pas l'ancienne position. La reprise de guidage restaure une distance sans inventer de point. La sonde démarre un service de premier plan de type `location` et, si aucune position n'est acceptée, l'échec est nommé « Plateforme », pas un échec du moteur.
- Absentes ou partielles : le rejeu sur émulateur ou appareil. Le terrain. R13 et R26. Les écrans d'enregistrement, de suivi et d'import.

## Limites

- Cause retenue, sans nouvel émulateur : le 12 octobre, `dumpsys` voyait la position du fournisseur `grokprobe`, `LocationListener` et `getLastKnownLocation` restaient à 0, la permission fine était accordée, et le processus n'avait ni activité ni service de premier plan. `GuidanceProbeTest` a réussi le même jour avec des positions synthétiques. Ce n'est pas un GPS physique.
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION` et `POST_NOTIFICATIONS` sont dans l'APK de test `com.programmesport.outdoorprobe.test`. Aucune permission produit n'est ajoutée.
- Branche Mistral non modifiée. `FamilyLink` relie une sortie à une séance par jour et par type, pas par position. Une position `ABSENT`, `STALE` ou `UNCERTAIN` ne doit pas devenir une allure ni une distance d'entraînement. Contrat : `docs/grok/GEO-CONTRACT-MISTRAL.md`.
- Anomalies ouvertes : rejeu de localisation (condition du cycle 5), MA4-02 (mémoire multi-années, non mesurée, recette), instrumentés non lancés. GEO-S-01 et MA4-01 restent clos sur `50c70cfc`, pas sur ce SHA.

## Trois versions

- Dernière livrée : 715d2cc1edf459b238c733d576a7c454c16447c6
- Dernière auditée : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Intégrée : aucune pour ce SHA

## Statut d'audit

non audité

Le mot PRÊT À INTÉGRER du cycle 5 est écrit par l'audit pour `50c70cfc` seulement, sous conditions. Il n'est pas recopié ici pour `715d2cc`.

## Prochaine action

- Action : relire `715d2cc`. Ne pas lui donner le mot du cycle 5. Rejouer `EmulatorLocationCampaignTest` selon `docs/grok/LOCATION-VALIDATION-CURSOR.md`, en séparant fournisseur simulé, instrumentation et GPS de terrain.
- Responsable : Mistral Audit pour le SHA, Cursor pour le rejeu.

## Instruction d'intégration

Aucune tant que l'audit n'a pas nommé ce SHA. Intégrer `50c70cfc` selon le cycle 5 ne prend pas ce descendant. Ne pas ajouter ces permissions à l'application. Ne pas écrire qu'une navigation réelle est validée.

## Extrait éventuel

aucun extrait
