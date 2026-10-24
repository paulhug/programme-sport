# Réception du run96 — test Samsung de navigation Santé

Run [40114094675](https://github.com/paulhug/programme-sport/actions/runs/40114094675), source `1cd518bd38781920166db604f1aaae8c2ab450eb` : signature sautée, aucune APK produite. Préflight, visa étendu et SDK officiel reçus ; Android Lint vert.

## Preuves reçues

- Lint : [12568367012](https://github.com/paulhug/programme-sport/actions/runs/40114094675/artifacts/12568367012), ZIP SHA256 be28c5830648e475823aecd634891aceec9a88cc77a2ba29930a2dec18b13727 téléchargé et vérifié ; rapport XML : zéro erreur, 55 avertissements, sept hints.
- Tests : [12569260142](https://github.com/paulhug/programme-sport/actions/runs/40114094675/artifacts/12569260142), ZIP SHA256 50ac8d6ba02325b5883bf340715cf37263b6d7248167d5eb7337d16b0af95106 téléchargé et vérifié ; 422 suites XML, 2990 réussites, un échec, zéro erreur, un ignoré. App-ui : 475 cas avant arrêt (473 réussites, un échec, un ignoré) ; les huit autres modules restent verts. Gate complet non reçu.

## Cause établie et correction bornée

`app-ui/src/samsungTest/kotlin/com/programmesport/adaptive/Health2027JourneyTest.kt`, longHistorySwitchesSourceThenOpensItsOriginalAndReturnsToTheSameMonth : `choosePeriod` cherche à la ligne498 une action dont le préfixe est le mois donné par DateTimeFormatter(MMMM yyyy, Locale.FRENCH), par exemple « octobre 2026 ». HealthHistory.scene capitalise délibérément `detailFr` ; HealthHistory2027 publie cette même chaîne dans CustomAccessibilityAction, donc « Octobre 2026 ». L'ouverture de l'année réussit ; celle du mois échoue à la ligne508, avant les assertions de lecture.

Le helper capitalise maintenant son libellé attendu avant la recherche. La comparaison reste sensible à la casse ; aucune sélection par défaut, aucun délai augmenté, aucun test supprimé ou nouveau cas ajouté. Succès de l'action, 120 bpm de la bonne source (pas 60), ouverture de l'original, retour à l'échelle jour/même source et ensemble des enregistrements exact restent contrôlés. Aucun code de production ni libellé utilisateur modifié.

Ce fichier est dans samsungTest, ajouté au source set test seulement avec le SDK officiel. La passe locale Claude 1479/1479 sans ce SDK n'incluait pas ces scénarios ; elle reste une preuve de son périmètre, pas une qualification de la variante officielle. La suite CI a de nouveau été interrompue au premier échec : aucune absence d'autres défauts n'en est déduite. Localement, SDK Android/Gradle indisponibles : le scénario corrigé ne peut pas être déclaré Robolectric vert ici.

Le visa Experience reste attaché à c0ddb44 et au périmètre exact de CW-RUN95-001 ; aucune nouvelle approbation Claude inventée. Seul ce test technique supplémentaire est admis par chemin, blob d'origine revu et SHA256 exact dans le workflow/reçu, avec les protections antérieures conservées. Les autres recherches de préfixes du source set Samsung n'utilisent pas ce rapprochement mois/minuscule et action capitalisée ; aucune réécriture générale engagée.

Contrôles avant relance : diff limité au helper attendu, nombre de tests inchangé ; politique de chaîne CI et contrôles existants Preview verts ; verrou de source exécuté sur l'arbre final et refus des octets/recus non admis ; scan direct des fichiers nouveaux sans finding. Aucun nouveau banc, aucune nouvelle campagne autonome, aucune permission/clé/secret ou règle de scanner modifiés. Le prochain run signé demeure obligatoire ; le proxy continue de limiter le déclenchement direct dans cet environnement.
