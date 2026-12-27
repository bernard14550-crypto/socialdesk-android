package com.socialdesk.android.tasks

import java.net.URI
import java.util.Locale
import java.util.UUID

/**
 * Parses task text copied by the user from PR.SOCIAL.
 * It only extracts task metadata; it never performs Instagram interactions.
 */
object PrSocialTaskParser {
    private val instagramHost = Regex("""(^|\\.)instagram\\.com$""", RegexOption.IGNORE_CASE)
    private val proofPattern = Regex(
        """(capture d'écran|screenshot|joindre.*preuve|ajouter.*capture|preuve visuelle|upload.*proof)""",
        RegexOption.IGNORE_CASE
    )
    private val handlePattern = Regex("""@[A-Za-z0-9._]{1,30}""")
    private val rewardPattern = Regex("""\\$\\s*(\\d+(?:[.,]\\d{1,6})?)""")

    fun parse(description: String): PrSocialTask? {
        val text = description.trim().replace(Regex("""\\s+"""), " ")
        if (text.isBlank()) return null

        val kind = classify(text) ?: "OTHER"
        val target = extractInstagramUrl(text)
        val targetLabel = handlePattern.find(text)?.value
        val reward = rewardPattern.find(text)?.groupValues?.getOrNull(1)
            ?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val now = System.currentTimeMillis()

        return PrSocialTask(
            id = UUID.randomUUID().toString(),
            title = text.take(180),
            kind = kind,
            targetUrl = target,
            assignedProfileId = null,
            status = TaskStatus.QUEUED,
            requiresProof = proofPattern.containsMatchIn(text),
            createdAt = now,
            updatedAt = now,
            targetLabel = targetLabel,
            rewardUsd = reward
        )
    }

    fun parseMany(raw: String): List<PrSocialTask> =
        raw.lineSequence()
            .mapNotNull(::parse)
            .toList()

    fun classify(text: String): String? {
        val t = text.lowercase(Locale.ROOT)
        return when {
            Regex("""\\b(comment|comments|commenter|commentaire|commentaires)\\b""").containsMatchIn(t) -> "COMMENT"
            Regex("""\\b(repost|reposter|republication|repartager)\\b""").containsMatchIn(t) -> "REPOST"
            Regex("""\\b(enregistrer|sauvegarder|save)\\b""").containsMatchIn(t) -> "SAVE"
            Regex("""\\b(story|stories)\\b""").containsMatchIn(t) -> "STORY"
            Regex("""\\b(like|likes|j'aime|aimer|aimez)\\b""").containsMatchIn(t) -> "LIKE"
            Regex("""\\b(vue|vues|view|views|regarder|voir|watch)\\b""").containsMatchIn(t) -> "VIEW"
            Regex("""\\b(abonnement|abonnements|s'abonner|abonner|suivre|follow)\\b""").containsMatchIn(t) -> "FOLLOW"
            else -> null
        }
    }

    fun extractInstagramUrl(text: String): String? {
        val candidate = Regex("""https?://[^\\s<>"']+""", RegexOption.IGNORE_CASE)
            .findAll(text)
            .map { it.value.trimEnd('.', ',', ';', ')', ']', '}') }
            .firstOrNull { raw ->
                runCatching {
                    val host = URI(raw).host ?: return@runCatching false
                    instagramHost.matches(host)
                }.getOrDefault(false)
            } ?: return null

        return runCatching {
            val uri = URI(candidate)
            if (uri.scheme !in setOf("http", "https")) null
            else URI("https", uri.userInfo, uri.host, uri.port, uri.path, uri.query, null).toString()
        }.getOrNull()
    }
}
