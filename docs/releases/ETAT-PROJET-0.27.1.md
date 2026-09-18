# Passation — audit interne 0.27.1

17 septembre 2026. **Ne pas repartir de zéro.** Dernière version remise : 0.27.0/code35, Play Protect réussi selon l’utilisateur et fonctionnement apparemment correct. Sources actuelles : **0.27.1/code36**, Room16, pack1.6.0, certificat essai2 conservé. Aucun nouvel APK remis pendant cet audit.

Lire d’abord `docs/AUDIT-SECURITE-0.27.1.md`, `docs/BILAN.md` et `docs/evidence/audit-0.27.1/final-summary.json`. La passation précédente complète est conservée dans `docs/releases/HANDOFF-0.27.0.md` et dans l’archive de la bêta 0.27.

## Terminé

Sept familles corrigées : ancien test utilisé pour l’allure ; volume couru augmenté par minimum et phases ajoutées ; référence manquante/chargée/mixte ; restriction sur zone inconnue ignorée ; validation de sauvegardes ; GPX volumineux en état Android ; dates impossibles normalisées. Tableau temporaire du mot de passe d’export nettoyé. Aucun changement du schéma, du format chiffré ou des clés.

651 tests réussis (285 moteur,69 connecteurs,297 Android), aucun échec/erreur/ignoré ; 14 tests d’outils ; 22 contrôles APK ; lint0 erreur/3 avertissements. Sources compilées : `3c9b715ddde76da085e24cb0ebabe1c6ffaf881fb14ed975f1a71e3d13532b1c`. APK interne : `33b4eb8876ab1e36c2783ce321aeb57e4502259585ded68f5292dcdc91750355`. Preuves exactes et reproductions avant/après dans `docs/evidence/audit-0.27.1/` ; compilation complète dans `docs/evidence/current-build/`.

## Ouvert et reprise exacte

1. Intégrer ce checkpoint vérifié dans les prochains lots internes, puis la prochaine grosse bêta. Le code36 est déjà utilisé par ce binaire interne ; éviter de réétiqueter une ancienne bêta. Respecter la préférence utilisateur de bêta après plusieurs lots, hors correctif urgent.
2. Planifier la mise à jour coordonnée de l’outillage : sept coordonnées avec avis connus, zéro dans les124 dépendances runtime. Voir le tableau d’avis, les réponses OSV et le graphe `buildEnvironment`. Aucun composant KAPT utilisé ; KSP actif ; pas d’import de cache de build non fiable. Ne pas présenter ces avis comme corrigés.
3. Recetter sur téléphone les correctifs regroupés, gros historiques, fournisseur Health Connect et comportements de processus/Doze. L’export GPX en préparation survit à une recréation d’écran mais demande un nouvel export après destruction du processus.
4. Reprendre ensuite les demandes fonctionnelles déjà consignées : périodisation avancée, fatigue musculaire/asymétries, intégrations externes à autorisations appropriées, KnowledgePack signé et accessibilité.

## Décisions conservées

Français ; Android natif et noyau hors ligne ; aucun réalisé inventé ; objectifs distincts des capacités ; volume toléré avant intensité ; restrictions conservées ; aucune dette après repos/refus ; Samsung prioritaire pour les doublons forts hors pesage ; objectifs de distances libres autorisés depuis0.27 ; sauvegardes chiffrées ; aucune publication publique/V1 tant que `release_go=false`.

Le seuil28jours de référence course est une règle logicielle existante harmonisée, pas une garantie physiologique. Les anciens scores restent visibles. Les zones inconnues restent nommées comme avant, mais une restriction de zone est appliquée conservativement jusqu’à clarification. Les sources natives de chiffrement/authentification/configuration n’ont pas changé ; preuve native11/11 historique0.21 non rejouée ici.

## Fichiers clés

`RunningPrograms.kt` : références et volume. `BodyLocation.kt` : propagation des restrictions. `Journal.kt` : validation des imports et écritures. `AppModel.kt`/`RoutePlanner.kt` : préparation GPX en mémoire et export. `MainActivity.kt` : dates strictes. Tests `SecurityAudit027Test.kt` et `SecurityAudit027IntegrationTest.kt`. `tools/package_delivery.py` versionné0.27.1 : contrôle et archive ; utiliser `SPORT_INTERNAL_CHECKPOINT=1` pour un checkpoint sans nouvel APK à remettre.

Archive intermédiaire `Programme-Sport-audit-0.27.1-intermediaire.zip` : état historique non final. L’archive finale d’audit et ce HANDOFF font autorité. Clé privée conservée séparément ; jamais dans les archives. Aucun dépôt Git externe.

## Directives complémentaires confirmées le 17 septembre 2026

Lire le complément intégral dans `docs/specification/Directives-complementaires-Coach-multisport.md` depuis la racine du projet, et le DOCX source conservé à côté. L’utilisateur confirme que ce document complète les directives précédentes. Le cahier des charges, les annexes, les demandes et les critères de validation restent cumulatifs ; le report Google/Samsung Calendar est circonscrit à cette intégration.

L’extension Coach multisport, objectifs fusionnés, priorités distinctes de l’intensité et trajectoire glissante 4–5 séances doit réutiliser le moteur existant. Respecter les grosses bêtas, les validations internes et les checkpoints réguliers. Vérifier les fonctions déjà présentes avant tout développement ; ne pas assimiler l’enregistrement des exigences à leur réalisation. Cette clarification documentaire ne modifie ni le code audité 0.27.1 ni les preuves précédentes.
