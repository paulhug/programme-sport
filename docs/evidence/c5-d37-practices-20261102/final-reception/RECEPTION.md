# D37 — réception du parcours intégré

Arbre qualifié : `3e5b6be45051e5ed3ef197f652c2331355cf9f93`, issu de la candidate `9b429b0122681879bb984ce82f0c18d9d116c8f5`.
Ce reçu remplace les mentions « hôte encore à qualifier » des étapes préparatoires conservées plus haut ; il ne transforme pas leurs essais intermédiaires en nouvelles preuves.

## Deux dernières exécutions, sans suite générale

- `:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.D37PlacementTransactionTest.aRealLiveCheckAdvancingTheClockCannotBackdateTheNewHeldDocument` : **1 réussi**, build 2 min 24 s, XML `clock-green/`. Une lecture runtime avançant réellement l'horloge de 3 ms reproduisait l'échec avant correction (`clock-red/`). La capture suit désormais la lecture fraîche ; le codec et sa condition temporelle restent stricts.
- `:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.D37MainPracticeJourneyTest` : **1 réussi**, build 19 s, XML `main-green/`. Vrai Main, gestes Compose, Room sur disque : conditions nuit sans écriture sportive → P4 des conditions → adoption C7 distincte → aperçu documentaire sans « Commencer » → P4 de placement → une activité PLANNED aux cibles et horaire exacts → bouton Annuler réel → seconde connexion Room vérifiant le tombstone, le Held et les conditions.

Les deux commandes utilisent `--offline --dependency-verification=strict --no-daemon --max-workers=1 -PrequireSamsungSdk=true`, Java 21, Gradle 9.6.0, `-Dorg.gradle.jvmargs=-Xmx1536m`, les installations Java 17/21 et le même init-script de banc existant. Verrou Gradle unique ; aucune campagne Android native ou générale. Empreinte AAR Samsung contrôlée : `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`.

## Preuves ciblées réutilisées

`night-placement-green/` conserve quatre cas Room verts après correction du reçu invalidé par sa propre écriture : parcours positif, révocation sans nouvelle tête, revue absente et adoption C7 révoquée. `technical-placement-green/` conserve le cas technique positif ; son callback cesse lui aussi de relire l'ancienne source après commit. Le cas de placement ordinaire déjà vert est réutilisé, sans le rejouer.

`canonical-input-green/` conserve les quinze cas moteur verts : trois nouveaux contrôles de complétude canonique, huit cas de cadence/pratique et quatre d'effort inconnu directement concernés. Toute activité d'entraînement doit figurer dans l'input ; les intentions PLANNED restent réservées sans être inventées comme entraînement. Les autres preuves de contrôleur, métadonnées Held, D35, projection et petits écrans restent dans leurs dossiers d'origine ; aucun total cumulé d'exécutions n'est revendiqué.

Les conditions sont volontaires, additives et ne confèrent aucune autorité au payload restauré. Les vrais identifiants historiques restent inchangés. La protection runtime est fraîche et volatile, relue en transaction avant l'écriture ; sans contexte, refus explicite. Aucun lecteur Santé, permission ou consentement supplémentaire, donnée personnelle ni transport IA modifié. Aucune séance ou dose ajoutée par la simple consultation.

## Visa CW-UX27-063 et dernier arbre

Le document Claude `6f4521e6557346c9285255784cc4d1309c68dc8e` est reçu intégralement en `9d9763ecdaba193a2fc71bf24a90a144305c933c` (D03). Le conflit du registre conserve tout le texte reçu et ajoute seulement la ligne CW063. Le fuseau est déjà masqué lorsqu'il correspond au téléphone. Les deux corrections supplémentaires sont exclusivement de présentation : le diagnostic moteur garde son identifiant, mais la comparaison affiche « Cette séance a changé : relis la proposition. » ; le résumé des conditions présente une condition par ligne cochée et « Fatigue déclarée ». Une condition fausse reste explicitement non cochée.

Code final : `ef60fec96a80195983351ba8b6c60064a33cd82a`. Les quatre cas de `cw063-green/` passent (build 3 min 6 s) : diagnostic projeté, résumé de nuit, contre-épreuve du sol non confirmé et parcours canonique dont le libellé change. Deux cas sont nouveaux ; deux cas existants sont revérifiés, sans recomptage. Ils ont démarré sur `9d9763ecd` avec les cinq fichiers CW063 déjà figés, ensuite committés sans modification en `ef60fec96` ; les empreintes des sources conservées correspondent à ce commit.

La liste plus haute justifie un seul nouveau passage de `D37MainPracticeJourneyTest` sur `ef60fec96` : **1 réussi**, XML `main-after-visa-green/`. Les gestes réels atteignent encore la confirmation, le placement, Annuler et la relecture Room. Ce cas remplace la preuve Main précédente, il ne s'y additionne pas. Les commandes réellement utilisées sont dans `COMMANDS.json` ; `SOURCE-SHA256SUMS` et `SHA256SUMS` permettent de vérifier sources et XML. Aucun autre test n'a été relancé après ce visa.

## Limites

Preuve JVM/Robolectric sur données synthétiques, pas de processus Android tué ni d'essai S21+/S25+. Le contexte de protection par défaut signale honnêtement les faits non lus ; aucune classification médicale ou de sommeil n'est déduite. Aucun APK assemblé pour ce reçu, aucune signature, publication propriétaire ou fusion dans main. Les anciennes APK figées restent inchangées.
