# Candidate : revue riche et réception P0 #222

Ce document conserve la portée de la réception initiale. Le correctif Android ultérieur, ses SHA, ses résultats ciblés et l’APK courant sont décrits dans [COPILOT-IME.md](COPILOT-IME.md) ; les reçus historiques ci-dessous ne sont pas réattribués à ce correctif.

Convergence reprise sur `codex/integration-experience-190-20261027@8e122b0358bbd402f9d5c1075015600b7b1db8a9`, PR #209. Le HEAD livré, les résultats finaux et le nouvel APK sont publiés dans le reçu de cette PR. L'APK historique `80867250` ne qualifie pas ce nouveau code.

## Produit

- Sept fichiers #222 reçus sélectivement depuis `956dc1752ad1bb128141ff1bed50b8d5c5345beb` (code fournisseur qualifié `034cc207`). L'appel de compréhension suit toujours `CapabilitySelection.deterministic`. Le garde-fou conserve les contrôles d'écriture, de sécurité et de provenance ; seules les allures déjà exprimées en secondes/km sont reconnues en plus.
- Une revue commune accessible depuis Jour, Planning, Copilote et les actions rapides de l'orbe : dernière semaine civile relue → faits et sources → apprentissages et WeekIntelligence → propositions/prescriptions → aperçu → confirmation P4 → reçu et relecture. Les périodes des faits et des propositions sont distinguées.
- Lectures issues de SundayChapter, WeekIntelligence et du planificateur existant. Charge typée, allure et origine, contraintes, périodes inconnues et estimations ne sont pas assimilées à des faits réalisés. Les sources disponibles s'ouvrent dans leurs écrans canoniques ; le retour conserve la section de revue, y compris après recréation Android. Le lien vers le Copilote joint les bornes exactes de la période relue ; son retour Android retrouve cette même section.
- Recalcul immédiat par révision, sans réafficher l'ancien résultat. Le monde de l'orbe et le Fil retirent également leurs propositions en attente du nouveau calcul. Les deux lectures asynchrones du journal doivent correspondre avant de publier leur monde commun.
- Une modification visible du journal retire l'aperçu P4 encore préparé. La transaction conserve indépendamment ses refus de concurrence/ABA, son permis unique, son rollback et son annulation conditionnée. Une confirmation conversationnelle ne devient jamais une validation P4.
- Composants et typographies de Claude conservés. Sections verticales et preuves dépliables ; aucun texte forcé sur une ligne, aucune nouvelle palette/police, aucun rayon nouveau.

## Qualification

Les résultats hôte, les recettes Android et leurs SHA restent séparés dans le reçu final #209. Un passage ciblé ne vaut pas campagne complète ; aucune ancienne recette native n'est réattribuée au nouveau SHA. La sélection KVM existante `experience-week-review` reçoit le parcours hebdomadaire modifié, y compris recréation et taille de texte Android à 200 %, puis le Copilote et l'adoption P4 réelle. Aucune nouvelle chaîne ou signature Preview.

Les captures Robolectric clair/sombre/200 % sont des captures de présentation, distinctes d'un appareil. Le service TalkBack physique, le GPS réel, la voix installée, les vibrations, Gemma sur Galaxy et les performances matérielles restent à essayer sur le Galaxy autorisé. Aucune exécution physique revendiquée.

## Guides et réserves

La PR #223 est reçue sélectivement depuis `623edb367f540f5af24eca850d2b3815d2d8cf0d` (code qualifié `2fb3e5662cfb56d382fb7c13c314d22a9230f0f0`, 169 réussis, aucun échec, un exporteur facultatif ignoré chez le fournisseur). Corrections farmer/db_step_up, fiches de charge, tests et preuves du fournisseur conservés. Les onze guides admis restent onze ; les cinq autres restent candidats hors registres de production. La réception ne vaut pas validation professionnelle de cette synthèse. Aucun rejeu du travail pédagogique ou de P8/P4. La suite du module sera également qualifiée sur le SHA de convergence livré.

La restauration arbitraire d'une ancienne semaine reste indisponible : seul le reçu courant est annulable selon ses conditions. Wear reste contractuel ; poids Gemma et SDK Samsung officiel ne sont pas déduits d'un Debug standard.

[Procédure Galaxy détaillée](RECETTE-PHYSIQUE.md#candidate-suivante--revue-riche-et-p0-222--procédure-galaxy). Questions Claude : densité des sections, hiérarchie prescriptions/preuves, libellé des sources et placement des entrées ; aucun arbitrage fonctionnel réservé à l'esthétique.
