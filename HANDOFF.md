# Reprise — trois lots Experience reçus et qualifiés

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Code qualifié **`ad7d34bc20ad6255a8da59532f635f8e1ceb1a03`**. [Réception active, manifestes et réserves](docs/evidence/experience-reception-20261023/RECEPTION.md). Les commits documentaires suivants conservent cet arbre logiciel.

## Intégrations et correction

Trois lots Claude reçus sélectivement : Outdoor/Natation `66d06f53`, Studio/voix/adversaire/batteries `4c16db88`, Aujourd’hui/Programmes/navigation `3b39f099` et reçu `d90aa42d`. 40 chemins distincts, 41 versions ; aucun HANDOFF donneur ni historique non pertinent fusionné. Expéditions, préparation/bilan piscine, Studio et accès progressifs utilisent les mêmes moteurs et écritures canoniques.

Correction produit : le carnet Outdoor utilise les segments du lecteur `MeasuredTrace`, au lieu de relier des points retenus à travers pauses, rejets et trous GPS. Les tests exigent les frontières exactes et un journal inchangé.

## Qualification du même code

[Hôte](https://github.com/paulhug/programme-sport/actions/runs/39873870311) : compilation, ciblés puis **3918 tests / 632 classes / neuf modules**, aucun échec, erreur ou ignoré. [Android KVM](https://github.com/paulhug/programme-sport/actions/runs/39873870270) : **33 exécutions / 32 méthodes distinctes**, aucun échec ou ignoré. Stockage/ressources/JNI/service, quatre parcours depuis les écrans Studio/Programmes/natation/séance, migrations/journal et Outdoor avec deux arrêts réels de processus. Archives téléchargées, SHA-256 et sources contrôlés ; sélection exacte des méthodes, APK internes installés et reçu strict Outdoor vérifiés. API34 x86_64 ; aucune preuve physique déduite.

Les erreurs intermédiaires de fixture GPS, helper JVM dans androidTest, retour Activity contournant la fenêtre modale, callbacks de séance libre, attente du catalogue et préparation de bilan navette sont conservées avec leurs reçus. Les assertions restent intactes. Les [anciens 3879 tests/28 exécutions](docs/evidence/convergence-2027-20261020/RECEPTION.md) restent historiques.

## Réserves actives

- PHANTOM-02 : cause du verrou SQLite historique inconnue ; hypothèse de fermeture du banc avec observateur actif, aucune correction spéculative ni nouvelle politique SEC-O2.
- Samsung officiel : transport existant tenté sur `0da4eec5`, SDK indisponible, aucune compilation SDK. Les archives, unités, provenance et consentements restent préservés. Watch Ultra 2 déclarée, connexion physique non qualifiée.
- Gemma : pas de poids réels disponibles ; JNI et reconnexion qualifiées sans génération. [Diagnostic physique borné](docs/evidence/experience-reception-20261023/DIAGNOSTICS.md).
- Galaxy : audibilité, Bluetooth/appels, arrière-plan prolongé, GPS/GPU, piscine, photo picker, gants et TalkBack à éprouver.
- Grok `64e7ec3c` : prototype reçu pour revue mais non admis, récupération après mort du processus et mémoire non prêtes ; rendu Android non vérifié. [Blocages et conditions](docs/evidence/experience-reception-20261023/GROK-REVIEW.md). Pas de second moteur cartographique.

Prochaine étape : recette physique bornée, accès au SDK officiel, révision Grok recevable et traitement de PHANTOM-02 seulement sur preuve. SEC-O2 reste propriétaire. Aucun nouveau chantier boxe/illustrations/Wear OS/N10–N17/Road Trip. Aucune fusion, APK utilisateur, Bêta Révélation, Release, clé/signature ou secret modifié.
