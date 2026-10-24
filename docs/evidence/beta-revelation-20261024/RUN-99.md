> Diagnostic précisé après réception Claude :le toucher simulé peut rater le bouton déplacé par le recalage de lecture ; l'attente seule ne corrige pas un clic manqué. La version combinée conserve les attentes et appelle l'action accessible du bouton. [Réception et limites](GUIDE-COMBINE.md). L'analyse initiale ci-dessous et ses preuves sont conservées comme historique.

# Run99 — un contrôle de guide avant la composition attendue

[Run 40132280566](https://github.com/paulhug/programme-sport/actions/runs/40132280566), source c6530d26bbc59a2bc0a8ef0ad645676001463efd. Préflight et Lint réussis. La campagne complète a fini normalement : 4248 tests, 4247 réussites, un échec, zéro erreur et zéro ignoré ; aucun test inachevé. Signature refusée, aucune APK.

## Preuve reçue

Artefact tests12576902436, ZIP SHA256 402e24042b5ed7148fe0e5015299e98ed6d1001dcf5b1132fe1c843c80215ef0 téléchargé et vérifié :689 suites XML,1731 tests app-ui. Seul ExerciseIllustration2027JourneyTest.newlyAdmittedPullupGuideIsAccessible échoue :assertExists ne trouve pas m3d-canvas à la ligne210, après un cas de0,229s. Ce même cas termine SUCCESS au run98 en0,63s sur les mêmes sources applicatives. Les deux autres guides du même helper passent au run99. Le gate n'a ni masqué les échecs ni dépassé son délai :cause assertion-failure, interruption=null, unfinishedTests=[] ;37min28 de commande.

## Correction technique du test

Movement3DEntry2027 bascule son état open ; la composition conditionnelle de Movement3D2027 porte le repère m3d-canvas. Le test cliquait puis exigeait immédiatement le repère, sans attendre l'état ouvert. Le helper partagé attend maintenant le canvas après ouverture et son absence après fermeture avec awaitOrDump déjà présent, au plafond existant de15s. Les assertions assertExists et assertCountEquals(0), les clics, les descriptions, l'absence d'image retirée et le retour à la destination restent tous inchangés. Supprimer exactement les deux blocs d'attente redonne les octets d'origine. Deux attentes de disponibilité sont ajoutées à15s chacune, soit le plafond déjà employé pour l'entrée du guide ; aucune attente existante n'est augmentée. Aucun nouveau test, retry, skip ni correspondance relâchée.

Aucune illustration, admission, ressource, prescription, navigation ou code de production n'est modifié. La correction n'ajoute pas de nouveau visa Claude : source revue57110f14 inchangée. Ce seul test est admis techniquement par chemin, blob original64338a0c9e55fb9dc5678269c2f6214cd20bd7fe et SHA256 exact dans le workflow et le reçu. Toute autre modification reste refusée.

Les contrôles de chaîne/imports et le garde réel de source sont exécutés localement. Le SDK Android/Gradle reste indisponible ici : le nouveau déroulement Robolectric ne doit pas être annoncé vert avant la prochaine réception Actions. La campagne du run99 a couvert tous les modules ; aucun autre échec n'est découvert dans ses rapports. Les validations Galaxy et poids réels Gemma restent distinctes. Les limites temporelles corrigées, la clé/certificat Preview, le SDK officiel, les secrets et le corpus restent inchangés.
