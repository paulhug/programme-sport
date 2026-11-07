package com.programmesport.physiology

/** Recommandation d'intensité pour la séance du jour (METHODES.md §4). */
enum class AdviceLabel { LIGHTEN, MAINTAIN, PUSH, UNKNOWN;

    val french: String
        get() = when (this) {
            LIGHTEN -> "alléger"
            MAINTAIN -> "maintenir"
            PUSH -> "possible de pousser"
            UNKNOWN -> "inconnu"
        }
}

data class Advice(
    val label: AdviceLabel,
    val reasons: List<String>,
)

/**
 * Règle de décision (METHODES.md §4, règle du prototype fondée sur les sorties
 * sourcées) : *alléger* si l'état du jour est fatigué ou si la charge récente
 * dépasse de plus de la moitié le niveau habituel ; *possible de pousser* si
 * l'état est frais et l'équilibre relatif ≤ +0,25 ; *maintenir* sinon ;
 * *inconnu* quand ni l'état ni l'équilibre ne sont exploitables.
 */
object IntensityAdvice {
    /** Au-delà, la charge récente dépasse de plus de la moitié l'habitude (Hulin 2016, sans langage médical). */
    const val RELATIVE_LIGHTEN_ABOVE = 0.5

    /** Possible de pousser seulement si l'équilibre relatif est connu et sous ce seuil. */
    const val RELATIVE_PUSH_BELOW = 0.25

    fun decide(recovery: RecoverySnapshot, balance: LoadBalance): Advice {
        val state = recovery.state
        val relative = balance.relative

        if (state == RecoveryLabel.UNKNOWN && balance.difference == null) {
            return Advice(
                AdviceLabel.UNKNOWN,
                listOf(
                    "Recommandation inconnue : ton état de récupération et ton équilibre de charge sont inconnus.",
                ),
            )
        }

        if (state == RecoveryLabel.TIRED) {
            val why = mutableListOf("Aujourd'hui, allège la séance : ton état de récupération est fatigué.")
            why += recovery.signals.filter { it.outcome == SignalOutcome.UNFAVORABLE }.flatMap { it.reasons }
            return Advice(AdviceLabel.LIGHTEN, why)
        }
        if (relative != null && relative > RELATIVE_LIGHTEN_ABOVE) {
            return Advice(
                AdviceLabel.LIGHTEN,
                listOf(
                    "Aujourd'hui, allège la séance : ta charge des 7 derniers jours dépasse de plus de la moitié ton niveau habituel (+${French.number(relative * 100)} %).",
                    "Ta charge récente (7 jours) : ${French.number(balance.acute ?: 0.0)} UA, contre ${French.number(balance.chronic ?: 0.0)} UA d'habitude.",
                ),
            )
        }

        if (state == RecoveryLabel.FRESH) {
            if (relative != null && relative <= RELATIVE_PUSH_BELOW) {
                return Advice(
                    AdviceLabel.PUSH,
                    listOf(
                        "Tu peux pousser aujourd'hui : ton état de récupération est frais et ta charge récente reste proche de ton niveau habituel (+${French.number(relative * 100)} %).",
                    ),
                )
            }
            if (relative == null) {
                return Advice(
                    AdviceLabel.MAINTAIN,
                    listOf(
                        "Maintiens l'intensité prévue : ton état de récupération est frais, mais ton niveau habituel est trop faible pour juger l'équilibre de charge.",
                    ),
                )
            }
        }

        val why = mutableListOf<String>()
        why += when (state) {
            RecoveryLabel.NORMAL -> "Maintiens l'intensité prévue : ton état de récupération est normal."
            RecoveryLabel.FRESH -> "Maintiens l'intensité prévue : tu es frais, mais ta charge récente est déjà nettement au-dessus de ton niveau habituel."
            else -> "Maintiens l'intensité prévue."
        }
        if (balance.difference == null) why.add("Ton équilibre de charge est inconnu.")
        return Advice(AdviceLabel.MAINTAIN, why)
    }
}
