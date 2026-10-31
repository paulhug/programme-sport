# GLM lot 2 — Confiance dans les données : sauvegarde vérifiée, parcours de confiance bout en bout

Base : **d83c5da19dc815e282d3b0db2a80c25877ed479b** (HEAD final du lot GLM 1, PR #244). Checkpoints : **44242175** (export journal vérifié + dialogues occupés), **cbf1a4a0** (parcours de confiance bout en bout). Branche `glm/data-trust-20261030`, PR brouillon empilée sur `glm/opencode-20261030`.

Mandat : grand chantier n°2 du 30 octobre (confiance dans les données : sauvegarde/restauration fiables, archive Santé sans gel, Assistant stable, parcours de confiance). Décisions Claude D-08 à D-11 lues sur `ccr-2063f853-zxv9rl` ; D-10 déjà implémenté par Claude (35b384c2) — non retouché ; convergence à 0b01dc94 non fusionnée (l'intégrateur reçoit par deltas) ; MiniMax, #241, #243 préservés.

## Chantier A — Sauvegarde/restauration réellement fiables

Audit du parcours réel (ProfileScreen → CreateDocument/OpenDocument → chiffrement → SAF → inspect → unlock → confirm protégé → repo.restore) et du parcours Santé (HealthBackupPanel/HealthPortableStore, identiques à la convergence). Constatés **sains et préservés** : confirmation par authentification système avec garde `busy` (pas de double restauration possible), refus `RESTORE_NEWER_REVISION_CONFLICT` avant toute écriture (une archive plus ancienne n'écrase jamais une révision locale plus récente — prouvé par le parcours du Chantier D), fusion conservant l'historique local non lié, séparation archives sportive/Santé/Outdoor, aucune permission réinstallée, secret zerofillé, préparation/déchiffrement hors fil principal.

**Défaut réel corrigé (44242175)** : l'export journal annonçait « Sauvegarde chiffrée exportée » dès que le provider acceptait les octets — alors que le parcours Santé, avec la même justification commentée dans son code, relit et re-déchiffre ce que le provider a réellement conservé (un SAF ou provider cloud peut tronquer silencieusement). `exportBackup` relit maintenant le fichier écrit, exige l'égalité octet à octet, re-déchiffre la copie lue et compare l'empreinte SHA-256 du clair avant tout succès ; échec honnête sinon, journal intact. `exportCsv` applique la même relecture. Les dialogues de restauration et d'effacement montrent leur occupation (surcharge `Confirm(busy)` rétrocompatible : action et « Annuler » inertes + progression pendant l'opération longue).

Reproductions réelles : provider qui tronque → avant « succès » mensonger, après « Export incomplet » avec journal identique (idem CSV) ; dialogue occupé inerte ; appel direct reste actif. **VISA CLAUDE demandé (D-08 catégorie 4)** pour les deux nouveaux messages d'échec « Export incomplet… » — formulation sobre, tous les autres textes inchangés, travail non bloqué.

## Chantier B — Archives Santé volumineuses : mesuré, pas de défaut fabrique

Banc existant rejoué (HealthLongArchive2027Test, 5 ans, 20 444 enregistrements, SQLite natif) : cold 15,5 s (indexation unique 2,3 s + décodage pages brutes — firstProgress à 271 ms), navigation mois 509 ms / jour 258 ms, retour en cache 1,1 s. Profil par segments sur 5 490 enregistrements : lecture/décodage 0,36 ms/enr dominant ; traitement pur (inspect/descriptors/values/matches) ≈ 1 s total. Une micro-optimisation du tokenizer de recherche (HealthDashboard.matches) a été essayée puis **revertée** : le banc ne montrait pas de gain hors variance — le mandat interdit de vendre un bénéfice non démontré. Conclusion honnête : la chaîne de consultation est saine (états, progression, annulation, invalidation par tampon, corrections prises en compte) ; la dette de lecture froide très longue est structurelle (décodage pages brutes) et son remède — cache persistant chiffré — relève de la politique de stockage, **réservée au propriétaire** (CW-UX27-005-1). Aucun changement conservé dans ce chantier.

## Chantier C — Assistant : audit convergent, chaînes préservées

Deux audits indépendants (lot 1 + ce lot) couvrent : reprise (AssistantResume pur), pagination du fil, brouillon hors état sauvegardé, contextes typés invalidés si illisibles, préparation de conversation dès l'ouverture, `NativeTaskWorker` (chaque appel natif borné par budget, abandon invalidant les résultats annulés, jamais de JNI sur le thread principal), `AssistantTurnRunner` (délais dépassés → repli honnête, jamais de réponse fictive ; capacités déterministes prioritaires), `AssistantHealthArchive` (consentement revérifié après lecture, fenêtres de 28 jours, bornes, échecs fermés), `sendToAssistant` (leases de commit, génération gardée, réveil des conversations révoquées impossible). Aucun défaut reproductible trouvé ; conformément au mandat, ces sous-parties sont préservées sans réécriture.

## Chantier D — Parcours de confiance bout en bout (cbf1a4a0)

`TrustJourneyTest` (Robolectric SDK 34, 25 s) relie les modules réels : un an de journal synthétique + trois mois d'archive Santé → consultation par les vrais lecteurs (pas + fréquence au repos) → question Assistant sans modèle local (réponse honnête déterministe, tour réellement écrit) → recréation d'activité puis reprise de la même conversation → sauvegarde chiffrée **vérifiée** → écritures locales (activité indépendante + entité corrigée) → restauration : refus honnête, révision locale et activité indépendante conservées → archive Santé séparée intacte → l'Assistant répond encore. L'archive vit sur SQLite framework (comme le banc P5) : SQLCipher/Keystore réels restent qualifiés sur émulateur. Point d'ingénierie consigné : tout accès au journal depuis le fil de test passe par `repositoryFixture` (un `runBlocking` direct peut s'interbloquer avec la lecture initiale de l'application).

## Tests exécutés (proportionnés, conformément à la règle du propriétaire et de D-08)

- Robolectric SDK 34+36 (JDK 21 local) : `EncryptedBackupIntegrationTest` (5 cas, dont les 2 nouvelles reproductions tronquées), `ConfirmBusyStateTest` (2), `EditorialExportRelayTest` (adapté à la relecture) — verts.
- `TrustJourneyTest` vert (25 s).
- Non relancés (règle « pas de campagnes générales ») : les suites massives déjà qualifiées ; aucune modification de production n'a touché les moteurs.
- CI : cinq campagnes du lot 1 mortes en 2 s/0 étape (panne Actions consignée au reçu du lot 1) ; ce lot a tenté l'unique campagne consolidée prévue par le mandat sur le SHA final — run [41163258096](https://github.com/paulhug/programme-sport/actions/runs/41163258096), mort identiquement avant toute étape. À exécuter quand l'infrastructure répond.

## Limites et frontières

- Émulateur local API 34 disponible (WHPX) : les parcours natifs ciblés (SQLCipher/Keystore réels, FileProvider Android) restent à y exécuter à la reprise ; ce lot s'est qualifié en Robolectric conformément à sa portée.
- Galaxy/TalkBack/poids Gemma réels : non qualifiés, comme au lot 1.
- D-10 (Fil × archive Santé) : non retouché (Claude, 35b384c2) ; `TimelineHealthBand.kt` intact dans ce lot.
- Aucun format, KDF, schéma, permission, secret ou politique de sauvegarde modifié ; aucun écran nouveau (la surcharge `Confirm` est additive et invisible hors occupation) ; données 100 % synthétiques.
