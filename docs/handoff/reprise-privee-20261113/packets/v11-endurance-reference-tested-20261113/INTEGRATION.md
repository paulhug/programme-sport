# Références endurance : réalisé partiel et bases de durée

Delta autonome de deux fichiers (FILES.txt) : EnduranceProgress + nouveau parcours6cas. API publiques et DTO conservés exactement. Aucune mutation ActiveDuration/RunningPrograms/RunTrainingZones/méthodes/RuntimeOutdoor. Aucune nouvelle formule, politique de progression ou borne.

Causes rouges : PARTIAL était admis à raison comme volume mais entrait ensuite dans longest/fastest/comparable, devenant un record ou le dernier témoin d’une tendance. Le mélange alluremoyenne au tempsécoulé et allure surduréeactive (pauses retirées) produisait une amélioration comparative trompeuse ; effort continu démontré et volumeavecpauses n’étaient pas séparés pourrun.

Correction : même sélection canonique de lignes, volume et source toujours visibles ; pools de records seulement COMPLETED. Une récente PARTIAL de même profil conserve les repères terminés historiques, mais ne termine pas une tendance. Pourcomparabilité, une clé privée reprend les faits ActiveDuration déjàexistants (activeSeconds connu vsécoulé, continuousEffortDemonstrated pourrununiquement). Les pauses naturelles ruck restent admises, charge exacte et tolérance5%/fenêtre28jours/5points inchangées. Aucun mode public ni format durable ajouté.

Parcours source : historique3courses + ancienneplusrapide et partielrécent ; partielseul/pluslong sansrecord ; baseselapsed/active etcontinu/volume séparées avecpositifs ; ruck12,125kg exact etbasesdistinctes ; vraies têtescanoniques correction/retrait/futur, suivi de RunningPrograms. La prescription existante lit déjà1200sactive plutôtque2400sécoulées, correction900→900, inconnuavecpauses ne devientpas2400, futurexclu. Cette partiepositive passeavantcorrection : aucune réécriture du moteur de prescription.

Qualification pure : rouge6cas/5échecs, vert50/50 en0,743s sur7classes (classes.txt). Tous acquis intacts. BaseMain3modules déjàcompilée ; ici4sourcesMainoverlay exactes puis7classes tests+cesmêmes sources fraîchement compilées. Supports Engine/CoachRecovery Temporal248 + RunningGoalsSource142 capturés pour reproduction UNIQUEMENT, ne republier que FILES.txt. Flags17/-nowarn, aucune prétention Werror/Android/CI.
