package com.programmesport

/** Source-offset-preserving absolute-target connector, including French keyboard decomposition. */
object AssistantTargetLiteral {
    const val PREFIX="(?:(?<![\\p{L}\\p{N}\\p{M}_])(?:a(?:\u0300)?|à|vers|pour)(?![\\p{L}\\p{M}_])\\s*|=\\s*)"
}
