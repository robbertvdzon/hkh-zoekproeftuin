package nl.vdzon.hkh.zoekproeftuin.article.api.model

data class AnswerRequest(val text: String, val continuation: String? = null, val adjustment: String? = null)
