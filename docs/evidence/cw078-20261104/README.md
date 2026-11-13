# CW078 / D49 — réception hôte préparatoire, 4 novembre 2026

**Dossier compact à réceptionner, pas un verdict final.** Aucun Gradle ni test physique CW078 n'a été exécuté pour constituer ce dossier. Aucun des 234 tests d'admission ou des 10 tests du validateur déjà reçus n'a été relancé. Les fichiers d'origine sont copiés octet pour octet ; `INDEX.json` en conserve les chemins d'origine, tailles, SHA256 et date de capture. Les JAR, classes, dépendances, caches et APK ne sont pas copiés ; leurs pins dans les reçus restent des références de provenance.

## Origine des demandes et faits reçus

- [Test Local — source7a, préflight et six cas physiques](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6624898653) : 1PASS KeyInfo v2, **5FAIL** (P4/carte/C14/C18/CW076), zéro ignoré. Reçu copié dans `baseline7a/received-comment-6624898653.json`. Cette exécution historique n'est pas une exécution des corrections CW078. Les faits d'installation/signature/Room18/UID/permissions/marqueur sont **rapportés par le banc** ; aucun APK n'a été inspecté physiquement par Work ici.
- [Test Local — nouvelle paire et rejeu ciblé demandés](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6627341493). Le départ exact7a doit être conservé ; ni effacement, ni répétition KeyInfo acquis. Le banc Windows réassemble après réception du nouveau SHA corrigé.
- [Claude — D49 marathon sans résultat, gardes D41/D43 inchangées](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6627783477). Commentaire reçu également copié à la racine. L'endurance générale admise ne devient jamais une mesure marathon ou du spécifique.

## Index par chantier — états exacts

| Répertoire | Source de preuve / état reçu | Limite |
|---|---|---|
| `c18/` | Patchc99cc3de…, projection et reçus ; compilation/JUnit CLI **23PASS** sur cinq classes cœur ; validateur Python **10PASS** rapporté dans SUMMARY. Inputs/JAR épinglés, logs/commandes/exit conservés. | Mesures de durée hôte ne sont pas des mesures S21. Le premier calcul froid10k reste réel ; pas de garantie250ms acquise. App/UI/AndroidTest non compilés par ce reçu. |
| `c18-ui-state/` | Supplément8c8e5af7… après le patch C18, remember/état réinitialisés par égalité, publication Main. | Reçu `tests_run=false`. ChaptersJourneyTest et compilation/Lint root restent à faire. |
| `map/` | Patch **complet**41d3b11a… : initialisation CW076 et oracle vectoriel indépendant ; **21PASS CLI** =14raster historiques +7vectoriels. | Ce patch contient les anciens partiels ; ne pas les appliquer deux fois. Aucune vraie collecte JNI/S21. Délais1000/300ms et fenêtre10s préservés, pas d'abaissement pour rendre vert. |
| `roi/` | Supplémentd8e67500… après map : feature query exactement sur ROI inspectée ; **11PASS CLI** =7vectoriels rejoués+4nouveaux spatiaux. | Ne pas additionner21+11 comme32 cas uniques : les7 sont rejoués. Raster14 non rejoués dans ROI. Aucun pixel S21 original utilisé ici. |
| `c14/` | Patch5b45009b… : absence de racine pendant polling devient false ; contrat strict150/250/100ms, horloge et timeout30s conservés ; lifecycle observé. | Contrôles statiques du reçu, pas une compilation ou mesure native. Fermeture Activity ne démontre ni crash ni cause exacte ; pas de faux diagnostic en l'absence de logcat. |
| `baseline7a/` | Patchccc54daf… de la paire complète7a avec provider existant ; **234 tests Python PASS** dans le log, CLIhelp ; mélanges et gardes signer/source/manifest/provider/Room refusés. | Unit tests synthétiques, pas une inspection d'APK. Hash exact app/test, pas un override ni un nouveau certificat. Les cinq scénarios physiques rouges ne deviennent pas PASS. |
| `d49-initial-received/` | Patch74489074… et historique rouge/vert CLI reçus, **20PASS** finale sur le périmètre initial ; premier19/20 et erreur de classpath conservés. | **Revue root : D43 +10% hebdomadaire / sortie longue≤40% non démontrés ; correction en cours.** Ce vert initial ne qualifie pas ce contrat. Ne pas présenter le lot D49 comme final ou prêt au rejeu sur cette seule preuve. |
| `planned-qualification/` | Scope root préparé53cas informatifs, AndroidTest/Lint listés, source non gelée. | `frozen=false`, pas d'exécution ni de verdict. Ne pas transformer ce plan en reçu. |

