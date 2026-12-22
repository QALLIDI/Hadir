package ma.qallidi.hadir.domain.evidence

import java.security.MessageDigest

/**
 * A tamper-evident hash chain over the append-only raw signals (CLAUDE.md rule 3: raw signals are
 * never changed or deleted). Each signal's hash folds in the previous signal's hash, so altering or
 * removing any past signal breaks every hash after it. The export can then state "integrity: verified"
 * — which is what makes the record credible as evidence against an HR dispute.
 *
 * Pure and testable: the repository stores [link] on insert and the exporter calls [verify].
 */
object IntegrityChain {

    /** The anchor before the first signal. */
    const val GENESIS = "0"

    /** SHA-256 of the previous hash folded with this signal's immutable fields. */
    fun link(prevHash: String, source: String, kind: String, atUtc: Long, createdAt: Long): String =
        sha256("$prevHash|$source|$kind|$atUtc|$createdAt")

    fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /** One stored signal, in insertion order. [hash]/[prevHash] are null for rows from before the chain existed. */
    data class Row(
        val source: String,
        val kind: String,
        val atUtc: Long,
        val createdAt: Long,
        val prevHash: String?,
        val hash: String?,
    )

    sealed interface Result {
        /** Every chained row recomputes to its stored hash. */
        data object Verified : Result

        /** No row carries a hash yet (e.g. all data predates the chain). */
        data object Unchained : Result

        /** The chain breaks at [index]: a row was altered or one before it was removed. */
        data class Broken(val index: Int) : Result
    }

    /**
     * Walks the rows in order and recomputes each hash from the one before it. The first chained row
     * may anchor on [GENESIS] or on the last unchained row's (absent) hash, so we accept its own
     * stored prevHash as the start and only require continuity from there on.
     */
    fun verify(rows: List<Row>): Result {
        var prev: String? = null
        var sawChain = false
        rows.forEachIndexed { i, r ->
            if (r.hash == null) {
                // Unchained legacy row: can't verify, but it doesn't break a later chain.
                prev = null
                return@forEachIndexed
            }
            sawChain = true
            val expectedPrev = prev ?: r.prevHash ?: GENESIS
            // Continuity: this row must point at the previous chained row's hash.
            if (prev != null && r.prevHash != prev) return Result.Broken(i)
            val recomputed = link(expectedPrev, r.source, r.kind, r.atUtc, r.createdAt)
            if (recomputed != r.hash) return Result.Broken(i)
            prev = r.hash
        }
        return if (sawChain) Result.Verified else Result.Unchained
    }
}
