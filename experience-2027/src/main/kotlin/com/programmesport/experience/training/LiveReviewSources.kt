package com.programmesport.experience.training

import com.programmesport.Codec
import com.programmesport.Session
import java.security.MessageDigest
import kotlinx.serialization.encodeToString

/** RAM source binding shared by live sheets; restoration never blesses a later source with old fields. */
object LiveReviewSources {
    fun stamp(source: Session): String = MessageDigest.getInstance("SHA-256")
        .digest(Codec.json.encodeToString(source).toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    fun matches(original: Session, savedStamp: String, visible: Session, canonical: Session?): Boolean =
        original == visible && original == canonical && stamp(original) == savedStamp && original.finished == null
}
