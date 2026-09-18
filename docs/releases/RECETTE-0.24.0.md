# Vérification — interne 0.24.0

615 tests applicatifs réussis : 263 moteur, 69 connecteurs, 283 Android locaux ; zéro échec, erreur ou test ignoré.

Quatorze tests d’outils, 22 contrôles APK, lint zéro erreur/3 avertissements. Vérification stricte sans filtre. Résultats exacts dans BILAN.md et evidence/verification.json.

Carte détaillée : tests DetailedBodyLocationTest et DetailedBodyJourneyTest couvrent restrictions, compatibilité historique, non-chevauchement des touches, côtés, rotation/recréation, saisie et restauration. Les tests maximaux de course reportent une douleur pertinente active. Les suites antérieures restent exécutées.

Carte corporelle : onze localisations nouvelles dont cuisse et adducteurs, cibles tactiles séparées, côtés conservés et rattachement explicite aux restrictions du catalogue.

Sources compilées : `bd39a3676bcc28c4ef2b33bec2d7f899e9b425bfe3663ffc86df0d90d75f5686`.

APK 0.24.0 : `952fb6ba63883261b2e98c1bf507b927cc17a1728dbca373d4cb6d6bd1a79409`.

La recette de la future bêta devra vérifier les nouveaux parcours sur le téléphone. Aucun APK interne n’est remis pour installation. Play Protect et son Cooper sont déjà rapportés réussis sur 0.23 ; ne pas les attribuer aux nouveaux binaires. Les validations natives antérieures restent circonscrites à leur environnement et à leurs sources inchangées.
