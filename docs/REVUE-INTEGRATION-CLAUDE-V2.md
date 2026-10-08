# Revue active — Work / Claude, 8 octobre 2026

Work lu sur `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, produit Run57 `a5616c75`. Claude lu **en lecture seule** sur `738cb488907b94d1aaaeb83cdebc0b3cb8e5da54`, branche `claude/v2-specialized-systems`.

Les [rapports phase 1](https://github.com/paulhug/programme-sport/blob/738cb488907b94d1aaaeb83cdebc0b3cb8e5da54/docs/contracts/INTEGRATION-REPORT.md), [phase 2](https://github.com/paulhug/programme-sport/blob/738cb488907b94d1aaaeb83cdebc0b3cb8e5da54/docs/contracts/INTEGRATION-REPORT-PHASE2.md), [alignement](https://github.com/paulhug/programme-sport/blob/738cb488907b94d1aaaeb83cdebc0b3cb8e5da54/docs/contracts/CLAUDE-WORK-ALIGNMENT.md) et [nouvelle phase 3](https://github.com/paulhug/programme-sport/blob/738cb488907b94d1aaaeb83cdebc0b3cb8e5da54/docs/contracts/INTEGRATION-REPORT-PHASE3.md) ont été lus. Diff ef70→738cb : nouveaux renderer anatomie, rig exercices, confiance par segment, corrections index/navigation, contrats/tests/previews.

**SUPERSEDED :** les verdicts « garder Work » pour Run57 ne sont ni une cible finale ni un veto permanent. [Première comparaison complète](archive/pre-experience-2027/docs/REVUE-INTEGRATION-CLAUDE-V2.md) conservée ; ses risques sont datés et doivent être requalifiés devant les corrections réelles. Ce lot lit des rapports et diffs, il ne recompile pas Claude et n’inspecte pas ses previews binaires.

| Sujet | Nouvel apport / statut rapporté par Claude | Décision de cet audit / prochaine comparaison |
| --- | --- | --- |
| Anatomie | 141 structures, atlas face/dos, 3 modes, couches profondes, sélection compatible ; métriques JVM | Candidat sérieux pour remplacer le renderer Work ; ne pas imposer l’ancien écran. Vérifier pédagogie, mapping/persistance, geste, coût Compose/Galaxy, comparaison de captures réelle |
| Exercices | Rig à longueurs fixes, matériel/phase/trajectoire, 5 références ; non relues professionnellement | Comparer/remplacer là où gain réel ; cinq poses ne couvrent pas tout le catalogue. Étendre proprement sans perdre matériel/mouvement ; aucune vidéo/3D réelle annoncée |
| Index carte | Grille bornée, cos(latitude), GeoWrap/antiméridien, tests adverses ajoutés | Réserves historiques C potentiellement traitées ; vérifier code/fixtures/couts réels avant adoption, pas rejet sur ancienne version |
| Navigation | Accuracy inconnue rejetée pour progression, seuil 50 m, gaps non prouvés >0,01 m, continuité temporelle | Requalifier F : bénéfice simulé ne prouve pas terrain ; conserver arcs/ambiguïtés/precision/consentement et tester overlap/demi-tour/process death |
| Praticabilité | Verdict par segment et sources terrain, inconnues ; seuils à calibrer, signalements sans stockage Work | Idée utile ; faire vérité/source/récence avant mise en scène. Aucune garantie absolue de sécurité, géométrie distincte ; représentation UI entièrement libre |
| Export / médias H / qualité D | Work conserve GPX corrigé et gate D ; H non proposé à embarquer en l’état | Ne pas refaire un acquis. Gate heuristique peut évoluer avec les primitives, sans supprimer protection d’actions réelles/motion réduite |

**Aucune intégration produit dans ce checkpoint.** Les chiffres 120 tests/performances/simulations sont déclarés par Claude, pas nouveaux résultats Work ou Galaxy. La doctrine active [BOUNDARIES](BOUNDARIES-2027.md) remplace les propositions « garder écran Work » comme contrainte.

Avant future candidate modifiée : revérifier les deux HEAD, relire les trois rapports obligatoires et nouveaux contrats/checkpoints, comparer moteur/taxonomie/renderer/navigation/terrain séparément. Garder Work, prendre Claude ou combiner selon le gain objectif, sans fusion massive et sans écrire sa branche. Aucun SDK/intégration Garmin prioritaire ; export/handoff génériques utiles.
