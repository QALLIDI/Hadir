package ma.qallidi.hadir.domain.engine

import java.text.Normalizer
import java.time.Duration
import java.time.Instant

/** A notification posted by the STid app, reduced to what we read. Never modified or dismissed (observe-only). */
data class StidNotice(
    val packageName: String,
    val key: String,
    val title: String,
    val text: String,
    val ongoing: Boolean,
    val at: Instant,
)

enum class StidMode { ANY, KEYWORDS }

/** Configurable because STid's exact wording is still unknown (DAT §12 item 1). */
data class StidRules(
    val packageName: String = DEFAULT_PACKAGE,
    val mode: StidMode = StidMode.ANY,
    val successKeywords: List<String> = emptyList(),
    val failureKeywords: List<String> = DEFAULT_FAILURE,
    /** STid's permanent "Bluetooth enabled" notification appears when the app is opened, not when badging. */
    val ignoreOngoing: Boolean = true,
    val dedupeWindow: Duration = Duration.ofSeconds(20),
) {
    companion object {
        const val DEFAULT_PACKAGE = "com.stid.stidmobileid"
        val DEFAULT_FAILURE = listOf("echec", "fail", "erreur", "error", "refus", "denied", "portee", "range", "impossible")
    }
}

enum class StidVerdict {
    BADGE, FAILED, OTHER_APP, ONGOING_IGNORED, DUPLICATE, NO_MATCH,

    /** Not a badge: a note in the badge log (e.g. the position check after a badge). */
    INFO;

    val isBadge get() = this == BADGE
}

object StidMatcher {

    /**
     * @param previous the last STid notice seen (any verdict), to drop re-posts of the same notification.
     * @param lastBadgeAt when the last notice classified as BADGE arrived.
     */
    fun classify(n: StidNotice, rules: StidRules, previous: StidNotice?, lastBadgeAt: Instant?): StidVerdict {
        if (!n.packageName.equals(rules.packageName, ignoreCase = true)) return StidVerdict.OTHER_APP
        if (n.ongoing && rules.ignoreOngoing) return StidVerdict.ONGOING_IGNORED

        val content = normalize("${n.title} ${n.text}")
        if (rules.failureKeywords.any { it.isNotBlank() && content.contains(normalize(it)) }) return StidVerdict.FAILED
        if (rules.mode == StidMode.KEYWORDS &&
            rules.successKeywords.none { it.isNotBlank() && content.contains(normalize(it)) }
        ) {
            return StidVerdict.NO_MATCH
        }

        val samePost = previous != null && previous.key == n.key &&
            normalize("${previous.title} ${previous.text}") == content
        if (samePost) return StidVerdict.DUPLICATE
        if (lastBadgeAt != null && Duration.between(lastBadgeAt, n.at).abs() < rules.dedupeWindow) return StidVerdict.DUPLICATE
        return StidVerdict.BADGE
    }

    /** Lower case, accents removed: "Échec" and "echec" match the same keyword. */
    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

    fun parseKeywords(csv: String): List<String> = csv.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * STid shows "Successful identification : <reader>" inside its own app when a badge works (no notification).
 * Hadir reads that line from STid's screen (accessibility, STid only). Pure.
 */
object StidScreenMatcher {
    private val success = listOf("successful identification", "identification reussie", "identification successful")
    private val failure = listOf("fail", "echec", "error", "erreur", "refus", "denied")

    /** The success line among the texts on STid's screen, or null. */
    fun successLine(texts: List<String>): String? = texts.firstOrNull { t ->
        val n = StidMatcher.normalize(t)
        success.any { n.contains(it) } && failure.none { n.contains(it) }
    }?.trim()
}
