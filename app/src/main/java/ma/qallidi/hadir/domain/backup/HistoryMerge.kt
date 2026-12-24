package ma.qallidi.hadir.domain.backup

import ma.qallidi.hadir.domain.evidence.IntegrityChain

/**
 * Puts a saved history back after a reinstall, together with whatever was recorded since. Pure.
 *
 * The record must stay honest: a file whose signal chain is broken is refused, a break already on this phone is
 * never hidden, and an event keeps its "badge" only if the file also holds the STid signal behind it.
 */
object HistoryMerge {

    data class Signal(
        val source: String, val kind: String, val atUtc: Long, val payload: String?, val createdAt: Long,
        val prevHash: String?, val hash: String?,
    )

    data class Event(
        val id: Long, val day: String, val direction: String, val atUtc: Long, val badgeAtUtc: Long?, val sources: String,
        val manual: Boolean, val reason: String?, val note: String?, val createdAt: Long, val updatedAt: Long,
    )

    data class Revision(val eventId: Long, val oldJson: String?, val newJson: String, val changedAt: Long, val reason: String?)

    data class History(val signals: List<Signal>, val events: List<Event>, val revisions: List<Revision>)

    class DamagedException(message: String) : Exception(message)

    /** @return everything the database should hold, or null when this phone already has all of the backup. */
    fun merge(backup: History, local: History): History? {
        if (isBroken(backup.signals)) throw DamagedException("The backup was modified")
        if (isBroken(local.signals)) throw DamagedException("The history on this phone was modified")

        val known = local.signals.map(::key).toSet()
        if (backup.signals.isNotEmpty() && backup.signals.all { key(it) in known }) return null

        // Signals: the saved chain first, as it was; those recorded since are chained after it.
        val saved = backup.signals.map(::key).toSet()
        val signals = backup.signals.toMutableList()
        var last = backup.signals.lastOrNull { it.hash != null }?.hash ?: IntegrityChain.GENESIS
        local.signals.filter { key(it) !in saved }.forEach { s ->
            signals += if (s.hash == null) s else {
                val hash = IntegrityChain.link(last, s.source, s.kind, s.atUtc, s.createdAt)
                s.copy(prevHash = last, hash = hash).also { last = hash }
            }
        }

        // Events: the creation time identifies one even after it was corrected; the latest version wins.
        val badges = backup.signals.filter { it.source == STID }.map { it.atUtc }.toSet()
        val fromBackup = backup.events.map { supported(it, badges) }
        val localByCreation = local.events.associateBy { it.createdAt }
        val savedCreations = fromBackup.map { it.createdAt }.toSet()
        val events = mutableListOf<Event>()
        val newIdOfBackup = mutableMapOf<Long, Long>()
        val newIdOfLocal = mutableMapOf<Long, Long>()
        var id = 0L
        fromBackup.forEach { b ->
            val l = localByCreation[b.createdAt]
            id++
            newIdOfBackup[b.id] = id
            if (l != null) newIdOfLocal[l.id] = id
            events += (if (l != null && l.updatedAt >= b.updatedAt) l else b).copy(id = id)
        }
        local.events.filter { it.createdAt !in savedCreations }.forEach { l ->
            id++
            newIdOfLocal[l.id] = id
            events += l.copy(id = id)
        }

        // Audit trail: all of it. Revisions of deleted events get ids that match no event.
        fun moved(r: Revision, ids: Map<Long, Long>) = r.copy(eventId = ids[r.eventId] ?: -r.eventId)
        val revisions = (backup.revisions.map { moved(it, newIdOfBackup) } + local.revisions.map { moved(it, newIdOfLocal) })
            .distinctBy { listOf(it.changedAt, it.reason, it.oldJson, it.newJson) }
            .sortedBy { it.changedAt }
        return History(signals, events, revisions)
    }

    /** A "badge" without its STid signal in the file was typed in: it comes back as a manual event. */
    private fun supported(e: Event, badges: Set<Long>): Event {
        val sources = e.sources.split(',').filter { it.isNotBlank() }
        if (STID !in sources || (e.badgeAtUtc != null && e.badgeAtUtc in badges)) return e
        return e.copy(badgeAtUtc = null, sources = (sources - STID + MANUAL).distinct().joinToString(","), manual = true)
    }

    private fun key(s: Signal) = listOf(s.source, s.kind, s.atUtc, s.createdAt)

    private fun isBroken(signals: List<Signal>) = IntegrityChain.verify(
        signals.map { IntegrityChain.Row(it.source, it.kind, it.atUtc, it.createdAt, it.prevHash, it.hash) },
    ) is IntegrityChain.Result.Broken

    private const val STID = "STID"
    private const val MANUAL = "MANUAL"
}