Les reçus initiaux D49 peuvent contenir « D41/D43 inchangés ». Ils restent intacts comme historique reçu, mais cette phrase ne démontre pas les deux plafonds ; le constat de revue ci-dessus prévaut pour l'état de réception du paquet. Ajouter le correctif D43 et ses preuves dans un **nouveau sous-dossier distinct** après réception, sans écraser les journaux/patchs initiaux.

## Données toujours absentes / suite nécessaire

Les **PNG source7a originaux** (archives carte/CW076 citées par leurs SHA dans le commentaire Test Local) et le **logcat C14 original** ne sont pas présents dans ce paquet. Des exports, logs CLI ou images synthétiques ne s'y substituent pas. La calibration/counter-revue des vrais témoins7a et la cause exacte C14 restent limitées par ces absences. Le manifeste CW076 original rapporte0/32 ; aucun nouveau visa ou capture n'est créé ici.

Qualification root à venir sur une source combinée propre et gelée après correction D49 : compilation app/AndroidTest, classes hôte ciblées et Lint, avec reçus réels et inputs inchangés. Puis communiquer SHA/arbre exacts au signataire Windows existant, construire/admettre la paire réelle et laisser Test Local rejouer seulement les cinq échecs. Ne pas rejouer KeyInfo ni les acquis16. Aucune admission APK, signature nouvelle, garantie de250ms/FPS, conformité visuelle ou livraison privée finale n'est déduite de ce dossier.


## Complément caméra initiale reçu

`initial-camera/` conserve le patch et les trois tests CLI : cible/zoom transmis à MapView dès sa création, déplacements initiaux immédiats avant première frame complète du style chargé ; mouvements ultérieurs inchangés. Revue indépendante favorable, API SDK13.6.1 vérifiée. Aucun gain physique attribué ni seuil1s/300ms acquis. Compilation native combinée encore à exécuter.


## D49 — garde finale reçue

`d49-final-guards/` conserve le complément reçu après contre-revue : admission des doses existantes avec plafonds +10 %, sortie longue40 %, progression15min/4h ; cumul du ledger, PLANNED canoniques et semaines achevées vérifiés. Contre-épreuve rouge15cas/5échecs puis30tests CLI réussis. Les états « correction en cours » précédents documentent la réception initiale ; cette étape est terminée. Qualification Gradle combinée et essais physiques restent à recevoir.


## Qualification parent be430 — rouge conservé

Le parent `be4301df4da82c552d9736ac4679451c8a176f18` a exécuté66cas :65PASS,1FAIL,0SKIP, sortieOS1. Core30 et expérience23 réussis ; app13 :12réussis, seul `chapterObjectsExposeOpenAndAskTalkBackActions` échoue car il défile avant disponibilité des détails. Compilation principale/AndroidTest terminée et Lint sans erreur. Sources/SDK inchangés ; aucun GO sur ce parent. Reçus complets `parent-be430-red/`.

Deux compléments reçus ensuite : `null-timezone/` corrige le repli UTC déjà utilisé par le composeur (rouge2cas/1échec puis2CLI réussis), `chapter-page-await/` ajoute uniquement l'attente de la page au test échoué. Qualification ciblée de l'enfant encore attendue :17tests core et ce seul test UI. Les neuf autres tests UI, les trois tests caméra, les23chapitres et les15autres core restent attribués au parent, sans prétendre une nouvelle campagne complète.


## Enfant qualifié et relais publié

`child-360724-qualified/` : sortieOS0 réelle,18cas ciblés frais réussis (17core+1UI), compilations principale/AndroidTest exécutées, Lint0erreur/105warningsSARIF,3297entrées et SDK conformes. Rouge parent inchangé. Source `360724beba80846e8218faf033e9fc95668f2eac`, arbre `710b8cd994373dd5c3996354c7ce32c16bb13d74`. [GO de test au banc](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6628926651) ; instructions et sept invocations dans `bank-relay-360724/`. Aucun APK nouveau ni résultat physique corrigé reçu à cette étape. Développement suivant C18 indépendant.
