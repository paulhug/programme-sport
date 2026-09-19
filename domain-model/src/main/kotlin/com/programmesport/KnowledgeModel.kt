package com.programmesport

import kotlinx.serialization.Serializable

@Serializable
data class KnowledgeReference(val id: String, val title: String, val source: String,
    val published: String, val reviewed: String, val evidence: String, val licence: String,
    val limits: String, val url: String? = null)

@Serializable
data class KnowledgeDocument(val id: String, val title: String, val domain: String,
    val text: String, val references: List<String>, val keywords: List<String> = emptyList())

@Serializable
data class KnowledgePack(val id: String, val version: String, val schema: Int = 1,
    val family: String = "documentation", val reviewed: String, val changelog: String,
    val references: List<KnowledgeReference>, val documents: List<KnowledgeDocument>)

data class KnowledgeHit(val document: KnowledgeDocument, val references: List<KnowledgeReference>,
    val packVersion: String)
