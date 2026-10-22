package com.programmesport

/** Qualitative learning alongside the one multisport engine. No technique score from meters/time. */
object AquaticLearning {
    const val KIND = "aquatic_lesson"
    data class Guide(val title: String, val objective: String, val instruction: String, val indicator: String,
        val teacherRequired: Boolean = false)
    val guides = linkedMapOf(
        AquaticSkill.ENTRY to Guide("Entrer dans l’eau sereinement", "Trouver une entrée confortable et pouvoir renoncer.",
            "Utilisez les marches dans une zone où vous avez pied, près du bord. Prenez le temps de vous acclimater ; aucune entrée sautée n’est demandée.",
            "Appréhension avant/après, aide nécessaire et confort exprimé."),
        AquaticSkill.BREATHING to Guide("Respiration et immersion simple", "Expirer confortablement dans l’eau, puis retrouver une respiration normale.",
            "Au bord, là où vous avez pied, essayez une expiration douce bouche dans l’eau si vous êtes à l’aise. Relevez-vous librement. Pour une immersion nouvelle ou difficile, demandez l’accompagnement d’un enseignant. Aucun temps sous l’eau à atteindre.",
            "Expiration confortable, gêne éventuelle, besoin d’aide ; pas de record d’apnée."),
        AquaticSkill.FLOATING to Guide("Flottaison, notamment sur le dos", "Trouver une position stable et revenir debout.",
            "Faites évaluer la flottaison dorsale et le retour debout par un enseignant, dans une zone adaptée. Suivez ses appuis et ses consignes ; l’autonomie en déplacement ne prouve pas cette compétence.",
            "Appuis nécessaires, confort sur le dos et retour debout observés.", true),
        AquaticSkill.RECOVERY to Guide("Récupérer et se stabiliser", "Retrouver une respiration calme avec un appui sûr.",
            "Rejoignez le bord avant la fatigue, prenez appui et attendez de respirer confortablement. Toute stabilisation sans appui encore inconnue se travaille avec un enseignant.",
            "Capacité à reconnaître le besoin de pause et à récupérer au bord."),
        AquaticSkill.ORIENTATION to Guide("Changer de position et s’orienter", "Passer d’une position à l’autre et retrouver un appui.",
            "Avec un enseignant, travaillez des changements de position adaptés à vos acquis. Il choisit la profondeur, l’aide et le parcours. Ne tentez pas seul une rotation ou une immersion inconnue.",
            "Transitions observées, aide utilisée, orientation vers le bord.", true),
        AquaticSkill.CRAWL to Guide("Crawl et coordination", "Améliorer un seul point technique à la fois.",
            "Conservez les passages courts de l’école crawl du Studio : respiration, alignement ou coordination. Restez à une allure facile et arrêtez-vous au bord dès que le geste ou la respiration se dégrade.",
            "Point travaillé, confort et retour de l’enseignant ; la distance ne certifie pas l’efficacité."),
        AquaticSkill.ENDURANCE to Guide("Endurance de nage", "Nager régulièrement avec une technique et une respiration confortables.",
            "Utilisez une séance piscine du moteur multisport adaptée à votre historique. Gardez des pauses au bord et réduisez la séance si le geste se dégrade. N’augmentez pas simultanément la durée et la difficulté technique.",
            "Durée réellement nagée, distance facultative, pauses, effort ressenti et qualité déclarée."),
        AquaticSkill.SUPERVISED_COURSE to Guide("Parcours aquatique encadré", "Définir avec l’enseignant un parcours compatible avec les acquis observés.",
            "Objectif à discuter avec un enseignant uniquement. Lui seul organise les obstacles, immersions, moyens de surveillance et conditions d’arrêt. L’application ne fournit pas de parcours autonome.",
            "Conditions du parcours et compétences observées par l’enseignant.", true),
        AquaticSkill.OBJECT_TRANSPORT to Guide("Transport d’objet encadré", "Aborder une tâche avancée dans un cadre pédagogique adapté.",
            "Objectif réservé à un enseignement adapté. L’enseignant choisit l’objet, les aides et les conditions. Aucune charge, distance ou immersion n’est prescrite par l’application.",
            "Tâche et aides choisies par l’enseignant, observation datée.", true),
    )
    const val SAFETY = "Piscine surveillée. Le téléphone reste au sec : préparez avant, renseignez après. Pas d’apnée prolongée ou chronométrée, ni d’hyperventilation. Arrêtez en cas de gêne, vertige ou essoufflement inhabituel et prévenez le personnel."
    fun valid(v: AquaticLesson): Boolean = v.version == 1 && v.id.length in 1..100 &&
        v.preparedAt in 0L..253402300799999L && v.goal.isNotBlank() && v.goal.length <= 1000 &&
        (!guides.getValue(v.skill).teacherRequired || v.teacherPlanned) &&
        (v.activityId?.let { it.length in 1..100 } ?: true) && v.observations.size <= 100 &&
        v.observations.all { o -> o.skill == v.skill && o.at in 0L..253402300799999L && o.note.isNotBlank() && o.note.length <= 2000 &&
            (o.teacher?.let { it.length in 1..120 } ?: true) &&
            (o.evidence !in setOf(AquaticEvidence.TEACHER_OBSERVED, AquaticEvidence.TEACHER_VALIDATED) || !o.teacher.isNullOrBlank()) &&
            (o.evidence == AquaticEvidence.DECLARED || v.activityId != null) }

    /** Observations stay visible if an activity is removed, but no longer establish practice. */
    fun practiced(lessons: List<AquaticLesson>, activities: List<Activity>, skill: AquaticSkill): Int {
        val observed = activities.filter { it.sport == "swim" && ActivityFacts.isObserved(it) }.map { it.id }.toSet()
        return lessons.filter { it.skill == skill }.mapNotNull { it.activityId }.toSet().count { it in observed }
    }
    fun suggested(lessons: List<AquaticLesson>): AquaticSkill = guides.keys.firstOrNull { skill ->
        lessons.flatMap { it.observations }.none { it.skill == skill && it.evidence == AquaticEvidence.TEACHER_VALIDATED }
    } ?: AquaticSkill.CRAWL
}
