# Jalon de convergence : compilation, causes typées et cohérence

Base : `6309bdf72ed1ea9de1e39bb3e67c8c8cca200c7a`. Branche exclusive et PR #112 conservées. SHA livré : commit portant ce fichier, indiqué dans la PR. Mission : recevoir les travaux disponibles, compiler et tester les parcours réels sans refaire les moteurs.

## Produit reçu

- #134 `5d2e6b94bd674e4ad77b896b527d9a37589eb831` : déplacement du dispatch dans SportApp, héros dans DayPage.Today, nom de fiche à stepTitleFr. Trois erreurs démontrées corrigées.
- #136 `bd2a69c51d60537b0313fe75abcf418133ffc117` : seul le delta des attentes de notification, pas un second import #134. Production inchangée.
- #135 `f47796b6c0ff23b90800954042ca7b2287cd45e8` : empreinte escalade obsolète corrigée, cause catalogue et refus structurés toujours exigés.
- #132 `867b1e10be2fe3de991b435952a95007544c5671` : fixture Paris explicite ; pas de changement du fuseau de production.
- #131 `94f68897f385e5f9846bc1db0a780a41554f99f5` : annulations exclues des doses observées, course indisponible respectée. Adaptation au refus DISCIPLINE_PAUSED typé du socle ; intentions déléguées et priorités inchangées.
- #130 `39babc1021d86324fe36d4c8f63b440ecf25ebd9` : garde Trail dominé par la route, variantes réellement obtenues ; urbain/vélo préservés, pas de réimport #126.
- #133 `c900046385585701c738ed88bd3c4390a2e45989` : causes et résultats typés des batteries, protocoles inconnus, espacement réel, corrections/provenance. Moteur reçu ; scènes Claude encore à raccorder, ne pas confondre avec un parcours nouveau.

Fichiers exacts et empreintes : `provenance.json`, lots `jalon28-*`. Contrats reçus : BATTERY-TYPED-CAUSES-20261019, CW-PLANNING-003-COHERENCE-COACH-PLANNING et MOUNTAIN-ROUTE-20261019.

## Exécutions et limites

- `python3 tools/check_ci_supply_chain.py` : 14 workflows, aucun constat.
- `python3 tools/check_workflow_self_trigger.py` : 14 workflows bornés, vert.
- Gradle 9.6.0, Java 17, SDK local, `:app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin --offline --dependency-verification=strict --no-daemon --console=plain` : premier essai arrêté avant tâches (adresse locale), second avec accès d’exécution réseau échoue en 3 min 15 à `:domain-model:compileKotlin`, dépendances verrouillées absentes du cache (Kotlin 2.4.20, serialization 1.9.0). Aucun test JUnit/Room/Robolectric exécuté par ces commandes. Essai sur arbre de travail, pas qualification d’un commit publié. Le proxy Maven répond HTTP 403, aucune répétition de téléchargement.
- Aucun instrumenté, émulateur ni Galaxy. Aucun changement de dépendance/lockfile/vérification, chiffrement, signature ou permission Android.
- Workflow interne `codex-beta-qualification.yml` ajouté selon le mandat : unique branche autorisée, jeton lecture seule, actions déjà épinglées, aucune écriture du dépôt ni APK. Compile tout app-ui puis suites ciblées moteurs, Experience et parcours Robolectric. Le run et son SHA doivent être lus avant tout verdict.

## Réception indépendante lue

#137 `8bcaf24fa839eafbb80902b316f79b6da9f4fa70`, `docs/evidence/oki1/qualif-croisee-20261019/RECU.md`, lu sans importer sa branche. Ses résultats concernent les SHA qu’il nomme. Le coût notification passe à 182,48816 ms sur 6309bdf7 chez Oki, contre 6290,8 ms sur l’ancien banc autonome local. Aucune borne modifiée ; coût à remesurer dans le nouveau run Gradle avant conclusion.

## Suite concrète

Lire le run interne du SHA publié, corriger les erreurs démontrées puis raccorder les scènes batteries Claude au journal et à la navigation existante. Planning/Santé/Outdoor restent à qualifier sur cet assemblage. #138 non reçue : diagnostic géométrique sans preuve physique. Décalage GPS et tuiles lentes restent ouverts. Gate complet après stabilisation ; candidate Preview seulement sur autorisation. Aucun verdict de bêta prête.
