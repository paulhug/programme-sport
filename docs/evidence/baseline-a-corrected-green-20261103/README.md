# Qualification corrective ciblée — 3 novembre 2026

311 cas uniques réussis sur 65 classes ; harnais de synchronisation des archives : 10 cas réussis séparément.

Cette agrégation conserve quatre origines : moteur 090cd92f (10), application f03ce091 (31), phase2 b03f3026 hors neuf classes remplacées (240), replay 792d4d0f (30). Elle ne prétend pas que 311 cas ont été exécutés au même SHA. Les sources de production sont identiques entre ces quatre réceptions ; les corrections suivantes concernent les fixtures et l’outillage D20.

Le replay 792d4d0fced927445af0071383cedd4016de0faa termine avec sortie OS 0, 30/30, aucun ignoré, compilation AndroidTest officielle et Lint 0 erreur/97 avertissements. Ses 3149 entrées sont inchangées et le dépôt propre au contrôle final. Commande, journal, XML, contrôles et empreintes sont conservés dans replay/.

Les chemins /workspace dans les JSON sont la provenance originale, conservée sans réécriture. Correspondances dans le dépôt : moteur 090 → ../baseline-a-phase1-20261103 ; app f03 → ../baseline-a-host-reception-20261103/runs ; phase2 b03 → ../baseline-a-phase2-b03-20261103 ; replay792 → replay/.

La campagne complète initiale demeure rouge : 6438 cas, 120 échecs, 6 ignorés, 6312 réussis, dans ../baseline-a-full-20261103. Les rouges intermédiaires sont conservés. Aucune campagne acquise n’est renommée ni comptée deux fois.

D47 se qualifie séparément dans son overlay ; ce document ne prouve ni l’affichage GL, ni les performances sur appareil, ni une APK signée, ni un visa privé final de Claude.
