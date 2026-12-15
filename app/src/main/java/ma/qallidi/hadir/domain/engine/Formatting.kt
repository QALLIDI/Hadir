package ma.qallidi.hadir.domain.engine

import java.time.Duration

/** One formatter for all durations (CLAUDE.md): 5h12, 52 min, −0h14, 1:01:43. */
object DurationFormatter {
    fun hoursMinutes(d: Duration): String {
        val m = d.toMinutes().coerceAtLeast(0)
        return "${m / 60}h${(m % 60).toString().padStart(2, '0')}"
    }

    fun minutes(d: Duration): String = "${d.toMinutes().coerceAtLeast(0)} min"

    fun signed(d: Duration): String = (if (d.isNegative) "−" else "+") + hoursMinutes(d.abs())

    fun clock(d: Duration): String {
        val s = d.seconds.coerceAtLeast(0)
        return "${s / 3600}:${((s / 60) % 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}"
    }
}
