# CI115 — état intermédiaire AVD, 7 novembre 2026

Source `9b7ccc6ba366153d3f4ef185f2d20feed3ac6d3d`, vérifiée dans le DEX ; APK SHA256 `b9e1cd6e2139c205120d3f5e38f49d5a2b7c192ddd1a7d846b62bdf33680ef2e`, certificat Preview historique `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`, `.preview`, code59, artefact CI115/42398363750/13586126251. Signature vérifiée localement.

AVD existant `PREVIEW_OCT10_UPGRADE_API35`, Android15/API35. Upgrade224→9b7 sans effacement, UID/date de première installation et empreinte installée vérifiés. [Accueil avec activité témoin Musculation2min conservée](accueil-temoin-conserve.png). Une première capture avant stabilisation était vide : elle est exclue de ce lot. Le premier dump UI a dépassé25s ; le suivant a abouti sans réinstallation.

## Santé40 : lecture et confirmation partielles acquises

Sélection des40familles conservée, période2026-10-09→2026-11-08 exclu, GMT, lecture réelle du fournisseur vide après accord des lectures disponibles sur la fixture synthétique. [Bilan117/119étapes, zéro élément, catégories et période](sante-partiel-details.png). Action Conserver cet import partiel effectuée ; aucun import entièrement échoué confirmé.

[Pleine conscience indisponible](sante-pleine-conscience.png). Diagnostic fermé relevé : `type=MindfulnessSessionRecord stage=PERMISSION code=HEALTH_CONNECT_SOURCE_ERROR exception=com.programmesport.healtharchive.HealthImportFailure`. Les autres familles observées, dont Consommation maximale d'oxygène, affichent Pas de donnée pour l'instant. Le nombre117/119 est un nombre d'étapes, pas un nombre de tests ni de familles. Aucun événement Santé non vide importé ou exporté.

[Titre après confirmation](sante-titre-apres-confirmation.png) : Pas à jour / Aucune donnée importée / Aucune synchronisation terminée / Pleine conscience : non disponible sur ce téléphone. Réserve9b7 annoncée par Work. Import confirmé et points de reprise conservés pour le contrôle du titre après upgrade3db ; aucune réinitialisation ni nouvelle lecture générale.

## Outdoor : commandes secondaires et refus d'arrêt

Notifications laissées refusées. Dans [la mise en page stabilisée](outdoor-secondaires-stables.png), les deux commandes secondaires sont entièrement visibles. Le message Notifications refusées n'était plus affiché au moment de cette capture : sa combinaison visuelle complète n'est donc pas qualifiée.

Clic au centre Ne plus suivre le tracé `[53,1816][527,1954]`, point290/1885 → [planificateur avec sortie en pause conservée](outdoor-secondaire-stop-trace.png). Retour à la sortie puis centre Revenir à Outdoor `[553,1816][1027,1942]`, point790/1879 → [planificateur](outdoor-secondaire-retour.png). Une tentative antérieure pendant la variation de mise en page n'est pas comptée comme réussite du clic secondaire.

Terminer puis Supprimer et sa confirmation → [refus réel après attente12s](outdoor-arret-non-confirme.png) : Sortie trop courte pour être mesurée,3min26s, L'arrêt n'est pas confirmé. Vérifie ta sortie avant de réessayer. Aucun ServiceRecord de cette application n'était alors présent. Sans force-stop ni reset, une seule seconde suppression par le bouton existant et sa confirmation a abouti : [retour au planificateur sans bandeau](outdoor-apres-suppression.png). Seule cette trace synthétique a été supprimée conformément au consentement initial ; la phase exacte et le résultat fermé STOP du premier refus n'ont pas été relevés avant cette suppression et ne sont pas inventés. Premier refus conservé comme défaut/limite à instruire par Work.

## Carte : fond neutre, pas de validation géographique

Une première annonce de carte ouverte a été corrigée dans #347/6711669292 après inspection des images. Le consentement Afficher la carte autour de toi ? Elle se charge depuis internet a ensuite été accepté sur cet AVD synthétique. [La vue reste neutre](carte-apres-consentement.png), sans géographie ; ce fichier est un constat de non-chargement.

[Diagnostic existant État du fond](carte-diagnostic-zero-tuiles.png) : Aucun fournisseur observé, zéro tuile demandée/reçue/revalidée/en attente, aucune réponse observée. Mode avion0, Wi-Fi1, réseau avec INTERNET et VALIDATED. Réglage global Fond de carte en ligne coché ; un état local désactivé avait été observé après Plus tard. Cause non attribuée au code à ce stade, aucun changement de production ni contournement.

## Suite suspendue

Work a suspendu le S21+ dans #347/6711699880 et demandé ces diagnostics avant upgrade suivante. S21+ reste en224, aucun APK115 physique installé. CI116 est suivie sans relance. AVD et import confirmé conservés ; auto-sync non activée, thème/police initiaux, lectures temporaires de fixture et mode capture encore actifs pendant la qualification en cours. Le nettoyage final doit être vérifié en fin de reprise. Aucun S25+ modifié, aucune campagne générale ni nouveau manifeste. Les11PNG ci-joints sont bruts.
