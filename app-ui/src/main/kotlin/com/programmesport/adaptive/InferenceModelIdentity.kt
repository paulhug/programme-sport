package com.programmesport.adaptive

import android.content.Context
import com.programmesport.AssistantFallbackReason
import com.programmesport.LocalInferenceUnavailable
import com.programmesport.LocalModelCard
import kotlinx.serialization.Serializable

/** Correlation metadata only. Presence is not a verified hash or a successful inference. */
@Serializable
internal data class InferenceModelIdentity(val modelId:String,val fileToken:String) {
    override fun toString()="InferenceModelIdentity(REDACTED)"
}

internal fun assistantModelIdentity(context:Context,model:LocalModelCard=assistantSelectedCard(context)):
    InferenceModelIdentity?=assistantFileToken(context,model)?.let {InferenceModelIdentity(model.id,it)}

internal fun requireInferenceIdentity(expected:InferenceModelIdentity,actual:InferenceModelIdentity?) {
    if (expected != actual) throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_FILE_ALTERED,
        "Le modèle de cette demande a changé ou son identité n’est pas attestée ; réessayez.")
}
