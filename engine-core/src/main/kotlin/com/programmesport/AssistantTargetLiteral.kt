package com.programmesport

/** Source-offset-preserving absolute-target connector, including French keyboard decomposition. */
object AssistantTargetLiteral {
    /** Verbs that may introduce an absolute new target; the value still needs [PREFIX] («à 80 kg»). */
    const val VERBS="ajuste|ajuster|modifie|modifier|change|changer|mets|mettre|passe|passer|fixe|fixer|monte|monter|" +
        "remonte|remonter|baisse|baisser|descends|descendre|redescends|augmente|augmenter|reduis|reduire|diminue|diminuer|" +
        "vise|viser|amene|amener|porte|porter"
    const val PREFIX="(?:(?<![\\p{L}\\p{N}\\p{M}_])(?:a(?:\u0300)?|à|vers|pour)(?![\\p{L}\\p{M}_])\\s*|=\\s*)"
}
