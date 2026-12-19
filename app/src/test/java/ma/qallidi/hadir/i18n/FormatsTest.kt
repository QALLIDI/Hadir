package ma.qallidi.hadir.i18n

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class FormatsTest {
    private val thu = LocalDate.of(2026, 12, 17)

    @Test fun `long dates in three languages`() {
        assertEquals("Thursday 17 December", Formats.dayLong(Lang.EN, thu))
        assertEquals("Jeudi 17 décembre", Formats.dayLong(Lang.FR, thu))
        assertEquals("الخميس 17 دجنبر", Formats.dayLong(Lang.AR, thu))
    }

    @Test fun `moroccan arabic month names`() {
        assertEquals("غشت", Formats.month(Lang.AR, 8))
        assertEquals("يوليوز", Formats.month(Lang.AR, 7))
    }

    @Test fun `durations use h in latin languages and a colon in arabic`() {
        assertEquals("6h12", Formats.hm(Lang.FR, 372))
        assertEquals("6:12", Formats.hm(Lang.AR, 372))
        assertEquals("−0h04", Formats.hm(Lang.EN, -4))
        assertEquals("+0h20", Formats.signedHm(Lang.EN, 20))
    }

    @Test fun `times are always western digits`() {
        assertEquals("08:05", Formats.time(LocalTime.of(8, 5)))
    }

    @Test fun `arabic plural forms`() {
        assertEquals("يوم واحد", StringsAr.days(1))
        assertEquals("يومان", StringsAr.days(2))
        assertEquals("9 أيام", StringsAr.days(9))
        assertEquals("12 يومًا", StringsAr.days(12))
        assertEquals("دقيقتان", StringsAr.minutes(2))
        assertEquals("+40 نقطة اليوم", StringsAr.xpToday(40))
        assertEquals("+10 نقاط", StringsAr.xpPlus(10))
    }

    @Test fun `numbers keep western digits and the right separators`() {
        assertEquals("1,240 XP", StringsEn.xp(1240))
        assertEquals("1\u202F240 XP", StringsFr.xp(1240))
    }

    @Test fun `system language falls back to english`() {
        assertEquals(Lang.FR, AppLanguage.SYSTEM.resolve("fr"))
        assertEquals(Lang.AR, AppLanguage.SYSTEM.resolve("ar"))
        assertEquals(Lang.EN, AppLanguage.SYSTEM.resolve("es"))
        assertEquals(Lang.AR, AppLanguage.AR.resolve("fr"))
    }
}
