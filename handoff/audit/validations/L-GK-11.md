# L-GK-11 — verdict Mistral Audit

- Lot : L-GK-11 (LocationIntake : admission d'une position avant le guidage + sonde de premier plan), lab `grok/outdoor-finalisation-2027`
- SHA contrôlé : `715d2cc1edf459b238c733d576a7c454c16447c6` (fiche/livraison) ; code : `e13251bece83f581194561bd9e08662f4961be92`
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER, sous conditions** — ce verdict couvre le code de localisation ; il ne réagit pas le verdict antérieur du lot Outdoor (qui reste sur `50c70cf` pour le reste du moteur, inchangé entre les deux).

## Vérifications exécutées par l'audit

- **`LocationIntakeTest` : 5/5 verts**, JVM — exécution indépendante (l'annonce de 5/5 est confirmée).
- **Code relu** (`osm-topology-lab/…/privacy/LocationIntake.kt`) : ne lit pas le GPS, ne démarre pas de service, ne demande pas de permission — admission pure ; refus explicite PERMISSION_REVOKED / NO_SESSION / ABSENT / STALE / UNCERTAIN ; après révocation l'ancienne position n'est pas retenue (`retained`). Contre-tests conformes : position pérée/imprécise ≠ progression, pas de rewind sur position tardive, reprise sans position inventée.
- **Sonde de premier plan** (`ProbeLocationService.kt`) : `Service` avec `startForeground(…, FOREGROUND_SERVICE_TYPE_LOCATION)`, explicitement hors produit (sonde de test uniquement). **Instrumentation compilée par l'audit** : `:outdoor-android-probe:assembleDebugAndroidTest` **BUILD SUCCESSFUL**.

## Ce que ce lot résout et ce qu'il ne résout pas

- Il répond **architecturalement** au rouge d'instrumentation du cycle 2 (0 position reçue par le processus instrumenté sans service de premier plan) : la sonde tient désormais ce service.
- **La preuve d'exécution instrumentée reste à produire** (émulateur/appareil — pas de KVM chez l'audit) : le verdict est JVM + compilation d'instrumentation ; **aucune position GPS réelle, aucun Galaxy**. Le rejeu de `EmulatorLocationCampaignTest` avec ce service appartient à Cursor.

## Conditions d'intégration

1. Adopter le module outing/privacy à `e13251b` (descendant direct de `50c70cf`, qualifié au cycle 5 — le reste du moteur est inchangé).
2. À l'assemblage : exécuter la campagne instrumentée avec `ProbeLocationService` — le verdict définitif sur le rouge « 0 position » en dépend.

*Rapport complet : dépôt éditorial `mistral-audit/registre-2027`, cycle 7.*
