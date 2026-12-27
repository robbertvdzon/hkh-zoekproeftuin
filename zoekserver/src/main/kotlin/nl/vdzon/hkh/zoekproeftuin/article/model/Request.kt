package nl.vdzon.hkh.zoekproeftuin.article.model

import java.util.UUID

/** Een unieke sleutel per zoekactie, verdieping, redactie of chatbeurt. */
data class Request(val id: UUID, val question: String, val literal: Boolean,
                   val continuation: String?, val adjustment: String?, val chat: String?)
