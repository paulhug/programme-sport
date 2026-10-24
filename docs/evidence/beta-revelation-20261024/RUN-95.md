# Réception réelle du run 95 — livraison bloquée

Run [40102709138](https://github.com/paulhug/programme-sport/actions/runs/40102709138), tentative 1, source `e590de31a12e102c8a9cb5372a4627c57c08496f` : **failure**. Préflight entièrement reçu, SDK officiel exact et visa/source acceptés. Les 28 contrôles V2 historiques sont réellement exécutés et verts sur le checkout complet. La signature n'a pas été exécutée et aucune APK installable n'est produite.

## Tests — fixture de reçu antérieure au contrat courant

Archive [12562974218](https://github.com/paulhug/programme-sport/actions/runs/40102709138/artifacts/12562974218) téléchargée, ZIP SHA256 `e8488cd984aab21ae0d3bee1ce7dd8b768fcc733307b727768e4fa54f1c94915` vérifié. 343 suites XML : 2640 réussites, 1 échec, 0 erreur et 1 ignoré ; gate complet interrompu, pas une campagne verte. Les huit modules autres que app-ui totalisent 2517 tests réussis ; app-ui n'en a achevé que 125 (123 réussis, un échec, un ignoré).

`AssistantFileIdentityRecipeTest.rejectedDigestIsReportedBeforeJniAndRetainsEvidenceForDiagnosis`, ligne 50 : le reçu synthétique legacy `digest:taille:date` ne remplit plus la précondition installationVerified. Le runtime exige déjà `:sha256-v2`. L'échec se produit avant le hachage/JNI : il ne démontre pas un défaut de rejet cryptographique.

Correction bornée du test : ses deux reçus synthétiques censés paraître courants sont écrits par verifiedModelReceipt ; toutes les assertions d'origine sont conservées, ainsi que le reçu périmé qui force un vrai hachage des douze octets invalides. Le second reçu v2 teste encore le maintien du refus malgré des métadonnées redevenues courantes. Aucun poids, JNI ou succès d'inférence inventé. Le blob revu et le SHA256 du test corrigé sont épinglés dans le workflow/reçu ; aucun autre fichier de test n'est admis. Code de production inchangé. Ce scénario corrigé n'a pas été réexécuté sous Robolectric ici : SDK/Gradle locaux indisponibles.

## Android Lint — deux corrections produit nécessaires, proposées seulement

Archive [12563787535](https://github.com/paulhug/programme-sport/actions/runs/40102709138/artifacts/12563787535) téléchargée, ZIP SHA256 `d69147fa78a859202dfce859fe11240e72662cd044bfeeb2e09f460371c0282a` vérifié. Rapport XML intégral : 2 erreurs StateFlowValueCalledInComposition, 55 avertissements et 7 hints. Aucun baseline, suppression de règle ou abandon de Lint ajouté.

- NativeMap.kt:313 : calculer `local` à partir de `atlas.enabled`, déjà observé par collectAsState, après la déclaration d'atlas. Le changement de carte régionale est alors lu avec le même état que le rendu.
- Screens.kt:738 : calculer SwimSchool.progress avec `state.activities`, Snapshot déjà fourni à l'écran, comme la suggestion voisine ; retirer la lecture directe non observable de vm.state.value.

[Patch exact de production proposé](run95-production-proposal.diff), non appliqué ni déclaré reçu. Il réutilise les états existants sans nouvelle navigation, moteur ou fonction. Le dernier mandat propriétaire demande une approbation pour tout dépassement du correctif technique ; ces deux fichiers de production dépassent ce périmètre. Le visa Claude ce2dadaa porte sur c6b9a253 + deux fichiers désignés, pas sur ce patch. Aucun nouveau code produit ne sera déclaré couvert par ce visa. Une autorisation de correction et une réception Experience authentique restent nécessaires avant signature.

## Réception locale de la correction de fixture

Préflight du run reçu ; vérificateur d'import local vert sur 656 fichiers. Contrôle supply-chain sans finding et 14 contrôles existants de structure Preview verts. Diff de fixture vérifié : mêmes assertions et même refus forcé avant JNI. Le verrou du workflow est vérifié sur un brouillon Git aux objets distants authentifiés ; seuls le test exact et le reçu exact passent, un autre contenu ou un reçu forgé échouent. Aucun nouveau banc ou test ajouté, aucune nouvelle campagne générale lancée.

Ne pas demander un nouveau lancement tant que les deux erreurs produit et leur réception ne sont pas réglées. Le run 95 demeure rouge ; ses deux archives ne sont que des rapports. Certificat historique, version 0.48.0/58 et package Preview restent inchangés ; aucune signature ou intégrité d'APK de livraison revendiquée.
