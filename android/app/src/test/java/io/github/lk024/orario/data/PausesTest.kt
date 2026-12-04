package io.github.lk024.orario.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PausesTest {

    private val christmas = Pause.of(LocalDate.of(2026, 12, 23), LocalDate.of(2027, 1, 6), "Natale")
    private val bridge = Pause.of(LocalDate.of(2027, 4, 26), LocalDate.of(2027, 4, 26))
    private val year = SchoolYear.of(LocalDate.of(2026, 9, 14), LocalDate.of(2027, 6, 9))
    private val calendar = PauseCalendar(listOf(christmas, bridge), year)

    @Test
    fun labelIsTheNameThenInPauseThenHolidays() {
        assertEquals("Natale", calendar.labelOn(LocalDate.of(2026, 12, 31)))
        assertEquals("In pausa", calendar.labelOn(LocalDate.of(2027, 4, 26)))
        assertEquals("Vacanze", calendar.labelOn(LocalDate.of(2027, 7, 1)))
        assertEquals("Vacanze", calendar.labelOn(LocalDate.of(2026, 9, 13)))
        assertNull(calendar.labelOn(LocalDate.of(2026, 9, 14)))
        assertNull(calendar.labelOn(LocalDate.of(2027, 6, 9)))
    }

    @Test
    fun upcomingHidesFinishedPauses() {
        assertEquals(listOf(bridge), calendar.upcoming(LocalDate.of(2027, 1, 7)))
        assertEquals(listOf(christmas, bridge), calendar.upcoming(LocalDate.of(2027, 1, 6)))
    }

    @Test
    fun oldScriptWithoutPausesIsUnsupported() {
        assertEquals(RemotePauses.Unsupported, parseRemotePauses("""{"substitutions":[],"pause":null}"""))
    }

    @Test
    fun pausesAndSchoolYearAreRead() {
        val text = """{"pauses":[{"from":"2026-12-23","to":"2027-01-06","name":"Natale"},{"from":"2027-04-26","to":"2027-04-26","name":null}],
            "schoolYear":{"start":"2026-09-14","end":"2027-06-09"}}"""
        assertEquals(RemotePauses.Known(calendar), parseRemotePauses(text))
    }

    @Test
    fun emptyListAndNoSchoolYear() {
        assertEquals(RemotePauses.Known(PauseCalendar()), parseRemotePauses("""{"pauses":[],"schoolYear":null}"""))
    }

    @Test(expected = IllegalStateException::class)
    fun scriptErrorsAreReported() {
        parseRemotePauses("""{"error":"unauthorized"}""")
    }
}
