# Bilan — bêta groupée Programme Sport 0.28.0

17 septembre 2026. **0.28.0 / code 37**, identité essai 2 conservée. Cette livraison regroupe les correctifs de l’audit de sécurité et le complément Coach ; les directives précédentes restent applicables.

## Ce qui est prêt

- Coach depuis Aujourd’hui : trajectoire commune, tous les objectifs, analyse et progression.
- Jusqu’à cinq prochaines étapes conditionnelles issues du moteur existant, priorités HAUTE/MOYENNE/FAIBLE distinctes de l’intensité, refus sans dette et contexte sans matériel.
- Objectifs par exercice, charge, répétitions, durée, distance ou densité, fenêtre chronométrée, côté, échéance et statuts. Modification, pause, réactivation et conservation dans les sauvegardes.
- Départ observé, dernier résultat comparable, meilleurs résultats, dates, provenance, tendances et scénarios conditionnels. Aucun résultat réalisé, allure ou capacité inventés depuis une cible.
- Sept familles de corrections de fiabilité/sécurité et durcissement du mot de passe d’export : références d’allure, volume couru, restrictions, imports, dates et gros GPX.

## Vérifications exécutées

**668 tests applicatifs réussis** : 296 moteur, 69 connecteurs et 303 Android locaux. Aucun échec, erreur ou test ignoré. Dix-sept exécutions supplémentaires couvrent le Coach par rapport à l’audit 0.27.1. Les parcours ciblés ont été suivis d’une validation complète sans filtre.

**14 tests d’outils et 22 contrôles APK réussis.** Android lint : zéro erreur et trois avertissements conservés. Compilation des cinq tâches avec vérification stricte des dépendances, sans cache de build, en 330.3 s.

Certificat essai 2 inchangé ; APK non débogable ; huit bibliothèques natives identiques aux deux AAR épinglés. Alignements ELF/ZIP de 16 Ko vérifiés ; protection RELRO présente, sans chevauchement de données modifiables hors RELRO dans les segments examinés. Licence SQLCipher embarquée. Aucun test natif sur appareil ou émulateur de 16 Ko n’est annoncé.

Analyse OSV actualisée : **124 dépendances d’exécution, aucun avis connu renvoyé**. **Sept coordonnées d’outillage restent signalées**, hors dépendances embarquées, et nécessitent une mise à jour dédiée. Le rapport d’audit détaille les défauts, preuves et risques ouverts.

## Installation et recette

Installer l’APK par-dessus **Programme Sport · essai 2**, sans désinstaller. Conserver une sauvegarde chiffrée avant la recette. Le code 37, le schéma Room 16 et la même identité de signature permettent la mise à jour de la bêta précédente ; la conservation réelle du journal du téléphone reste à vérifier après installation.

Trois parcours regroupés sont fournis : objectifs et trajectoire ; adaptation et séance ; progrès et conservation. Le succès Play Protect rapporté pour la 0.27.0 ne constitue pas le verdict du nouvel APK.

## Limites restantes

Les tests Android sont locaux, avec Robolectric et base en mémoire. Les 11 tests natifs SQLCipher/Keystore API 35 de la 0.21 restent historiques, non rejoués ici. Gros historiques, fournisseur Health Connect réel, Doze, arrêt du processus, accessibilité et ergonomie Galaxy restent à recetter.

La trajectoire n’est pas encore une périodisation complète jusqu’à compétition ni une simulation de récupération sur cinq séances. Une absence de prescription fiable reste explicite. Fatigue musculaire détaillée, certaines intégrations externes et KnowledgePack distant signé restent ouverts. **V1 complète non déclarée ; release_go=false.**

## Identification exacte

Sources compilées SHA-256 : `11e941bfce101e1c02c024170cc4ebb5aee70e5caa0f3ce8d3d8fb05f264424c`.

APK SHA-256 : `eda90023ab54d17b4006596b689e192ef373da89e399215ef20bf472d3b183cc`.

Les preuves, correctifs, directives intégrales et limites sont inclus dans l’archive des sources. Les clés privées de signature sont conservées séparément et ne figurent pas dans cette archive.
