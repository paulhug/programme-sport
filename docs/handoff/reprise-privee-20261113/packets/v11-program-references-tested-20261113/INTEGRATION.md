# Références fractionnaires exactes

Delta autonome de trois fichiers (FILES.txt), source/test checkout identiques au gel. Aucune source support modifiée, aucun ancien underlay à publier.

Deux pertes de précision du même parcours : ProgramSheet.lift lisait actuellement50,5kg comme50kg ; ProgramReferences arrondissait le maximum estimé de42,125kg×6 (=50,55kg) à50,5kg. La première correction reconnaît les décimales explicites dans les mêmes tokens de2–3 chiffres entiers (cible/départ/plage/pointe/acquis) ; la seconde transmet la valeur déjà calculée par ProgramProgress sans nouvelle quantification. Les méthodes, limites, formules et prescriptions restent identiques.

Parcours nouveau7cas : vraie ambition adoptée/held6axes ; comparaison exact calcul/référence ; correction de6→5répétitions puis tombstone courant ; futur(activité et ligne), PARTIAL, échauffement, technique invalide et seule prescription exclus ; conventions per-hand/machine/barre/tare séparées ; bande sanskg ; corruption courante refusée ; fractions virgule/point et niveaux déclarés jamais datés.

Rouge propre7cas/6échecs, vert48/48 en7,865s (six classes). Les assertions acquises sont inchangées. Les premières nouvelles fixtures avaient trois problèmes corrigés avant la preuve finale : séparateur ; hors clause d’exercice pour la pointe, assertion JUnit Double sansdelta, et charge de la branche barre sous l’hypothèse de nonamélioration. Les logs initiaux sont conservés séparément. Les mêmes sept cas finaux ont été exécutés sur la version rouge et verte.

Main de référence complet précédemment compilé domain-model/content/engine-core ; ici seuls les deux Main possédés sont recompilés puis les six classes de test avec ces mêmes Main source pour garder la cohérence des types. Plugin serialization pour fixtures tests. Flags-jvm-target17/-nowarn, aucune prétention Werror. Les testsdomain-model/content et SDK ne sont pas exécutés. Les scripts capturent les chemins exacts de travail dans /workspace/v11-program-references-validation-20261113 ; les preuves, sources et manifests se trouvent dans ce paquet.
