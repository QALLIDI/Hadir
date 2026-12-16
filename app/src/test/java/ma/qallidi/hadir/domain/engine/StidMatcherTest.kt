package ma.qallidi.hadir.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class StidMatcherTest {
    private val t0 = Instant.parse("2026-12-14T12:36:00Z")
    private val rules = StidRules()

    private fun notice(text: String, title: String = "STid Mobile ID", key: String = "k1", ongoing: Boolean = false, sec: Long = 0) =
        StidNotice(StidRules.DEFAULT_PACKAGE, key, title, text, ongoing, t0.plusSeconds(sec))

    @Test fun `any STid notification is a badge by default`() {
        assertEquals(StidVerdict.BADGE, StidMatcher.classify(notice("Badge envoyé"), rules, null, null))
    }

    @Test fun `other apps are ignored`() {
        val n = notice("Badge envoyé").copy(packageName = "com.whatsapp")
        assertEquals(StidVerdict.OTHER_APP, StidMatcher.classify(n, rules, null, null))
    }

    @Test fun `failure words win, with or without accents`() {
        assertEquals(StidVerdict.FAILED, StidMatcher.classify(notice("Échec de l'identification"), rules, null, null))
        assertEquals(StidVerdict.FAILED, StidMatcher.classify(notice("Lecteur hors de portée"), rules, null, null))
    }

    @Test fun `keyword mode needs a success word`() {
        val k = rules.copy(mode = StidMode.KEYWORDS, successKeywords = listOf("identifié", "accès"))
        assertEquals(StidVerdict.NO_MATCH, StidMatcher.classify(notice("Service actif"), k, null, null))
        assertEquals(StidVerdict.BADGE, StidMatcher.classify(notice("Vous êtes identifie"), k, null, null))
    }

    @Test fun `re-post of the same notification is a duplicate`() {
        val first = notice("Badge envoyé")
        val again = notice("Badge envoyé", sec = 300)
        assertEquals(StidVerdict.DUPLICATE, StidMatcher.classify(again, rules, first, null))
    }

    @Test fun `two badges seconds apart count once`() {
        val first = notice("Badge envoyé", key = "a")
        val second = notice("Accès autorisé", key = "b", sec = 8)
        assertEquals(StidVerdict.DUPLICATE, StidMatcher.classify(second, rules, first, first.at))
        val later = notice("Accès autorisé", key = "b", sec = 60)
        assertEquals(StidVerdict.BADGE, StidMatcher.classify(later, rules, first, first.at))
    }

    @Test fun `STid's permanent Bluetooth enabled notification is ignored by default`() {
        val n = notice("Bluetooth enabled", title = "", ongoing = true)
        assertEquals(StidVerdict.ONGOING_IGNORED, StidMatcher.classify(n, rules, null, null))
        assertEquals(StidVerdict.BADGE, StidMatcher.classify(n, rules.copy(ignoreOngoing = false), null, null))
    }

    @Test fun `keywords parse from a comma list`() {
        assertEquals(listOf("a b", "c", "d"), StidMatcher.parseKeywords(" a b, c;\nd,, "))
    }
}
