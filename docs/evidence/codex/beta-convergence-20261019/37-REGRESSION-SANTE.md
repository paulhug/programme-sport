# Régression Santé après réception L-CL-28/29

Périmètre : convergence #112, correction des six échecs démontrés du run 39310057075 / job 118257004303, au SHA d2b9886f4861701f38f2a9c1a8d3a10123465734. Aucune modification de lecteur, consentement persistant, chiffrement, permissions ou couverture.

## Réellement exécuté sur d2b9886f

Compilation élargie app, tests hôtes et compilation des sources instrumentées publiques réussies. Contre-épreuve mobilité : ancien moteur réellement rouge sur le nouveau cas puis octets courants restaurés ; ciblés moteurs/Experience/visuels et tous les parcours ciblés app-ui verts, dont les trois nouveaux tests d'affinité/annulation, Explorer et les illustrations admises. Régressions transversales exécutées : six échecs HealthSyncTest, aucun autre rouge. Synthèse XML finale : 2 285 cas distincts, six échecs, zéro erreur/ignoré. Suite app-ui entière non exécutée après ce prérequis rouge ; aucun résultat entier ancien transféré. Les deux verrous graphiques stricts passent.

Commandes exactes : `.github/workflows/codex-beta-qualification.yml`, étapes 9 à 15. Résultats détaillés : `37-RESULTATS-d2b9886f.json`. Aucune exécution instrumentée, ART, SDK Samsung officiel ou Galaxy ; voir préparation native 34.

## Correction ciblée

- `HealthSync.kt` : restaure les trois faits de rattrapage fournis par Android (`backfillTreatedFr`, `backfillRemainingFr`, `backfillRefusalFr`) dans le coup d'œil. Leur omission était une régression du préfixe reçu. Pas de période déduite d'une simple date de lecture ; null reste absent.
- `HealthSyncTest.kt` : les cinq autres cas visaient la scène antérieure aux décisions CV-SANTE-4/6. Assertions exactes sur la garantie de consentement et la confirmation d'aperçu ; ancienneté prioritaire STALE après 6/9/20 jours ; tentative échouée/non aboutie, sigles, autorisation retirée, date réelle de confirmation et journal UNSTATED restent contrôlés à leur emplacement actuel. Les refus, confirmations, dates et contrôles de grand livre existants sont conservés. Le test des trois périodes manquantes est conservé sans modification.
- Le ciblé CI inclut désormais aussi HealthSyncTest pour diagnostiquer ces faits avant les parcours longs. Les régressions complètes restent exigées.

Ce correctif est écrit, pas encore exécuté lors de ce checkpoint. Requalifier son SHA exact ; le vert d2b ciblé n'est pas celui du futur HEAD. Prochaine action : compilation stricte, ciblés, transversales, suite app-ui entière puis compilation instrumentée publique ; corriger tout défaut démontré. Oki reçoit le SHA figé et les résultats du même SHA. CV-SANTE-5 reste partiel, SDK officiel/ART/Galaxy et GPS/tuiles restent ouverts. Aucune APK utilisateur, signature, clé, Release, dépendance, permission ou fusion.
